// Messages and voice notes: the write path, the read path, the time change and
// the delete. Every user id here comes from identify(), never from the body.

import { json, err, readJson, fromBase64Url, MAX_JSON } from "./http.js";
import { identify } from "./identity.js";
import * as github from "./github.js";
import {
  validMessageId, messagePath, voicePath, profilePath, profileFile,
  validateTextFile, canonicalTextFile, canonicalVoiceFile, validateVoiceContainer, VOICE_MAX_BYTES,
} from "./ids.js";

const WRITE_LIMIT = 60;
const WRITE_WINDOW = 60 * 60 * 1000;
const FIVE_MINUTES = 5 * 60 * 1000;
const HUNDRED_YEARS = 100 * 365 * 24 * 60 * 60 * 1000;

function storageError(fail) {
  const headers = fail && fail.retryAfter ? { "Retry-After": String(fail.retryAfter) } : {};
  return err((fail && fail.code) || "storage_unavailable", (fail && fail.status) || 502, headers);
}

function messageOut(row) {
  return {
    id: row.id,
    type: row.type,
    status: row.status,
    deliveryAt: row.delivery_at,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
    rev: row.rev,
    repoPath: row.text_path || null,
  };
}

// 60 writes per rolling hour per account, so a looping client cannot burn the
// GitHub token's quota.
async function consumeQuota(env, userId) {
  const windowStart = Math.floor(Date.now() / WRITE_WINDOW) * WRITE_WINDOW;
  try {
    const row = await env.DB.prepare(
      "SELECT writes FROM write_quota WHERE user_id = ? AND window_start = ?"
    ).bind(userId, windowStart).first();
    const used = row ? row.writes : 0;
    if (used >= WRITE_LIMIT) {
      return { blocked: true, retryAfter: Math.ceil((windowStart + WRITE_WINDOW - Date.now()) / 1000) };
    }
    await env.DB.prepare(
      `INSERT INTO write_quota (user_id, window_start, writes) VALUES (?, ?, 1)
       ON CONFLICT(user_id, window_start) DO UPDATE SET writes = write_quota.writes + 1`
    ).bind(userId, windowStart).run();
    return { blocked: false };
  } catch (e) {
    return { blocked: false };
  }
}

function clampCreatedAt(value, now) {
  if (!Number.isInteger(value)) return now;
  if (value > now + FIVE_MINUTES) return now;
  if (value < Date.UTC(2000, 0, 1)) return now;
  return value;
}

const upsertMessage = (env, row) =>
  env.DB.prepare(
    `INSERT INTO messages (id, user_id, type, status, delivery_at, delivered_at, created_at, updated_at,
                           deleted_at, text_path, text_sha, voice_path, voice_sha, voice_bytes,
                           voice_duration_ms, rev, delete_pending)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL, ?, ?, ?, ?, ?, ?, 1, 0)
     ON CONFLICT(id) DO UPDATE SET
       type = excluded.type,
       status = excluded.status,
       delivery_at = excluded.delivery_at,
       delivered_at = excluded.delivered_at,
       updated_at = excluded.updated_at,
       text_path = excluded.text_path,
       text_sha = excluded.text_sha,
       voice_path = excluded.voice_path,
       voice_sha = excluded.voice_sha,
       voice_bytes = excluded.voice_bytes,
       voice_duration_ms = excluded.voice_duration_ms,
       rev = messages.rev + 1`
  ).bind(
    row.id, row.userId, row.type, row.status, row.deliveryAt, row.deliveredAt, row.createdAt,
    row.updatedAt, row.textPath, row.textSha, row.voicePath, row.voiceSha, row.voiceBytes,
    row.voiceDurationMs
  );

const insertNotification = (env, userId, messageId, now) =>
  env.DB.prepare(
    "INSERT INTO notifications (user_id, message_id, kind, created_at) VALUES (?, ?, 'delivered', ?)"
  ).bind(userId, messageId, now);

// ---- PUT /messages/{id} -------------------------------------------------

