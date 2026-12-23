// The Telegram bot: onboarding, commands, and a reminder channel.
//
// Rules that shape everything below.
//   1. The bot never receives capsule content (docs/backend-spec.md 8.3). A
//      message is read only far enough to see whether it is a command or an
//      answer to the step the chat is on; nothing is stored, logged or echoed
//      except the username and the code hash the onboarding needs.
//   2. Every update gets an answer. Nothing is silently swallowed.
//   3. One language per chat, chosen once, used for every reply and for that
//      chat's own command menu.
//
// The bot only knows what the index knows: how many capsules are waiting and
// when each one opens. There are no titles and no contents to leak.

import { json, err, readJson } from "./http.js";
import { identify } from "./identity.js";
import { adminAuthorized } from "./admin.js";
import { sha256Hex, timingSafeEqualStr, newLinkCode, normalizeCode, codeShapeOk } from "./crypto.js";
import { intakeOn, handleNote, handleWhenAnswer, handleConfirm, draftFor } from "./intake.js";

const LINK_TTL = 10 * 60 * 1000;
const API = "https://api.telegram.org";
const MAX_LETTERS = 10;
const DEFAULT_TZ = "Africa/Cairo";
const LANGS = ["ar", "en"];

// Same shape the public worker accepts, so the bot refuses exactly what the app
// would refuse instead of saying yes to a name that cannot exist.
const USERNAME_RE = /^[a-z0-9][a-z0-9._-]{2,31}$/;
const RESERVED_USERNAMES = new Set([
  "admin", "administrator", "root", "system", "futureme", "futurity", "support", "help",
  "api", "www", "me", "null", "undefined", "test",
]);

// The command menu. Order is the order Telegram shows. Every command has both
// descriptions; the menu is registered per language and per chat.
export const COMMANDS = [
  { command: "start", ar: "ربط الشات بحسابك في Futurity", en: "Link this chat to your Futurity account" },
  { command: "status", ar: "حالة الربط وكام كبسولة مستنية", en: "Link state and how many capsules are waiting" },
  { command: "letters", ar: "الكبسولات المقفولة وميعاد فتحها", en: "Sealed capsules and when each one opens" },
  { command: "pause", ar: "إيقاف التنبيهات للشات ده", en: "Turn reminders off for this chat" },
  { command: "resume", ar: "تشغيل التنبيهات تاني", en: "Turn reminders back on" },
  { command: "username", ar: "عرض أو تغيير اسم المستخدم", en: "Show or change the username" },
  { command: "language", ar: "تغيير اللغة", en: "Change the language" },
  { command: "help", ar: "عرض الأوامر", en: "List the commands" },
  { command: "unlink", ar: "فصل الشات عن حسابك", en: "Disconnect this chat from your account" },
];

const COMMAND_NAMES = COMMANDS.map((c) => c.command);

