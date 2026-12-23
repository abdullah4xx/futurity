// The Telegram bot, offline: the real worker handler, the real SQL, and a fake
// Telegram. The database is node:sqlite over the actual migrations, so a column
// this code needs but a migration does not add fails here, not in production.
//
//   node --test test/telegram.test.mjs

import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync, readdirSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { dirname, join } from "node:path";

import {
  COMMANDS, REMINDER_TEXT, reminderFor, parseCommand, formatWhen, normalizeUsername,
  statusText, lettersText, helpText, registerCommands,
} from "../src/telegram.js";

const HERE = dirname(fileURLToPath(import.meta.url));

let DatabaseSync = null;
try {
  ({ DatabaseSync } = await import("node:sqlite"));
} catch (e) {
  DatabaseSync = null;
}

const skipIfNoSqlite = DatabaseSync ? false : "node:sqlite is not available in this Node build";

// ---- the pieces ---------------------------------------------------------

function migrate() {
  const db = new DatabaseSync(":memory:");
  const dir = join(HERE, "..", "migrations");
  for (const file of readdirSync(dir).filter((f) => f.endsWith(".sql")).sort()) {
    db.exec(readFileSync(join(dir, file), "utf8"));
  }
  return db;
}

function d1(sqlite) {
  const wrap = (sql) => {
    const st = {
      args: [],
      bind(...args) {
        st.args = args;
        return st;
      },
      async first() {
        const row = sqlite.prepare(sql).get(...st.args);
        return row === undefined ? null : { ...row };
      },
      async all() {
        return { results: sqlite.prepare(sql).all(...st.args).map((r) => ({ ...r })) };
      },
      async run() {
        const r = sqlite.prepare(sql).run(...st.args);
        return { meta: { changes: Number(r.changes), last_row_id: Number(r.lastInsertRowid) } };
      },
    };
    return st;
  };
  return { prepare: wrap };
}

const TELEGRAM_TOKEN = "123456:test-token-never-real";
const SERVICE_TOKEN = "service-token-for-tests";

// Every call the worker makes to Telegram, captured. Nothing leaves the box.
const calls = [];
let sentCount = 0;
function stubTelegram() {
  calls.length = 0;
  sentCount = 0;
  const reply = (obj) => ({ ok: true, status: 200, json: async () => obj });
  globalThis.fetch = async (url, init) => {
    const method = String(url).split("/").pop();
    calls.push({ method, body: init && init.body ? JSON.parse(init.body) : null });
    if (method === "getWebhookInfo") {
      return reply({ ok: true, result: { url: "", pending_update_count: 0, allowed_updates: ["message"] } });
    }
    if (method === "getMyCommands") {
      return reply({ ok: true, result: COMMANDS.map((c) => ({ command: c.command, description: c.en })) });
    }
    if (method === "sendMessage") {
      sentCount += 1;
      return reply({ ok: true, result: { message_id: 5000 + sentCount } });
    }
    return reply({ ok: true, result: true });
  };
}

// The public worker's lookup, reached through the service binding.
const identityCalls = [];
function stubIdentity(existing = []) {
  identityCalls.length = 0;
  const names = new Set(existing.map((n) => String(n).toLowerCase()));
  return {
    async fetch(url, init) {
      const body = JSON.parse(init.body || "{}");
      identityCalls.push({ url: String(url), token: init.headers["X-Service-Token"], username: body.username });
      return { status: 200, json: async () => ({ valid: true, exists: names.has(String(body.username)) }) };
    },
  };
}

function newEnv(sqlite, existing = []) {
  return {
    DB: d1(sqlite),
    IDENTITY: stubIdentity(existing),
    TELEGRAM_BOT_TOKEN: TELEGRAM_TOKEN,
    TELEGRAM_WEBHOOK_SECRET: "webhook-secret-for-tests",
    TELEGRAM_BOT_USERNAME: "futur_itybot",
    ADMIN_TOKEN: "admin-token-for-tests",
    SERVICE_TOKEN,
    DISPLAY_TZ: "Africa/Cairo",
  };
}

const sentTexts = () => calls.filter((c) => c.method === "sendMessage").map((c) => c.body.text);
const lastSent = () => sentTexts()[sentTexts().length - 1] || "";
const sentMarkups = () => calls.filter((c) => c.method === "sendMessage").map((c) => c.body.reply_markup);
const callsTo = (method) => calls.filter((c) => c.method === method);

let updateId = 1000;

function post(worker, env, update, { secret = "webhook-secret-for-tests" } = {}) {
  const headers = { "Content-Type": "application/json" };
  if (secret !== null) headers["X-Telegram-Bot-Api-Secret-Token"] = secret;
  return worker.fetch(
    new Request("https://futurity-private.test/telegram/webhook", {
      method: "POST", headers, body: JSON.stringify(update),
    }),
    env,
    { waitUntil() {} },
  );
}