export async function putText(request, env, id) {
  const auth = await identify(request, env);
  if (!auth.ok) return err("unauthorized");
  if (!validMessageId(id)) return err("id_invalid");

  const parsed = await readJson(request, MAX_JSON);
  if (parsed.tooLarge) return err("payload_too_large");
  if (parsed.bad) return err("bad_request");
  const body = parsed.body;

  if (body.id !== id) return err("id_invalid");
  if (body.userId !== undefined && body.userId !== auth.userId) return err("bad_payload");
  if (body.v !== 1 || body.type !== "text") return err("bad_payload");

  const now = Date.now();
  if (!Number.isInteger(body.deliveryAt)) return err("bad_request");
  if (body.deliveryAt < now - FIVE_MINUTES) return err("delivery_in_past");
  if (body.deliveryAt > now + HUNDRED_YEARS) return err("bad_request");
  const createdAt = clampCreatedAt(body.createdAt, now);
  const deliveryAt = body.deliveryAt;

  const shape = validateTextFile(body, { id, userId: auth.userId });
  if (!shape.ok) return err(shape.error);

  const quota = await consumeQuota(env, auth.userId);
  if (quota.blocked) return err("too_many_attempts", 429, { "Retry-After": String(quota.retryAfter) });

  const existing = await env.DB.prepare("SELECT * FROM messages WHERE id = ?").bind(id).first();
  if (existing && existing.user_id !== auth.userId) return err("message_not_found");
  if (existing && existing.status !== "upcoming") return err("not_editable");

  const file = canonicalTextFile(body, { id, userId: auth.userId, createdAt, deliveryAt });
  const bytes = new TextEncoder().encode(JSON.stringify(file));
  const sha = await github.blobSha(bytes);
  const path = messagePath(auth.userId, createdAt, id);

  // Identical bytes: no commit, no change, the row as it stands.
  if (existing && existing.text_sha === sha && existing.type === "text") {
    return json(messageOut(existing), 200);
  }

  const files = [{ path, content: bytes }];
  const profile = profilePath(auth.userId);
  const profileState = await github.fileSha(env, profile);
  if (!profileState.ok) return storageError(profileState.fail);
  if (profileState.sha === null) {
    files.push({ path: profile, content: profileFile(auth.userId, auth.username || "", now) });
  }

  const commit = await github.commitChanges(env, files, `msg ${id.slice(4)} text`);
  if (!commit.ok) return storageError(commit.fail);

  const status = deliveryAt > now ? "upcoming" : "delivered";
  const deliveredAt = status === "delivered" ? now : null;
  const statements = [
    upsertMessage(env, {
      id, userId: auth.userId, type: "text", status, deliveryAt, deliveredAt, createdAt,
      updatedAt: now, textPath: path, textSha: sha, voicePath: null, voiceSha: null,
      voiceBytes: null, voiceDurationMs: null,
    }),
  ];
  if (status === "delivered" && (!existing || existing.status !== "delivered")) {
    statements.push(insertNotification(env, auth.userId, id, now));
  }
  await env.DB.batch(statements);

  const row = await env.DB.prepare("SELECT * FROM messages WHERE id = ?").bind(id).first();
  return json(messageOut(row), existing ? 200 : 201);
}

// ---- PUT /messages/{id}/voice -------------------------------------------

