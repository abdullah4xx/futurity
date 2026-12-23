// The Telegram bot: a reminder channel that also answers.
//
// Two rules shape everything below.
//   1. The bot never receives letter content (docs/backend-spec.md 8.3). A
//      message is read only far enough to tell whether it is a command; a body
//      that is not a command is never stored, logged, forwarded or echoed.
//   2. Every update gets an answer. Nothing is silently swallowed.
//
// The bot only knows what the index knows: how many letters are waiting and
// when each one opens. There are no titles and no contents to leak, because the
// worker holds ciphertext only.

import { json, err, readJson } from "./http.js";
import { identify } from "./identity.js";
import { adminAuthorized } from "./admin.js";
import { sha256Hex, timingSafeEqualStr, newLinkCode, normalizeCode } from "./crypto.js";

const LINK_TTL = 10 * 60 * 1000;
const API = "https://api.telegram.org";
const MAX_LETTERS = 10;
const DEFAULT_TZ = "Africa/Cairo";

// The command menu. Order is the order Telegram shows. Descriptions are
// registered for Arabic and English separately (see registerCommands).
export const COMMANDS = [
  { command: "start", ar: "ربط الشات ده بحسابك في Futurity", en: "Link this chat to your Futurity account" },
  { command: "status", ar: "حالة الربط وكام رسالة مستنية", en: "Link state and how many letters are waiting" },
  { command: "letters", ar: "الرسايل المقفولة وميعاد فتحها", en: "Sealed letters and when each one opens" },
  { command: "pause", ar: "إيقاف التنبيهات للشات ده", en: "Turn reminders off for this chat" },
  { command: "resume", ar: "تشغيل التنبيهات تاني", en: "Turn reminders back on" },
  { command: "help", ar: "عرض الأوامر", en: "List the commands" },
  { command: "unlink", ar: "فصل الشات ده عن حسابك", en: "Disconnect this chat from your account" },
];

const COMMAND_NAMES = COMMANDS.map((c) => c.command);

export const REMINDER_TEXT =
  "\u23f3 وصل ميعاد رسالة من نفسك. افتح FutureMe.\n" +
  "A letter from your past self is due. Open FutureMe.";

export const LINKED_TEXT =
  "تم الربط. FutureMe هيبعتلك تنبيه لما رسالة يحين ميعادها.\n" +
  "Linked. FutureMe will nudge you when a letter is due.\n\n" +
  "اكتب /status تشوف حالتك، أو /help تشوف الأوامر.\n" +
  "Send /status for your state, or /help for the commands.";

export const BAD_CODE_TEXT = "الكود مش صالح أو انتهى.\nThat code is not valid or has expired.";

export const LINK_HOW_TEXT =
  "عشان تربط الشات: افتح تطبيق Futurity ← الإعدادات ← تليجرام، وخد الكود، وبعدين ابعت /start والكود مع بعض.\n" +
  "To link: open the Futurity app → Settings → Telegram, take the code, then send /start with it here.";

export const ALREADY_LINKED_TEXT =
  "الشات ده مربوط بالفعل. /status يشوف الحالة، و/unlink يفصل.\n" +
  "This chat is already linked. /status shows it; /unlink disconnects it.";

// What a message that is not a command gets. It carries no trace of what was
// sent, and it lists every command so nobody is left guessing.
export const HINT_TEXT =
  "مش بستقبل رسايل هنا. الرسايل بتتكتب في تطبيق Futurity، والبوت بيبعتلك تنبيه لما واحدة يحين ميعادها.\n" +
  "I don't take messages here. Letters are written in the Futurity app; this bot nudges you when one is due.\n\n" +
  "الأوامر / Commands:\n" +
  "/" + COMMAND_NAMES.join(" · /");

export const PRIVATE_CHAT_TEXT =
  "البوت ده بيشتغل في محادثة خاصة. ابعتلي رسالة على الخاص.\n" +
  "This bot works in a private chat. Message me there.";

export const NOT_LINKED_TEXT =
  "الشات ده مش مربوط بحساب.\n" +
  "This chat is not linked to an account.\n\n" +
  LINK_HOW_TEXT;

export const UNLINKED_TEXT =
  "تم فصل الشات عن حسابك. مش هيجيلك تنبيهات هنا لحد ما تربطه تاني.\n" +
  "This chat is disconnected. No reminders arrive here until you link it again.\n\n" +
  LINK_HOW_TEXT;

