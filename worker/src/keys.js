// The encryption envelope: shape validation and storage.
// The server never derives, wraps, unwraps, decrypts or logs an envelope.

import { json, err, readJson } from "./http.js";
import { checkPassword } from "./crypto.js";
import { activity } from "./db.js";

const B64 = /^[A-Za-z0-9+/]+={0,2}$/;

function b64Bytes(s) {
  if (typeof s !== "string" || !B64.test(s)) return -1;
  try {
    return atob(s).length;
  } catch {
    return -1;
  }
}

export function validateEnvelope(e) {
  if (!e || typeof e !== "object" || Array.isArray(e)) return false;
  if (JSON.stringify(e).length > 4096) return false;
  if (e.version !== 1) return false;
  const k = e.kdf;
  const w = e.wrap;
  if (!k || !w || typeof k !== "object" || typeof w !== "object") return false;
  const salt = b64Bytes(k.salt);
  if (salt < 16 || salt > 32) return false;
  if (k.algo === "argon2id") {
    if (!Number.isInteger(k.m) || k.m < 8192 || k.m > 262144 || k.m % 1024 !== 0) return false;
    if (!Number.isInteger(k.t) || k.t < 1 || k.t > 10) return false;
    if (!Number.isInteger(k.p) || k.p < 1 || k.p > 4) return false;
  } else if (k.algo === "pbkdf2-sha256") {
    if (!Number.isInteger(k.iterations) || k.iterations < 100000 || k.iterations > 2000000) return false;
  } else {
    return false;
  }
  if (w.algo !== "AES-256-GCM") return false;
  if (b64Bytes(w.iv) !== 12) return false;
  const ct = b64Bytes(w.ciphertext);
  if (ct < 48 || ct > 64) return false;
  if (e.createdAt !== undefined && !Number.isInteger(e.createdAt)) return false;
  return true;
}

export function keysOut(row) {
  if (!row) return null;
  let envelope;
  try {
    envelope = JSON.parse(row.envelope);
  } catch {
    return null;
  }
  return { version: row.key_version, envelope };
}

export async function getKeysRow(env, userId) {
  return env.DB.prepare("SELECT envelope, key_version FROM user_keys WHERE user_id = ?").bind(userId).first();
}

export async function getKeys(env, userId) {
  return keysOut(await getKeysRow(env, userId));
}

// Writes an envelope. `current` is the account password and is required: a
// stolen token must not be able to plant an envelope the thief controls.
export async function putKeys(request, env, ctx, auth) {
  const parsed = await readJson(request);
  if (parsed.tooLarge) return err("too_large");
  if (parsed.bad) return err("bad_request");
  const body = parsed.body;

  if (typeof body.current !== "string" || !body.current) return err("bad_request");
  const user = await env.DB.prepare("SELECT * FROM users WHERE id = ?").bind(auth.userId).first();
  if (!user) return err("unauthorized");
  const ok = await checkPassword(env, body.current, user);
  if (!ok) return err("invalid_credentials");
  if (!body.keyEnvelope || !validateEnvelope(body.keyEnvelope)) return err("bad_envelope");

  const now = Date.now();
  await env.DB.prepare(
    `INSERT INTO user_keys (user_id, envelope, key_version, created_at, updated_at)
     VALUES (?, ?, 1, ?, ?)
     ON CONFLICT(user_id) DO UPDATE SET
       envelope = excluded.envelope,
       key_version = user_keys.key_version + 1,
       updated_at = excluded.updated_at`
  ).bind(auth.userId, JSON.stringify(body.keyEnvelope), now, now).run();

  await activity(env, { userId: auth.userId, action: "keys_set", entity: "user", entityId: auth.userId });
  const keys = await getKeys(env, auth.userId);
  return json({ ok: true, keys });
}

export async function readKeys(request, env, ctx, auth) {
  const keys = await getKeys(env, auth.userId);
  return json({ keys });
}