export async function putVoice(request, env, id) {
  const auth = await identify(request, env);
  if (!auth.ok) return err("unauthorized");
  if (!validMessageId(id)) return err("id_invalid");

  const declared = Number(request.headers.get("Content-Length") || 0);
  if (declared && declared > VOICE_MAX_BYTES) return err("payload_too_large");

  const metaHeader = request.headers.get("X-FutureMe-Meta") || "";
  if (!metaHeader) return err("bad_payload");
  let meta;
  try {
    meta = JSON.parse(new TextDecoder().decode(fromBase64Url(metaHeader)));
  } catch (e) {
    return err("bad_payload");
  }
  if (!meta || typeof meta !== "object" || Array.isArray(meta)) return err("bad_payload");
  if (meta.v !== 1 || meta.type !== "voice") return err("bad_payload");

  const now = Date.now();
  if (!Number.isInteger(meta.deliveryAt)) return err("bad_request");
  if (meta.deliveryAt < now - FIVE_MINUTES) return err("delivery_in_past");
  if (meta.deliveryAt > now + HUNDRED_YEARS) return err("bad_request");
  const createdAt = clampCreatedAt(meta.createdAt, now);
  const deliveryAt = meta.deliveryAt;

  const bytes = new Uint8Array(await request.arrayBuffer());
  if (bytes.length > VOICE_MAX_BYTES) return err("payload_too_large");
  if (!validateVoiceContainer(bytes)) return err("bad_payload");

  const durationMs = Number.isInteger(meta.durationMs) ? meta.durationMs : 0;
  if (durationMs < 0) return err("bad_payload");

  const quota = await consumeQuota(env, auth.userId);
  if (quota.blocked) return err("too_many_attempts", 429, { "Retry-After": String(quota.retryAfter) });

  const existing = await env.DB.prepare("SELECT * FROM messages WHERE id = ?").bind(id).first();
  if (existing && existing.user_id !== auth.userId) return err("message_not_found");
  if (existing && existing.status !== "upcoming") return err("not_editable");

  const jsonFile = canonicalVoiceFile({
    id, userId: auth.userId, createdAt, deliveryAt, sizeBytes: bytes.length, durationMs,
    clientVersion: meta.clientVersion,
  });
  const jsonBytes = new TextEncoder().encode(JSON.stringify(jsonFile));
  const voiceSha = await github.blobSha(bytes);
  const textSha = await github.blobSha(jsonBytes);
  const voice = voicePath(auth.userId, id);
  const text = messagePath(auth.userId, createdAt, id);

  const unchanged = existing && existing.voice_sha === voiceSha && existing.text_sha === textSha;
  if (!unchanged) {
    const files = [
      { path: voice, content: bytes },
      { path: text, content: jsonBytes },
    ];
    const profile = profilePath(auth.userId);
    const profileState = await github.fileSha(env, profile);
    if (!profileState.ok) return storageError(profileState.fail);
    if (profileState.sha === null) {
      files.push({ path: profile, content: profileFile(auth.userId, auth.username || "", now) });
    }
    const commit = await github.commitChanges(env, files, `msg ${id.slice(4)} voice`);
    if (!commit.ok) return storageError(commit.fail);
  } else {
    return json({ ...messageOut(existing), voicePath: existing.voice_path, voiceBytes: existing.voice_bytes, durationMs: existing.voice_duration_ms }, 200);
  }

  const status = deliveryAt > now ? "upcoming" : "delivered";
  const deliveredAt = status === "delivered" ? now : null;
  const statements = [
    upsertMessage(env, {
      id, userId: auth.userId, type: "voice", status, deliveryAt, deliveredAt, createdAt,
      updatedAt: now, textPath: text, textSha, voicePath: voice, voiceSha,
      voiceBytes: bytes.length, voiceDurationMs: durationMs,
    }),
  ];
  if (status === "delivered" && (!existing || existing.status !== "delivered")) {
    statements.push(insertNotification(env, auth.userId, id, now));
  }
  await env.DB.batch(statements);

  const row = await env.DB.prepare("SELECT * FROM messages WHERE id = ?").bind(id).first();
  return json({
    ...messageOut(row),
    voicePath: row.voice_path,
    voiceBytes: row.voice_bytes,
    durationMs: row.voice_duration_ms,
  }, existing ? 200 : 201);
}

// ---- GET /messages/{id} -------------------------------------------------

