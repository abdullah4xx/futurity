// Pure-function tests for the public worker: node --test test/
import test from "node:test";
import assert from "node:assert/strict";

import {
  validUsername, reservedUsername, validPassword, validDisplayName, readJson, MAX_BODY,
} from "../src/http.js";
import {
  newToken, TOKEN_RE, newInviteCode, normalizeInvite, inviteShapeOk, codeHint, makePassword,
  checkPassword, timingSafeEqualStr, sha256Hex,
} from "../src/crypto.js";
import { validateEnvelope } from "../src/keys.js";

const ENVELOPE_ARGON = {
  version: 1,
  kdf: { algo: "argon2id", salt: "nywad7PgTVihssPU5fYHGA==", m: 65536, t: 3, p: 1 },
  wrap: { algo: "AES-256-GCM", iv: "obLD1OX2BxgpOktc", ciphertext: "O5kTZLt1OtRsG9y0D2gnbkAcMLgYNJl1aHDqYSFuXJiP5AaqggduHekAd70XXFDu" },
  createdAt: 1766422800000,
};

const ENVELOPE_PBKDF2 = {
  version: 1,
  kdf: { algo: "pbkdf2-sha256", salt: "nywad7PgTVihssPU5fYHGA==", iterations: 600000 },
  wrap: { algo: "AES-256-GCM", iv: "obLD1OX2BxgpOktc", ciphertext: "wUIyPsckVWAc4iyuAbvG0hWDu4IqcH4z5i7vMEBssQSnKA2sLUAPi5IOrugRlWHO" },
};

test("usernames: the documented pattern", () => {
  assert.equal(validUsername("abdullah"), "abdullah");
  assert.equal(validUsername("  Abdullah  "), "abdullah");
  assert.equal(validUsername("a.b_c-d"), "a.b_c-d");
  assert.equal(validUsername("ab"), null, "2 characters is too short");
  assert.equal(validUsername("a".repeat(33)), null, "33 characters is too long");
  assert.equal(validUsername("_abdullah"), null, "must start with a letter or digit");
  assert.equal(validUsername("abd ullah"), null);
  assert.equal(validUsername("abdullah!"), null);
  assert.equal(validUsername(""), null);
  assert.equal(validUsername(42), null);
});

test("usernames: reserved names are refused", () => {
  for (const name of ["admin", "administrator", "root", "system", "futureme", "futurity", "support", "help", "api", "www", "me", "null", "undefined", "test"]) {
    assert.equal(reservedUsername(name), true, name);
  }
  assert.equal(reservedUsername("abdullah"), false);
});

test("passwords: 8 to 128 characters, not the username", () => {
  assert.equal(validPassword("correct horse", "abdullah"), true);
  assert.equal(validPassword("1234567", "abdullah"), false);
  assert.equal(validPassword("12345678", "abdullah"), true);
  assert.equal(validPassword("x".repeat(128), "abdullah"), true);
  assert.equal(validPassword("x".repeat(129), "abdullah"), false);
  assert.equal(validPassword("ABDULLAH", "abdullah"), false);
  assert.equal(validPassword(undefined, "abdullah"), false);
});

test("display names: trimmed, 1 to 64 characters", () => {
  assert.equal(validDisplayName(undefined, "abdullah"), "abdullah");
  assert.equal(validDisplayName("  Abdullah  ", "x"), "Abdullah");
  assert.equal(validDisplayName("", "x"), null);
  assert.equal(validDisplayName("x".repeat(65), "x"), null);
});

test("invite codes: shape, normalization and hint", () => {
  for (let i = 0; i < 200; i++) {
    const code = newInviteCode();
    assert.match(code, /^FM-[0-9A-HJKMNP-TV-Z]{4}-[0-9A-HJKMNP-TV-Z]{4}$/);
    const normalized = normalizeInvite(code);
    assert.equal(normalized.length, 8);
    assert.equal(inviteShapeOk(normalized), true);
    assert.match(codeHint(code), /^FM-[0-9A-HJKMNP-TV-Z]{4}-\*{4}$/);
  }
  assert.equal(normalizeInvite(" fm-7k3q-9wxd "), "7K3Q9WXD");
  assert.equal(inviteShapeOk(normalizeInvite("FM-7K3Q-9WXD")), true);
  assert.equal(inviteShapeOk(normalizeInvite("FM-7K3Q-9WX")), false, "7 characters");
  assert.equal(inviteShapeOk(normalizeInvite("FM-7K3Q-9WXDD")), false, "9 characters");
  assert.equal(inviteShapeOk(normalizeInvite("FM-7K3Q-9WXI")), false, "I is not in the alphabet");
  assert.equal(inviteShapeOk(normalizeInvite("FM-7K3Q-9WXO")), false, "O is not in the alphabet");
});

test("session tokens: fm_ plus 43 base64url characters", () => {
  const seen = new Set();
  for (let i = 0; i < 100; i++) {
    const token = newToken();
    assert.match(token, TOKEN_RE);
    assert.equal(token.length, 46);
    assert.equal(seen.has(token), false);
    seen.add(token);
  }
});

test("constant-time compare still compares", () => {
  assert.equal(timingSafeEqualStr("abc", "abc"), true);
  assert.equal(timingSafeEqualStr("abc", "abd"), false);
  assert.equal(timingSafeEqualStr("abc", "abcd"), false);
  assert.equal(timingSafeEqualStr("", ""), true);
  assert.equal(timingSafeEqualStr(undefined, "abc"), false);
});

