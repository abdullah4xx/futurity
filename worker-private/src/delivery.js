// The cron tick: deliver what is due, send the content-free nudges, finish the
// pending repository deletes, then housekeeping. Running it twice in a minute
// must not deliver or announce anything twice.

import * as github from "./github.js";
import { removeFiles } from "./messages.js";
import { sendMessage, reminderFor } from "./telegram.js";

const MAX_DUE = 200;
const MAX_NOTIFICATIONS = 100;
const MAX_DELETES = 50;
const MAX_ATTEMPTS = 5;

export async function deliveryTick(env) {
  const now = Date.now();
  const report = { delivered: 0, notified: 0, deletes: 0, skipped: 0 };

  try {
    report.delivered = await deliverDue(env, now);
  } catch (e) {
    console.error("tick deliver", e && e.message ? e.message : "error");
  }
  try {
    report.notified = await sendNotifications(env);
  } catch (e) {
    console.error("tick notify", e && e.message ? e.message : "error");
  }
  try {
    report.deletes = await finishDeletes(env);
  } catch (e) {
    console.error("tick delete", e && e.message ? e.message : "error");
  }
  try {
    await housekeeping(env, now);
  } catch (e) {
    console.error("tick housekeeping", e && e.message ? e.message : "error");
  }
  return report;
}

export async function deliverDue(env, now = Date.now(), userId = null) {
  const query = userId
    ? env.DB.prepare(
        `SELECT id, user_id FROM messages
          WHERE user_id = ? AND status = 'upcoming' AND delivery_at <= ? AND deleted_at IS NULL
          ORDER BY delivery_at LIMIT ?`
      ).bind(userId, now, MAX_DUE)
    : env.DB.prepare(
        `SELECT id, user_id FROM messages
          WHERE status = 'upcoming' AND delivery_at <= ? AND deleted_at IS NULL
          ORDER BY delivery_at LIMIT ?`
      ).bind(now, MAX_DUE);

  const due = (await query.all()).results || [];

  let delivered = 0;
  for (const row of due) {
    // The guarded update is the whole point: a letter deleted a second before
    // its time matches nothing here, so it is never delivered or announced.
    const updated = await env.DB.prepare(
      `UPDATE messages SET status = 'delivered', delivered_at = ?, updated_at = ?, rev = rev + 1
        WHERE id = ? AND status = 'upcoming' AND deleted_at IS NULL`
    ).bind(now, now, row.id).run();
    if (updated.meta && updated.meta.changes === 1) {
      delivered += 1;
      await env.DB.prepare(
        "INSERT INTO notifications (user_id, message_id, kind, created_at) VALUES (?, ?, 'delivered', ?)"
      ).bind(row.user_id, row.id, now).run();
    }
  }
  return delivered;
}

async function sendNotifications(env) {
  // A paused chat is not selected at all: its reminder is still owed, so the
  // row stays pending and goes out after /resume instead of being dropped.
  const rows = (await env.DB.prepare(
    `SELECT n.id, n.user_id, n.message_id, n.attempts, l.chat_id, c.lang AS lang
       FROM notifications n
       JOIN telegram_links l ON l.user_id = n.user_id
       LEFT JOIN telegram_chats c ON c.chat_id = l.chat_id
      WHERE n.sent_at IS NULL AND n.attempts < ? AND l.paused_at IS NULL
      ORDER BY n.created_at DESC LIMIT ?`
  ).bind(MAX_ATTEMPTS, MAX_NOTIFICATIONS).all()).results || [];

  // An account with no chat at all is a different case: the nudge can never be
  // sent, so it is closed with not_linked rather than retried forever.
  const orphans = (await env.DB.prepare(
    `SELECT n.id FROM notifications n
       LEFT JOIN telegram_links l ON l.user_id = n.user_id
      WHERE n.sent_at IS NULL AND l.user_id IS NULL
      LIMIT ?`
  ).bind(MAX_NOTIFICATIONS).all()).results || [];
  for (const row of orphans) {
    await env.DB.prepare(
      "UPDATE notifications SET sent_at = ?, last_error = 'not_linked' WHERE id = ?"
    ).bind(Date.now(), row.id).run();
  }

  let sent = 0;
  for (const row of rows) {
    const result = await sendMessage(env, row.chat_id, reminderFor(row.lang));
    if (result.ok) {
      sent += 1;
      await env.DB.prepare("UPDATE notifications SET sent_at = ?, attempts = attempts + 1 WHERE id = ?")
        .bind(Date.now(), row.id).run();
      continue;
    }
    const blocked = result.status === 403;
    await env.DB.prepare(
      `UPDATE notifications SET attempts = attempts + 1, last_error = ?, sent_at = ? WHERE id = ?`
    ).bind(blocked ? "blocked" : (result.error || `status ${result.status || 0}`),
           blocked ? Date.now() : null, row.id).run();
  }
  return sent;
}

async function finishDeletes(env) {
  const rows = (await env.DB.prepare(
    `SELECT id, text_path, voice_path FROM messages
      WHERE delete_pending = 1 ORDER BY updated_at LIMIT ?`
  ).bind(MAX_DELETES).all()).results || [];

  let cleared = 0;
  for (const row of rows) {
    const removed = await removeFiles(env, row);
    if (removed.ok) {
      cleared += 1;
      await env.DB.prepare(
        `UPDATE messages SET delete_pending = 0, text_path = NULL, text_sha = NULL,
                voice_path = NULL, voice_sha = NULL, updated_at = ?
          WHERE id = ?`
      ).bind(Date.now(), row.id).run();
    }
  }
  return cleared;
}

async function housekeeping(env, now) {
  await env.DB.prepare("DELETE FROM telegram_link_codes WHERE expires_at <= ?").bind(now).run();
  await env.DB.prepare("DELETE FROM notifications WHERE created_at <= ?").bind(now - 30 * 24 * 3600 * 1000).run();
  await env.DB.prepare("DELETE FROM write_quota WHERE window_start <= ?").bind(now - 2 * 3600 * 1000).run();
  await env.DB.prepare("DELETE FROM telegram_drafts WHERE created_at <= ?").bind(now - 3600 * 1000).run();
}