export const PAUSED_TEXT =
  "التنبيهات متوقفة للشات ده. الرسايل هتفتح في ميعادها في التطبيق زي ما هي.\n" +
  "Reminders are off for this chat. Letters still open on time in the app.\n\n" +
  "/resume يشغّلها تاني · /resume turns them back on";

export const ALREADY_PAUSED_TEXT =
  "التنبيهات متوقفة أصلاً. /resume يشغّلها.\n" +
  "Reminders are already off. /resume turns them back on.";

export const RESUMED_TEXT =
  "التنبيهات رجعت. هبعتلك تنبيه لما رسالة يحين ميعادها.\n" +
  "Reminders are back on. I'll nudge you when a letter is due.";

export const ALREADY_ON_TEXT =
  "التنبيهات شغالة أصلاً. /pause يوقفها.\n" +
  "Reminders are already on. /pause turns them off.";

export const HELP_TEXT =
  "أوامر البوت:\n" +
  "/start كود — اربط الشات ده بحسابك (الكود من التطبيق: الإعدادات ← تليجرام)\n" +
  "/status — الشات مربوط ولا لأ، الحساب، وكام رسالة مستنية\n" +
  "/letters — الرسايل المقفولة وميعاد فتح كل واحدة، من غير أي محتوى\n" +
  "/pause — وقّف التنبيهات للشات ده\n" +
  "/resume — رجّع التنبيهات\n" +
  "/unlink — افصل الشات عن حسابك\n" +
  "/help — الأوامر دي\n\n" +
  "Bot commands:\n" +
  "/start code — link this chat (the code is in the app: Settings → Telegram)\n" +
  "/status — link state, account, and how many letters are waiting\n" +
  "/letters — sealed letters and when each opens, with no contents\n" +
  "/pause — turn reminders off for this chat\n" +
  "/resume — turn reminders back on\n" +
  "/unlink — disconnect this chat from your account\n" +
  "/help — this list";

// ---- parsing ------------------------------------------------------------

const COMMAND_RE = /^\/([a-z]{1,32})(?:@([a-z0-9_]{1,64}))?(?:\s+([\s\S]*))?$/i;

// Returns {name, bot, args} for a message that starts with a command, else
// null. Only the first line is looked at, and only a leading "/" is followed:
// everything after a command name is passed on as arguments or dropped.
export function parseCommand(text) {
  if (typeof text !== "string" || text.charCodeAt(0) !== 47) return null;
  const firstLine = text.split("\n", 1)[0].trim();
  const m = COMMAND_RE.exec(firstLine);
  if (!m) return null;
  return {
    name: m[1].toLowerCase(),
    bot: (m[2] || "").toLowerCase(),
    args: (m[3] || "").trim(),
  };
}

// ---- time ---------------------------------------------------------------

function zone(env) {
  return (env && env.DISPLAY_TZ) || DEFAULT_TZ;
}

function absolute(ms, locale, tz) {
  try {
    return new Intl.DateTimeFormat(locale, {
      day: "numeric",
      month: "long",
      year: "numeric",
      hour: "2-digit",
      minute: "2-digit",
      timeZone: tz,
    }).format(new Date(ms));
  } catch (e) {
    return new Date(ms).toISOString().slice(0, 16).replace("T", " ") + " UTC";
  }
}

function zoneAbbr(ms, tz) {
  try {
    const parts = new Intl.DateTimeFormat("en-GB", { timeZone: tz, timeZoneName: "short" })
      .formatToParts(new Date(ms));
    const hit = parts.find((p) => p.type === "timeZoneName");
    return hit ? hit.value : "UTC";
  } catch (e) {
    return "UTC";
  }
}

// Arabic counts three to ten with the plural and eleven and up with the
// singular; "بعد 3 يوم" reads wrong to the person this is written for.
function arSpan(n, { one, two, few, many }) {
  if (n === 1) return one;
  if (n === 2) return two;
  if (n >= 3 && n <= 10) return `${n} ${few}`;
  return `${n} ${many}`;
}