// Every string the bot can say, in both languages. {name} is filled in.
const T = {
  welcome: {
    ar: "أهلاً بيك في Futurity.\nهبعتلك تنبيه لما كبسولة من كبسولاتك يحين ميعاد فتحها، من غير أي محتوى — الكبسولة بتتقرا في التطبيق بس.",
    en: "Welcome to Futurity.\nI'll nudge you when a capsule of yours is due to open, with no content at all — capsules are read in the app only.",
  },
  chooseLang: {
    ar: "اختار اللغة اللي أكلمك بيها.",
    en: "Choose the language you'd like me to use.",
  },
  langSet: {
    ar: "تمام، من دلوقتي هكلمك بالعربي.",
    en: "Right, I'll use English from here on.",
  },
  langToastAr: { ar: "تمام، عربي", en: "Arabic it is" },
  langToastEn: { ar: "تمام، إنجليزي", en: "English it is" },
  askUsername: {
    ar: "اكتب اسم المستخدم بتاعك في Futurity — نفس الاسم اللي بتسجل بيه الدخول في التطبيق.",
    en: "Send me your Futurity username — the one you sign in with in the app.",
  },
  usernameShape: {
    ar: "الاسم ده مش صالح. لازم يبقى من 3 لـ 32 حرف: حروف إنجليزي أو أرقام أو . _ - ويبدأ بحرف أو رقم. ابعتهولي تاني.",
    en: "That name isn't valid. It has to be 3 to 32 characters — letters, digits, dot, underscore or dash — starting with a letter or a digit. Send it again.",
  },
  usernameUnknown: {
    ar: "مفيش حساب في Futurity بالاسم ده. راجع الاسم وابعتهولي تاني، ولو لسه معندكش حساب اعمله من التطبيق الأول.",
    en: "No Futurity account goes by that name. Check the spelling and send it again; if you don't have an account yet, create one in the app first.",
  },
  usernameSaved: {
    ar: "تمام يا {name}.\nدلوقتي افتح التطبيق ← الإعدادات ← تيليجرام، اضغط «اربط تيليجرام» عشان يطلعلك كود، وابعتهولي هنا.",
    en: "Got it, {name}.\nNow open the app → Settings → Telegram, tap “Link Telegram” to get a code, and send it to me here.",
  },
  askCode: {
    ar: "ابعتلي الكود اللي ظهرلك في التطبيق (8 حروف وأرقام).",
    en: "Send me the code the app showed you (8 letters and digits).",
  },
  codeShape: {
    ar: "الكود بيبقى 8 حروف وأرقام. راجع الكود وابعتهولي تاني.",
    en: "A code is 8 letters and digits. Check it and send it again.",
  },
  codeExpired: {
    ar: "الكود ده مش صالح أو انتهت صلاحيته (الكود بيعيش 10 دقايق). اطلب كود جديد من التطبيق وابعتهولي.",
    en: "That code isn't valid or has expired (a code lives for 10 minutes). Get a fresh one from the app and send it.",
  },
  codeOtherAccount: {
    ar: "الكود ده بيخص حساب تاني ({name}). لو انت {name} اكتب /username {name} وبعدين ابعت الكود تاني، أو اطلب كود جديد من حسابك.",
    en: "That code belongs to another account ({name}). If that's you, send /username {name} and then the code again; otherwise get a fresh code from your own account.",
  },
  linkedOk: {
    ar: "تم الربط يا {name} ✅\nهبعتلك تنبيه لما كبسولة يحين ميعادها.\n/status حالتك · /letters الكبسولات المستنية · /help الأوامر",
    en: "Linked, {name} ✅\nI'll nudge you when a capsule is due.\n/status your state · /letters what's waiting · /help commands",
  },
  alreadyLinked: {
    ar: "الشات ده مربوط بالفعل بحساب {name}.\n/status حالتك · /unlink يفصل",
    en: "This chat is already linked to {name}.\n/status your state · /unlink disconnects it",
  },
  notLinked: {
    ar: "الشات ده مش مربوط بحساب. اكتب /start ونكمل الربط خطوة خطوة.",
    en: "This chat isn't linked yet. Send /start and we'll finish linking step by step.",
  },
  hint: {
    ar: "مش بستقبل رسايل هنا. الكبسولات بتتكتب في تطبيق Futurity، وأنا ببعتلك تنبيه لما واحدة يحين ميعادها.\n\nالأوامر: /status · /letters · /pause · /resume · /username · /language · /help · /unlink",
    en: "I don't take messages here. Capsules are written in the Futurity app; I nudge you when one is due.\n\nCommands: /status · /letters · /pause · /resume · /username · /language · /help · /unlink",
  },
  paused: {
    ar: "التنبيهات متوقفة للشات ده. الكبسولات هتفتح في ميعادها في التطبيق زي ما هي.\n/resume يشغّلها تاني",
    en: "Reminders are off for this chat. Capsules still open on time in the app.\n/resume turns them back on",
  },
  alreadyPaused: {
    ar: "التنبيهات متوقفة أصلاً. /resume يشغّلها.",
    en: "Reminders are already off. /resume turns them on.",
  },
  resumed: {
    ar: "التنبيهات رجعت. هبعتلك تنبيه لما كبسولة يحين ميعادها.",
    en: "Reminders are back on. I'll nudge you when a capsule is due.",
  },
  alreadyOn: {
    ar: "التنبيهات شغالة أصلاً. /pause يوقفها.",
    en: "Reminders are already on. /pause turns them off.",
  },
  unlinked: {
    ar: "تم فصل الشات عن حسابك. مش هيجيلك تنبيهات هنا لحد ما تربطه تاني.\n/start نربط من جديد",
    en: "This chat is disconnected. No reminders arrive here until you link it again.\n/start links it again",
  },
  lookupDown: {
    ar: "مش قادر أتأكد من الاسم دلوقتي. جرّب تاني بعد شوية.",
    en: "I can't check that name right now. Try again in a moment.",
  },
  usernameNow: {
    ar: "اسم المستخدم المسجل هنا: {name}.\nعايز تغيّره؟ اكتب /username والاسم الجديد.",
    en: "The username saved here is {name}.\nTo change it, send /username and the new one.",
  },
  usernameChanged: {
    ar: "تمام، الاسم بقى {name}.",
    en: "Done, the username is now {name}.",
  },
  usernameChangedUnlinked: {
    ar: "تمام، الاسم بقى {name}. الربط القديم كان لحساب تاني، ففصلت الشات — اطلب كود جديد من التطبيق وابعتهولي.",
    en: "Done, the username is now {name}. The old link belonged to a different account, so I disconnected this chat — get a fresh code from the app and send it.",
  },
  privateChat: {
    ar: "البوت ده بيشتغل في محادثة خاصة. ابعتلي رسالة على الخاص.",
    en: "This bot works in a private chat. Message me there.",
  },
  kindText: { ar: "رسالتك", en: "your message" },
  kindVoice: { ar: "تسجيلك", en: "your voice note" },
  intakeAskWhen: {
    ar: "تمام، هحفظ {kind} كبسولة. تفتح إمتى؟\nاكتب مثلاً: بكرة الساعة 6، الجمعة الجاية، 5 يناير، أو بعد أسبوع.",
    en: "Right, I'll keep {kind} as a capsule. When should it open?\nFor example: tomorrow at 6, next Friday, 5 January, or in a week.",
  },
  intakeNoDate: {
    ar: "مفهمتش التاريخ. جرّب: بكرة الساعة 6، الجمعة الجاية، 5 يناير، أو بعد أسبوع.",
    en: "I couldn't read a date there. Try: tomorrow at 6, next Friday, 5 January, or in a week.",
  },
  intakePast: {
    ar: "الميعاد ده عدّى. ابعتلي ميعاد جاي.",
    en: "That time has already gone. Send me one that is still ahead.",
  },
  intakeConfirm: {
    ar: "هحفظ {kind} كبسولة تفتح {when}.\nتمام؟",
    en: "I'll keep {kind} as a capsule that opens {when}.\nShall I?",
  },
  intakeSaved: {
    ar: "تم ✅ الكبسولة اتحفظت وتفتح {when}.",
    en: "Done ✅ The capsule is saved and opens {when}.",
  },
  intakeSavedKeptMessage: {
    ar: "الكبسولة اتحفظت وتفتح {when}، بس مقدرتش أمسح رسالتك من الشات — تليجرام بيمنع المسح بعد 48 ساعة.",
    en: "The capsule is saved and opens {when}, but I couldn't remove your message — Telegram refuses deletes after 48 hours.",
  },
  intakeCannotSave: {
    ar: "مش قادر أحفظ الكبسولة دلوقتي، فسِبت رسالتك زي ما هي. جرّب من التطبيق.",
    en: "I can't save a capsule right now, so your message stays where it is. Try from the app.",
  },
  intakeCancelled: {
    ar: "تمام، مش هحفظها. رسالتك سايبها زي ما هي.",
    en: "Fine, not saved. Your message stays as it is.",
  },
  intakeNothing: {
    ar: "مفيش كبسولة مستنية. ابعت الرسالة أو التسجيل تاني.",
    en: "There's nothing waiting. Send the message or the voice note again.",
  },
};