export async function getMessage(request, env, id) {
  const auth = await identify(request, env);
  if (!auth.ok) return err("unauthorized");
  if (!validMessageId(id)) return err("id_invalid");

  const row = await env.DB.prepare("SELECT * FROM messages WHERE id = ?").bind(id).first();
  if (!row || row.user_id !== auth.userId) return err("message_not_found");
  if (row.status === "deleted" || !row.text_sha) return err("message_not_found");

  const blob = await github.readBlob(env, row.text_sha);
  if (!blob.ok) {
    await github.recordError(env, `blob ${row.text_sha} unreadable`);
    console.error("blob read failed", row.text_sha);
    return storageError(blob.fail);
  }
  let text;
  try {
    text = JSON.parse(new TextDecoder().decode(blob.bytes));
  } catch (e) {
    console.error("blob is not JSON", row.text_sha);
    return err("storage_unavailable", 502);
  }

  return json({
    id: row.id,
    type: row.type,
    status: row.status,
    deliveryAt: row.delivery_at,
    deliveredAt: row.delivered_at,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
    rev: row.rev,
    text,
    voice: row.type === "voice" && row.voice_path
      ? { path: row.voice_path, sizeBytes: row.voice_bytes, durationMs: row.voice_duration_ms }
      : null,
  });
}

// ---- GET /messages/{id}/voice -------------------------------------------

export async function getVoice(request, env, id) {
  const auth = await identify(request, env);
  if (!auth.ok) return err("unauthorized");
  if (!validMessageId(id)) return err("id_invalid");

  const row = await env.DB.prepare("SELECT * FROM messages WHERE id = ?").bind(id).first();
  if (!row || row.user_id !== auth.userId || row.type !== "voice" || !row.voice_sha || row.status === "deleted") {
    return err("message_not_found");
  }
  const blob = await github.readBlob(env, row.voice_sha);
  if (!blob.ok) {
    await github.recordError(env, `voice blob ${row.voice_sha} unreadable`);
    return storageError(blob.fail);
  }
  return new Response(blob.bytes, {
    status: 200,
    headers: {
      "Content-Type": "application/octet-stream",
      "Content-Length": String(blob.bytes.length),
      ETag: `"${row.voice_sha}"`,
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
      "Referrer-Policy": "no-referrer",
    },
  });
}

// ---- PATCH /messages/{id} ----------------------------------------------

export async function patchMessage(request, env, id) {
  const auth = await identify(request, env);
  if (!auth.ok) return err("unauthorized");
  if (!validMessageId(id)) return err("id_invalid");

  const parsed = await readJson(request, MAX_JSON);
  if (parsed.tooLarge) return err("too_large");
  if (parsed.bad) return err("bad_request");
  const body = parsed.body;

  const now = Date.now();
  if (!Number.isInteger(body.deliveryAt)) return err("bad_request");
  if (body.deliveryAt < now - FIVE_MINUTES) return err("delivery_in_past");
  if (body.deliveryAt > now + HUNDRED_YEARS) return err("bad_request");

  const quota = await consumeQuota(env, auth.userId);
  if (quota.blocked) return err("too_many_attempts", 429, { "Retry-After": String(quota.retryAfter) });

  const row = await env.DB.prepare("SELECT * FROM messages WHERE id = ?").bind(id).first();
  if (!row || row.user_id !== auth.userId) return err("message_not_found");
  if (row.status !== "upcoming") return err("not_editable");

  // The file is not rewritten for a time change: the delivery time lives in the index.
  await env.DB.prepare(
    "UPDATE messages SET delivery_at = ?, updated_at = ?, rev = rev + 1 WHERE id = ? AND status = 'upcoming'"
  ).bind(body.deliveryAt, now, id).run();

  const updated = await env.DB.prepare("SELECT * FROM messages WHERE id = ?").bind(id).first();
  return json(messageOut(updated));
}

// ---- DELETE /messages/{id} ---------------------------------------------

