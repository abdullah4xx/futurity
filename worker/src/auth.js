// Accounts, sessions, the auth guard, and the password change.
// The password is never logged, never echoed, and never stored except as its
// three password columns.

import {
  json, err, readJson, clientIp, validUsername, validPassword, validDisplayName,
  reservedUsername, sessionCookie, clearedCookie, cookieValue,
} from "./http.js";
import {
  makePassword, checkPassword, DUMMY_ROW, sha256Hex, newToken, normalizeInvite, inviteShapeOk,
} from "./crypto.js";
import { newUserId, userOut, activity, throttleCheck, throttleFail, throttleClear } from "./db.js";
import { validateEnvelope, getKeys } from "./keys.js";

const SESSION_TTL = 30 * 24 * 3600 * 1000;
const REFRESH_BELOW = 15 * 24 * 3600 * 1000;
const LOGIN_LIMIT = 8;
const LOGIN_WINDOW = 15 * 60 * 1000;
const SIGNUP_LIMIT = 5;
const SIGNUP_WINDOW = 60 * 60 * 1000;
const COOKIE_MAX_AGE = 2592000;

const PLATFORMS = new Set(["app", "web", "telegram"]);

export async function createSession(env, userId, request, platform) {
  const token = newToken();
  const id = await sha256Hex(token);
  const now = Date.now();
  await env.DB.prepare(
    "INSERT INTO sessions (id, user_id, created_at, expires_at, last_seen_at, ua, platform) VALUES (?, ?, ?, ?, ?, ?, ?)"
  ).bind(id, userId, now, now + SESSION_TTL, now,
         String(request.headers.get("User-Agent") || "").slice(0, 200), platform).run();
  return { token, createdAt: now, expiresAt: now + SESSION_TTL, platform };
}

// Never throws. { ok, userId, sessionId, platform, createdAt, expiresAt, via }
export async function requireAuth(request, env, ctx) {
  const header = request.headers.get("Authorization") || "";
  const m = /^Bearer\s+(fm_[A-Za-z0-9_-]{43})$/.exec(header);
  const cookie = m ? "" : cookieValue(request, "fm_session");
  const token = m ? m[1] : cookie;
  const via = m ? "header" : "cookie";
  if (!token || !/^fm_[A-Za-z0-9_-]{43}$/.test(token)) return { ok: false };
  if (via === "cookie" && !["GET", "HEAD"].includes(request.method)) {
    const origin = request.headers.get("Origin");
    if (!origin || origin !== new URL(request.url).origin) return { ok: false, csrf: true };
  }
  const id = await sha256Hex(token);
  const row = await env.DB.prepare(
    `SELECT s.id, s.user_id, s.created_at, s.expires_at, s.platform, u.disabled
       FROM sessions s JOIN users u ON u.id = s.user_id
      WHERE s.id = ? AND s.revoked_at IS NULL`
  ).bind(id).first();
  const now = Date.now();
  if (!row || row.disabled || row.expires_at <= now) return { ok: false };
  if (row.expires_at - now < REFRESH_BELOW) {
    ctx.waitUntil(
      env.DB.prepare("UPDATE sessions SET expires_at = ?, last_seen_at = ? WHERE id = ?")
        .bind(now + SESSION_TTL, now, id).run()
    );
  }
  return {
    ok: true,
    userId: row.user_id,
    sessionId: row.id,
    platform: row.platform,
    createdAt: row.created_at,
    expiresAt: row.expires_at,
    via,
  };
}

