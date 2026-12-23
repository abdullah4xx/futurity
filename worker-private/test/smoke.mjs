#!/usr/bin/env node
// The private worker end to end, against a running pair of workers.
//
//   PUBLIC_BASE=https://futurity.<sub>.workers.dev \
//   PRIVATE_BASE=https://futurity-private.<sub>.workers.dev \
//   ADMIN_TOKEN=... node test/smoke.mjs
//
// PRIVATE_BASE may point at a local `wrangler dev` instead, as long as its
// IDENTITY binding reaches a public worker. Exits non-zero on the first failure.

import { randomBytes } from "node:crypto";

const PUBLIC_BASE = (process.env.PUBLIC_BASE || "").replace(/\/$/, "");
const PRIVATE_BASE = (process.env.PRIVATE_BASE || "").replace(/\/$/, "");
const ADMIN_TOKEN = process.env.ADMIN_TOKEN || "";

if (!PUBLIC_BASE || !PRIVATE_BASE || !ADMIN_TOKEN) {
  console.error("PUBLIC_BASE, PRIVATE_BASE and ADMIN_TOKEN are required");
  process.exit(2);
}

const CROCKFORD = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
const suffix = Date.now().toString(36).slice(-6);
let checks = 0;
let skipped = 0;

function ok(condition, label, detail = "") {
  checks += 1;
  if (condition) {
    console.log(`  ok   ${label}`);
    return;
  }
  console.error(`  FAIL ${label}${detail ? ` — ${detail}` : ""}`);
  process.exit(1);
}

const skip = (label, why) => {
  skipped += 1;
  console.log(`  skip ${label} — ${why}`);
};

const newMessageId = () => "msg_" + [...randomBytes(26)].map((b) => CROCKFORD[b % 32]).join("");

function textFile(userId, id, deliveryAt) {
  return {
    v: 1,
    id,
    userId,
    type: "text",
    createdAt: Date.now(),
    deliveryAt,
    enc: {
      alg: "AES-256-GCM",
      salt: randomBytes(16).toString("base64"),
      iv: randomBytes(12).toString("base64"),
      ciphertext: randomBytes(96).toString("base64"),
      aad: `futureme-msg-v1|${id}|${userId}`,
    },
    meta: { clientVersion: "smoke", sizeBytes: 96 },
  };
}

async function call(base, path, { method = "GET", token, admin, body, headers = {}, raw } = {}) {
  const h = { ...headers };
  if (token) h.Authorization = `Bearer ${token}`;
  if (admin) h["X-Admin-Token"] = ADMIN_TOKEN;
  let payload;
  if (raw !== undefined) payload = raw;
  else if (body !== undefined) {
    h["Content-Type"] = "application/json";
    payload = JSON.stringify(body);
  }
  const res = await fetch(base + path, { method, headers: h, body: payload });
  const buf = Buffer.from(await res.arrayBuffer());
  let parsed = null;
  try {
    parsed = JSON.parse(buf.toString("utf8"));
  } catch (e) {
    parsed = null;
  }
  return { status: res.status, body: parsed, headers: res.headers, bytes: buf };
}

async function newAccount(label, password) {
  const invite = await call(PUBLIC_BASE, "/admin/invites", { method: "POST", admin: true, body: { note: `private smoke ${label}` } });
  ok(invite.status === 201, `an invite for ${label}`);
  const username = `${label}${suffix}`;
  const signup = await call(PUBLIC_BASE, "/auth/signup", {
    method: "POST",
    body: { username, password, inviteCode: invite.body.invites[0].code },
  });
  ok(signup.status === 201, `${label} signs up`, `${signup.status} ${JSON.stringify(signup.body)}`);
  return { token: signup.body.token, user: signup.body.user, username };
}

