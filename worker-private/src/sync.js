// GET /sync — what changed since. Tombstones are returned forever so a device
// that was offline for a month still learns about a deletion.

import { json, err } from "./http.js";
import { identify } from "./identity.js";
import { deliverDue } from "./delivery.js";

export async function syncMessages(request, env) {
  const auth = await identify(request, env);
  if (!auth.ok) return err("unauthorized");

  try {
    await deliverDue(env, Date.now(), auth.userId);
  } catch (e) {
    console.error("sync deliverDue", e && e.message ? e.message : "error");
  }

  const url = new URL(request.url);
  const sinceRaw = url.searchParams.get("since");
  const limitRaw = url.searchParams.get("limit");
  const since = sinceRaw === null || sinceRaw === "" ? 0 : Number(sinceRaw);
  const limit = limitRaw === null || limitRaw === "" ? 100 : Number(limitRaw);
  if (!Number.isInteger(since) || since < 0) return err("bad_request");
  if (!Number.isInteger(limit) || limit < 1 || limit > 200) return err("bad_request");

  const rows = (await env.DB.prepare(
    `SELECT id, type, status, delivery_at, delivered_at, created_at, updated_at, rev,
            voice_bytes, voice_duration_ms
       FROM messages
      WHERE user_id = ? AND updated_at > ?
      ORDER BY updated_at ASC, id ASC
      LIMIT ?`
  ).bind(auth.userId, since, limit).all()).results || [];

  const messages = rows.map((row) => ({
    id: row.id,
    type: row.type,
    status: row.status,
    deliveryAt: row.delivery_at,
    deliveredAt: row.delivered_at,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
    rev: row.rev,
    deleted: row.status === "deleted",
    voiceBytes: row.voice_bytes,
    durationMs: row.voice_duration_ms,
  }));

  return json({
    serverTime: Date.now(),
    messages,
    nextSince: rows.length ? rows[rows.length - 1].updated_at : since,
    hasMore: rows.length === limit,
  });
}
