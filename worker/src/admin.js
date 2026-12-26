// Invite codes and the user list. Two ways in, both checked here:
//   1. the X-Admin-Token header, for curl and the owner's scripts;
//   2. a session token belonging to the owner's own account, for the app.
// The owner is decided by one rule, isOwnerUsername() in owner.js, which the
// app mirrors so the Settings panel and this gate always agree.
// Fails closed when ADMIN_TOKEN is not set and no session is sent.
//
// The throttle counts failed authorisations only: a successful owner call must
// not spend the budget (twenty calls an hour is small when a refresh spends one).

import { json, err, readJson, clientIp } from "./http.js";
import { timingSafeEqualStr, sha256Hex, newInviteCode, normalizeInvite, inviteShapeOk, codeHint } from "./crypto.js";
import { newInviteId, activity, throttleCheck, throttleFail } from "./db.js";
import { requireAuth } from "./auth.js";
import { isOwnerUsername } from "./owner.js";

const HOUR = 60 * 60 * 1000;

export async function adminAuthorized(request, env, ctx) {
  const token = env.ADMIN_TOKEN;
  const given = request.headers.get("X-Admin-Token") || "";
  if (token && timingSafeEqualStr(given, token)) return true;
  if (ctx) {
    try {
      const auth = await requireAuth(request, env, ctx);
      if (auth && auth.ok && auth.userId) {
        const row = await env.DB.prepare(
          "SELECT username_lower FROM users WHERE id = ?"
        ).bind(auth.userId).first();
        if (isOwnerUsername(row && row.username_lower, env && env.OWNER_USERNAME)) return true;
      }
    } catch (e) {
      // ignore
    }
  }
  return false;
}

async function adminGate(request, env, ctx) {
  const ip = clientIp(request);
  const key = `admin:${ip}`;
  const state = await throttleCheck(env, key);
  if (state.blocked) return { blocked: state };
  const ok = await adminAuthorized(request, env, ctx);
  if (!ok) {
    await throttleFail(env, key, 20, HOUR);
    return { unauthorized: true };
  }
  return {};
}

export async function createInvites(request, env, ctx) {
  const gate = await adminGate(request, env, ctx);
  if (gate.blocked) return err("too_many_attempts", 429, { "Retry-After": String(gate.blocked.retryAfter) });
  if (gate.unauthorized) return err("admin_unauthorized");

  const parsed = await readJson(request);
  if (parsed.tooLarge) return err("too_large");
  if (parsed.bad) return err("bad_request");
  const body = parsed.body;

  const count = body.count === undefined || body.count === null ? 1 : body.count;
  if (!Number.isInteger(count) || count < 1 || count > 20) return err("bad_request");

  let expiresInDays = 30;
  if (body.expiresInDays === null) expiresInDays = null;
  else if (body.expiresInDays !== undefined) {
    if (!Number.isInteger(body.expiresInDays) || body.expiresInDays < 1 || body.expiresInDays > 365) return err("bad_request");
    expiresInDays = body.expiresInDays;
  }

  const note = body.note === undefined || body.note === null ? "" : body.note;
  if (typeof note !== "string" || note.length > 200) return err("bad_request");

  const now = Date.now();
  const expiresAt = expiresInDays === null ? null : now + expiresInDays * 24 * 60 * 60 * 1000;
  const invites = [];
  for (let i = 0; i < count; i++) {
    const code = newInviteCode();
    const normalized = normalizeInvite(code);
    if (!inviteShapeOk(normalized)) return err("internal_error");
    const id = newInviteId();
    await env.DB.prepare(
      `INSERT INTO invite_codes (id, code_hash, code_hint, note, created_at, expires_at, max_uses, uses)
       VALUES (?, ?, ?, ?, ?, ?, 1, 0)`
    ).bind(id, await sha256Hex(normalized), codeHint(code), note, now, expiresAt).run();
    await activity(env, { action: "invite_created", entity: "invite", entityId: id, detail: { note } });
    invites.push({ id, code, note, expiresAt });
  }
  return json({ invites }, 201);
}

