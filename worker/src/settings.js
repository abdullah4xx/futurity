// Preferences: one opaque JSON object per account, stored verbatim.
// Nothing private belongs here, and the server never reads a field out of it.

import { json, err, readJson } from "./http.js";

const MAX_SETTINGS = 8192;

export async function getSettings(request, env, ctx, auth) {
  const row = await env.DB.prepare(
    "SELECT data, version, updated_at FROM user_settings WHERE user_id = ?"
  ).bind(auth.userId).first();
  if (!row) return json({ settings: {}, version: 0, updatedAt: null });
  let settings = {};
  try {
    settings = JSON.parse(row.data || "{}");
  } catch {
    settings = {};
  }
  return json({ settings, version: row.version, updatedAt: row.updated_at });
}

export async function putSettings(request, env, ctx, auth) {
  const parsed = await readJson(request);
  if (parsed.tooLarge) return err("too_large");
  if (parsed.bad) return err("bad_request");
  const body = parsed.body;

  const settings = body.settings;
  if (!settings || typeof settings !== "object" || Array.isArray(settings)) return err("bad_request");
  const text = JSON.stringify(settings);
  if (text.length > MAX_SETTINGS) return err("bad_request");

  if (body.ifVersion !== undefined && body.ifVersion !== null && !Number.isInteger(body.ifVersion)) {
    return err("bad_request");
  }

  const row = await env.DB.prepare(
    "SELECT version FROM user_settings WHERE user_id = ?"
  ).bind(auth.userId).first();
  const current = row ? row.version : 0;
  if (body.ifVersion !== undefined && body.ifVersion !== null && body.ifVersion !== current) {
    return err("settings_conflict");
  }

  const now = Date.now();
  const next = current + 1;
  if (row) {
    await env.DB.prepare(
      "UPDATE user_settings SET data = ?, version = ?, updated_at = ? WHERE user_id = ?"
    ).bind(text, next, now, auth.userId).run();
  } else {
    await env.DB.prepare(
      "INSERT INTO user_settings (user_id, data, version, updated_at) VALUES (?, ?, ?, ?)"
    ).bind(auth.userId, text, next, now).run();
  }
  return json({ ok: true, version: next, updatedAt: now });
}