// The nudge itself. Wording unchanged; it is now sent in the chat's language.
export const REMINDER_TEXT = {
  ar: "\u23f3 وصل ميعاد رسالة من نفسك. افتح FutureMe.",
  en: "A letter from your past self is due. Open FutureMe.",
};

// A language is used when it is known; before the choice, both languages, so
// nobody has to guess.
export function say(key, lang, vars) {
  const entry = T[key];
  let out = (lang && entry[lang]) || `${entry.ar}\n${entry.en}`;
  if (vars) for (const [k, v] of Object.entries(vars)) out = out.split(`{${k}}`).join(String(v));
  return out;
}

export function reminderFor(lang) {
  return REMINDER_TEXT[lang] || `${REMINDER_TEXT.ar}\n${REMINDER_TEXT.en}`;
}

// ---- time ---------------------------------------------------------------

function zone(env) {
  return (env && env.DISPLAY_TZ) || DEFAULT_TZ;
}

function absolute(ms, locale, tz) {
  try {
    return new Intl.DateTimeFormat(locale, {
      day: "numeric", month: "long", year: "numeric", hour: "2-digit", minute: "2-digit", timeZone: tz,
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
    ar, en,
    atAr: absolute(ms, "ar-EG-u-nu-latn", tz),
    atEn: absolute(ms, "en-GB", tz),
    zone: zoneAbbr(ms, tz),
  };
}

const TYPE = {
  ar: { text: "كبسولة نصية", voice: "كبسولة صوتية" },
  en: { text: "text capsule", voice: "voice capsule" },
};

const maskedId = (id) => {
  const s = String(id || "");
  return s.length > 12 ? `${s.slice(0, 6)}…${s.slice(-4)}` : s;
};

// ---- Telegram API -------------------------------------------------------

// Every call goes through here so the token stays in one place and never
// reaches a response body, an error string or a log line.
export async function api(env, method, payload) {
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
      detail: (body && body.description) || "",
    };
  }
  return { ok: true, result: body.result };
}

async function sendMessage(env, chatId, text, replyMarkup) {
  const payload = { chat_id: chatId, text, disable_web_page_preview: true };
  if (replyMarkup) payload.reply_markup = replyMarkup;
  const out = await api(env, "sendMessage", payload);
  if (out.ok) return { ok: true };
  return { ok: false, error: out.error, status: out.status, retryAfter: out.retryAfter };
}

const LANGUAGE_KEYBOARD = {
  inline_keyboard: [[
    { text: "العربية", callback_data: "lang:ar" },
    { text: "English", callback_data: "lang:en" },
  ]],
};

// ---- the chat's own state ----------------------------------------------

const CHAT_BY_ID = "SELECT chat_id, lang, app_username, pending_code_hash FROM telegram_chats WHERE chat_id = ?";
const LINK_BY_CHAT =
  "SELECT user_id, chat_id, tg_username, linked_at, paused_at, app_username FROM telegram_links WHERE chat_id = ?";