export async function listInvites(request, env, ctx) {
  const gate = await adminGate(request, env, ctx);
  if (gate.blocked) return err("too_many_attempts", 429, { "Retry-After": String(gate.blocked.retryAfter) });
  if (gate.unauthorized) return err("admin_unauthorized");

  const url = new URL(request.url);
  const state = url.searchParams.get("state") || "all";
  if (!["unused", "used", "all"].includes(state)) return err("bad_request");
  const limit = Number(url.searchParams.get("limit") || 50);
  const offset = Number(url.searchParams.get("offset") || 0);
  if (!Number.isInteger(limit) || limit < 1 || limit > 100) return err("bad_request");
  if (!Number.isInteger(offset) || offset < 0) return err("bad_request");

  const now = Date.now();
  let where = "";
  if (state === "unused") {
    where = "WHERE revoked_at IS NULL AND uses < max_uses AND (expires_at IS NULL OR expires_at > ?)";
  } else if (state === "used") {
    where = "WHERE uses >= max_uses OR revoked_at IS NOT NULL OR (expires_at IS NOT NULL AND expires_at <= ?)";
  }
  const sql =
    `SELECT id, code_hint, note, max_uses, uses, used_by, used_at, created_at, expires_at, revoked_at
       FROM invite_codes ${where} ORDER BY created_at DESC LIMIT ? OFFSET ?`;
  const stmt = env.DB.prepare(sql);
  const bound = state === "all" ? stmt.bind(limit, offset) : stmt.bind(now, limit, offset);
  const rows = (await bound.all()).results || [];

  return json({
    invites: rows.map((r) => ({
      id: r.id,
      hint: r.code_hint,
      note: r.note,
      maxUses: r.max_uses,
      uses: r.uses,
      usedBy: r.used_by,
      usedAt: r.used_at,
      createdAt: r.created_at,
      expiresAt: r.expires_at,
      revokedAt: r.revoked_at,
    })),
    count: rows.length,
  });
}

export async function revokeInvite(request, env, inviteId, ctx) {
  const gate = await adminGate(request, env, ctx);
  if (gate.blocked) return err("too_many_attempts", 429, { "Retry-After": String(gate.blocked.retryAfter) });
  if (gate.unauthorized) return err("admin_unauthorized");

  const row = await env.DB.prepare("SELECT id FROM invite_codes WHERE id = ?").bind(inviteId).first();
  if (!row) return err("not_found");
  await env.DB.prepare("UPDATE invite_codes SET revoked_at = COALESCE(revoked_at, ?) WHERE id = ?")
    .bind(Date.now(), inviteId).run();
  await activity(env, { action: "invite_revoked", entity: "invite", entityId: inviteId });
  return json({ ok: true });
}

export async function listUsers(request, env, ctx) {
  const gate = await adminGate(request, env, ctx);
  if (gate.blocked) return err("too_many_attempts", 429, { "Retry-After": String(gate.blocked.retryAfter) });
  if (gate.unauthorized) return err("admin_unauthorized");

  const url = new URL(request.url);
  const limit = Number(url.searchParams.get("limit") || 50);
  const offset = Number(url.searchParams.get("offset") || 0);
  if (!Number.isInteger(limit) || limit < 1 || limit > 100) return err("bad_request");
  if (!Number.isInteger(offset) || offset < 0) return err("bad_request");

  const now = Date.now();
  const rows = (await env.DB.prepare(
    `SELECT u.id, u.username, u.display_name, u.created_at, u.last_login_at, u.disabled,
            (SELECT COUNT(*) FROM user_keys k WHERE k.user_id = u.id) AS key_rows,
            (SELECT COUNT(*) FROM sessions s
              WHERE s.user_id = u.id AND s.revoked_at IS NULL AND s.expires_at > ?) AS live_sessions
       FROM users u ORDER BY u.created_at DESC LIMIT ? OFFSET ?`
  ).bind(now, limit, offset).all()).results || [];

  return json({
    users: rows.map((r) => ({
      id: r.id,
      username: r.username,
      displayName: r.display_name || r.username,
      createdAt: r.created_at,
      lastLoginAt: r.last_login_at,
      hasKeys: r.key_rows > 0,
      sessions: r.live_sessions,
    })),
    count: rows.length,
  });
}
