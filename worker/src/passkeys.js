// Passkeys (WebAuthn). The password stays exactly what it was: the fallback, and
// the thing that wraps the vault key in the browser. A passkey only replaces the
// sign-in step, and it opens the same session the password opens.
//
// Nothing secret is stored: passkeys holds public keys, webauthn_challenges holds
// one-time challenges that are deleted the moment they are used.

import { json, err, readJson } from "./http.js";
import { sessionCookie } from "./http.js";
import { createSession } from "./auth.js";
import { getKeys } from "./keys.js";
import { activity } from "./db.js";

const RP_NAME = "Futurity";

function rpId(request, env) {
  if (env && env.RP_ID) return String(env.RP_ID).toLowerCase();
  return new URL(request.url).hostname.toLowerCase();
}

export function b64url(bytes) {
  const view = new Uint8Array(bytes);
  let s = "";
  for (let i = 0; i < view.length; i++) s += String.fromCharCode(view[i]);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

export function unb64url(value) {
  const s = String(value || "").replace(/-/g, "+").replace(/_/g, "/");
  const padded = s.length % 4 ? s + "=".repeat(4 - (s.length % 4)) : s;
  const bin = atob(padded);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

async function sha256(bytes) {
  return new Uint8Array(await crypto.subtle.digest("SHA-256", bytes));
}

function concat(a, b) {
  const out = new Uint8Array(a.length + b.length);
  out.set(a, 0);
  out.set(b, a.length);
  return out;
}

function equal(a, b) {
  if (!a || !b || a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a[i] ^ b[i];
  return diff === 0;
}

async function newChallenge(env, kind, userId) {
  const challenge = b64url(crypto.getRandomValues(new Uint8Array(32)));
  const id = b64url(crypto.getRandomValues(new Uint8Array(16)));
  await env.DB.prepare("INSERT INTO webauthn_challenges (id, user_id, kind, challenge, created_at) VALUES (?, ?, ?, ?, ?)")
    .bind(id, userId || "", kind, challenge, Date.now()).run();
  try {
    await env.DB.prepare("DELETE FROM webauthn_challenges WHERE created_at < ?").bind(Date.now() - 10 * 60 * 1000).run();
  } catch (e) {
    // housekeeping only
  }
  return { id, challenge };
}

async function takeChallenge(env, id, kind) {
  if (!id) return null;
  const row = await env.DB.prepare("SELECT * FROM webauthn_challenges WHERE id = ?").bind(String(id)).first();
  if (!row || row.kind !== kind) return null;
  await env.DB.prepare("DELETE FROM webauthn_challenges WHERE id = ?").bind(String(id)).run();
  if (Date.now() - Number(row.created_at || 0) > 5 * 60 * 1000) return null;
  return row.challenge;
}

function clientData(encoded) {
  const parsed = JSON.parse(new TextDecoder().decode(unb64url(encoded)));
  return { type: parsed.type, challenge: parsed.challenge, origin: parsed.origin };
}

async function checkAuthData(authData, id, needAttested) {
  if (!authData || authData.length < 37) throw new Error("authenticator data too short");
  if (!equal(authData.slice(0, 32), await sha256(new TextEncoder().encode(id)))) {
    throw new Error("this passkey was made for another site");
  }
  const flags = authData[32];
  if (!(flags & 0x01)) throw new Error("the device did not confirm someone was there");
  if (needAttested && !(flags & 0x40)) throw new Error("no credential data in that answer");
}

function importParams(alg) {
  switch (Number(alg)) {
    case -257: return { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" };
    case -8: return { name: "Ed25519" };
    default: return { name: "ECDSA", namedCurve: "P-256" };
  }
}

export function verifyParams(alg) {
  switch (Number(alg)) {
    case -257: return { name: "RSASSA-PKCS1-v1_5" };
    case -8: return { name: "Ed25519" };
    default: return { name: "ECDSA", hash: "SHA-256" };
  }
}

export function importKey(spki, alg) {
  return crypto.subtle.importKey("spki", unb64url(spki), importParams(alg), false, ["verify"]);
}

// WebAuthn hands over ASN.1 DER; WebCrypto verifies the raw r||s pair.
export function derToRaw(sig, size = 32) {
  if (!sig || sig.length < 8 || sig[0] !== 0x30) return sig;
  let offset = 2;
  if (sig[1] & 0x80) offset = 2 + (sig[1] & 0x7f);
  const out = new Uint8Array(size * 2);
  for (let i = 0; i < 2; i++) {
    if (sig[offset] !== 0x02) return sig;
    const len = sig[offset + 1];
    const start = offset + 2;
    let part = sig.slice(start, start + len);
    while (part.length > size && part[0] === 0) part = part.slice(1);
    out.set(part, i === 0 ? size - part.length : size * 2 - part.length);
    offset = start + len;
  }
  return out;
}

const out = (row) => ({
  id: row.id,
  label: row.label || "",
  createdAt: row.created_at,
  lastUsedAt: row.last_used_at || null,
});

// ---- sign in ---------------------------------------------------------------

export async function loginOptions(request, env) {
  const parsed = await readJson(request);
  if (parsed.tooLarge) return err("too_large");
  const body = parsed.body || {};
  let creds = [];
  const username = typeof body.username === "string" ? body.username.trim().toLowerCase() : "";
  if (username) {
    const user = await env.DB.prepare("SELECT id FROM users WHERE username_lower = ?").bind(username).first();
    if (user) {
      const found = await env.DB.prepare("SELECT id FROM passkeys WHERE user_id = ?").bind(user.id).all();
      creds = found.results || [];
    }
  }
  const { id, challenge } = await newChallenge(env, "login", "");
  return json({
    challengeId: id,
    publicKey: {
      challenge,
      rpId: rpId(request, env),
      timeout: 120000,
      userVerification: "preferred",
      allowCredentials: creds.map((c) => ({ type: "public-key", id: c.id })),
    },
  });
}

export async function loginVerify(request, env) {
  const parsed = await readJson(request);
  if (parsed.tooLarge) return err("too_large");
  if (parsed.bad) return err("bad_request");
  const body = parsed.body || {};
  const challenge = await takeChallenge(env, body.challengeId, "login");
  if (!challenge) return err("challenge_expired");

  const credId = typeof body.credentialId === "string" ? body.credentialId : "";
  const row = credId ? await env.DB.prepare("SELECT * FROM passkeys WHERE id = ?").bind(credId).first() : null;
  if (!row) return err("passkey_unknown", 401);

  try {
    const cd = clientData(body.clientDataJSON);
    if (cd.type !== "webauthn.get") throw new Error("wrong client data");
    if (cd.challenge !== challenge) throw new Error("challenge mismatch");
    if (cd.origin !== new URL(request.url).origin) throw new Error("origin mismatch");
    const authData = unb64url(body.authenticatorData);
    await checkAuthData(authData, rpId(request, env), false);
    const signed = concat(authData, await sha256(unb64url(body.clientDataJSON)));
    const key = await importKey(row.public_key, row.alg);
    const sig = Number(row.alg) === -257 || Number(row.alg) === -8
      ? unb64url(body.signature)
      : derToRaw(unb64url(body.signature));
    const ok = await crypto.subtle.verify(verifyParams(row.alg), key, sig, signed);
    if (!ok) throw new Error("signature did not verify");
  } catch (e) {
    return err("passkey_failed", 401);
  }

  const user = await env.DB.prepare("SELECT * FROM users WHERE id = ?").bind(row.user_id).first();
  if (!user) return err("unauthorized", 401);
  if (user.disabled) return err("account_disabled");

  await env.DB.prepare("UPDATE passkeys SET last_used_at = ? WHERE id = ?").bind(Date.now(), row.id).run();
  await env.DB.prepare("UPDATE users SET last_login_at = ? WHERE id = ?").bind(Date.now(), user.id).run();
  const session = await createSession(env, user.id, request, "web");
  await activity(env, { userId: user.id, action: "login", entity: "user", entityId: user.id, detail: { platform: "web", via: "passkey" } });
  const keys = await getKeys(env, user.id);
  return json({
    user: { id: user.id, username: user.username, displayName: user.display_name || user.username },
    token: session.token,
    keys,
    session: { createdAt: session.createdAt, expiresAt: session.expiresAt, platform: "web" },
  }, 200, { "Set-Cookie": sessionCookie(session.token) });
}

// ---- add a passkey ---------------------------------------------------------

export async function registerOptions(request, env, auth) {
  const user = await env.DB.prepare("SELECT * FROM users WHERE id = ?").bind(auth.userId).first();
  if (!user) return err("unauthorized");
  const existing = await env.DB.prepare("SELECT id FROM passkeys WHERE user_id = ?").bind(user.id).all();
  const { id, challenge } = await newChallenge(env, "register", user.id);
  return json({
    challengeId: id,
    publicKey: {
      challenge,
      rp: { name: RP_NAME, id: rpId(request, env) },
      user: {
        id: b64url(new TextEncoder().encode(user.id)),
        name: user.username,
        displayName: user.display_name || user.username,
      },
      pubKeyCredParams: [{ type: "public-key", alg: -7 }, { type: "public-key", alg: -257 }],
      timeout: 120000,
      attestation: "none",
      authenticatorSelection: { residentKey: "preferred", requireResidentKey: false, userVerification: "preferred" },
      excludeCredentials: (existing.results || []).map((r) => ({ type: "public-key", id: r.id })),
    },
  });
}

export async function registerVerify(request, env, auth) {
  const parsed = await readJson(request);
  if (parsed.tooLarge) return err("too_large");
  if (parsed.bad) return err("bad_request");
  const body = parsed.body || {};
  const challenge = await takeChallenge(env, body.challengeId, "register");
  if (!challenge) return err("challenge_expired");

  try {
    const cd = clientData(body.clientDataJSON);
    if (cd.type !== "webauthn.create") throw new Error("wrong client data");
    if (cd.challenge !== challenge) throw new Error("challenge mismatch");
    if (cd.origin !== new URL(request.url).origin) throw new Error("origin mismatch");
    await checkAuthData(unb64url(body.authenticatorData), rpId(request, env), true);
    const id = typeof body.credentialId === "string" ? body.credentialId : "";
    const spki = typeof body.publicKey === "string" ? body.publicKey : "";
    if (!id || !spki) throw new Error("missing credential");
    const alg = Number(body.alg || -7);
    await importKey(spki, alg);
    const label = typeof body.label === "string" ? body.label.trim().slice(0, 40) : "";
    await env.DB.prepare("INSERT OR REPLACE INTO passkeys (id, user_id, public_key, alg, label, created_at) VALUES (?, ?, ?, ?, ?, ?)")
      .bind(id, auth.userId, spki, alg, label, Date.now()).run();
  } catch (e) {
    return err("passkey_failed");
  }
  await activity(env, { userId: auth.userId, action: "passkey_added", entity: "user", entityId: auth.userId, detail: {} });
  return json({ ok: true }, 201);
}

export async function list(request, env, auth) {
  const rows = await env.DB.prepare("SELECT * FROM passkeys WHERE user_id = ? ORDER BY created_at").bind(auth.userId).all();
  return json({ passkeys: (rows.results || []).map(out) });
}

export async function remove(request, env, auth) {
  const parsed = await readJson(request);
  const body = parsed.body || {};
  const id = typeof body.id === "string" ? body.id : "";
  if (id) await env.DB.prepare("DELETE FROM passkeys WHERE id = ? AND user_id = ?").bind(id, auth.userId).run();
  else await env.DB.prepare("DELETE FROM passkeys WHERE user_id = ?").bind(auth.userId).run();
  return json({ ok: true });
}