function textMessage(text, chatId, extra = {}) {
  updateId += 1;
  return {
    update_id: updateId,
    message: {
      message_id: updateId,
      date: Math.floor(Date.now() / 1000),
      chat: { id: chatId, type: "private" },
      from: { id: chatId, username: "abdullah_4_s" },
      ...(text === null ? {} : { text }),
      ...extra,
    },
  };
}

function callback(data, chatId, messageId = 1) {
  updateId += 1;
  return {
    update_id: updateId,
    callback_query: {
      id: `cb-${updateId}`,
      from: { id: chatId, username: "abdullah_4_s" },
      message: { message_id: messageId, chat: { id: chatId, type: "private" } },
      data,
    },
  };
}

const CHAT = 900001;
const USER = "u_9f2c1a77b3e04d58";

async function insertCode(sqlite, code, userId, { expiresIn = 10 * 60 * 1000, username = "abdullah" } = {}) {
  const { sha256Hex } = await import("../src/crypto.js");
  sqlite.prepare(
    "INSERT INTO telegram_link_codes (code_hash, user_id, username, created_at, expires_at) VALUES (?, ?, ?, ?, ?)",
  ).run(await sha256Hex(code), userId, username, Date.now(), Date.now() + expiresIn);
}

function insertMessage(sqlite, { id, userId = USER, type = "text", status = "upcoming", deliveryAt, rev = 1 }) {
  sqlite.prepare(
    `INSERT INTO messages (id, user_id, type, status, delivery_at, created_at, updated_at, rev)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
  ).run(id, userId, type, status, deliveryAt, Date.now(), Date.now(), rev);
}

const chatRow = (sqlite, chatId = CHAT) =>
  sqlite.prepare("SELECT * FROM telegram_chats WHERE chat_id = ?").get(String(chatId));
const linkRow = (sqlite, chatId = CHAT) =>
  sqlite.prepare("SELECT * FROM telegram_links WHERE chat_id = ?").get(String(chatId));

// ---- pure parsing and formatting ---------------------------------------

test("a command is recognised, an ordinary message is not", () => {
  assert.deepEqual(parseCommand("/status"), { name: "status", bot: "", args: "" });
  assert.deepEqual(parseCommand("/username abdullah"), { name: "username", bot: "", args: "abdullah" });
  assert.deepEqual(parseCommand("/Status@futur_itybot"), { name: "status", bot: "futur_itybot", args: "" });
  assert.equal(parseCommand("hello there"), null);
  assert.equal(parseCommand(" /status"), null);
  assert.equal(parseCommand(""), null);
  assert.equal(parseCommand(null), null);
});

test("the menu is complete in both languages, with no duplicates", () => {
  const names = COMMANDS.map((c) => c.command);
  assert.deepEqual(names, [
    "start", "status", "letters", "pause", "resume", "username", "language", "help", "unlink",
  ]);
  assert.equal(new Set(names).size, names.length);
  for (const c of COMMANDS) {
    assert.match(c.command, /^[a-z_]{1,32}$/);
    assert.match(c.ar, /[\u0600-\u06FF]/, `${c.command} has real Arabic`);
    assert.ok(c.en.length > 3);
  }
  const help = helpText("ar");
  for (const name of names) assert.ok(help.includes(`/${name}`), `/help mentions /${name}`);
});

test("usernames are normalised the way the app validates them", () => {
  assert.equal(normalizeUsername("  Abdullah "), "abdullah");
  assert.equal(normalizeUsername("@abdullah"), "abdullah");
  assert.equal(normalizeUsername("abd.ullah_4-x"), "abd.ullah_4-x");
  assert.equal(normalizeUsername("ab"), null, "too short");
  assert.equal(normalizeUsername("-abdullah"), null, "must start with a letter or digit");
  assert.equal(normalizeUsername("abdullah mohamed"), null, "no spaces");
  assert.equal(normalizeUsername("admin"), null, "reserved");
  assert.equal(normalizeUsername("عبدالله"), null, "not latin");
  assert.equal(normalizeUsername(undefined), null);
});

test("times read as both a moment and a distance", () => {
  const now = Date.UTC(2026, 11, 23, 11, 0, 0);
  const w = formatWhen(now + 12 * 24 * 3600 * 1000, now, "Africa/Cairo");
  assert.match(w.ar, /بعد 12 يوم/);
  assert.match(w.en, /in 12 days/);
  assert.ok(w.atAr.includes("2027"), w.atAr);
  assert.match(formatWhen(now - 1000, now, "Africa/Cairo").en, /now/);
  assert.ok(formatWhen(now + 1000, now, "Not/AZone").atEn.length > 4);
});

// ---- the webhook --------------------------------------------------------

test("the webhook refuses a missing or wrong secret", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  const none = await post(worker, env, textMessage("/status", CHAT), { secret: null });
  assert.equal(none.status, 401);
  const wrong = await post(worker, env, textMessage("/status", CHAT), { secret: "nope" });
  assert.equal(wrong.status, 401);
  assert.equal(sentTexts().length, 0);
});

test("the first /start asks for a language and offers two buttons", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  const res = await post(worker, env, textMessage("/start", CHAT));
  assert.equal(res.status, 200);
  const text = lastSent();
  assert.match(text, /أهلاً بيك في Futurity/);
  assert.match(text, /Welcome to Futurity/);
  assert.match(text, /اختار اللغة/);
  const markup = sentMarkups().pop();
  assert.deepEqual(markup.inline_keyboard[0].map((b) => b.callback_data), ["lang:ar", "lang:en"]);
  assert.equal(chatRow(sqlite)?.lang ?? null, null, "nothing is stored until the choice is made");
});

test("choosing Arabic stores it, switches the menu and answers in Arabic", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  await post(worker, env, textMessage("/start", CHAT));
  calls.length = 0;
  const res = await post(worker, env, callback("lang:ar", CHAT, 42));
  assert.equal(res.status, 200);

  assert.equal(chatRow(sqlite).lang, "ar");
  const answered = callsTo("answerCallbackQuery");
  assert.equal(answered.length, 1);
  assert.match(answered[0].body.text, /تمام/);
  const edited = callsTo("editMessageReplyMarkup");
  assert.equal(edited.length, 1);
  assert.deepEqual(edited[0].body.reply_markup, { inline_keyboard: [] });

  const menus = callsTo("setMyCommands");
  assert.equal(menus.length, 1, "the chat gets its own menu");
  assert.deepEqual(menus[0].body.scope, { type: "chat", chat_id: CHAT });
  assert.deepEqual(menus[0].body.commands.map((c) => c.command), COMMANDS.map((c) => c.command));
  assert.match(menus[0].body.commands[0].description, /[\u0600-\u06FF]/);

  assert.match(lastSent(), /اكتب اسم المستخدم بتاعك في Futurity/);
  assert.ok(!lastSent().includes("Send me your Futurity username"), "Arabic only after the choice");
});

test("choosing English switches the reply and the menu to English", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  await post(worker, env, textMessage("/start", CHAT));
  calls.length = 0;
  await post(worker, env, callback("lang:en", CHAT));
  assert.equal(chatRow(sqlite).lang, "en");
  assert.match(lastSent(), /Send me your Futurity username/);
  assert.ok(!lastSent().includes("اكتب اسم المستخدم"), "English only");
  assert.match(callsTo("setMyCommands")[0].body.commands[1].description, /^Link state/);
});

test("an unknown button press is acknowledged and changes nothing", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  await post(worker, env, textMessage("/start", CHAT));
  calls.length = 0;
  await post(worker, env, callback("something:else", CHAT));
  assert.equal(callsTo("answerCallbackQuery").length, 1);
  assert.equal(chatRow(sqlite)?.lang ?? null, null);
  assert.equal(sentTexts().length, 0);
});

test("the username step refuses a bad shape, an unknown name, then accepts a real one", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite, ["abdullah"]);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  await post(worker, env, textMessage("/start", CHAT));
  await post(worker, env, callback("lang:ar", CHAT));

  calls.length = 0;
  await post(worker, env, textMessage("ab", CHAT));
  assert.match(lastSent(), /الاسم ده مش صالح/);
  assert.equal(identityCalls.length, 0, "a bad shape never reaches the lookup");

  calls.length = 0;
  await post(worker, env, textMessage("nobody_here", CHAT));
  assert.match(lastSent(), /مفيش حساب في Futurity بالاسم ده/);
  assert.equal(identityCalls.length, 1);
  assert.equal(identityCalls[0].token, SERVICE_TOKEN);
  assert.equal(chatRow(sqlite).app_username, null);

  calls.length = 0;
  await post(worker, env, textMessage("@Abdullah", CHAT));
  assert.equal(chatRow(sqlite).app_username, "abdullah");
  assert.match(lastSent(), /تمام يا abdullah/);
  assert.match(lastSent(), /افتح التطبيق/);

  calls.length = 0;
  await post(worker, env, textMessage("/start", CHAT));
  assert.match(lastSent(), /ابعتلي الكود اللي ظهرلك في التطبيق/, "the next step is the code");
});

test("a wrong code, an expired code and another account's code each get their own answer", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite, ["abdullah"]);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  await post(worker, env, textMessage("/start", CHAT));
  await post(worker, env, callback("lang:ar", CHAT));
  await post(worker, env, textMessage("abdullah", CHAT));

  calls.length = 0;
  await post(worker, env, textMessage("abc", CHAT));
  assert.match(lastSent(), /الكود بيبقى 8 حروف/);

  calls.length = 0;
  await post(worker, env, textMessage("ZZ99ZZ99", CHAT));
  assert.match(lastSent(), /مش صالح أو انتهت صلاحيته/);
  assert.equal(linkRow(sqlite), undefined);

  await insertCode(sqlite, "AB12CD34", "u_1111111111111111", { username: "someone_else" });
  calls.length = 0;
  await post(worker, env, textMessage("AB12CD34", CHAT));
  assert.match(lastSent(), /الكود ده بيخص حساب تاني \(someone_else\)/);
  assert.equal(linkRow(sqlite), undefined, "a code for another account never links");

  await insertCode(sqlite, "CD34EF56", USER, { expiresIn: -1000, username: "abdullah" });
  calls.length = 0;
  await post(worker, env, textMessage("CD34EF56", CHAT));
  assert.match(lastSent(), /مش صالح أو انتهت صلاحيته/);
  assert.equal(linkRow(sqlite), undefined);
});

test("the right code links the chat, in Arabic, and marks the code used", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite, ["abdullah"]);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  await post(worker, env, textMessage("/start", CHAT));
  await post(worker, env, callback("lang:ar", CHAT));
  await post(worker, env, textMessage("abdullah", CHAT));
  await insertCode(sqlite, "AB12CD34", USER, { username: "abdullah" });

  calls.length = 0;
  await post(worker, env, textMessage("ab12cd34", CHAT));
  assert.match(lastSent(), /تم الربط يا abdullah/);

  const link = linkRow(sqlite);
  assert.equal(link.user_id, USER);
  assert.equal(link.app_username, "abdullah");
  assert.equal(link.tg_username, "abdullah_4_s");
  assert.equal(link.paused_at, null);
  const code = sqlite.prepare("SELECT used_at FROM telegram_link_codes WHERE user_id = ?").get(USER);
  assert.ok(code.used_at > 0, "the code is single use");
});

test("a deep link code waits for the onboarding, then links without a second code", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite, ["abdullah"]);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await insertCode(sqlite, "AB12CD34", USER, { username: "abdullah" });

  await post(worker, env, textMessage("/start AB12CD34", CHAT));
  assert.match(lastSent(), /اختار اللغة/);
  assert.ok(chatRow(sqlite).pending_code_hash, "the code is kept, hashed");

  await post(worker, env, callback("lang:ar", CHAT));
  assert.match(lastSent(), /اكتب اسم المستخدم/);

  calls.length = 0;
  await post(worker, env, textMessage("abdullah", CHAT));
  assert.match(lastSent(), /تم الربط يا abdullah/, "the deep link code was used at the end");
  assert.equal(linkRow(sqlite).user_id, USER);
  assert.equal(chatRow(sqlite).pending_code_hash, null, "the pending code is cleared");
});

// ---- a linked chat ------------------------------------------------------

async function onboard(worker, sqlite, env, { lang = "ar", username = "abdullah", code = "AB12CD34" } = {}) {
  await post(worker, env, textMessage("/start", CHAT));
  await post(worker, env, callback(`lang:${lang}`, CHAT));
  await post(worker, env, textMessage(username, CHAT));
  await insertCode(sqlite, code, USER, { username });
  await post(worker, env, textMessage(code, CHAT));
  calls.length = 0;
}

test("after linking, every command answers in the chosen language only", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite, ["abdullah"]);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await onboard(worker, sqlite, env);

  const now = Date.now();
  insertMessage(sqlite, { id: "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W", deliveryAt: now + 5 * 24 * 3600 * 1000 });
  insertMessage(sqlite, { id: "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3X", type: "voice", deliveryAt: now + 40 * 24 * 3600 * 1000 });
  insertMessage(sqlite, { id: "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3Y", status: "delivered", deliveryAt: now - 86400000 });

  const checks = [
    ["/status", /كبسولات مستنية الفتح: 2/, /Capsules waiting/],
    ["/letters", /كبسولاتك المقفولة \(2\)/, /Your sealed capsules/],
    ["/help", /أوامر البوت/, /Bot commands/],
    ["/pause", /التنبيهات متوقفة للشات ده/, /Reminders are off/],
    ["/resume", /التنبيهات رجعت/, /Reminders are back on/],
  ];
  for (const [cmd, arRe, enRe] of checks) {
    calls.length = 0;
    await post(worker, env, textMessage(cmd, CHAT));
    const text = lastSent();
    assert.match(text, arRe, `${cmd} in Arabic`);
    assert.doesNotMatch(text, enRe, `${cmd} carries no English`);
  }

  calls.length = 0;
  await post(worker, env, textMessage("/status", CHAT));
  assert.match(lastSent(), /الحساب: abdullah/);
  assert.match(lastSent(), /@abdullah_4_s/);
  assert.ok(!lastSent().includes("msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W"), "no ids leave the worker");
});

test("the same chat switches to English and back with /language", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite, ["abdullah"]);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await onboard(worker, sqlite, env);

  calls.length = 0;
  await post(worker, env, textMessage("/language", CHAT));
  assert.deepEqual(sentMarkups().pop().inline_keyboard[0].map((b) => b.callback_data), ["lang:ar", "lang:en"]);

  calls.length = 0;
  await post(worker, env, callback("lang:en", CHAT));
  assert.equal(chatRow(sqlite).lang, "en");
  assert.ok(
    sentTexts().some((line) => line.startsWith("Right, I'll use English")),
    `the switch is confirmed: ${JSON.stringify(sentTexts())}`,
  );

  calls.length = 0;
  await post(worker, env, textMessage("/status", CHAT));
  assert.match(lastSent(), /Capsules waiting: 0/);
  assert.ok(!lastSent().includes("كبسولات مستنية"), "English only");
});

test("a linked chat that types something gets the hint, not a code attempt", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite, ["abdullah"]);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await onboard(worker, sqlite, env);

  calls.length = 0;
  const secretText = "my private note that must not be stored";
  await post(worker, env, textMessage(secretText, CHAT));
  const text = lastSent();
  assert.match(text, /مش بستقبل رسايل هنا/);
  assert.ok(!text.includes(secretText), "the body is never echoed");
  assert.ok(!JSON.stringify(calls).includes(secretText), "the body never reaches Telegram again");
  for (const c of COMMANDS.filter((x) => x.command !== "start")) {
    assert.ok(text.includes(`/${c.command}`), `the hint lists /${c.command}`);
  }
});

test("/username shows the saved name and changes it, unlinking when it moves account", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite, ["abdullah", "abdullah2"]);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await onboard(worker, sqlite, env);

  calls.length = 0;
  await post(worker, env, textMessage("/username", CHAT));
  assert.match(lastSent(), /اسم المستخدم المسجل هنا: abdullah/);

  calls.length = 0;
  await post(worker, env, textMessage("/username nobody_here", CHAT));
  assert.match(lastSent(), /مفيش حساب في Futurity بالاسم ده/);
  assert.equal(chatRow(sqlite).app_username, "abdullah", "a rejected name changes nothing");

  calls.length = 0;
  await post(worker, env, textMessage("/username abdullah2", CHAT));
  assert.match(lastSent(), /الربط القديم كان لحساب تاني/);
  assert.equal(chatRow(sqlite).app_username, "abdullah2");
  assert.equal(linkRow(sqlite), undefined, "the old link is gone, a new code is needed");

  calls.length = 0;
  await post(worker, env, textMessage("/username abdullah", CHAT));
  assert.match(lastSent(), /تمام، الاسم بقى abdullah/);
});

test("a photo before the choice asks for the language, and nothing is downloaded", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  const update = textMessage(null, CHAT, { photo: [{ file_id: "AgACAgQAAx", file_unique_id: "u1" }] });
  await post(worker, env, update);
  assert.match(lastSent(), /اختار اللغة/);
  assert.equal(callsTo("getFile").length, 0);
});

test("a group chat is answered and never linked", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite, ["abdullah"]);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await insertCode(sqlite, "AB12CD34", USER, { username: "abdullah" });

  const update = textMessage("/start AB12CD34", -100123456);
  update.message.chat = { id: -100123456, type: "group" };
  await post(worker, env, update);
  assert.match(lastSent(), /محادثة خاصة/);
  assert.equal(linkRow(sqlite, -100123456), undefined);
  assert.equal(chatRow(sqlite, -100123456), undefined);
});

test("/unlink removes the link and keeps the username for the next time", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite, ["abdullah"]);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await onboard(worker, sqlite, env);

  calls.length = 0;
  await post(worker, env, textMessage("/unlink", CHAT));
  assert.match(lastSent(), /تم فصل الشات عن حسابك/);
  assert.equal(linkRow(sqlite), undefined);
  assert.equal(chatRow(sqlite).app_username, "abdullah");

  calls.length = 0;
  await post(worker, env, textMessage("/start", CHAT));
  assert.match(lastSent(), /ابعتلي الكود/, "the username step is not repeated");
});

// ---- the delivery clock ------------------------------------------------

test("the nudge follows the chat's language and respects pause", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite, ["abdullah"]);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  const { deliveryTick } = await import("../src/delivery.js");
  await onboard(worker, sqlite, env, { lang: "en" });

  insertMessage(sqlite, { id: "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W", deliveryAt: Date.now() - 1000 });
  calls.length = 0;
  await deliveryTick(env);
  assert.equal(sentTexts().length, 1);
  assert.equal(lastSent(), REMINDER_TEXT.en, "English chat, English nudge");
  assert.equal(sqlite.prepare("SELECT status FROM messages WHERE id = ?").get("msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W").status, "delivered");

  await post(worker, env, textMessage("/pause", CHAT));
  insertMessage(sqlite, { id: "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3X", deliveryAt: Date.now() - 1000 });
  calls.length = 0;
  await deliveryTick(env);
  assert.equal(sentTexts().length, 0, "a paused chat gets nothing");
  const pending = sqlite.prepare("SELECT sent_at, attempts FROM notifications ORDER BY id DESC LIMIT 1").get();
  assert.equal(pending.sent_at, null);
  assert.equal(pending.attempts, 0);

  await post(worker, env, textMessage("/resume", CHAT));
  calls.length = 0;
  await deliveryTick(env);
  await deliveryTick(env);
  assert.equal(sentTexts().length, 1, "one nudge, not one per tick");
  assert.equal(lastSent(), REMINDER_TEXT.en);
});

test("a chat with no language yet gets the nudge in both languages", async () => {
  if (skipIfNoSqlite) return;
  assert.equal(reminderFor(null), `${REMINDER_TEXT.ar}\n${REMINDER_TEXT.en}`);
  assert.equal(reminderFor("ar"), REMINDER_TEXT.ar);
});

// ---- the menu and the setup endpoint -----------------------------------

test("registerCommands sends the menu in Arabic and English", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();

  const out = await registerCommands(env);
  assert.deepEqual(out, { default: true, en: true, ar: true });
  const menus = callsTo("setMyCommands");
  assert.equal(menus.length, 3);
  const byLang = Object.fromEntries(menus.map((c) => [c.body.language_code || "default", c.body.commands]));
  for (const key of ["default", "ar", "en"]) {
    assert.deepEqual(byLang[key].map((c) => c.command), COMMANDS.map((c) => c.command));
  }
  assert.match(byLang.ar[1].description, /[\u0600-\u06FF]/);
  assert.ok(!JSON.stringify(out).includes(TELEGRAM_TOKEN));
});

test("POST /telegram/setup is admin only and registers the webhook for messages and buttons", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = {
    ...newEnv(sqlite),
    TELEGRAM_WEBHOOK_URL: "https://futurity-private.example.workers.dev/telegram/webhook",
  };
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  const noToken = await worker.fetch(
    new Request("https://futurity-private.test/telegram/setup", { method: "POST", body: "{}" }),
    env, { waitUntil() {} },
  );
  assert.equal(noToken.status, 401);
  assert.equal(callsTo("setMyCommands").length, 0);

  calls.length = 0;
  const res = await worker.fetch(
    new Request("https://futurity-private.test/telegram/setup", {
      method: "POST",
      headers: { "X-Admin-Token": "admin-token-for-tests" },
      body: JSON.stringify({ webhook: true }),
    }),
    env, { waitUntil() {} },
  );
  const body = await res.json();
  assert.equal(res.status, 200);
  assert.equal(body.ok, true);
  const hook = callsTo("setWebhook")[0];
  assert.deepEqual(hook.body.allowed_updates, ["message", "callback_query"]);
  assert.equal(hook.body.secret_token, env.TELEGRAM_WEBHOOK_SECRET);
  assert.ok(!JSON.stringify(body).includes(env.TELEGRAM_WEBHOOK_SECRET));
});

test("GET /telegram/setup reports the menu per language and the webhook state", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  const res = await worker.fetch(
    new Request("https://futurity-private.test/telegram/setup", {
      method: "GET", headers: { "X-Admin-Token": "admin-token-for-tests" },
    }),
    env, { waitUntil() {} },
  );
  const body = await res.json();
  assert.equal(res.status, 200);
  assert.deepEqual(body.commands.ar, COMMANDS.map((c) => c.command));
  assert.deepEqual(body.commands.en, COMMANDS.map((c) => c.command));
  assert.deepEqual(body.webhook.allowedUpdates, ["message"]);
  assert.ok(!JSON.stringify(body).includes(TELEGRAM_TOKEN));
});

// ---- the text builders, without a database -----------------------------

test("statusText says nothing about capsules beyond the count and the next date", () => {
  const now = Date.UTC(2026, 11, 23, 11, 0, 0);
  const link = { user_id: USER, tg_username: "abdullah_4_s", paused_at: null, app_username: "abdullah" };
  const stats = { waiting: 3, next_at: now + 2 * 24 * 3600 * 1000 };

  const ar = statusText(link, stats, now, "Africa/Cairo", "ar");
  assert.match(ar, /الحساب: abdullah/);
  assert.match(ar, /كبسولات مستنية الفتح: 3/);
  assert.ok(!ar.includes("Capsules waiting"), "Arabic only");

  const en = statusText(link, stats, now, "Africa/Cairo", "en");
  assert.match(en, /Capsules waiting: 3/);
  assert.ok(!en.includes("كبسولات"), "English only");

  const both = statusText(link, stats, now, "Africa/Cairo", null);
  assert.match(both, /Capsules waiting: 3/);
  assert.match(both, /كبسولات مستنية الفتح: 3/);
});

test("lettersText stays a list, in one language, with no ids", () => {
  const now = Date.UTC(2026, 11, 23, 11, 0, 0);
  const rows = Array.from({ length: 10 }, (_, i) => ({
    id: `msg_${i}`, type: i % 2 ? "voice" : "text", delivery_at: now + (i + 1) * 86400000,
  }));
  const ar = lettersText(42, rows, now, "Africa/Cairo", "ar");
  assert.match(ar, /كبسولاتك المقفولة \(42\)/);
  assert.match(ar, /وفيه 32 كمان/);
  assert.ok(!ar.includes("msg_"));
  assert.ok(!ar.includes("Your sealed capsules"));

  const en = lettersText(42, rows, now, "Africa/Cairo", "en");
  assert.match(en, /32 more/);
  assert.ok(!en.includes("كبسولاتك"));
});

// ---- capsule intake -----------------------------------------------------

const INTAKE_ENV = (sqlite, existing = ["abdullah"]) => ({ ...newEnv(sqlite, existing), BOT_CAPSULE_INTAKE: "on" });

async function linkedChat(worker, sqlite, env) {
  await onboard(worker, sqlite, env);
}

test("with intake on, a text note asks when it should open and holds only a draft", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = INTAKE_ENV(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await linkedChat(worker, sqlite, env);

  calls.length = 0;
  await post(worker, env, textMessage("رسالة لنفسي بعد سنة", CHAT));
  assert.match(lastSent(), /هحفظ رسالتك كبسولة\. تفتح إمتى؟/);
  const draft = sqlite.prepare("SELECT * FROM telegram_drafts WHERE chat_id = ?").get(String(CHAT));
  assert.equal(draft.kind, "text");
  assert.equal(draft.state, "when");
  assert.equal(draft.body, "رسالة لنفسي بعد سنة");
  assert.ok(draft.source_message_id > 0, "his message id is remembered for deletion");
  assert.ok(draft.prompt_message_id > 0, "the bot's question is remembered too");
  assert.equal(draft.user_id, "u_9f2c1a77b3e04d58", "the draft knows whose capsule it is");
});

test("the date answer is read back, and only a yes saves", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = INTAKE_ENV(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  const { handleConfirm } = await import("../src/intake.js");
  await linkedChat(worker, sqlite, env);

  await post(worker, env, textMessage("ملاحظة", CHAT));
  calls.length = 0;
  await post(worker, env, textMessage("مش فاهم", CHAT));
  assert.match(lastSent(), /مفهمتش التاريخ/);
  assert.equal(sqlite.prepare("SELECT state FROM telegram_drafts WHERE chat_id = ?").get(String(CHAT)).state, "when");

  calls.length = 0;
  await post(worker, env, textMessage("بكرة الساعة 6", CHAT));
  assert.match(lastSent(), /هحفظ رسالتك كبسولة تفتح [\s\S]*تمام؟/);
  assert.deepEqual(sentMarkups().pop().inline_keyboard[0].map((b) => b.callback_data), ["cap:yes", "cap:no"]);
  const draft = sqlite.prepare("SELECT * FROM telegram_drafts WHERE chat_id = ?").get(String(CHAT));
  assert.equal(draft.state, "confirm");
  assert.ok(draft.open_at > Date.now(), "the open time is in the future");

  // No sealing path yet, so the save refuses and nothing is deleted.
  calls.length = 0;
  const saved = await handleConfirm(env, CHAT, true, "ar");
  assert.equal(saved, undefined);
  assert.match(lastSent(), /مش قادر أحفظ الكبسولة دلوقتي/);
  assert.equal(callsTo("deleteMessage").length, 0, "his note is not deleted when nothing was saved");
  assert.equal(sqlite.prepare("SELECT COUNT(*) n FROM telegram_drafts").get().n, 0, "the draft is dropped");
});

test("a cancel removes the bot's own messages and leaves his note", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = INTAKE_ENV(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await linkedChat(worker, sqlite, env);

  await post(worker, env, textMessage("ملاحظة", CHAT));
  await post(worker, env, textMessage("الجمعة الجاية", CHAT));
  const draft = sqlite.prepare("SELECT * FROM telegram_drafts WHERE chat_id = ?").get(String(CHAT));
  calls.length = 0;
  await post(worker, env, callback("cap:no", CHAT));
  assert.match(lastSent(), /مش هحفظها/);
  const deleted = callsTo("deleteMessage").map((c) => c.body.message_id);
  assert.ok(deleted.includes(draft.prompt_message_id), "the question is removed");
  assert.ok(deleted.includes(draft.confirm_message_id), "the read-back is removed");
  assert.ok(!deleted.includes(draft.source_message_id), "his note stays");
  assert.equal(sqlite.prepare("SELECT COUNT(*) n FROM telegram_drafts").get().n, 0);
});

test("a successful save deletes his message and leaves one short confirmation", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = INTAKE_ENV(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  const { handleConfirm } = await import("../src/intake.js");
  await linkedChat(worker, sqlite, env);

  await post(worker, env, textMessage("حاجة مهمة", CHAT));
  await post(worker, env, textMessage("بعد أسبوع", CHAT));
  const draft = sqlite.prepare("SELECT * FROM telegram_drafts WHERE chat_id = ?").get(String(CHAT));

  calls.length = 0;
  const seen = [];
  const saver = async (e, capsule) => { seen.push(capsule); return { ok: true }; };
  await handleConfirm(env, CHAT, true, "ar", saver);

  assert.equal(seen.length, 1);
  assert.equal(seen[0].kind, "text");
  assert.equal(seen[0].text, "حاجة مهمة");
  assert.ok(seen[0].openAt > Date.now());
  const deleted = callsTo("deleteMessage").map((c) => c.body.message_id);
  assert.ok(deleted.includes(draft.source_message_id), "his original is deleted");
  assert.ok(deleted.includes(draft.prompt_message_id));
  assert.ok(deleted.includes(draft.confirm_message_id));
  const texts = sentTexts();
  assert.equal(texts.length, 1, "one message is left behind");
  assert.match(texts[0], /تم ✅ الكبسولة اتحفظت وتفتح/);
});

test("a message Telegram will not delete is reported, not hidden", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = INTAKE_ENV(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  const { handleConfirm } = await import("../src/intake.js");
  await linkedChat(worker, sqlite, env);

  await post(worker, env, textMessage("قديمة", CHAT));
  await post(worker, env, textMessage("بكرة", CHAT));

  // deleteMessage fails the way Telegram fails on an old message.
  const realFetch = globalThis.fetch;
  globalThis.fetch = async (url, init) => {
    if (String(url).endsWith("/deleteMessage")) {
      return { ok: false, status: 400, json: async () => ({ ok: false, description: "Bad Request: message can't be deleted for everyone" }) };
    }
    return realFetch(url, init);
  };
  calls.length = 0;
  await handleConfirm(env, CHAT, true, "ar", async () => ({ ok: true }));
  assert.match(lastSent(), /مقدرتش أمسح رسالتك/);
  globalThis.fetch = realFetch;
});

test("a voice note is held as a voice capsule with the file id, never its bytes", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = INTAKE_ENV(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await linkedChat(worker, sqlite, env);

  const update = textMessage(null, CHAT, {
    voice: { file_id: "AwACAgQAAx0E", file_unique_id: "u1", duration: 7, mime_type: "audio/ogg" },
  });
  calls.length = 0;
  await post(worker, env, update);
  assert.match(lastSent(), /هحفظ تسجيلك كبسولة/);
  const draft = sqlite.prepare("SELECT * FROM telegram_drafts WHERE chat_id = ?").get(String(CHAT));
  assert.equal(draft.kind, "voice");
  assert.equal(draft.file_id, "AwACAgQAAx0E");
  assert.equal(draft.body, null);
  assert.equal(callsTo("getFile").length, 0, "the audio is not downloaded to ask the question");
});

test("with intake off, a note is answered with the hint as before", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite, ["abdullah"]);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await linkedChat(worker, sqlite, env);

  calls.length = 0;
  await post(worker, env, textMessage("ملاحظة", CHAT));
  assert.match(lastSent(), /مش بستقبل رسايل هنا/);
  assert.equal(sqlite.prepare("SELECT COUNT(*) n FROM telegram_drafts").get().n, 0);
});