export async function readState(env, chatId) {
  const chat = await env.DB.prepare(CHAT_BY_ID).bind(String(chatId)).first();
  const link = await env.DB.prepare(LINK_BY_CHAT).bind(String(chatId)).first();
  return {
    chat: chat || null,
    lang: chat ? chat.lang : null,
    username: chat ? chat.app_username : null,
    pending: chat ? chat.pending_code_hash : null,
    link: link || null,
  };
}

async function saveChat(env, chatId, next) {
  const now = Date.now();
  await env.DB.prepare(
    `INSERT INTO telegram_chats (chat_id, lang, app_username, pending_code_hash, created_at, updated_at)
     VALUES (?, ?, ?, ?, ?, ?)
     ON CONFLICT(chat_id) DO UPDATE SET lang = excluded.lang,
                                        app_username = excluded.app_username,
                                        pending_code_hash = excluded.pending_code_hash,
                                        updated_at = excluded.updated_at`
  ).bind(String(chatId), next.lang || null, next.username || null, next.pending || null, now, now).run();
}

// ---- usernames ----------------------------------------------------------

// Lowercased when it is a name the app could have issued, otherwise null.
export function normalizeUsername(raw) {
  if (typeof raw !== "string") return null;
  const lower = raw.trim().replace(/^@/, "").toLowerCase();
  if (!USERNAME_RE.test(lower)) return null;
  if (RESERVED_USERNAMES.has(lower)) return null;
  return lower;
}

// Asks the public worker, through the service binding, whether the name exists.
// A failure to ask is reported as such and never guessed either way.
export async function usernameExists(env, name) {
  if (!env.SERVICE_TOKEN || !env.IDENTITY) {
    console.error("lookup unavailable: no service token or binding");
    return { ok: false };
  }
  // One retry: a cold service binding or a blip must not turn into "I can't
  // check that name right now" for someone in the middle of the first run.
  for (let attempt = 0; attempt < 2; attempt++) {
    let res;
    try {
      res = await env.IDENTITY.fetch("https://identity/internal/user-lookup", {
        method: "POST",
        headers: { "Content-Type": "application/json", "X-Service-Token": env.SERVICE_TOKEN },
        body: JSON.stringify({ username: name }),
      });
    } catch (e) {
      console.error("lookup failed", e && e.message ? e.message : "error");
      continue;
    }
    if (res.status !== 200) {
      console.error("lookup status", res.status);
      continue;
    }
    let body;
    try {
      body = await res.json();
    } catch (e) {
      console.error("lookup body unreadable");
      continue;
    }
    if (!body || typeof body.exists !== "boolean") {
      console.error("lookup shape");
      continue;
    }
    return { ok: true, exists: body.exists };
  }
  return { ok: false };
}

// ---- the link endpoints -------------------------------------------------