export async function signup(request, env, ctx) {
  const ip = clientIp(request);
  const signupKey = `signup:${ip}`;
  const gate = await throttleCheck(env, signupKey);
  if (gate.blocked) return err("too_many_attempts", 429, { "Retry-After": String(gate.retryAfter) });

  const parsed = await readJson(request);
  if (parsed.tooLarge) return err("too_large");
  if (parsed.bad) return err("bad_request");
  const body = parsed.body;

  // 1. body shape, username, password
  const usernameLower = validUsername(body.username);
  if (!usernameLower) return err("bad_request");
  const usernameTyped = body.username.trim();
  const displayName = validDisplayName(body.displayName, usernameTyped);
  if (displayName === null) return err("bad_request");
  if (!validPassword(body.password, usernameLower)) return err("weak_password");

  let envelope = null;
  if (body.keyEnvelope !== undefined && body.keyEnvelope !== null) {
    if (!validateEnvelope(body.keyEnvelope)) return err("bad_envelope");
    envelope = body.keyEnvelope;
  }

  if (typeof body.inviteCode !== "string") return err("bad_request");
  const normalized = normalizeInvite(body.inviteCode);
  if (!inviteShapeOk(normalized)) return err("invalid_invite");

  // The attempt is counted here: anything that reached the invite check counts.
  await throttleFail(env, signupKey, SIGNUP_LIMIT, SIGNUP_WINDOW);

  // 2. the invite
  const invite = await env.DB.prepare("SELECT * FROM invite_codes WHERE code_hash = ?")
    .bind(await sha256Hex(normalized)).first();
  if (!invite) return err("invalid_invite");

  // 3. is it usable
  const now = Date.now();
  if (invite.expires_at !== null && invite.expires_at !== undefined && invite.expires_at <= now) {
    return err("invite_expired");
  }
  if (invite.revoked_at !== null || invite.uses >= invite.max_uses) return err("invite_exhausted");

  // 4. is the username free
  if (reservedUsername(usernameLower)) return err("username_taken");
  const taken = await env.DB.prepare("SELECT id FROM users WHERE username_lower = ?").bind(usernameLower).first();
  if (taken) return err("username_taken");

  // 5. spend the invite with a guarded update
  const userId = newUserId();
  const spent = await env.DB.prepare(
    `UPDATE invite_codes SET uses = uses + 1, used_by = ?, used_at = ?
      WHERE id = ? AND revoked_at IS NULL AND uses < max_uses
        AND (expires_at IS NULL OR expires_at > ?)`
  ).bind(userId, now, invite.id, now).run();
  if (!spent.meta || spent.meta.changes !== 1) return err("invite_exhausted");

  // 6. hash the password
  const pass = await makePassword(env, body.password);

  // 7. insert the user, releasing the invite if the username was lost in a race
  try {
    await env.DB.prepare(
      `INSERT INTO users (id, username, username_lower, display_name, pass_hash, pass_salt, pass_algo,
                          invite_id, created_at, updated_at, disabled, last_login_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?)`
    ).bind(userId, usernameTyped, usernameLower, displayName, pass.hash, pass.salt, pass.algo,
           invite.id, now, now, now).run();
  } catch (e) {
    const message = String((e && e.message) || "");
    if (/UNIQUE/i.test(message)) {
      await env.DB.prepare(
        "UPDATE invite_codes SET uses = uses - 1, used_by = NULL, used_at = NULL WHERE id = ?"
      ).bind(invite.id).run();
      return err("username_taken");
    }
    throw e;
  }

  // 8. envelope, session, activity
  if (envelope) {
    await env.DB.prepare(
      "INSERT INTO user_keys (user_id, envelope, key_version, created_at, updated_at) VALUES (?, ?, 1, ?, ?)"
    ).bind(userId, JSON.stringify(envelope), now, now).run();
  }
  const session = await createSession(env, userId, request, "app");
  await activity(env, { userId, action: "signup", entity: "user", entityId: userId });
  await activity(env, { userId, action: "invite_used", entity: "invite", entityId: invite.id });

  return json({
    user: { id: userId, username: usernameTyped, displayName, createdAt: now },
    token: session.token,
    keys: envelope ? { version: 1, envelope } : null,
    session: { createdAt: session.createdAt, expiresAt: session.expiresAt, platform: "app" },
  }, 201);
}