test("password hashing: pass_algo round trip, and the row wins over the environment", async () => {
  const made = await makePassword({}, "correct horse battery staple");
  assert.match(made.algo, /^pbkdf2:\d+:0$/);
  assert.equal(made.salt.length, 32);
  assert.equal(made.hash.length, 64);
  const row = { pass_salt: made.salt, pass_hash: made.hash, pass_algo: made.algo };
  assert.equal(await checkPassword({}, "correct horse battery staple", row), true);
  assert.equal(await checkPassword({}, "wrong password", row), false);

  const peppered = await makePassword({ PASS_PEPPER: "pepper-value", PBKDF2_ITER: "200000" }, "another password");
  assert.match(peppered.algo, /^pbkdf2:200000:1$/);
  assert.equal(await checkPassword({ PASS_PEPPER: "pepper-value", PBKDF2_ITER: "200000" }, "another password",
    { pass_salt: peppered.salt, pass_hash: peppered.hash, pass_algo: peppered.algo }), true);
  assert.equal(await checkPassword({}, "correct horse battery staple", row), true,
    "a row written without a pepper still verifies when the environment changes");
  assert.equal(await checkPassword({}, "another password",
    { pass_salt: peppered.salt, pass_hash: peppered.hash, pass_algo: peppered.algo }), false,
    "a peppered row does not verify without the pepper");
  assert.equal(await checkPassword({ PASS_PEPPER: "different" }, "another password",
    { pass_salt: peppered.salt, pass_hash: peppered.hash, pass_algo: peppered.algo }), false);
});

test("sha256 hex is stable", async () => {
  assert.equal(await sha256Hex("abc"),
    "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
});

test("envelope: both documented variants pass", () => {
  assert.equal(validateEnvelope(ENVELOPE_ARGON), true);
  assert.equal(validateEnvelope(ENVELOPE_PBKDF2), true);
});

test("envelope: every bound and every rejection", () => {
  const clone = (e) => JSON.parse(JSON.stringify(e));
  const reject = (mutate) => {
    const e = clone(ENVELOPE_ARGON);
    mutate(e);
    assert.equal(validateEnvelope(e), false, mutate.toString());
  };

  assert.equal(validateEnvelope(null), false);
  assert.equal(validateEnvelope([]), false);
  assert.equal(validateEnvelope("envelope"), false);
  reject((e) => { e.version = 2; });
  reject((e) => { delete e.kdf; });
  reject((e) => { delete e.wrap; });
  reject((e) => { e.kdf.algo = "scrypt"; });
  reject((e) => { e.kdf.salt = "AAAA"; });
  reject((e) => { e.kdf.salt = "A".repeat(48); });
  reject((e) => { e.kdf.m = 1000; });
  reject((e) => { e.kdf.m = 300000; });
  reject((e) => { e.kdf.m = 66000; });
  reject((e) => { e.kdf.t = 0; });
  reject((e) => { e.kdf.t = 11; });
  reject((e) => { e.kdf.p = 0; });
  reject((e) => { e.kdf.p = 5; });
  reject((e) => { e.kdf = { algo: "pbkdf2-sha256", salt: "nywad7PgTVihssPU5fYHGA==", iterations: 99999 }; });
  reject((e) => { e.kdf = { algo: "pbkdf2-sha256", salt: "nywad7PgTVihssPU5fYHGA==", iterations: 2000001 }; });
  reject((e) => { e.wrap.algo = "AES-128-GCM"; });
  reject((e) => { e.wrap.iv = "AAAA"; });
  reject((e) => { e.wrap.ciphertext = "AAAA"; });
  reject((e) => { e.wrap.ciphertext = "A".repeat(88); });
  reject((e) => { e.createdAt = "yesterday"; });
  reject((e) => { e.padding = "x".repeat(4200); });

  const ok = clone(ENVELOPE_ARGON);
  ok.kdf.m = 8192;
  ok.kdf.t = 1;
  ok.kdf.p = 4;
  assert.equal(validateEnvelope(ok), true);
  const okPbkdf2 = clone(ENVELOPE_PBKDF2);
  okPbkdf2.kdf.iterations = 100000;
  assert.equal(validateEnvelope(okPbkdf2), true);
  const okPbkdf2Max = clone(ENVELOPE_PBKDF2);
  okPbkdf2Max.kdf.iterations = 2000000;
  assert.equal(validateEnvelope(okPbkdf2Max), true);
});

test("readJson: limits, missing body, non-object", async () => {
  const req = (body, headers = {}) => new Request("https://example.com/x", { method: "POST", body, headers });
  assert.deepEqual(await readJson(req("")), { body: {} });
  assert.deepEqual(await readJson(req('{"a":1}')), { body: { a: 1 } });
  assert.deepEqual(await readJson(req("not json")), { bad: true });
  assert.deepEqual(await readJson(req("[1,2]")), { bad: true });
  assert.deepEqual(await readJson(req("null")), { bad: true });
  assert.deepEqual(await readJson(req("x".repeat(MAX_BODY + 1))), { tooLarge: true });
  assert.deepEqual(await readJson(req("{}", { "Content-Length": String(MAX_BODY + 1) })), { tooLarge: true });
});
