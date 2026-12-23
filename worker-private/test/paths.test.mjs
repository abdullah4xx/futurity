// Pure-function tests for the private worker: ids, paths and the message file shape.
import test from "node:test";
import assert from "node:assert/strict";

import {
  validMessageId, validUserId, monthPath, messagePath, voicePath, profilePath, profileFile,
  validateTextFile, canonicalTextFile, canonicalVoiceFile, validateVoiceContainer, aadForText,
} from "../src/ids.js";
import { blobSha } from "../src/github.js";

const ID = "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W";
const USER = "u_9f2c1a77b3e04d58";
// 1766422800000 is 2025-12-22T15:00:00Z. The plan uses that epoch in its
// example while dating itself December 2026; the path is derived from the value,
// so the value wins.
const CREATED = 1766422800000;

const goodFile = () => ({
  v: 1,
  id: ID,
  userId: USER,
  type: "text",
  createdAt: CREATED,
  deliveryAt: 1798000000000,
  enc: {
    alg: "AES-256-GCM",
    salt: "ABEiM0RVZneImaq7zN3u/w==",
    iv: "Dx4tPEtaaXiHlqW0",
    ciphertext: "imv3CHOegmlisP/QJ5Sdk5ZLkSesPwPB+xpPFlSBWkLyaU9NcXKkGheyIr70Ely6jkswVzEoZiXqNJ5ywE12pBYE/QAKLyLp1N7a3WfqNEqdkm1mqZtRiwwGgVEfvV8umqvrdhde1rZI732h",
    aad: aadForText(ID, USER),
  },
  meta: { clientVersion: "1.0.0", sizeBytes: 108 },
});

test("message ids: Crockford base32, 26 characters, no I L O U", () => {
  assert.equal(validMessageId(ID), true);
  assert.equal(validMessageId("msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3I"), false, "I is not allowed");
  assert.equal(validMessageId("msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3O"), false, "O is not allowed");
  assert.equal(validMessageId("msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3U"), false, "U is not allowed");
  assert.equal(validMessageId("msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3"), false, "25 characters");
  assert.equal(validMessageId("MSG_01JQ8Z3K4M5N6P7Q8R9S0T2V3W"), false);
  assert.equal(validMessageId("msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W "), false);
  assert.equal(validMessageId("../../etc/passwd"), false);
  assert.equal(validMessageId(undefined), false);
});

test("user ids: u_ plus 16 lowercase hex", () => {
  assert.equal(validUserId(USER), true);
  assert.equal(validUserId("u_9F2C1A77B3E04D58"), false, "uppercase hex is refused");
  assert.equal(validUserId("u_9f2c1a77b3e04d5"), false, "15 characters");
  assert.equal(validUserId("u_9f2c1a77b3e04d589"), false, "17 characters");
  assert.equal(validUserId("u_9f2c1a77b3e04d5g"), false);
});

test("paths come from the id, the user id and the UTC month", () => {
  assert.equal(monthPath(CREATED), "2025/12");
  assert.equal(monthPath(Date.UTC(2027, 0, 1)), "2027/01");
  assert.equal(monthPath(Date.UTC(2026, 11, 31, 23, 59, 59)), "2026/12");
  assert.equal(messagePath(USER, CREATED, ID), `users/${USER}/messages/2025/12/${ID}.json`);
  assert.equal(voicePath(USER, ID), `users/${USER}/voice/${ID}.enc`);
  assert.equal(profilePath(USER), `users/${USER}/profile.json`);
  assert.deepEqual(JSON.parse(profileFile(USER, "abdullah", CREATED)),
    { v: 1, userId: USER, username: "abdullah", createdAt: CREATED });
});

test("a valid text file passes", () => {
  assert.deepEqual(validateTextFile(goodFile(), { id: ID, userId: USER }), { ok: true });
});

