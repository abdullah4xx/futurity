#!/usr/bin/env node
// The walkthrough from section 11.5, against a running pair of workers.
//
//   PUBLIC_BASE=https://futurity.<sub>.workers.dev \
//   PRIVATE_BASE=https://futurity-private.<sub>.workers.dev \
//   ADMIN_TOKEN=... node test/smoke.mjs
//
// Exits non-zero on the first failure. Steps that need the private content
// repository print SKIP when GITHUB_TOKEN is not configured yet, so the
// identity half can be verified before the owner's repository exists.

import { randomBytes } from "node:crypto";

const PUBLIC_BASE = (process.env.PUBLIC_BASE || "").replace(/\/$/, "");
const PRIVATE_BASE = (process.env.PRIVATE_BASE || "").replace(/\/$/, "");
const ADMIN_TOKEN = process.env.ADMIN_TOKEN || "";
const WAIT_FOR_CRON = process.env.SMOKE_WAIT_DELIVERY !== "0";
const SKIP_PRIVATE = process.env.SMOKE_SKIP_PRIVATE === "1";

if (!PUBLIC_BASE || !ADMIN_TOKEN) {
  console.error("PUBLIC_BASE and ADMIN_TOKEN are required");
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

function skip(label, why) {
  skipped += 1;
  console.log(`  skip ${label} — ${why}`);
}

function newMessageId() {
  const bytes = randomBytes(26);
  return "msg_" + [...bytes].map((b) => CROCKFORD[b % 32]).join("");
}

function textFile(userId, id, deliveryAt, createdAt = Date.now()) {
  const salt = randomBytes(16).toString("base64");
  const iv = randomBytes(12).toString("base64");
  const ciphertext = randomBytes(108).toString("base64");
  return {
    v: 1,
    id,
    userId,
    type: "text",
    createdAt,
    deliveryAt,
    enc: { alg: "AES-256-GCM", salt, iv, ciphertext, aad: `futureme-msg-v1|${id}|${userId}` },
    meta: { clientVersion: "smoke", sizeBytes: 108 },
  };
}

function voiceContainer() {
  const header = Buffer.concat([
    Buffer.from("FMV1", "utf8"),
    Buffer.from([1, 0, 0, 0]),
    randomBytes(16),
    randomBytes(12),
  ]);
  return Buffer.concat([header, randomBytes(160)]);
}

const ENVELOPE = {
  version: 1,
  kdf: { algo: "pbkdf2-sha256", salt: "nywad7PgTVihssPU5fYHGA==", iterations: 600000 },
  wrap: {
    algo: "AES-256-GCM",
    iv: "obLD1OX2BxgpOktc",
    ciphertext: "wUIyPsckVWAc4iyuAbvG0hWDu4IqcH4z5i7vMEBssQSnKA2sLUAPi5IOrugRlWHO",
  },
  createdAt: Date.now(),
};

async function call(base, path, { method = "GET", token, admin, body, headers = {}, raw } = {}) {
  const h = { ...headers };
  if (token) h.Authorization = `Bearer ${token}`;
  if (admin) h["X-Admin-Token"] = ADMIN_TOKEN;
  let payload;
  if (raw !== undefined) {
    payload = raw;
  } else if (body !== undefined) {
    h["Content-Type"] = "application/json";
    payload = JSON.stringify(body);
  }
  const res = await fetch(base + path, { method, headers: h, body: payload });
  const text = await res.text();
  let parsed = null;
  try {
    parsed = text ? JSON.parse(text) : null;
  } catch (e) {
    parsed = null;
  }
  return { status: res.status, body: parsed, headers: res.headers, bytes: Buffer.from(text) };
}

const storageMissing = (res) =>
  res.status === 500 && res.body && res.body.error === "storage_misconfigured";

async function main() {
  console.log(`public  ${PUBLIC_BASE}`);
  console.log(`private ${PRIVATE_BASE || "(none)"}`);

  console.log("\n1. health");
  const health = await call(PUBLIC_BASE, "/health");
  ok(health.status === 200 && health.body.ok === true, "public /health answers ok", `${health.status}`);
  const root = await call(PUBLIC_BASE, "/");
  ok(
    root.status === 200 && root.bytes.toString("utf8").includes("<title>Futurity"),
    "public / serves the vault page",
    `${root.status}`
  );
  const lettersAnon = await call(PUBLIC_BASE, "/letters/sync");
  ok(
    lettersAnon.status === 401 && lettersAnon.body && lettersAnon.body.error === "unauthorized",
    "/letters is forwarded and refuses an anonymous caller",
    `${lettersAnon.status}`
  );
  const config = await call(PUBLIC_BASE, "/config");
  ok(config.status === 200 && typeof config.body.privateBaseUrl === "string", "/config names the private worker");
  if (PRIVATE_BASE) {
    const privateHealth = await call(PRIVATE_BASE, "/health");
    ok(privateHealth.status === 200 && privateHealth.body.ok === true, "private /health answers ok", `${privateHealth.status}`);
  }

  console.log("\n2. invites");
  const noHeader = await call(PUBLIC_BASE, "/admin/invites", { method: "POST", body: {} });
  ok(noHeader.status === 401 && noHeader.body.error === "admin_unauthorized", "an invite without the admin header is 401");
  const inviteA = await call(PUBLIC_BASE, "/admin/invites", { method: "POST", admin: true, body: { note: `smoke ${suffix}` } });
  ok(inviteA.status === 201 && inviteA.body.invites.length === 1, "an invite is created", `${inviteA.status}`);
  const codeA = inviteA.body.invites[0].code;
  ok(/^FM-[0-9A-HJKMNP-TV-Z]{4}-[0-9A-HJKMNP-TV-Z]{4}$/.test(codeA), "the code is printed once in the documented shape");
  const inviteB = await call(PUBLIC_BASE, "/admin/invites", { method: "POST", admin: true, body: { count: 2, expiresInDays: null } });
  ok(inviteB.status === 201 && inviteB.body.invites.length === 2, "two more invites, no expiry");

  console.log("\n3. signup");
  const username = `smoke${suffix}`;
  const password = "correct horse battery staple";
  const badCode = await call(PUBLIC_BASE, "/auth/signup", {
    method: "POST",
    body: { username, password, inviteCode: "FM-AAAA-BBBB" },
  });
  ok(badCode.status === 400 && badCode.body.error === "invalid_invite", "a made-up invite is invalid_invite", `${badCode.status} ${JSON.stringify(badCode.body)}`);
  const signup = await call(PUBLIC_BASE, "/auth/signup", {
    method: "POST",
    body: { username, password, inviteCode: codeA, displayName: "Smoke Test" },
  });
  ok(signup.status === 201, "signup answers 201", `${signup.status} ${JSON.stringify(signup.body)}`);
  ok(/^fm_[A-Za-z0-9_-]{43}$/.test(signup.body.token), "the token is fm_ plus 43 characters");
  ok(signup.body.keys === null, "a fresh account has no envelope");
  ok(signup.body.user.username === username && signup.body.user.displayName === "Smoke Test", "the user comes back");
  const userA = signup.body.user;
  const tokenA = signup.body.token;

  console.log("\n4. a code is single use, a username is taken");
  const reuse = await call(PUBLIC_BASE, "/auth/signup", {
    method: "POST",
    body: { username: `other${suffix}`, password, inviteCode: codeA },
  });
  ok(reuse.status === 400 && reuse.body.error === "invite_exhausted", "the same code again is invite_exhausted", `${reuse.status} ${JSON.stringify(reuse.body)}`);
  const taken = await call(PUBLIC_BASE, "/auth/signup", {
    method: "POST",
    body: { username, password, inviteCode: inviteB.body.invites[0].code },
  });
  ok(taken.status === 409 && taken.body.error === "username_taken", "the same username is username_taken", `${taken.status} ${JSON.stringify(taken.body)}`);

  console.log("\n5. who am I");
  const me = await call(PUBLIC_BASE, "/auth/me", { token: tokenA });
  ok(me.status === 200 && me.body.user.id === userA.id, "the token answers with the same user");
  const anon = await call(PUBLIC_BASE, "/auth/me");
  ok(anon.status === 401 && anon.body.error === "unauthorized", "no token is 401");

  console.log("\n6. the envelope");
  const putKeys = await call(PUBLIC_BASE, "/auth/keys", { method: "PUT", token: tokenA, body: { current: password, keyEnvelope: ENVELOPE } });
  ok(putKeys.status === 200 && putKeys.body.keys.version === 1, "the envelope is stored at version 1", `${putKeys.status} ${JSON.stringify(putKeys.body)}`);
  const meWithKeys = await call(PUBLIC_BASE, "/auth/me", { token: tokenA });
  ok(meWithKeys.body.keys && meWithKeys.body.keys.version === 1, "/auth/me now returns the envelope");

  console.log("\n7. login");
  const login = await call(PUBLIC_BASE, "/auth/login", { method: "POST", body: { username, password, platform: "app" } });
  ok(login.status === 200 && login.body.keys && login.body.keys.version === 1, "login returns a new token and the same envelope");
  ok(login.body.token !== tokenA, "the new token is different");
  const tokenB = login.body.token;
  const wrong = await call(PUBLIC_BASE, "/auth/login", { method: "POST", body: { username, password: "not the password" } });
  ok(wrong.status === 401 && wrong.body.error === "invalid_credentials", "a wrong password is invalid_credentials");

  console.log("\n8. preferences");
  const settings0 = await call(PUBLIC_BASE, "/settings", { token: tokenA });
  ok(settings0.status === 200 && settings0.body.version === 0 && settings0.body.updatedAt === null, "a new account reads version 0");
  const settings1 = await call(PUBLIC_BASE, "/settings", { method: "PUT", token: tokenA, body: { settings: { language: "ar", theme: "black_gold" }, ifVersion: 0 } });
  ok(settings1.status === 200 && settings1.body.version === 1, "a conditional write moves it to 1");
  const settingsConflict = await call(PUBLIC_BASE, "/settings", { method: "PUT", token: tokenA, body: { settings: { language: "en" }, ifVersion: 0 } });
  ok(settingsConflict.status === 409 && settingsConflict.body.error === "settings_conflict", "the same ifVersion again is settings_conflict");

  if (!PRIVATE_BASE || SKIP_PRIVATE) {
    skip("9-18 message, voice, delivery and Telegram steps", "no private base configured");
  } else {
    console.log("\n9-10. a letter");
    const id = newMessageId();
    const deliveryAt = Date.now() + 40 * 24 * 3600 * 1000;
    const file = textFile(userA.id, id, deliveryAt);
    const put = await call(PRIVATE_BASE, `/messages/${id}`, { method: "PUT", token: tokenA, body: file });
    if (storageMissing(put)) {
      skip("9-18 message, voice, delivery and Telegram steps", "the private worker has no GITHUB_TOKEN yet (storage_misconfigured)");
    } else {
      ok(put.status === 201, "the letter is stored", `${put.status} ${JSON.stringify(put.body)}`);
      ok(put.body.repoPath === `users/${userA.id}/messages/${new Date(file.createdAt).toISOString().slice(0, 7).replace("-", "/")}/${id}.json`, "the repo path is derived from the user id and the month", put.body.repoPath);
      const again = await call(PRIVATE_BASE, `/messages/${id}`, { method: "PUT", token: tokenA, body: file });
      ok(again.status === 200 && again.body.rev === put.body.rev, "the same body again is 200 with no change", `rev ${again.body.rev} vs ${put.body.rev}`);

      const read = await call(PRIVATE_BASE, `/messages/${id}`, { token: tokenA });
      ok(read.status === 200, "the letter reads back");
      ok(read.body.text.enc.ciphertext === file.enc.ciphertext, "the ciphertext is byte for byte what was written");

      console.log("\n11. sync");
      const sync = await call(PRIVATE_BASE, "/sync?since=0", { token: tokenA });
      ok(sync.status === 200 && sync.body.messages.some((m) => m.id === id && m.status === "upcoming"), "sync lists the letter as upcoming");

      console.log("\n12. move the time");
      const patch = await call(PRIVATE_BASE, `/messages/${id}`, { method: "PATCH", token: tokenA, body: { deliveryAt: deliveryAt + 86400000 } });
      ok(patch.status === 200 && patch.body.rev === put.body.rev + 1, "the patch bumps rev", `${patch.status} ${JSON.stringify(patch.body)}`);

      console.log("\n14. isolation");
      const signup2 = await call(PUBLIC_BASE, "/auth/signup", {
        method: "POST",
        body: { username: `second${suffix}`, password, inviteCode: inviteB.body.invites[1].code },
      });
      ok(signup2.status === 201, "a second account signs up", `${signup2.status} ${JSON.stringify(signup2.body)}`);
      const tokenC = signup2.body.token;
      const userC = signup2.body.user;
      const peek = await call(PRIVATE_BASE, `/messages/${id}`, { token: tokenC });
      ok(peek.status === 404 && peek.body.error === "message_not_found", "the second account cannot read the first account's letter");
      const overwrite = await call(PRIVATE_BASE, `/messages/${id}`, { method: "PUT", token: tokenC, body: textFile(userC.id, id, deliveryAt) });
      ok(overwrite.status === 404 && overwrite.body.error === "message_not_found", "the second account cannot write to that id");
      const ownSync = await call(PRIVATE_BASE, "/sync?since=0", { token: tokenC });
      ok(ownSync.body.messages.length === 0, "the second account's sync is empty");

      console.log("\n15. a voice note");
      const voiceId = newMessageId();
      const container = voiceContainer();
      const meta = Buffer.from(JSON.stringify({
        v: 1, type: "voice", createdAt: Date.now(), deliveryAt, durationMs: 42000, clientVersion: "smoke",
      })).toString("base64url");
      const voicePut = await call(PRIVATE_BASE, `/messages/${voiceId}/voice`, {
        method: "PUT", token: tokenA, raw: container,
        headers: { "Content-Type": "application/octet-stream", "X-FutureMe-Meta": meta },
      });
      ok(voicePut.status === 201 && voicePut.body.voicePath, "the voice note is stored", `${voicePut.status} ${JSON.stringify(voicePut.body)}`);
      ok(voicePut.body.voiceBytes === container.length, "the size is the encrypted size");
      const voiceGet = await call(PRIVATE_BASE, `/messages/${voiceId}/voice`, { token: tokenA });
      ok(voiceGet.status === 200, "the voice note reads back");
      const voiceBytes = await fetch(`${PRIVATE_BASE}/messages/${voiceId}/voice`, { headers: { Authorization: `Bearer ${tokenA}` } }).then((r) => r.arrayBuffer());
      ok(Buffer.from(voiceBytes).equals(container), "the bytes are byte for byte what was uploaded");

      console.log("\n13. delete");
      const del = await call(PRIVATE_BASE, `/messages/${id}`, { method: "DELETE", token: tokenA });
      ok(del.status === 200 && del.body.status === "deleted", "the letter is deleted", `${del.status} ${JSON.stringify(del.body)}`);
      const delAgain = await call(PRIVATE_BASE, `/messages/${id}`, { method: "DELETE", token: tokenA });
      ok(delAgain.status === 200 && delAgain.body.status === "deleted", "deleting twice is idempotent");
      const afterDelete = await call(PRIVATE_BASE, "/sync?since=0", { token: tokenA });
      ok(afterDelete.body.messages.some((m) => m.id === id && m.deleted === true), "sync shows the tombstone");
      const gone = await call(PRIVATE_BASE, `/messages/${id}`, { token: tokenA });
      ok(gone.status === 404, "the deleted letter cannot be read");

      console.log("\n16. the password change");
      const noEnvelope = await call(PUBLIC_BASE, "/auth/password", { method: "POST", token: tokenA, body: { current: password, new: "a much better password" } });
      ok(noEnvelope.status === 409 && noEnvelope.body.error === "key_envelope_required", "a password change without an envelope is refused", `${noEnvelope.status} ${JSON.stringify(noEnvelope.body)}`);
      const withEnvelope = await call(PUBLIC_BASE, "/auth/password", {
        method: "POST", token: tokenA,
        body: { current: password, new: "a much better password", keyEnvelope: { ...ENVELOPE, createdAt: Date.now() } },
      });
      ok(withEnvelope.status === 200, "with the rewrapped envelope it is accepted", `${withEnvelope.status} ${JSON.stringify(withEnvelope.body)}`);
      const oldSession = await call(PUBLIC_BASE, "/auth/me", { token: tokenB });
      ok(oldSession.status === 401, "the other session is revoked");
      const stillMe = await call(PUBLIC_BASE, "/auth/me", { token: tokenA });
      ok(stillMe.status === 200, "the session that changed the password is still valid");
      ok(stillMe.body.keys.version === 2, "the envelope version moved to 2");
      const relogin = await call(PUBLIC_BASE, "/auth/login", { method: "POST", body: { username, password: "a much better password" } });
      ok(relogin.status === 200 && relogin.body.keys.version === 2, "the new password signs in and returns the new envelope");

      console.log("\n17. telegram");
      const link = await call(PRIVATE_BASE, "/telegram/link", { method: "POST", token: tokenA });
      ok(link.status === 201 && /^[0-9A-HJKMNP-TV-Z]{8}$/.test(link.body.code), "a link code is issued", `${link.status} ${JSON.stringify(link.body)}`);
      ok(link.body.deepLink.includes(link.body.code), "the deep link carries the code");
      const badSecret = await call(PRIVATE_BASE, "/telegram/webhook", { method: "POST", body: { message: { text: "/start x" } }, headers: { "X-Telegram-Bot-Api-Secret-Token": "wrong" } });
      ok(badSecret.status === 401, "a webhook call with the wrong secret is 401", `${badSecret.status}`);
      if (!process.env.TELEGRAM_WEBHOOK_SECRET) {
        skip("the webhook link round trip", "TELEGRAM_WEBHOOK_SECRET is not available to the smoke run");
      } else {
        const chatId = 500000 + (Date.now() % 400000); // Telegram chat ids are integers
        const start = await call(PRIVATE_BASE, "/telegram/webhook", {
          method: "POST",
          headers: { "X-Telegram-Bot-Api-Secret-Token": process.env.TELEGRAM_WEBHOOK_SECRET },
          body: { update_id: 1, message: { message_id: 1, chat: { id: chatId }, from: { username: "smoke" }, text: `/start ${link.body.code}` } },
        });
        ok(start.status === 200, "the webhook accepts /start");
        const linked = await call(PRIVATE_BASE, "/telegram/link", { token: tokenA });
        ok(linked.body.linked === true, "the account is linked");
        const plain = await call(PRIVATE_BASE, "/telegram/webhook", {
          method: "POST",
          headers: { "X-Telegram-Bot-Api-Secret-Token": process.env.TELEGRAM_WEBHOOK_SECRET },
          body: { update_id: 2, message: { message_id: 2, chat: { id: chatId }, text: "a letter typed into the bot" } },
        });
        ok(plain.status === 200 && plain.body.ok === true, "a plain text update answers 200 and is discarded");
        const unlink = await call(PRIVATE_BASE, "/telegram/link", { method: "DELETE", token: tokenA });
        ok(unlink.status === 200, "unlink works");
        const unlinkAgain = await call(PRIVATE_BASE, "/telegram/link", { method: "DELETE", token: tokenA });
        ok(unlinkAgain.status === 409 && unlinkAgain.body.error === "telegram_not_linked", "unlinking twice is telegram_not_linked");
      }

      console.log("\n18. delivery");
      const dueId = newMessageId();
      const dueAt = Date.now() + 70 * 1000;
      const duePut = await call(PRIVATE_BASE, `/messages/${dueId}`, { method: "PUT", token: tokenA, body: textFile(userA.id, dueId, dueAt) });
      ok(duePut.status === 201 && duePut.body.status === "upcoming", "a letter due in 70 seconds is upcoming");
      const cancelId = newMessageId();
      const cancelPut = await call(PRIVATE_BASE, `/messages/${cancelId}`, { method: "PUT", token: tokenA, body: textFile(userA.id, cancelId, dueAt) });
      ok(cancelPut.status === 201, "a second letter is scheduled for the same moment");
      const cancel = await call(PRIVATE_BASE, `/messages/${cancelId}`, { method: "DELETE", token: tokenA });
      ok(cancel.status === 200, "and deleted one second later");
      if (!WAIT_FOR_CRON) {
        skip("the cron tick", "SMOKE_WAIT_DELIVERY=0");
      } else {
        console.log("  waiting 130s for the deployed cron tick (it runs every minute)…");
        await new Promise((r) => setTimeout(r, 130000));
        const after = await call(PRIVATE_BASE, "/sync?since=0", { token: tokenA });
        const due = after.body.messages.find((m) => m.id === dueId);
        const cancelled = after.body.messages.find((m) => m.id === cancelId);
        ok(due && due.status === "delivered", "the due letter was delivered by the tick", JSON.stringify(due));
        ok(cancelled && cancelled.status === "deleted", "the deleted one never became delivered", JSON.stringify(cancelled));
      }
    }
  }

  console.log("\n19. throttling");
  const throttleUser = `throttle${suffix}`;
  await call(PUBLIC_BASE, "/auth/signup", { method: "POST", body: { username: throttleUser, password, inviteCode: inviteB.body.invites[0].code } });
  let ninth = null;
  for (let i = 0; i < 9; i++) {
    ninth = await call(PUBLIC_BASE, "/auth/login", { method: "POST", body: { username: throttleUser, password: "wrong password" } });
  }
  ok(ninth.status === 429 && ninth.body.error === "too_many_attempts", "the ninth wrong login is too_many_attempts", `${ninth.status} ${JSON.stringify(ninth.body)}`);
  ok(Number(ninth.headers.get("retry-after")) > 0, "and it carries Retry-After");

  console.log("\n20. routing");
  const options = await call(PUBLIC_BASE, "/anything", { method: "OPTIONS" });
  ok(options.status === 204, "OPTIONS answers 204");
  ok((options.headers.get("access-control-allow-methods") || "").includes("PATCH"), "the preflight lists the methods");
  const unknown = await call(PUBLIC_BASE, "/nope");
  ok(unknown.status === 404 && unknown.body.error === "not_found", "an unknown path is not_found");
  const wrongMethod = await call(PUBLIC_BASE, "/auth/signup");
  ok(wrongMethod.status === 405 && wrongMethod.body.error === "method_not_allowed", "GET on a POST path is method_not_allowed");

  console.log(`\n${checks} checks passed${skipped ? `, ${skipped} skipped` : ""}`);
}

main().catch((e) => {
  console.error("smoke failed:", e && e.message ? e.message : e);
  process.exit(1);
});
