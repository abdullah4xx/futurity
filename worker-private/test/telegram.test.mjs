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
  COMMANDS, REMINDER_TEXT, LINKED_TEXT, BAD_CODE_TEXT, LINK_HOW_TEXT, ALREADY_LINKED_TEXT,
  HINT_TEXT, PRIVATE_CHAT_TEXT, NOT_LINKED_TEXT, UNLINKED_TEXT, PAUSED_TEXT, RESUMED_TEXT,
  ALREADY_ON_TEXT, HELP_TEXT, parseCommand, formatWhen, statusText, lettersText, registerCommands,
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

// The slice of the D1 API this worker uses, over node:sqlite.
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

function newEnv(sqlite) {
  return {
    DB: d1(sqlite),
    TELEGRAM_BOT_TOKEN: TELEGRAM_TOKEN,
    TELEGRAM_WEBHOOK_SECRET: "webhook-secret-for-tests",
    TELEGRAM_BOT_USERNAME: "futur_itybot",
    ADMIN_TOKEN: "admin-token-for-tests",
    DISPLAY_TZ: "Africa/Cairo",
  };
}

// Every call the worker makes to Telegram, captured. Nothing leaves the box.
const calls = [];
function stubTelegram() {
  calls.length = 0;
  const reply = (obj) => ({ ok: true, status: 200, json: async () => obj });
  globalThis.fetch = async (url, init) => {
    const method = String(url).split("/").pop();
    calls.push({ method, body: init && init.body ? JSON.parse(init.body) : null });
    if (method === "getWebhookInfo") {
      return reply({ ok: true, result: { url: "", pending_update_count: 0 } });
    }
    if (method === "getMyCommands") {
      return reply({ ok: true, result: COMMANDS.map((c) => ({ command: c.command, description: c.en })) });
    }
    return reply({ ok: true, result: true });
  };
}

const sentTexts = () => calls.filter((c) => c.method === "sendMessage").map((c) => c.body.text);
const lastSent = () => sentTexts()[sentTexts().length - 1] || "";

let updateId = 1000;