const MINUTE = { one: "دقيقة", two: "دقيقتين", few: "دقايق", many: "دقيقة" };
const HOUR = { one: "ساعة", two: "ساعتين", few: "ساعات", many: "ساعة" };
const DAY = { one: "يوم", two: "يومين", few: "أيام", many: "يوم" };
const MONTH = { one: "شهر", two: "شهرين", few: "شهور", many: "شهر" };

// Both the exact moment (in the worker's display timezone) and how far away it
// is, because "in 12 days" is what a person actually reads.
export function formatWhen(ms, now, tz) {
  const left = ms - now;
  let ar;
  let en;
  if (left <= 0) {
    ar = "دلوقتي";
    en = "now";
  } else {
    const mins = Math.round(left / 60000);
    const hours = Math.round(mins / 60);
    const days = Math.round(hours / 24);
    if (mins < 1) {
      ar = "بعد أقل من دقيقة";
      en = "in under a minute";
    } else if (mins < 60) {
      ar = `بعد ${arSpan(mins, MINUTE)}`;
      en = `in ${mins} min`;
    } else if (hours < 24) {
      ar = `بعد ${arSpan(hours, HOUR)}`;
      en = `in ${hours} h`;
    } else if (days < 60) {
      ar = `بعد ${arSpan(days, DAY)}`;
      en = `in ${days} days`;
    } else {
      const months = Math.round(days / 30);
      ar = `بعد ${arSpan(months, MONTH)}`;
      en = `in ${months} months`;
    }
  }
  return {
    ar,
    en,
    atAr: absolute(ms, "ar-EG-u-nu-latn", tz),
    atEn: absolute(ms, "en-GB", tz),
    zone: zoneAbbr(ms, tz),
  };
}

const typeAr = (t) => (t === "voice" ? "رسالة صوتية" : "رسالة نصية");
const typeEn = (t) => (t === "voice" ? "voice note" : "text letter");

const maskedId = (id) => {
  const s = String(id || "");
  return s.length > 12 ? `${s.slice(0, 6)}…${s.slice(-4)}` : s;
};

// ---- Telegram API -------------------------------------------------------

// Every call goes through here so the token stays in one place and never
// reaches a response body, an error string or a log line.
async function api(env, method, payload) {
  if (!env.TELEGRAM_BOT_TOKEN) return { ok: false, error: "no_bot_token" };
  let res;
  try {
    res = await fetch(`${API}/bot${env.TELEGRAM_BOT_TOKEN}/${method}`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload || {}),
    });
  } catch (e) {
    return { ok: false, error: "network" };
  }
  let body = null;
  try {
    body = await res.json();
  } catch (e) {
    body = null;
  }
  if (!res.ok || !body || body.ok !== true) {
    const retryAfter = body && body.parameters && body.parameters.retry_after;
    return {
      ok: false,
      error: body && body.description ? "telegram_error" : `status_${res.status}`,
      status: res.status,
      retryAfter: retryAfter || null,
    };
  }
  return { ok: true, result: body.result };
}

async function sendMessage(env, chatId, text) {
  const out = await api(env, "sendMessage", {
    chat_id: chatId,
    text,
    disable_web_page_preview: true,
  });
  if (out.ok) return { ok: true };
  return { ok: false, error: out.error, status: out.status, retryAfter: out.retryAfter };
}

// ---- the link endpoints -------------------------------------------------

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
    "SELECT chat_id, tg_username, linked_at, paused_at FROM telegram_links WHERE user_id = ?"
  ).bind(auth.userId).first();
  if (!row) return json({ linked: false });
  return json({
    linked: true,
    tgUsername: row.tg_username || "",
    linkedAt: row.linked_at,
    remindersPaused: row.paused_at !== null && row.paused_at !== undefined,
  });
}

export async function deleteLink(request, env) {
  const auth = await identify(request, env);
  if (!auth.ok) return err("unauthorized");

  const row = await env.DB.prepare("SELECT user_id FROM telegram_links WHERE user_id = ?").bind(auth.userId).first();
  if (!row) return err("telegram_not_linked");
  await env.DB.prepare("DELETE FROM telegram_links WHERE user_id = ?").bind(auth.userId).run();
  return json({ ok: true });
}

// ---- the command handlers ----------------------------------------------

const LINK_BY_CHAT = "SELECT user_id, chat_id, tg_username, linked_at, paused_at FROM telegram_links WHERE chat_id = ?";
const WAITING = `SELECT COUNT(*) AS waiting, MIN(delivery_at) AS next_at
                   FROM messages
                  WHERE user_id = ? AND status = 'upcoming' AND deleted_at IS NULL`;