async function main() {
  console.log(`public  ${PUBLIC_BASE}`);
  console.log(`private ${PRIVATE_BASE}`);

  const password = "correct horse battery staple";
  const a = await newAccount("pa", password);

  console.log("\n1. the auth guard on every private route");
  const id = newMessageId();
  const guards = [
    ["GET", "/sync"],
    ["GET", "/messages/" + id],
    ["PUT", "/messages/" + id],
    ["PATCH", "/messages/" + id],
    ["DELETE", "/messages/" + id],
    ["GET", "/messages/" + id + "/voice"],
    ["POST", "/telegram/link"],
    ["GET", "/telegram/link"],
    ["DELETE", "/telegram/link"],
  ];
  for (const [method, path] of guards) {
    const res = await call(PRIVATE_BASE, path, { method, body: method === "PUT" ? {} : undefined });
    ok(res.status === 401 && res.body.error === "unauthorized", `${method} ${path} without a token is 401`, `${res.status}`);
  }
  const badToken = await call(PRIVATE_BASE, "/sync", { token: "fm_" + "a".repeat(43) });
  ok(badToken.status === 401, "an unknown token is 401");
  const badId = await call(PRIVATE_BASE, "/messages/not-an-id", { token: a.token });
  ok(badId.status === 400 && badId.body.error === "id_invalid", "a malformed id is id_invalid", `${badId.status} ${JSON.stringify(badId.body)}`);

  console.log("\n2. a text letter");
  const deliveryAt = Date.now() + 30 * 24 * 3600 * 1000;
  const file = textFile(a.user.id, id, deliveryAt);
  const put = await call(PRIVATE_BASE, `/messages/${id}`, { method: "PUT", token: a.token, body: file });
  if (put.status === 500 && put.body && put.body.error === "storage_misconfigured") {
    skip("the storage steps", "GITHUB_TOKEN is not configured on this worker");
    console.log(`\n${checks} checks passed, ${skipped} skipped`);
    return;
  }
  ok(put.status === 201, "the letter is created", `${put.status} ${JSON.stringify(put.body)}`);
  ok(put.body.status === "upcoming" && put.body.rev === 1, "it starts upcoming at rev 1");
  ok(put.body.repoPath.startsWith(`users/${a.user.id}/messages/`), "the repo path is under the account", put.body.repoPath);

  const repeat = await call(PRIVATE_BASE, `/messages/${id}`, { method: "PUT", token: a.token, body: file });
  ok(repeat.status === 200 && repeat.body.rev === 1, "an identical retry changes nothing");

  const read = await call(PRIVATE_BASE, `/messages/${id}`, { token: a.token });
  ok(read.status === 200 && read.body.text.enc.ciphertext === file.enc.ciphertext, "the ciphertext round trips exactly");

  const mismatch = { ...textFile(a.user.id, id, deliveryAt), userId: "u_0000000000000000" };
  const wrongUser = await call(PRIVATE_BASE, `/messages/${id}`, { method: "PUT", token: a.token, body: mismatch });
  ok(wrongUser.status === 400 && wrongUser.body.error === "bad_payload", "a body naming another user is bad_payload", `${wrongUser.status} ${JSON.stringify(wrongUser.body)}`);

  const past = await call(PRIVATE_BASE, `/messages/${newMessageId()}`, {
    method: "PUT", token: a.token, body: textFile(a.user.id, newMessageId(), Date.now() - 3600 * 1000),
  });
  ok(past.status === 400, "a delivery time in the past is refused", `${past.status} ${JSON.stringify(past.body)}`);

  console.log("\n3. sync");
  const sync = await call(PRIVATE_BASE, "/sync?since=0", { token: a.token });
  ok(sync.status === 200 && sync.body.messages.some((m) => m.id === id), "sync lists it");
  const later = await call(PRIVATE_BASE, `/sync?since=${sync.body.nextSince}`, { token: a.token });
  ok(later.status === 200 && later.body.messages.length === 0, "nothing new after nextSince");

  console.log("\n4. move the time");
  const patch = await call(PRIVATE_BASE, `/messages/${id}`, { method: "PATCH", token: a.token, body: { deliveryAt: deliveryAt + 1000 } });
  ok(patch.status === 200 && patch.body.rev === 2 && patch.body.deliveryAt === deliveryAt + 1000, "the time moves and rev increments", JSON.stringify(patch.body));

  console.log("\n5. a voice note");
  const voiceId = newMessageId();
  const container = Buffer.concat([
    Buffer.from("FMV1"), Buffer.from([1, 0, 0, 0]), randomBytes(16), randomBytes(12), randomBytes(200),
  ]);
  const meta = Buffer.from(JSON.stringify({
    v: 1, type: "voice", createdAt: Date.now(), deliveryAt, durationMs: 42000, clientVersion: "smoke",
  })).toString("base64url");
  const voicePut = await call(PRIVATE_BASE, `/messages/${voiceId}/voice`, {
    method: "PUT", token: a.token, raw: container,
    headers: { "Content-Type": "application/octet-stream", "X-FutureMe-Meta": meta },
  });
  ok(voicePut.status === 201 && voicePut.body.type === "voice", "the voice note is created", `${voicePut.status} ${JSON.stringify(voicePut.body)}`);
  const voiceGet = await call(PRIVATE_BASE, `/messages/${voiceId}/voice`, { token: a.token });
  ok(voiceGet.status === 200 && voiceGet.bytes.equals(container), "the encrypted bytes round trip exactly");
  ok(voiceGet.headers.get("etag") !== null, "the ETag carries the blob sha");
  const brokenVoice = Buffer.concat([Buffer.from("FMV1"), Buffer.from([2, 0, 0, 0]), randomBytes(28), randomBytes(40)]);
  const badVoice = await call(PRIVATE_BASE, `/messages/${newMessageId()}/voice`, {
    method: "PUT", token: a.token, raw: brokenVoice,
    headers: { "Content-Type": "application/octet-stream", "X-FutureMe-Meta": meta },
  });
  ok(badVoice.status === 400 && badVoice.body.error === "bad_payload", "a container with the wrong version is bad_payload", `${badVoice.status}`);

  console.log("\n6. isolation");
  const b = await newAccount("pb", password);
  const peek = await call(PRIVATE_BASE, `/messages/${id}`, { token: b.token });
  ok(peek.status === 404 && peek.body.error === "message_not_found", "another account cannot read it");
  const steal = await call(PRIVATE_BASE, `/messages/${id}`, { method: "PUT", token: b.token, body: textFile(b.user.id, id, deliveryAt) });
  ok(steal.status === 404, "another account cannot overwrite it");
  const bSync = await call(PRIVATE_BASE, "/sync?since=0", { token: b.token });
  ok(bSync.body.messages.length === 0, "the other account's sync is empty");

  console.log("\n7. delete");
  const del = await call(PRIVATE_BASE, `/messages/${id}`, { method: "DELETE", token: a.token });
  ok(del.status === 200 && del.body.status === "deleted", "the letter is deleted");
  const afterDel = await call(PRIVATE_BASE, "/sync?since=0", { token: a.token });
  ok(afterDel.body.messages.find((m) => m.id === id).deleted === true, "the tombstone is in sync");
  const gone = await call(PRIVATE_BASE, `/messages/${id}`, { token: a.token });
  ok(gone.status === 404, "it cannot be read after the delete");
  const delVoice = await call(PRIVATE_BASE, `/messages/${voiceId}`, { method: "DELETE", token: a.token });
  ok(delVoice.status === 200, "the voice note is deleted");

  console.log("\n8. telegram");
  const link = await call(PRIVATE_BASE, "/telegram/link", { method: "POST", token: a.token });
  ok(link.status === 201 && link.body.code.length === 8, "a link code is issued");
  const secret = process.env.TELEGRAM_WEBHOOK_SECRET;
  if (!secret) {
    skip("the webhook round trip", "TELEGRAM_WEBHOOK_SECRET is not available to this run");
  } else {
    const chat = 900000 + (Date.now() % 90000);
    const wrong = await call(PRIVATE_BASE, "/telegram/webhook", {
      method: "POST", body: { message: { chat: { id: chat }, text: `/start ${link.body.code}` } },
      headers: { "X-Telegram-Bot-Api-Secret-Token": "nope" },
    });
    ok(wrong.status === 401, "a wrong webhook secret is 401");
    const right = await call(PRIVATE_BASE, "/telegram/webhook", {
      method: "POST", body: { update_id: 11, message: { message_id: 11, chat: { id: chat }, from: { username: "smoke" }, text: `/start ${link.body.code}` } },
      headers: { "X-Telegram-Bot-Api-Secret-Token": secret },
    });
    ok(right.status === 200, "the right secret is accepted");
    const linked = await call(PRIVATE_BASE, "/telegram/link", { token: a.token });
    ok(linked.body.linked === true, "the chat is linked");
    ok(linked.body.remindersPaused === false, "reminders start on for a fresh link");

    // A message that is not a command is answered with the hint and nothing
    // else: no content is stored, and the update still answers 200.
    const plain = await call(PRIVATE_BASE, "/telegram/webhook", {
      method: "POST", body: { update_id: 12, message: { message_id: 12, chat: { id: chat }, text: "content that must be discarded" } },
      headers: { "X-Telegram-Bot-Api-Secret-Token": secret },
    });
    ok(plain.status === 200, "an ordinary message answers 200");

    const commands = ["/status", "/letters", "/pause", "/resume", "/help", "/nonsense"];
    for (let i = 0; i < commands.length; i++) {
      const res = await call(PRIVATE_BASE, "/telegram/webhook", {
        method: "POST",
        body: { update_id: 20 + i, message: { message_id: 20 + i, chat: { id: chat }, from: { username: "smoke" }, text: commands[i] } },
        headers: { "X-Telegram-Bot-Api-Secret-Token": secret },
      });
      ok(res.status === 200, `${commands[i]} answers 200`);
    }

    const paused = await call(PRIVATE_BASE, "/telegram/link", { token: a.token });
    ok(paused.body.remindersPaused === false, "resume is the state after the /pause, /resume pair");
    await call(PRIVATE_BASE, "/telegram/webhook", {
      method: "POST", body: { update_id: 40, message: { message_id: 40, chat: { id: chat }, text: "/pause" } },
      headers: { "X-Telegram-Bot-Api-Secret-Token": secret },
    });
    const afterPause = await call(PRIVATE_BASE, "/telegram/link", { token: a.token });
    ok(afterPause.body.remindersPaused === true, "/pause shows on GET /telegram/link");
    await call(PRIVATE_BASE, "/telegram/webhook", {
      method: "POST", body: { update_id: 41, message: { message_id: 41, chat: { id: chat }, text: "/resume" } },
      headers: { "X-Telegram-Bot-Api-Secret-Token": secret },
    });
    const afterResume = await call(PRIVATE_BASE, "/telegram/link", { token: a.token });
    ok(afterResume.body.remindersPaused === false, "/resume clears it");

    const setup = await call(PRIVATE_BASE, "/telegram/setup", { method: "POST", admin: true, body: {} });
    if (setup.status === 503 && setup.body && setup.body.error === "bot_token_missing") {
      skip("the command menu", "TELEGRAM_BOT_TOKEN is not configured on this worker");
    } else {
      ok(setup.status === 200 && setup.body.ok === true, "the command menu is registered", `${setup.status} ${JSON.stringify(setup.body)}`);
      const state = await call(PRIVATE_BASE, "/telegram/setup", { admin: true });
      const names = (state.body.commands && state.body.commands.default) || [];
      for (const cmd of ["start", "status", "letters", "pause", "resume", "help", "unlink"]) {
        ok(names.includes(cmd), `the menu lists /${cmd}`, JSON.stringify(names));
      }
      const arNames = (state.body.commands && state.body.commands.ar) || [];
      ok(arNames.length === names.length, "the Arabic menu carries the same commands", JSON.stringify(arNames));
    }
    const unlink = await call(PRIVATE_BASE, "/telegram/link", { method: "DELETE", token: a.token });
    ok(unlink.status === 200, "unlink works");
    const again = await call(PRIVATE_BASE, "/telegram/link", { method: "DELETE", token: a.token });
    ok(again.status === 409 && again.body.error === "telegram_not_linked", "a second unlink is telegram_not_linked");
  }

  console.log(`\n${checks} checks passed${skipped ? `, ${skipped} skipped` : ""}`);
}

main().catch((e) => {
  console.error("smoke failed:", e && e.message ? e.message : e);
  process.exit(1);
});