function post(worker, env, update, { secret = "webhook-secret-for-tests" } = {}) {
  const headers = { "Content-Type": "application/json" };
  if (secret !== null) headers["X-Telegram-Bot-Api-Secret-Token"] = secret;
  return worker.fetch(
    new Request("https://futurity-private.test/telegram/webhook", {
      method: "POST",
      headers,
      body: JSON.stringify(update),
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

const CHAT = 900001;
const USER = "u_9f2c1a77b3e04d58";

function insertCode(sqlite, code, userId, { expiresIn = 10 * 60 * 1000 } = {}) {
  // The worker stores only the hash; the test writes the same shape.
  return (async () => {
    const { sha256Hex } = await import("../src/crypto.js");
    sqlite.prepare(
      "INSERT INTO telegram_link_codes (code_hash, user_id, created_at, expires_at) VALUES (?, ?, ?, ?)",
    ).run(await sha256Hex(code), userId, Date.now(), Date.now() + expiresIn);
  })();
}

function insertMessage(sqlite, { id, userId = USER, type = "text", status = "upcoming", deliveryAt, rev = 1 }) {
  sqlite.prepare(
    `INSERT INTO messages (id, user_id, type, status, delivery_at, created_at, updated_at, rev)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
  ).run(id, userId, type, status, deliveryAt, Date.now(), Date.now(), rev);
}

// ---- pure parsing and formatting ---------------------------------------

test("a command is recognised, an ordinary message is not", () => {
  assert.deepEqual(parseCommand("/status"), { name: "status", bot: "", args: "" });
  assert.deepEqual(parseCommand("/pause now please"), { name: "pause", bot: "", args: "now please" });
  assert.deepEqual(parseCommand("/Status@futur_itybot"), { name: "status", bot: "futur_itybot", args: "" });
  assert.deepEqual(parseCommand("/start AB12CD34"), { name: "start", bot: "", args: "AB12CD34" });
  assert.equal(parseCommand("hello there"), null);
  assert.equal(parseCommand(" /status"), null, "a leading space is not a command");
  assert.equal(parseCommand(""), null);
  assert.equal(parseCommand(null), null);
});

test("every command in the menu is handled, and the menu has no duplicates", () => {
  const names = COMMANDS.map((c) => c.command);
  assert.deepEqual(names, ["start", "status", "letters", "pause", "resume", "help", "unlink"]);
  assert.equal(new Set(names).size, names.length);
  for (const c of COMMANDS) {
    assert.match(c.command, /^[a-z_]{1,32}$/);
    assert.ok(c.ar.length > 3 && c.en.length > 3);
    assert.ok(c.ar !== c.en, `${c.command} has a real Arabic description`);
  }
  for (const name of names) assert.ok(HELP_TEXT.includes(`/${name}`), `/help mentions /${name}`);
});

test("times read as both a moment and a distance", () => {
  const now = Date.UTC(2026, 11, 23, 11, 0, 0);
  const w = formatWhen(now + 12 * 24 * 3600 * 1000, now, "Africa/Cairo");
  assert.match(w.ar, /بعد 12 يوم/);
  assert.match(w.en, /in 12 days/);
  assert.ok(w.atAr.includes("2027"), w.atAr);
  assert.match(formatWhen(now - 1000, now, "Africa/Cairo").en, /now/);
  // A bad timezone must not throw: it falls back rather than dropping the reply.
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
  assert.equal(sentTexts().length, 0, "nothing is sent for an unauthenticated update");
});

test("an ordinary message is answered, not swallowed, and nothing is stored", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  const secretText = "my secret diary entry, please keep it";
  const res = await post(worker, env, textMessage(secretText, CHAT));
  assert.equal(res.status, 200);
  const text = lastSent();
  assert.equal(text, HINT_TEXT);
  assert.ok(text.includes("مش بستقبل رسايل هنا"));
  assert.ok(text.includes("I don't take messages here"));
  for (const c of COMMANDS) assert.ok(text.includes(`/${c.command}`), `the hint lists /${c.command}`);
  assert.ok(!text.includes(secretText), "the message is not echoed back");
  assert.ok(!JSON.stringify(calls).includes(secretText), "the message never reaches Telegram again");
  const rows = sqlite.prepare("SELECT COUNT(*) AS n FROM telegram_links").get();
  assert.equal(rows.n, 0);
});

test("a photo or voice note with no text gets the same hint, and is never fetched", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  const update = textMessage(null, CHAT, { photo: [{ file_id: "AgACAgQAAx", file_unique_id: "u1" }] });
  const res = await post(worker, env, update);
  assert.equal(res.status, 200);
  assert.equal(lastSent(), HINT_TEXT);
  assert.equal(calls.filter((c) => c.method === "getFile").length, 0, "the file is never downloaded");
});

test("an unknown command gets the same hint as an ordinary message", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  await post(worker, env, textMessage("/whatever", CHAT));
  assert.equal(lastSent(), HINT_TEXT);
});

test("a command addressed to another bot is ignored", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  await post(worker, env, textMessage("/status@some_other_bot", CHAT));
  assert.equal(sentTexts().length, 0);
});

test("in a group chat the bot answers and links nothing", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await insertCode(sqlite, "AB12CD34", USER);

  const update = textMessage("/start AB12CD34", -100123456, {});
  update.message.chat = { id: -100123456, type: "group" };
  await post(worker, env, update);
  assert.equal(lastSent(), PRIVATE_CHAT_TEXT);
  assert.equal(sqlite.prepare("SELECT COUNT(*) AS n FROM telegram_links").get().n, 0);
});

// ---- linking and the commands ------------------------------------------

test("/start links a code once, and says how to link when there is no code", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  await post(worker, env, textMessage("/start", CHAT));
  assert.equal(lastSent(), LINK_HOW_TEXT);

  await insertCode(sqlite, "AB12CD34", USER);
  await post(worker, env, textMessage("/start ab12cd34", CHAT));
  assert.equal(lastSent(), LINKED_TEXT);
  const link = sqlite.prepare("SELECT * FROM telegram_links WHERE chat_id = ?").get(String(CHAT));
  assert.equal(link.user_id, USER);
  assert.equal(link.tg_username, "abdullah_4_s");
  assert.equal(link.paused_at, null);

  // The code is single use.
  await post(worker, env, textMessage("/start AB12CD34", CHAT));
  assert.equal(lastSent(), BAD_CODE_TEXT);

  // /start with no code on a linked chat says so instead of re-explaining.
  await post(worker, env, textMessage("/start", CHAT));
  assert.equal(lastSent(), ALREADY_LINKED_TEXT);
});

test("an expired code is refused", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await insertCode(sqlite, "ZZ99ZZ99", USER, { expiresIn: -1000 });

  await post(worker, env, textMessage("/start ZZ99ZZ99", CHAT));
  assert.equal(lastSent(), BAD_CODE_TEXT);
  assert.equal(sqlite.prepare("SELECT COUNT(*) AS n FROM telegram_links").get().n, 0);
});

test("/status, /letters, /pause, /resume and /unlink need a link first", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  for (const cmd of ["/status", "/letters", "/pause", "/resume", "/unlink"]) {
    calls.length = 0;
    await post(worker, env, textMessage(cmd, CHAT));
    assert.equal(lastSent(), NOT_LINKED_TEXT, `${cmd} on an unlinked chat`);
  }
  calls.length = 0;
  await post(worker, env, textMessage("/help", CHAT));
  assert.equal(lastSent(), HELP_TEXT, "/help works without a link");
});

test("/status counts what is waiting and when the next one opens", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await insertCode(sqlite, "AB12CD34", USER);
  await post(worker, env, textMessage("/start AB12CD34", CHAT));

  const now = Date.now();
  insertMessage(sqlite, { id: "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W", deliveryAt: now + 5 * 24 * 3600 * 1000 });
  insertMessage(sqlite, { id: "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3X", type: "voice", deliveryAt: now + 40 * 24 * 3600 * 1000 });
  insertMessage(sqlite, { id: "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3Y", status: "delivered", deliveryAt: now - 86400000 });

  calls.length = 0;
  await post(worker, env, textMessage("/status", CHAT));
  const text = lastSent();
  assert.match(text, /رسايل مستنية الفتح: 2/);
  assert.match(text, /Letters waiting: 2/);
  assert.match(text, /u_9f2c…4d58/, "the account is shown, masked");
  assert.match(text, /@abdullah_4_s/);
  assert.match(text, /شغالة/, "reminders read as on");
  assert.match(text, /بعد 5 يوم|بعد 5 أيام/, "the next open date is there");
});

test("/letters lists type and open date only, never contents", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await insertCode(sqlite, "AB12CD34", USER);
  await post(worker, env, textMessage("/start AB12CD34", CHAT));

  const now = Date.now();
  insertMessage(sqlite, { id: "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W", deliveryAt: now + 3 * 24 * 3600 * 1000 });
  insertMessage(sqlite, { id: "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3X", type: "voice", deliveryAt: now + 30 * 24 * 3600 * 1000 });

  calls.length = 0;
  await post(worker, env, textMessage("/letters", CHAT));
  const text = lastSent();
  assert.match(text, /رسايلك المقفولة \(2\)/);
  assert.match(text, /رسالة نصية/);
  assert.match(text, /رسالة صوتية/);
  assert.match(text, /Your sealed letters \(2\)/);
  assert.ok(text.includes("مفيش") === false);
  // Nothing but type and date may travel: no ids, no ciphertext, no titles.
  assert.ok(!text.includes("msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W"), "no message id leaves the worker");
  assert.ok(text.length < 1500, "the reply stays a short list");
});

test("/letters on an empty vault says so", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await insertCode(sqlite, "AB12CD34", USER);
  await post(worker, env, textMessage("/start AB12CD34", CHAT));

  calls.length = 0;
  await post(worker, env, textMessage("/letters", CHAT));
  assert.match(lastSent(), /مفيش رسايل مستنية الفتح/);
  assert.match(lastSent(), /Nothing is waiting to open/);
});

test("/pause and /resume flip one chat and are idempotent", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await insertCode(sqlite, "AB12CD34", USER);
  await post(worker, env, textMessage("/start AB12CD34", CHAT));

  await post(worker, env, textMessage("/pause", CHAT));
  assert.equal(lastSent(), PAUSED_TEXT);
  assert.ok(sqlite.prepare("SELECT paused_at FROM telegram_links WHERE chat_id = ?").get(String(CHAT)).paused_at > 0);

  await post(worker, env, textMessage("/pause", CHAT));
  assert.match(lastSent(), /متوقفة أصلاً/);

  calls.length = 0;
  await post(worker, env, textMessage("/status", CHAT));
  assert.match(lastSent(), /التنبيهات: متوقفة/);

  await post(worker, env, textMessage("/resume", CHAT));
  assert.equal(lastSent(), RESUMED_TEXT);
  assert.equal(sqlite.prepare("SELECT paused_at FROM telegram_links WHERE chat_id = ?").get(String(CHAT)).paused_at, null);

  await post(worker, env, textMessage("/resume", CHAT));
  assert.equal(lastSent(), ALREADY_ON_TEXT);
});

test("/unlink disconnects the chat and leaves the code path open", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  await insertCode(sqlite, "AB12CD34", USER);
  await post(worker, env, textMessage("/start AB12CD34", CHAT));

  await post(worker, env, textMessage("/unlink", CHAT));
  assert.equal(lastSent(), UNLINKED_TEXT);
  assert.equal(sqlite.prepare("SELECT COUNT(*) AS n FROM telegram_links").get().n, 0);

  await post(worker, env, textMessage("/unlink", CHAT));
  assert.equal(lastSent(), NOT_LINKED_TEXT);
});

// ---- the delivery clock ------------------------------------------------

test("a paused chat is not nudged, and the nudge is not lost", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");
  const { deliveryTick } = await import("../src/delivery.js");

  await insertCode(sqlite, "AB12CD34", USER);
  await post(worker, env, textMessage("/start AB12CD34", CHAT));

  // Due now: the tick delivers it and queues one nudge.
  insertMessage(sqlite, { id: "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W", deliveryAt: Date.now() - 1000 });
  calls.length = 0;
  await deliveryTick(env);
  assert.equal(sentTexts().length, 1);
  assert.equal(lastSent(), REMINDER_TEXT);
  assert.equal(sqlite.prepare("SELECT status FROM messages WHERE id = ?").get("msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W").status, "delivered");
  assert.ok(sqlite.prepare("SELECT sent_at FROM notifications").get().sent_at > 0);

  // Paused: the letter still opens, but nothing is sent and the row waits.
  await post(worker, env, textMessage("/pause", CHAT));
  insertMessage(sqlite, { id: "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3X", deliveryAt: Date.now() - 1000 });
  calls.length = 0;
  await deliveryTick(env);
  assert.equal(sentTexts().length, 0, "a paused chat gets nothing");
  const pending = sqlite.prepare("SELECT sent_at, attempts FROM notifications ORDER BY id DESC LIMIT 1").get();
  assert.equal(pending.sent_at, null, "the nudge is still owed");
  assert.equal(pending.attempts, 0, "a pause is not a failed attempt");

  // Resume: the owed nudge goes out once, and only once.
  await post(worker, env, textMessage("/resume", CHAT));
  calls.length = 0;
  await deliveryTick(env);
  await deliveryTick(env);
  assert.equal(sentTexts().length, 1, "one nudge, not one per tick");
  assert.equal(lastSent(), REMINDER_TEXT);
});

test("an account with no chat is closed as not_linked instead of retried", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { deliveryTick } = await import("../src/delivery.js");

  insertMessage(sqlite, { id: "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W", deliveryAt: Date.now() - 1000 });
  calls.length = 0;
  await deliveryTick(env);
  assert.equal(sentTexts().length, 0);
  const row = sqlite.prepare("SELECT sent_at, last_error FROM notifications").get();
  assert.ok(row.sent_at > 0);
  assert.equal(row.last_error, "not_linked");
});

// ---- the menu and the setup endpoint -----------------------------------

test("registerCommands sends the menu in Arabic and English", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();

  const out = await registerCommands(env);
  assert.deepEqual(out, { default: true, en: true, ar: true });
  const menus = calls.filter((c) => c.method === "setMyCommands");
  assert.equal(menus.length, 3);
  const byLang = Object.fromEntries(menus.map((c) => [c.body.language_code || "default", c.body.commands]));
  assert.deepEqual(byLang.default.map((c) => c.command), COMMANDS.map((c) => c.command));
  assert.deepEqual(byLang.ar.map((c) => c.command), COMMANDS.map((c) => c.command));
  assert.deepEqual(byLang.en.map((c) => c.command), COMMANDS.map((c) => c.command));
  assert.match(byLang.ar[1].description, /[\u0600-\u06FF]/, "the Arabic menu is Arabic");
  assert.doesNotMatch(byLang.en[1].description, /[\u0600-\u06FF]/);
  assert.ok(!JSON.stringify(out).includes(TELEGRAM_TOKEN), "the token is never in the result");
});

test("POST /telegram/setup is admin only, and refuses a webhook without a URL", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = newEnv(sqlite);
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  const noToken = await worker.fetch(
    new Request("https://futurity-private.test/telegram/setup", { method: "POST", body: "{}" }),
    env, { waitUntil() {} },
  );
  assert.equal(noToken.status, 401);
  assert.equal((await noToken.json()).error, "admin_unauthorized");
  assert.equal(calls.filter((c) => c.method === "setMyCommands").length, 0);

  const wrongToken = await worker.fetch(
    new Request("https://futurity-private.test/telegram/setup", {
      method: "POST", headers: { "X-Admin-Token": "nope" }, body: "{}",
    }),
    env, { waitUntil() {} },
  );
  assert.equal(wrongToken.status, 401);

  calls.length = 0;
  const ok = await worker.fetch(
    new Request("https://futurity-private.test/telegram/setup", {
      method: "POST", headers: { "X-Admin-Token": "admin-token-for-tests" }, body: "{}",
    }),
    env, { waitUntil() {} },
  );
  const body = await ok.json();
  assert.equal(ok.status, 200);
  assert.equal(body.ok, true);
  assert.equal(body.botUsername, "futur_itybot");
  assert.equal(calls.filter((c) => c.method === "setMyCommands").length, 3);
  assert.ok(!JSON.stringify(body).includes(TELEGRAM_TOKEN));

  calls.length = 0;
  const noUrl = await worker.fetch(
    new Request("https://futurity-private.test/telegram/setup", {
      method: "POST", headers: { "X-Admin-Token": "admin-token-for-tests" }, body: JSON.stringify({ webhook: true }),
    }),
    env, { waitUntil() {} },
  );
  assert.equal(noUrl.status, 400);
  assert.equal((await noUrl.json()).error, "webhook_url_missing");
  assert.equal(calls.filter((c) => c.method === "setWebhook").length, 0);
});

test("POST /telegram/setup registers the webhook when the URL is configured", async () => {
  if (skipIfNoSqlite) return;
  const sqlite = migrate();
  const env = { ...newEnv(sqlite), TELEGRAM_WEBHOOK_URL: "https://futurity-private.example.workers.dev/telegram/webhook" };
  stubTelegram();
  const { default: worker } = await import("../src/index.js");

  const res = await worker.fetch(
    new Request("https://futurity-private.test/telegram/setup", {
      method: "POST", headers: { "X-Admin-Token": "admin-token-for-tests" }, body: JSON.stringify({ webhook: true }),
    }),
    env, { waitUntil() {} },
  );
  const body = await res.json();
  assert.equal(body.ok, true);
  assert.deepEqual(body.webhook, { ok: true });
  const hook = calls.find((c) => c.method === "setWebhook");
  assert.ok(hook);
  assert.equal(hook.body.url, env.TELEGRAM_WEBHOOK_URL);
  assert.equal(hook.body.secret_token, env.TELEGRAM_WEBHOOK_SECRET);
  assert.deepEqual(hook.body.allowed_updates, ["message"]);
  assert.ok(!JSON.stringify(body).includes(env.TELEGRAM_WEBHOOK_SECRET), "the secret is not echoed");
});

test("GET /telegram/setup reports the live menu and webhook state", async () => {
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
  assert.equal(body.webhook.url, "");
  assert.ok(!JSON.stringify(body).includes(TELEGRAM_TOKEN));
});

// ---- the text builders, without a database -----------------------------

test("statusText says nothing about letters beyond the count and the next date", () => {
  const now = Date.UTC(2026, 11, 23, 11, 0, 0);
  const text = statusText(
    { user_id: USER, tg_username: "abdullah_4_s", paused_at: null },
    { waiting: 3, next_at: now + 2 * 24 * 3600 * 1000 },
    now, "Africa/Cairo",
  );
  assert.match(text, /رسايل مستنية الفتح: 3/);
  assert.match(text, /Letters waiting: 3/);
  assert.ok(text.includes("u_9f2c…4d58"));
});

test("lettersText stays a list even when there are more letters than fit", () => {
  const now = Date.UTC(2026, 11, 23, 11, 0, 0);
  const rows = Array.from({ length: 10 }, (_, i) => ({
    id: `msg_${i}`, type: i % 2 ? "voice" : "text", delivery_at: now + (i + 1) * 86400000,
  }));
  const text = lettersText(42, rows, now, "Africa/Cairo");
  assert.match(text, /رسايلك المقفولة \(42\)/);
  assert.match(text, /32 more/);
  assert.match(text, /وفيه 32 كمان/);
  assert.ok(!text.includes("msg_"), "no ids");
});