const OPEN_LETTERS = `SELECT id, type, delivery_at
                        FROM messages
                       WHERE user_id = ? AND status = 'upcoming' AND deleted_at IS NULL
                       ORDER BY delivery_at ASC LIMIT ?`;

const isPaused = (link) => link.paused_at !== null && link.paused_at !== undefined;

export function statusText(link, stats, now, tz) {
  const waiting = Number(stats && stats.waiting) || 0;
  const nextAt = stats && stats.next_at ? Number(stats.next_at) : 0;
  const ar = [
    "✅ الشات ده مربوط",
    `الحساب: ${maskedId(link.user_id)}`,
    `تليجرام: ${link.tg_username ? "@" + link.tg_username : "—"}`,
    `التنبيهات: ${isPaused(link) ? "متوقفة — /resume يشغّلها" : "شغالة — /pause يوقفها"}`,
    `رسايل مستنية الفتح: ${waiting}`,
  ];
  const en = [
    "✅ This chat is linked",
    `Account: ${maskedId(link.user_id)}`,
    `Telegram: ${link.tg_username ? "@" + link.tg_username : "—"}`,
    `Reminders: ${isPaused(link) ? "off — /resume turns them on" : "on — /pause turns them off"}`,
    `Letters waiting: ${waiting}`,
  ];
  if (waiting && nextAt) {
    const w = formatWhen(nextAt, now, tz);
    ar.push(`أقرب واحدة تفتح ${w.atAr} · ${w.ar}`);
    en.push(`Next one opens ${w.atEn} · ${w.en}`);
    ar.push(`التوقيت: ${w.zone}`);
    en.push(`Times: ${w.zone}`);
  } else {
    ar.push("مفيش رسالة مستنية — اكتب واحدة من التطبيق.");
    en.push("Nothing is waiting — write one in the app.");
  }
  return ar.join("\n") + "\n\n" + en.join("\n");
}

export function lettersText(total, rows, now, tz) {
  if (!total || !rows.length) {
    return "مفيش رسايل مستنية الفتح.\nNothing is waiting to open.\n\n" +
      "اكتب رسالة من التطبيق واختار يوم الفتح.\nWrite a letter in the app and pick the day it opens.";
  }
  const ar = [`رسايلك المقفولة (${total}):`];
  const en = [`Your sealed letters (${total}):`];
  let zone = "";
  rows.forEach((row, i) => {
    const w = formatWhen(Number(row.delivery_at), now, tz);
    zone = w.zone;
    ar.push(`${i + 1}. ${typeAr(row.type)} — تفتح ${w.atAr} · ${w.ar}`);
    en.push(`${i + 1}. ${typeEn(row.type)} — opens ${w.atEn} · ${w.en}`);
  });
  if (total > rows.length) {
    ar.push(`وفيه ${total - rows.length} كمان — افتح التطبيق تشوفهم كلهم.`);
    en.push(`${total - rows.length} more — open the app to see them all.`);
  }
  if (zone) {
    ar.push(`التوقيت: ${zone}`);
    en.push(`Times: ${zone}`);
  }
  ar.push("البوت مش شايف عناوين ولا محتوى: الرسايل متشفّرة، وتتقرأ في التطبيق بس.");
  en.push("The bot has no titles and no contents: letters are sealed and only the app can open them.");
  return ar.join("\n") + "\n\n" + en.join("\n");
}