export async function deleteMessage(request, env, id) {
  const auth = await identify(request, env);
  if (!auth.ok) return err("unauthorized");
  if (!validMessageId(id)) return err("id_invalid");

  const quota = await consumeQuota(env, auth.userId);
  if (quota.blocked) return err("too_many_attempts", 429, { "Retry-After": String(quota.retryAfter) });

  const row = await env.DB.prepare("SELECT * FROM messages WHERE id = ?").bind(id).first();
  if (!row || row.user_id !== auth.userId) return err("message_not_found");

  const now = Date.now();
  if (row.status !== "deleted") {
    // 1. cancel the delivery first; the tick only ever selects status = 'upcoming'
    await env.DB.prepare(
      `UPDATE messages SET status = 'deleted', deleted_at = ?, delete_pending = 1, updated_at = ?, rev = rev + 1
        WHERE id = ?`
    ).bind(now, now, id).run();
  }

  // 3. nothing is ever announced for a deleted letter
  await env.DB.prepare("DELETE FROM notifications WHERE message_id = ?").bind(id).run();

  // 2. then the files, and a storage failure never fails the delete
  const removed = await removeFiles(env, row);
  if (removed.ok) {
    await env.DB.prepare(
      `UPDATE messages SET delete_pending = 0, text_path = NULL, text_sha = NULL,
              voice_path = NULL, voice_sha = NULL, updated_at = ?
        WHERE id = ?`
    ).bind(Date.now(), id).run();
  }

  return json({ ok: true, id, status: "deleted" });
}

// Shared with the cron tick's retry of a pending delete.
export async function removeFiles(env, row) {
  const paths = [];
  if (row.text_path) paths.push(row.text_path);
  if (row.voice_path) paths.push(row.voice_path);
  if (!paths.length) return { ok: true, skipped: true };

  const existing = [];
  for (const path of paths) {
    const state = await github.fileSha(env, path);
    if (!state.ok) return { ok: false, fail: state.fail };
    if (state.sha !== null) existing.push(path);
  }
  if (!existing.length) return { ok: true, skipped: true };

  const commit = await github.commitChanges(
    env,
    existing.map((path) => ({ path, delete: true })),
    `msg ${String(row.id).slice(4)} delete`
  );
  if (!commit.ok) return { ok: false, fail: commit.fail };
  return { ok: true };
}

// ---- POST /account/wipe -------------------------------------------------
// Called by the public worker (or directly by the user) before deleting the
// account row so identify() still resolves the caller strictly from their token.
export async function wipeAccount(request, env) {
  const auth = await identify(request, env);
  if (!auth.ok) return err("unauthorized");

  const now = Date.now();
  const rows = (await env.DB.prepare(
    "SELECT id, text_path, voice_path FROM messages WHERE user_id = ?"
  ).bind(auth.userId).all()).results || [];

  // Mark every message deleted immediately so no delivery tick can fire.
  await env.DB.batch([
    env.DB.prepare("UPDATE messages SET status = 'deleted', deleted_at = ?, delete_pending = 1, updated_at = ?, rev = rev + 1 WHERE user_id = ?").bind(now, now, auth.userId),
    env.DB.prepare("DELETE FROM notifications WHERE user_id = ?").bind(auth.userId),
    env.DB.prepare("DELETE FROM telegram_links WHERE user_id = ?").bind(auth.userId),
    env.DB.prepare("DELETE FROM telegram_link_codes WHERE user_id = ?").bind(auth.userId),
    env.DB.prepare("DELETE FROM write_quota WHERE user_id = ?").bind(auth.userId),
  ]);

  // Best-effort batched delete of message/voice files + profile.json in storage.
  // Any failure leaves delete_pending = 1 so the cron tick finishes cleanup.
  const candidatePaths = new Set([profilePath(auth.userId)]);
  for (const row of rows) {
    if (row.text_path) candidatePaths.add(row.text_path);
    if (row.voice_path) candidatePaths.add(row.voice_path);
  }

  let filesCleared = true;
  if (candidatePaths.size > 0) {
    const existing = [];
    for (const path of candidatePaths) {
      const state = await github.fileSha(env, path);
      if (!state.ok) {
        filesCleared = false;
        break;
      }
      if (state.sha !== null) existing.push(path);
    }
    if (filesCleared && existing.length > 0) {
      const commit = await github.commitChanges(
        env,
        existing.map((path) => ({ path, delete: true })),
        `account ${auth.userId} wipe`
      );
      if (!commit.ok) filesCleared = false;
    }
  }

  if (filesCleared) {
    await env.DB.prepare("DELETE FROM messages WHERE user_id = ?").bind(auth.userId).run();
  }

  return json({ ok: true, wipedMessages: rows.length, filesCleared });
}