test("a text file is refused for every documented reason", () => {
  const reject = (mutate) => {
    const f = goodFile();
    mutate(f);
    const out = validateTextFile(f, { id: ID, userId: USER });
    assert.equal(out.ok, false, mutate.toString());
    return out;
  };
  reject((f) => { f.id = "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3X"; });
  reject((f) => { f.userId = "u_0000000000000000"; });
  reject((f) => { f.type = "voice"; });
  reject((f) => { delete f.enc; });
  reject((f) => { f.enc.alg = "AES-128-GCM"; });
  reject((f) => { f.enc.salt = "AAAA"; });
  reject((f) => { f.enc.iv = "AAAA"; });
  reject((f) => { f.enc.ciphertext = "AAAA"; });
  reject((f) => { f.enc.aad = "futureme-msg-v1|something-else"; });
  reject((f) => { f.meta = { clientVersion: 12 }; });
  reject((f) => { f.meta = { sizeBytes: 7 }; });

  const tooBig = goodFile();
  tooBig.enc.ciphertext = Buffer.alloc(65537).toString("base64");
  assert.deepEqual(validateTextFile(tooBig, { id: ID, userId: USER }),
    { ok: false, error: "payload_too_large" });
});

test("the canonical file has exactly the documented shape", () => {
  const file = canonicalTextFile(goodFile(), { id: ID, userId: USER, createdAt: CREATED, deliveryAt: 1798000000000 });
  assert.deepEqual(Object.keys(file), ["v", "id", "userId", "type", "createdAt", "deliveryAt", "enc", "meta"]);
  assert.deepEqual(Object.keys(file.enc), ["alg", "salt", "iv", "ciphertext", "aad"]);
  assert.equal(file.enc.aad, `futureme-msg-v1|${ID}|${USER}`);
  const noMeta = canonicalTextFile({ ...goodFile(), meta: undefined }, { id: ID, userId: USER, createdAt: CREATED, deliveryAt: 1 });
  assert.equal("meta" in noMeta, false);
});

test("the voice message file carries no ciphertext", () => {
  const file = canonicalVoiceFile({ id: ID, userId: USER, createdAt: CREATED, deliveryAt: 1798000000000, sizeBytes: 180, durationMs: 42000, clientVersion: "1.0.0" });
  assert.deepEqual(file.voice, { sizeBytes: 180, durationMs: 42000 });
  assert.equal("enc" in file, false);
  assert.deepEqual(Object.keys(file), ["v", "id", "userId", "type", "createdAt", "deliveryAt", "voice", "meta"]);
});

test("the FMV1 container", () => {
  const header = Buffer.concat([Buffer.from("FMV1"), Buffer.from([1, 0, 0, 0]), Buffer.alloc(16, 7), Buffer.alloc(12, 9)]);
  const ok = new Uint8Array(Buffer.concat([header, Buffer.alloc(16, 1)]));
  assert.equal(validateVoiceContainer(ok), true);

  const bad = (mutate) => {
    const buf = Buffer.from(ok);
    mutate(buf);
    assert.equal(validateVoiceContainer(new Uint8Array(buf)), false, mutate.toString());
  };
  bad((b) => { b.write("FMV2", 0, "utf8"); });
  bad((b) => { b[4] = 2; });
  bad((b) => { b[5] = 1; });
  assert.equal(validateVoiceContainer(new Uint8Array(Buffer.concat([header, Buffer.alloc(15, 1)]))), false, "no room for the tag");
  assert.equal(validateVoiceContainer(new Uint8Array(Buffer.alloc(20))), false, "too short to hold a header");
  assert.equal(validateVoiceContainer("FMV1"), false);
});

test("the git blob sha matches git's own rule", async () => {
  // git hash-object: sha1("blob <len>\\0" + content)
  assert.equal(await blobSha(new TextEncoder().encode("hello\n")),
    "ce013625030ba8dba906f756967f9e9ca394464a");
  assert.equal(await blobSha(new TextEncoder().encode("")),
    "e69de29bb2d1d6434b8b29ae775ad8c2e48c5391");
});
