// Telegram is a reminder channel and nothing else. The bot receives no content:
// the webhook handles /start <code> and answers every other update with one
// fixed line and throws it away without reading it.

import { json, err, readJson, toBase64 } from "./http.js";
import { identify } from "./identity.js";
import { sha256Hex, timingSafeEqualStr, newLinkCode, ALPHABET, normalizeCode } from "./crypto.js";

const LINK_TTL = 10 * 60 * 1000;
const API = "https://api.telegram.org";

export const REMINDER_TEXT =
  "\u23f3 وصل ميعاد رسالة من نفسك. افتح FutureMe.\n" +
  "A letter from your past self is due. Open FutureMe.";

const LINKED_TEXT =
  "تم الربط. FutureMe هيبعتلك تنبيه لما رسالة يحين ميعادها.\n" +
  "Linked. FutureMe will nudge you when a letter is due.";

const BAD_CODE_TEXT = "الكود مش صالح أو انتهى.\nThat code is not valid or has expired.";

const TEXT_ONLY_TEXT =
  "البوت ده للتنبيهات بس. اكتب رسالتك من تطبيق FutureMe.\n" +
  "This bot only sends reminders. Write your letter in the FutureMe app.";

async function sendMessage(env, chatId, text) {
  if (!env.TELEGRAM_BOT_TOKEN) return { ok: false, error: "no_bot_token" };
  let res;
  try {
    res = await fetch(`${API}/bot${env.TELEGRAM_BOT_TOKEN}/sendMessage`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ chat_id: chatId, text, disable_web_page_preview: true }),
    });
  } catch (e) {
    return { ok: false, error: "network" };
  }
  if (res.ok) return { ok: true };
  let body = null;
  try {
    body = await res.json();
  } catch (e) {
    body = null;
  }
  const retryAfter = body && body.parameters && body.parameters.retry_after;
  return { ok: false, status: res.status, retryAfter: retryAfter || null };
}

// ---- the three link endpoints ------------------------------------------

export async function createLink(request, env) {
  const auth = await identify(request, env);
  if (!auth.ok) return err("unauthorized");

  const code = newLinkCode();
  const now = Date.now();
  await env.DB.prepare("DELETE FROM telegram_link_codes WHERE user_id = ? AND used_at IS NULL").bind(auth.userId).run();
  await env.DB.prepare(
    "INSERT INTO telegram_link_codes (code_hash, user_id, created_at, expires_at) VALUES (?, ?, ?, ?)"
  ).bind(await sha256Hex(code), auth.userId, now, now + LINK_TTL).run();

  const botUsername = env.TELEGRAM_BOT_USERNAME || "futureme_bot";
  return json({
    code,
    deepLink: `https://t.me/${botUsername}?start=${code}`,
    expiresAt: now + LINK_TTL,
  }, 201);
}

export async function getLink(request, env) {
  const auth = await identify(request, env);
  if (!auth.ok) return err("unauthorized");

  const row = await env.DB.prepare(
    "SELECT chat_id, tg_username, linked_at FROM telegram_links WHERE user_id = ?"
  ).bind(auth.userId).first();
  if (!row) return json({ linked: false });
  return json({ linked: true, tgUsername: row.tg_username || "", linkedAt: row.linked_at });
}

export async function deleteLink(request, env) {
  const auth = await identify(request, env);
  if (!auth.ok) return err("unauthorized");

  const row = await env.DB.prepare("SELECT user_id FROM telegram_links WHERE user_id = ?").bind(auth.userId).first();
  if (!row) return err("telegram_not_linked");
  await env.DB.prepare("DELETE FROM telegram_links WHERE user_id = ?").bind(auth.userId).run();
  return json({ ok: true });
}

// ---- the webhook -------------------------------------------------------

export async function webhook(request, env) {
  const secret = env.TELEGRAM_WEBHOOK_SECRET;
  const given = request.headers.get("X-Telegram-Bot-Api-Secret-Token") || "";
  if (!secret || !timingSafeEqualStr(given, secret)) return err("unauthorized");

  const parsed = await readJson(request);
  if (parsed.bad || parsed.tooLarge) return json({ ok: true });
  const update = parsed.body;
  const message = update && update.message;

  // Only /start <code> is read. Everything else is answered and discarded: the
  // handler does not touch message.text, media, or anything else in the update.
  const startMatch = message && typeof message.text === "string"
    ? /^\/start(?:\s+(\S+))?\s*$/.exec(message.text)
    : null;

  if (!startMatch) {
    const chatId = message && message.chat && message.chat.id;
    if (chatId !== undefined) await sendMessage(env, chatId, TEXT_ONLY_TEXT);
    return json({ ok: true });
  }

  const chatId = message && message.chat && message.chat.id;
  const code = normalizeCode(startMatch[1] || "");
  if (!code || !chatId) return json({ ok: true });

  const now = Date.now();
  const row = await env.DB.prepare(
    "SELECT code_hash, user_id, expires_at, used_at FROM telegram_link_codes WHERE code_hash = ?"
  ).bind(await sha256Hex(code)).first();

  if (!row || row.used_at !== null || row.expires_at <= now) {
    await sendMessage(env, chatId, BAD_CODE_TEXT);
    return json({ ok: true });
  }

  const tgUsername = (message.from && message.from.username) || "";
  await env.DB.prepare("DELETE FROM telegram_links WHERE chat_id = ?").bind(String(chatId)).run();
  await env.DB.prepare(
    `INSERT INTO telegram_links (user_id, chat_id, tg_username, linked_at) VALUES (?, ?, ?, ?)
     ON CONFLICT(user_id) DO UPDATE SET chat_id = excluded.chat_id,
                                        tg_username = excluded.tg_username,
                                        linked_at = excluded.linked_at`
  ).bind(row.user_id, String(chatId), tgUsername, now).run();
  await env.DB.prepare("UPDATE telegram_link_codes SET used_at = ? WHERE code_hash = ?").bind(now, row.code_hash).run();

  await sendMessage(env, chatId, LINKED_TEXT);
  return json({ ok: true });
}

export { sendMessage };