async function handleStart(env, chatId, cmd, message) {
  const code = normalizeCode(cmd.args);
  const now = Date.now();

  if (!code) {
    const existing = await env.DB.prepare(LINK_BY_CHAT).bind(String(chatId)).first();
    await sendMessage(env, chatId, existing ? ALREADY_LINKED_TEXT : LINK_HOW_TEXT);
    return;
  }

  const row = await env.DB.prepare(
    "SELECT code_hash, user_id, expires_at, used_at FROM telegram_link_codes WHERE code_hash = ?"
  ).bind(await sha256Hex(code)).first();

  if (!row || row.used_at !== null || row.expires_at <= now) {
    await sendMessage(env, chatId, BAD_CODE_TEXT);
    return;
  }

  const tgUsername = (message.from && message.from.username) || "";
  await env.DB.prepare("DELETE FROM telegram_links WHERE chat_id = ?").bind(String(chatId)).run();
  await env.DB.prepare(
    `INSERT INTO telegram_links (user_id, chat_id, tg_username, linked_at, paused_at) VALUES (?, ?, ?, ?, NULL)
     ON CONFLICT(user_id) DO UPDATE SET chat_id = excluded.chat_id,
                                        tg_username = excluded.tg_username,
                                        linked_at = excluded.linked_at,
                                        paused_at = NULL`
  ).bind(row.user_id, String(chatId), tgUsername, now).run();
  await env.DB.prepare("UPDATE telegram_link_codes SET used_at = ? WHERE code_hash = ?").bind(now, row.code_hash).run();

  await sendMessage(env, chatId, LINKED_TEXT);
}

async function handleStatus(env, chatId) {
  const link = await env.DB.prepare(LINK_BY_CHAT).bind(String(chatId)).first();
  if (!link) return sendMessage(env, chatId, NOT_LINKED_TEXT);
  const stats = await env.DB.prepare(WAITING).bind(link.user_id).first();
  return sendMessage(env, chatId, statusText(link, stats, Date.now(), zone(env)));
}

async function handleLetters(env, chatId) {
  const link = await env.DB.prepare(LINK_BY_CHAT).bind(String(chatId)).first();
  if (!link) return sendMessage(env, chatId, NOT_LINKED_TEXT);
  const stats = await env.DB.prepare(WAITING).bind(link.user_id).first();
  const rows = (await env.DB.prepare(OPEN_LETTERS).bind(link.user_id, MAX_LETTERS).all()).results || [];
  const total = Number(stats && stats.waiting) || rows.length;
  return sendMessage(env, chatId, lettersText(total, rows, Date.now(), zone(env)));
}

async function handlePause(env, chatId) {
  const link = await env.DB.prepare(LINK_BY_CHAT).bind(String(chatId)).first();
  if (!link) return sendMessage(env, chatId, NOT_LINKED_TEXT);
  if (isPaused(link)) return sendMessage(env, chatId, ALREADY_PAUSED_TEXT);
  await env.DB.prepare("UPDATE telegram_links SET paused_at = ? WHERE chat_id = ?").bind(Date.now(), String(chatId)).run();
  return sendMessage(env, chatId, PAUSED_TEXT);
}

async function handleResume(env, chatId) {
  const link = await env.DB.prepare(LINK_BY_CHAT).bind(String(chatId)).first();
  if (!link) return sendMessage(env, chatId, NOT_LINKED_TEXT);
  if (!isPaused(link)) return sendMessage(env, chatId, ALREADY_ON_TEXT);
  await env.DB.prepare("UPDATE telegram_links SET paused_at = NULL WHERE chat_id = ?").bind(String(chatId)).run();
  return sendMessage(env, chatId, RESUMED_TEXT);
}

async function handleUnlink(env, chatId) {
  const link = await env.DB.prepare(LINK_BY_CHAT).bind(String(chatId)).first();
  if (!link) return sendMessage(env, chatId, NOT_LINKED_TEXT);
  await env.DB.prepare("DELETE FROM telegram_links WHERE chat_id = ?").bind(String(chatId)).run();
  return sendMessage(env, chatId, UNLINKED_TEXT);
}

async function handleMessage(env, message) {
  const chat = message && message.chat;
  const chatId = chat && chat.id;
  if (chatId === undefined || chatId === null) return;

  // A group chat would put one person's letters in front of everyone else, and
  // a link code sent there would link the wrong chat. Private chats only.
  if (chat.type && chat.type !== "private") {
    await sendMessage(env, chatId, PRIVATE_CHAT_TEXT);
    return;
  }

  const cmd = parseCommand(message.text);
  if (!cmd) {
    await sendMessage(env, chatId, HINT_TEXT);
    return;
  }
  // "/status@other_bot" is another bot's command.
  if (cmd.bot && env.TELEGRAM_BOT_USERNAME && cmd.bot !== String(env.TELEGRAM_BOT_USERNAME).toLowerCase()) return;

  switch (cmd.name) {
    case "start":
      return handleStart(env, chatId, cmd, message);
    case "status":
      return handleStatus(env, chatId);
    case "letters":
      return handleLetters(env, chatId);
    case "pause":
      return handlePause(env, chatId);
    case "resume":
      return handleResume(env, chatId);
    case "unlink":
      return handleUnlink(env, chatId);
    case "help":
      return sendMessage(env, chatId, HELP_TEXT);
    default:
      return sendMessage(env, chatId, HINT_TEXT);
  }
}

