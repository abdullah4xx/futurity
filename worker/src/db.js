// Ids, the public user shape, the activity log, and the brute-force counter.

import { randomHex } from "./crypto.js";

export const newUserId = () => "u_" + randomHex(8);
export const newInviteId = () => "inv_" + randomHex(6);

export function userOut(row) {
  return {
    id: row.id,
    username: row.username,
    displayName: row.display_name || row.username,
    createdAt: row.created_at,
  };
}

// Append-only. `detail` is short JSON and never holds a secret.
export async function activity(env, { userId = null, action, entity = null, entityId = null, detail = null, actor = "api" }) {
  try {
    await env.DB.prepare(
      "INSERT INTO activity (ts, user_id, actor, action, entity, entity_id, detail) VALUES (?, ?, ?, ?, ?, ?, ?)"
    ).bind(Date.now(), userId, actor, action, entity, entityId, detail ? JSON.stringify(detail).slice(0, 500) : null).run();
  } catch (e) {
    // The activity log must never break a request that already succeeded.
  }
}

// ---- throttling ---------------------------------------------------------

// A read failure allows the request (a database hiccup must not lock everyone out).
export async function throttleCheck(env, key) {
  try {
    const row = await env.DB.prepare(
      "SELECT fails, window_start, blocked_until FROM auth_throttle WHERE key = ?"
    ).bind(key).first();
    if (!row) return { blocked: false };
    const now = Date.now();
    if (row.blocked_until && row.blocked_until > now) {
      return { blocked: true, retryAfter: Math.ceil((row.blocked_until - now) / 1000) };
    }
    return { blocked: false };
  } catch (e) {
    return { blocked: false };
  }
}

// A write failure never fails the request.
export async function throttleFail(env, key, limit, windowMs) {
  try {
    const now = Date.now();
    const row = await env.DB.prepare(
      "SELECT fails, window_start FROM auth_throttle WHERE key = ?"
    ).bind(key).first();
    if (!row) {
      const blockedUntil = limit <= 1 ? now + windowMs : 0;
      await env.DB.prepare(
        "INSERT INTO auth_throttle (key, fails, window_start, blocked_until) VALUES (?, ?, ?, ?)"
      ).bind(key, 1, now, blockedUntil).run();
      return;
    }
    const stale = row.window_start + windowMs <= now;
    const fails = (stale ? 0 : row.fails) + 1;
    const windowStart = stale ? now : row.window_start;
    const blockedUntil = fails >= limit ? windowStart + windowMs : 0;
    await env.DB.prepare(
      "UPDATE auth_throttle SET fails = ?, window_start = ?, blocked_until = ? WHERE key = ?"
    ).bind(fails, windowStart, blockedUntil, key).run();
  } catch (e) {
    // never fail the request because the counter could not be written
  }
}

export async function throttleClear(env, key) {
  try {
    await env.DB.prepare("DELETE FROM auth_throttle WHERE key = ?").bind(key).run();
  } catch (e) {
    // ignore
  }
}