export async function login(request, env, ctx) {
  const ip = clientIp(request);
  const parsed = await readJson(request);
  if (parsed.tooLarge) return err("too_large");
  if (parsed.bad) return err("bad_request");
  const body = parsed.body;

  if (typeof body.username !== "string" || typeof body.password !== "string") return err("bad_request");
  const usernameLower = body.username.trim().toLowerCase();
  if (!usernameLower) return err("bad_request");
  let platform = "app";
  if (body.platform !== undefined && body.platform !== null) {
    if (!PLATFORMS.has(body.platform)) return err("bad_request");
    platform = body.platform;
  }

  const throttleKey = `login:${usernameLower}|${ip}`;
  const gate = await throttleCheck(env, throttleKey);
  if (gate.blocked) return err("too_many_attempts", 429, { "Retry-After": String(gate.retryAfter) });

  const user = await env.DB.prepare("SELECT * FROM users WHERE username_lower = ?").bind(usernameLower).first();
  if (!user) {
    await checkPassword(env, body.password, DUMMY_ROW); // same work as a real check
    await throttleFail(env, throttleKey, LOGIN_LIMIT, LOGIN_WINDOW);
    return err("invalid_credentials");
  }
  const ok = await checkPassword(env, body.password, user);
  if (!ok) {
    await throttleFail(env, throttleKey, LOGIN_LIMIT, LOGIN_WINDOW);
    return err("invalid_credentials");
  }
  if (user.disabled) return err("account_disabled");

  await throttleClear(env, throttleKey);
  const now = Date.now();
  await env.DB.prepare("UPDATE users SET last_login_at = ? WHERE id = ?").bind(now, user.id).run();

  // Opportunistic cleanup; never allowed to break a login.
  try {
    await env.DB.prepare("DELETE FROM sessions WHERE expires_at <= ? OR (revoked_at IS NOT NULL AND revoked_at <= ?)")
      .bind(now, now - 7 * 24 * 3600 * 1000).run();
  } catch (e) {
    // ignore
  }

  const session = await createSession(env, user.id, request, platform);
  await activity(env, { userId: user.id, action: "login", entity: "user", entityId: user.id, detail: { platform } });
  const keys = await getKeys(env, user.id);

  const headers = {};
  if (platform === "web") headers["Set-Cookie"] = sessionCookie(session.token, COOKIE_MAX_AGE);
  return json({
    user: userOut(user),
    token: session.token,
    keys,
    session: { createdAt: session.createdAt, expiresAt: session.expiresAt, platform },
  }, 200, headers);
}

export async function me(request, env, ctx, auth) {
  const user = await env.DB.prepare("SELECT * FROM users WHERE id = ?").bind(auth.userId).first();
  if (!user || user.disabled) return err("unauthorized");
  const keys = await getKeys(env, user.id);
  return json({
    user: userOut(user),
    keys,
    session: { createdAt: auth.createdAt, expiresAt: auth.expiresAt, platform: auth.platform },
  });
}

export async function logout(request, env, ctx, auth) {
  const parsed = await readJson(request);
  if (parsed.tooLarge) return err("too_large");
  if (parsed.bad) return err("bad_request");
  const all = parsed.body.all === true;

  const now = Date.now();
  if (all) {
    await env.DB.prepare("UPDATE sessions SET revoked_at = ? WHERE user_id = ? AND revoked_at IS NULL")
      .bind(now, auth.userId).run();
  } else {
    await env.DB.prepare("UPDATE sessions SET revoked_at = ? WHERE id = ?").bind(now, auth.sessionId).run();
  }
  await activity(env, { userId: auth.userId, action: "logout", entity: "user", entityId: auth.userId, detail: { all } });

  const headers = {};
  if (auth.via === "cookie") headers["Set-Cookie"] = clearedCookie();
  return json({ ok: true }, 200, headers);
}