export async function createLink(request, env) {
  const auth = await identify(request, env);
  if (!auth.ok) return err("unauthorized");

  const code = newLinkCode();
  const now = Date.now();
  await env.DB.prepare("DELETE FROM telegram_link_codes WHERE user_id = ? AND used_at IS NULL").bind(auth.userId).run();
  await env.DB.prepare(
    "INSERT INTO telegram_link_codes (code_hash, user_id, username, created_at, expires_at) VALUES (?, ?, ?, ?, ?)"
  ).bind(await sha256Hex(code), auth.userId, auth.username || "", now, now + LINK_TTL).run();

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
    "SELECT chat_id, tg_username, linked_at, paused_at, app_username FROM telegram_links WHERE user_id = ?"
  ).bind(auth.userId).first();
  if (!row) return json({ linked: false });
  return json({
    linked: true,
    tgUsername: row.tg_username || "",
    linkedAt: row.linked_at,
    remindersPaused: row.paused_at !== null && row.paused_at !== undefined,
    appUsername: row.app_username || "",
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

// ---- the replies --------------------------------------------------------

const WAITING = `SELECT COUNT(*) AS waiting, MIN(delivery_at) AS next_at
                   FROM messages
                  WHERE user_id = ? AND status = 'upcoming' AND deleted_at IS NULL`;
const OPEN_LETTERS = `SELECT id, type, delivery_at
                        FROM messages
                       WHERE user_id = ? AND status = 'upcoming' AND deleted_at IS NULL
                       ORDER BY delivery_at ASC LIMIT ?`;

const isPaused = (link) => link.paused_at !== null && link.paused_at !== undefined;

const YES = new Set(["تمام", "ايوه", "أيوه", "اه", "أه", "ماشي", "يلا", "اوك", "أوك", "ok", "okay", "yes", "y", "sure"]);
const isYes = (raw) => YES.has(String(raw || "").trim().toLowerCase().replace(/[.!,،]/g, ""));

export function statusText(link, stats, now, tz, lang, username) {
  const name = String(username || link.app_username || "").trim();
  const waiting = Number(stats && stats.waiting) || 0;
  const nextAt = stats && stats.next_at ? Number(stats.next_at) : 0;
  const paused = isPaused(link);
  const handle = link.tg_username ? `@${link.tg_username}` : "—";
  const w = waiting && nextAt ? formatWhen(nextAt, now, tz) : null;

  const ar = [
    "✅ الشات ده مربوط",
    `الحساب: ${name || maskedId(link.user_id)}`,
    `تليجرام: ${handle}`,
    `التنبيهات: ${paused ? "متوقفة — /resume يشغّلها" : "شغالة — /pause يوقفها"}`,
    `كبسولات مستنية الفتح: ${waiting}`,
  ];
  if (w) {
    ar.push(`أقرب واحدة تفتح ${w.atAr} · ${w.ar}`);
    ar.push(`التوقيت: ${w.zone}`);
  } else {
    ar.push("مفيش كبسولة مستنية — اكتب واحدة من التطبيق.");
  }

  const en = [
    "✅ This chat is linked",
    `Account: ${name || maskedId(link.user_id)}`,
    `Telegram: ${handle}`,
    `Reminders: ${paused ? "off — /resume turns them on" : "on — /pause turns them off"}`,
    `Capsules waiting: ${waiting}`,
  ];
  if (w) {
    en.push(`Next one opens ${w.atEn} · ${w.en}`);
    en.push(`Times: ${w.zone}`);
  } else {
    en.push("Nothing is waiting — write one in the app.");
  }

  if (lang === "ar") return ar.join("\n");
  if (lang === "en") return en.join("\n");
  return ar.join("\n") + "\n\n" + en.join("\n");
}

export function lettersText(total, rows, now, tz, lang) {
  const build = (l) => {
    if (!total || !rows.length) {
      return l === "ar"
        ? "مفيش كبسولات مستنية الفتح.\nاكتب كبسولة من التطبيق واختار يوم الفتح."
        : "Nothing is waiting to open.\nWrite a capsule in the app and pick the day it opens.";
    }
    const lines = [l === "ar" ? `كبسولاتك المقفولة (${total}):` : `Your sealed capsules (${total}):`];
    let zoneLabel = "";
    rows.forEach((row, i) => {
      const w = formatWhen(Number(row.delivery_at), now, tz);
      zoneLabel = w.zone;
      const type = TYPE[l][row.type === "voice" ? "voice" : "text"];
      lines.push(l === "ar"
        ? `${i + 1}. ${type} — تفتح ${w.atAr} · ${w.ar}`
        : `${i + 1}. ${type} — opens ${w.atEn} · ${w.en}`);
    });
    if (total > rows.length) {
      lines.push(l === "ar"
        ? `وفيه ${total - rows.length} كمان — افتح التطبيق تشوفهم كلهم.`
        : `${total - rows.length} more — open the app to see them all.`);
    }
    if (zoneLabel) lines.push(l === "ar" ? `التوقيت: ${zoneLabel}` : `Times: ${zoneLabel}`);
    lines.push(l === "ar"
      ? "البوت مش شايف عناوين ولا محتوى: الكبسولات متشفّرة، وتتقرا في التطبيق بس."
      : "The bot has no titles and no contents: capsules are sealed and only the app can open them.");
    return lines.join("\n");
  };
  if (lang === "ar") return build("ar");
  if (lang === "en") return build("en");
  return build("ar") + "\n\n" + build("en");
}

export function helpText(lang) {
  const build = (l) => {
    const lines = COMMANDS.map((c) => `/${c.command} — ${c[l]}`);
    return (l === "ar" ? "أوامر البوت:" : "Bot commands:") + "\n" + lines.join("\n");
  };
  if (lang === "ar") return build("ar");
  if (lang === "en") return build("en");
  return build("ar") + "\n\n" + build("en");
}

// ---- onboarding --------------------------------------------------------

async function sendLanguagePrompt(env, chatId) {
  return sendMessage(
    env, chatId,
    `${say("welcome", null)}\n\n${T.chooseLang.ar}\n${T.chooseLang.en}`,
    LANGUAGE_KEYBOARD,
  );
}

async function askCode(env, chatId, lang) {
  return sendMessage(env, chatId, say("askCode", lang));
}

// The single place a code becomes a link. Returns "linked", "bad" or "other";
// every failure sends its own explanation first.
async function linkWithCodeHash(env, chatId, hash, lang, typedUsername, tgUsername) {
  const row = await env.DB.prepare(
    "SELECT code_hash, user_id, username, expires_at, used_at FROM telegram_link_codes WHERE code_hash = ?"
  ).bind(hash).first();

  if (!row || row.used_at !== null || row.expires_at <= Date.now()) {
    await sendMessage(env, chatId, say("codeExpired", lang));
    return "bad";
  }

  const codeUser = String(row.username || "").toLowerCase();
  if (typedUsername && codeUser && codeUser !== typedUsername) {
    await sendMessage(env, chatId, say("codeOtherAccount", lang, { name: codeUser }));
    return "other";
  }

  const now = Date.now();
  const name = typedUsername || codeUser;
  await env.DB.prepare("DELETE FROM telegram_links WHERE chat_id = ?").bind(String(chatId)).run();
  await env.DB.prepare(
    `INSERT INTO telegram_links (user_id, chat_id, tg_username, linked_at, paused_at, app_username)
     VALUES (?, ?, ?, ?, NULL, ?)
     ON CONFLICT(user_id) DO UPDATE SET chat_id = excluded.chat_id,
                                        tg_username = excluded.tg_username,
                                        linked_at = excluded.linked_at,
                                        paused_at = NULL,
                                        app_username = excluded.app_username`
  ).bind(row.user_id, String(chatId), tgUsername || "", now, name).run();
  await env.DB.prepare("UPDATE telegram_link_codes SET used_at = ? WHERE code_hash = ?").bind(now, row.code_hash).run();
  // A code that came in as a deep link has done its job; nothing is left over.
  await env.DB.prepare(
    "UPDATE telegram_chats SET pending_code_hash = NULL, updated_at = ? WHERE chat_id = ? AND pending_code_hash = ?"
  ).bind(now, String(chatId), hash).run();
  await sendMessage(env, chatId, say("linkedOk", lang, { name: name || "" }));
  return "linked";
}

// Where the chat goes next: username, then code, then done.
async function nextStep(env, chatId, st, tgUsername) {
  if (!st.lang) return sendLanguagePrompt(env, chatId);
  if (st.link) {
    return sendMessage(env, chatId, say("alreadyLinked", st.lang, { name: st.link.app_username || st.username || "" }));
  }
  if (!st.username) return sendMessage(env, chatId, say("askUsername", st.lang));
  if (st.pending) {
    const res = await linkWithCodeHash(env, chatId, st.pending, st.lang, st.username, tgUsername);
    if (res === "linked") return undefined;
    await saveChat(env, chatId, { ...st, pending: null });
    return undefined;
  }
  return askCode(env, chatId, st.lang);
}

async function handleCallback(env, cq) {
  const chatId = cq && cq.message && cq.message.chat && cq.message.chat.id;
  if (chatId === undefined || chatId === null) return;
  const data = typeof cq.data === "string" ? cq.data : "";

  const cap = /^cap:(yes|no)$/.exec(data);
  if (cap) {
    const st = await readState(env, chatId);
    await api(env, "answerCallbackQuery", { callback_query_id: cq.id });
    if (cq.message && cq.message.message_id) {
      await api(env, "editMessageReplyMarkup", {
        chat_id: chatId,
        message_id: cq.message.message_id,
        reply_markup: { inline_keyboard: [] },
      });
    }
    return handleConfirm(env, chatId, cap[1] === "yes", st.lang);
  }

  const m = /^lang:(ar|en)$/.exec(data);

  if (!m) {
    await api(env, "answerCallbackQuery", { callback_query_id: cq.id });
    return;
  }

  const lang = m[1];
  const st = await readState(env, chatId);
  await saveChat(env, chatId, { ...st, lang });
  await api(env, "answerCallbackQuery", {
    callback_query_id: cq.id,
    text: say(lang === "ar" ? "langToastAr" : "langToastEn", lang),
  });
  // The buttons have done their job; leaving them invites a second tap.
  if (cq.message && cq.message.message_id) {
    await api(env, "editMessageReplyMarkup", {
      chat_id: chatId,
      message_id: cq.message.message_id,
      reply_markup: { inline_keyboard: [] },
    });
  }
  await setChatMenu(env, chatId, lang);
  await sendMessage(env, chatId, say("langSet", lang));
  const next = await readState(env, chatId);
  return nextStep(env, chatId, next, cq.from && cq.from.username);
}

async function handleUsernameInput(env, chatId, text, st, from) {
  const name = normalizeUsername(text);
  if (!name) return sendMessage(env, chatId, say("usernameShape", st.lang));

  const check = await usernameExists(env, name);
  if (!check.ok) return sendMessage(env, chatId, say("lookupDown", st.lang));
  if (!check.exists) return sendMessage(env, chatId, say("usernameUnknown", st.lang));

  await saveChat(env, chatId, { ...st, username: name });
  const next = await readState(env, chatId);

  // A code that arrived as a deep link is used now, without asking for another.
  if (next.pending) {
    const res = await linkWithCodeHash(env, chatId, next.pending, next.lang, name, from && from.username);
    if (res === "linked") return undefined;
    await saveChat(env, chatId, { ...next, pending: null });
    return undefined;
  }

  return sendMessage(env, chatId, say("usernameSaved", st.lang, { name }));
}

async function handleCodeInput(env, chatId, text, st, from) {
  const code = normalizeCode(text);
  if (!codeShapeOk(code)) return sendMessage(env, chatId, say("codeShape", st.lang));
  const res = await linkWithCodeHash(env, chatId, await sha256Hex(code), st.lang, st.username, from && from.username);
  if (res === "linked") return undefined;
  return undefined;
}

// ---- parsing ------------------------------------------------------------

const COMMAND_RE = /^\/([a-z]{1,32})(?:@([a-z0-9_]{1,64}))?(?:\s+([\s\S]*))?$/i;

// {name, bot, args} for a message that starts with a command, else null. Only
// the first line is looked at, and only a leading "/" is followed.
export function parseCommand(text) {
  if (typeof text !== "string" || text.charCodeAt(0) !== 47) return null;
  const firstLine = text.split("\n", 1)[0].trim();
  const m = COMMAND_RE.exec(firstLine);
  if (!m) return null;
  return { name: m[1].toLowerCase(), bot: (m[2] || "").toLowerCase(), args: (m[3] || "").trim() };
}

// ---- the commands -------------------------------------------------------

async function handleStart(env, chatId, cmd, message, st) {
  // A t.me deep link arrives as "/start <code>". Keep the hash and finish with
  // it once the language and the username are in, so the link still works.
  const code = normalizeCode(cmd.args);
  let pending = st.pending || null;
  if (code) pending = await sha256Hex(code);
  if (pending !== (st.pending || null)) await saveChat(env, chatId, { ...st, pending });

  const fresh = await readState(env, chatId);
  const tgUsername = message.from && message.from.username;

  if (!fresh.lang) return sendLanguagePrompt(env, chatId);
  if (fresh.link) {
    if (fresh.pending) await saveChat(env, chatId, { ...fresh, pending: null });
    return sendMessage(env, chatId, say("alreadyLinked", fresh.lang, { name: fresh.link.app_username || fresh.username || "" }));
  }
  if (!fresh.username) return sendMessage(env, chatId, say("askUsername", fresh.lang));
  if (fresh.pending) {
    const res = await linkWithCodeHash(env, chatId, fresh.pending, fresh.lang, fresh.username, tgUsername);
    if (res === "linked") return undefined;
    await saveChat(env, chatId, { ...fresh, pending: null });
    return undefined;
  }
  return askCode(env, chatId, fresh.lang);
}

async function handleStatus(env, chatId, st) {
  if (!st.link) return sendMessage(env, chatId, say("notLinked", st.lang));
  const stats = await env.DB.prepare(WAITING).bind(st.link.user_id).first();
  return sendMessage(env, chatId, statusText(st.link, stats, Date.now(), zone(env), st.lang, st.username));
}

async function handleLetters(env, chatId, st) {
  if (!st.link) return sendMessage(env, chatId, say("notLinked", st.lang));
  const stats = await env.DB.prepare(WAITING).bind(st.link.user_id).first();
  const rows = (await env.DB.prepare(OPEN_LETTERS).bind(st.link.user_id, MAX_LETTERS).all()).results || [];
  const total = Number(stats && stats.waiting) || rows.length;
  return sendMessage(env, chatId, lettersText(total, rows, Date.now(), zone(env), st.lang));
}

async function handlePause(env, chatId, st) {
  if (!st.link) return sendMessage(env, chatId, say("notLinked", st.lang));
  if (isPaused(st.link)) return sendMessage(env, chatId, say("alreadyPaused", st.lang));
  await env.DB.prepare("UPDATE telegram_links SET paused_at = ? WHERE chat_id = ?").bind(Date.now(), String(chatId)).run();
  return sendMessage(env, chatId, say("paused", st.lang));
}

async function handleResume(env, chatId, st) {
  if (!st.link) return sendMessage(env, chatId, say("notLinked", st.lang));
  if (!isPaused(st.link)) return sendMessage(env, chatId, say("alreadyOn", st.lang));
  await env.DB.prepare("UPDATE telegram_links SET paused_at = NULL WHERE chat_id = ?").bind(String(chatId)).run();
  return sendMessage(env, chatId, say("resumed", st.lang));
}

async function handleUnlink(env, chatId, st) {
  if (!st.link) return sendMessage(env, chatId, say("notLinked", st.lang));
  await env.DB.prepare("DELETE FROM telegram_links WHERE chat_id = ?").bind(String(chatId)).run();
  return sendMessage(env, chatId, say("unlinked", st.lang));
}

async function handleLanguage(env, chatId) {
  return sendMessage(env, chatId, `${T.chooseLang.ar}\n${T.chooseLang.en}`, LANGUAGE_KEYBOARD);
}

async function handleUsernameCommand(env, chatId, cmd, st, from) {
  const arg = cmd.args.trim();
  if (!arg) {
    if (!st.username) return sendMessage(env, chatId, say("askUsername", st.lang));
    return sendMessage(env, chatId, say("usernameNow", st.lang, { name: st.username }));
  }

  const name = normalizeUsername(arg);
  if (!name) return sendMessage(env, chatId, say("usernameShape", st.lang));
  const check = await usernameExists(env, name);
  if (!check.ok) return sendMessage(env, chatId, say("lookupDown", st.lang));
  if (!check.exists) return sendMessage(env, chatId, say("usernameUnknown", st.lang));

  const linkedAs = st.link ? String(st.link.app_username || "").toLowerCase() : "";
  if (st.link && linkedAs && linkedAs !== name) {
    // The link belongs to the account that owns the code, not to the name. Say
    // so and start the code step again rather than pretend it moved.
    await env.DB.prepare("DELETE FROM telegram_links WHERE chat_id = ?").bind(String(chatId)).run();
    await saveChat(env, chatId, { ...st, username: name });
    return sendMessage(env, chatId, say("usernameChangedUnlinked", st.lang, { name }));
  }

  await saveChat(env, chatId, { ...st, username: name });
  return sendMessage(env, chatId, say("usernameChanged", st.lang, { name }));
}

// ---- the webhook -------------------------------------------------------

async function handleMessage(env, message) {
  const chat = message && message.chat;
  const chatId = chat && chat.id;
  if (chatId === undefined || chatId === null) return;

  // A group chat would put one person's capsules in front of everyone else.
  if (chat.type && chat.type !== "private") {
    await sendMessage(env, chatId, say("privateChat", null));
    return;
  }

  const st = await readState(env, chatId);
  const from = message.from;

  // Anything that is not text cannot be a username or a code; answer with the
  // step the chat is on instead of pretending it was an answer.
  if (typeof message.text !== "string") {
    if (!st.lang) return sendLanguagePrompt(env, chatId);
    if (st.link) {
      // A voice note is a capsule to keep, once intake is switched on.
      if (intakeOn(env) && message.voice) return handleNote(env, chatId, message, st.lang, st.link.user_id);
      return sendMessage(env, chatId, say("hint", st.lang));
    }
    if (!st.username) return sendMessage(env, chatId, say("askUsername", st.lang));
    return askCode(env, chatId, st.lang);
  }

  const cmd = parseCommand(message.text);
  if (!cmd) {
    if (!st.lang) return sendLanguagePrompt(env, chatId);
    if (st.link) {
      if (intakeOn(env)) {
        const draft = await draftFor(env, chatId);
        if (draft && draft.state === "when") {
          return handleWhenAnswer(env, chatId, message.text, st.lang, zone(env), draft);
        }
        if (draft && draft.state === "confirm") {
          return handleConfirm(env, chatId, isYes(message.text), st.lang);
        }
        return handleNote(env, chatId, message, st.lang, st.link.user_id);
      }
      return sendMessage(env, chatId, say("hint", st.lang));
    }
    if (!st.username) return handleUsernameInput(env, chatId, message.text, st, from);
    return handleCodeInput(env, chatId, message.text, st, from);
  }
  // "/status@other_bot" is another bot's command.
  if (cmd.bot && env.TELEGRAM_BOT_USERNAME && cmd.bot !== String(env.TELEGRAM_BOT_USERNAME).toLowerCase()) return undefined;

  switch (cmd.name) {
    case "start": return handleStart(env, chatId, cmd, message, st);
    case "status": return handleStatus(env, chatId, st);
    case "letters": return handleLetters(env, chatId, st);
    case "pause": return handlePause(env, chatId, st);
    case "resume": return handleResume(env, chatId, st);
    case "unlink": return handleUnlink(env, chatId, st);
    case "language": return handleLanguage(env, chatId);
    case "username": return handleUsernameCommand(env, chatId, cmd, st, from);
    case "help": return sendMessage(env, chatId, helpText(st.lang));
    default: return sendMessage(env, chatId, say("hint", st.lang));
  }
}

export async function webhook(request, env) {
  const secret = env.TELEGRAM_WEBHOOK_SECRET;
  const given = request.headers.get("X-Telegram-Bot-Api-Secret-Token") || "";
  if (!secret || !timingSafeEqualStr(given, secret)) return err("unauthorized");

  const parsed = await readJson(request);
  if (parsed.bad || parsed.tooLarge) return json({ ok: true });
  const update = parsed.body;

  // Edits, channel posts and everything else are not ours. They answer 200 with
  // nothing done, which is what stops Telegram retrying.
  if (update && update.callback_query) {
    await handleCallback(env, update.callback_query);
    return json({ ok: true });
  }
  if (update && update.message) await handleMessage(env, update.message);
  return json({ ok: true });
}

// ---- the menu -----------------------------------------------------------

const menuFor = (lang) => COMMANDS.map((c) => ({ command: c.command, description: c[lang] }));

// A chat that has chosen a language gets that language's menu, whatever the
// Telegram app itself is set to.
async function setChatMenu(env, chatId, lang) {
  const id = Number(chatId);
  return api(env, "setMyCommands", {
    commands: menuFor(lang),
    scope: { type: "chat", chat_id: Number.isFinite(id) ? id : String(chatId) },
  });
}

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
    const res = await api(env, "setWebhook", { url, secret_token: secret, allowed_updates: ["message", "callback_query"] });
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
    commands: { default: commandNames(def), en: commandNames(en), ar: commandNames(ar) },
    webhook: hook.ok
      ? {
        url: (hook.result && hook.result.url) || "",
        pendingUpdates: (hook.result && hook.result.pending_update_count) || 0,
        lastError: (hook.result && hook.result.last_error_message) || "",
        allowedUpdates: (hook.result && hook.result.allowed_updates) || [],
      }
      : { error: hook.error },
  });
}

export { sendMessage };