// ---- the webhook -------------------------------------------------------

export async function webhook(request, env) {
  const secret = env.TELEGRAM_WEBHOOK_SECRET;
  const given = request.headers.get("X-Telegram-Bot-Api-Secret-Token") || "";
  if (!secret || !timingSafeEqualStr(given, secret)) return err("unauthorized");

  const parsed = await readJson(request);
  if (parsed.bad || parsed.tooLarge) return json({ ok: true });
  const update = parsed.body;

  // Edits, channel posts, callback queries and everything else are not ours.
  // They answer 200 with nothing done, which is what stops Telegram retrying.
  if (update && update.message) await handleMessage(env, update.message);
  return json({ ok: true });
}

// ---- the one-time setup, behind the admin token ------------------------

function menuFor(lang) {
  return COMMANDS.map((c) => ({ command: c.command, description: c[lang] }));
}

// Registers the command menu for the default locale, Arabic and English. Safe
// to run more than once: setMyCommands replaces the previous list.
export async function registerCommands(env) {
  const out = {};
  const menus = [
    ["default", { commands: menuFor("en") }],
    ["en", { commands: menuFor("en"), language_code: "en" }],
    ["ar", { commands: menuFor("ar"), language_code: "ar" }],
  ];
  for (const [lang, payload] of menus) {
    const res = await api(env, "setMyCommands", payload);
    out[lang] = res.ok;
    if (!res.ok) out[`${lang}_error`] = res.error;
  }
  return out;
}

const commandNames = (res) =>
  res.ok && Array.isArray(res.result) ? res.result.map((c) => c.command) : null;

export async function telegramSetup(request, env) {
  if (!adminAuthorized(request, env)) return err("admin_unauthorized");
  if (!env.TELEGRAM_BOT_TOKEN) return json({ ok: false, error: "bot_token_missing" }, 503);

  const parsed = await readJson(request);
  if (parsed.tooLarge) return err("too_large");
  if (parsed.bad) return err("bad_request");
  const body = parsed.body || {};

  const commands = await registerCommands(env);
  let hook = null;
  if (body.webhook === true) {
    const url = env.TELEGRAM_WEBHOOK_URL || "";
    const secret = env.TELEGRAM_WEBHOOK_SECRET || "";
    if (!url) return json({ ok: false, error: "webhook_url_missing", commands }, 400);
    if (!secret) return json({ ok: false, error: "webhook_secret_missing", commands }, 400);
    const res = await api(env, "setWebhook", { url, secret_token: secret, allowed_updates: ["message"] });
    hook = res.ok ? { ok: true } : { ok: false, error: res.error };
  }
  const menuOk = ["default", "en", "ar"].every((k) => commands[k] === true);
  return json({ ok: menuOk && (!hook || hook.ok), botUsername: env.TELEGRAM_BOT_USERNAME || "", commands, webhook: hook });
}

export async function telegramSetupStatus(request, env) {
  if (!adminAuthorized(request, env)) return err("admin_unauthorized");
  if (!env.TELEGRAM_BOT_TOKEN) return json({ ok: false, error: "bot_token_missing" }, 503);

  const [def, en, ar, hook] = await Promise.all([
    api(env, "getMyCommands", {}),
    api(env, "getMyCommands", { language_code: "en" }),
    api(env, "getMyCommands", { language_code: "ar" }),
    api(env, "getWebhookInfo", {}),
  ]);
  return json({
    ok: true,
    botUsername: env.TELEGRAM_BOT_USERNAME || "",
    commands: {
      default: commandNames(def),
      en: commandNames(en),
      ar: commandNames(ar),
    },
    webhook: hook.ok
      ? {
        url: (hook.result && hook.result.url) || "",
        pendingUpdates: (hook.result && hook.result.pending_update_count) || 0,
        lastError: (hook.result && hook.result.last_error_message) || "",
      }
      : { error: hook.error },
  });
}

export { sendMessage };