export async function changePassword(request, env, ctx, auth) {
  const parsed = await readJson(request);
  if (parsed.tooLarge) return err("too_large");
  if (parsed.bad) return err("bad_request");
  const body = parsed.body;

  if (typeof body.current !== "string" || !body.current) return err("bad_request");
  if (typeof body.new !== "string") return err("bad_request");

  const user = await env.DB.prepare("SELECT * FROM users WHERE id = ?").bind(auth.userId).first();
  if (!user || user.disabled) return err("unauthorized");

  const throttleKey = `login:${user.username_lower}|${clientIp(request)}`;
  const gate = await throttleCheck(env, throttleKey);
  if (gate.blocked) return err("too_many_attempts", 429, { "Retry-After": String(gate.retryAfter) });

  const ok = await checkPassword(env, body.current, user);
  if (!ok) {
    await throttleFail(env, throttleKey, LOGIN_LIMIT, LOGIN_WINDOW);
    return err("invalid_credentials");
  }
  if (!validPassword(body.new, user.username_lower)) return err("weak_password");

  const existing = await env.DB.prepare("SELECT key_version FROM user_keys WHERE user_id = ?")
    .bind(user.id).first();
  const envelope = body.keyEnvelope;
  if (existing && (!envelope || typeof envelope !== "object")) return err("key_envelope_required");
  if (envelope !== undefined && envelope !== null && !validateEnvelope(envelope)) return err("bad_envelope");
  if (existing && !validateEnvelope(envelope)) return err("bad_envelope");

  const pass = await makePassword(env, body.new);
  const now = Date.now();

  const statements = [
    env.DB.prepare(
      "UPDATE users SET pass_hash = ?, pass_salt = ?, pass_algo = ?, updated_at = ? WHERE id = ?"
    ).bind(pass.hash, pass.salt, pass.algo, now, user.id),
    env.DB.prepare(
      "UPDATE sessions SET revoked_at = ? WHERE user_id = ? AND id <> ? AND revoked_at IS NULL"
    ).bind(now, user.id, auth.sessionId),
  ];
  if (existing && envelope) {
    statements.push(
      env.DB.prepare(
        "UPDATE user_keys SET envelope = ?, key_version = key_version + 1, updated_at = ? WHERE user_id = ?"
      ).bind(JSON.stringify(envelope), now, user.id)
    );
  }
  await env.DB.batch(statements);

  await activity(env, { userId: user.id, action: "password_changed", entity: "user", entityId: user.id });
  return json({ ok: true });
}

export async function deleteAccount(request, env, ctx, auth) {
  const parsed = await readJson(request);
  if (parsed.tooLarge) return err("too_large");
  if (parsed.bad) return err("bad_request");
  const body = parsed.body;

  if (typeof body.password !== "string" || !body.password) return err("bad_request");

  const user = await env.DB.prepare("SELECT * FROM users WHERE id = ?").bind(auth.userId).first();
  if (!user || user.disabled) return err("unauthorized");

  const throttleKey = `login:${user.username_lower}|${clientIp(request)}`;
  const gate = await throttleCheck(env, throttleKey);
  if (gate.blocked) return err("too_many_attempts", 429, { "Retry-After": String(gate.retryAfter) });

  const ok = await checkPassword(env, body.password, user);
  if (!ok) {
    await throttleFail(env, throttleKey, LOGIN_LIMIT, LOGIN_WINDOW);
    return err("invalid_credentials");
  }

  await throttleClear(env, throttleKey);

  // Wipe private worker data while the bearer session is still valid for identify().
  let privateWiped = false;
  const authHeader = request.headers.get("Authorization") || "";
  if (env.LETTERS && authHeader.startsWith("Bearer ")) {
    try {
      const wipeRes = await env.LETTERS.fetch("https://letters/account/wipe", {
        method: "POST",
        headers: { Authorization: authHeader },
      });
      privateWiped = wipeRes.ok;
    } catch (e) {
      privateWiped = false;
    }
  }

  await env.DB.batch([
    env.DB.prepare("DELETE FROM sessions WHERE user_id = ?").bind(user.id),
    env.DB.prepare("DELETE FROM user_settings WHERE user_id = ?").bind(user.id),
    env.DB.prepare("DELETE FROM user_keys WHERE user_id = ?").bind(user.id),
    env.DB.prepare("DELETE FROM users WHERE id = ?").bind(user.id),
  ]);
  await activity(env, { userId: user.id, action: "account_deleted", entity: "user", entityId: user.id });

  const headers = {};
  if (auth.via === "cookie") headers["Set-Cookie"] = clearedCookie();
  return json({ ok: true, privateWiped }, 200, headers);
}

