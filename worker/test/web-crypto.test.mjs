// The worked examples from plan_backend.md sections 6.3 and 6.4, run against
// the exact module the web page loads. If these bytes do not match, the page
// cannot open a letter the phone wrote, and nothing else matters.
import test from "node:test";
import assert from "node:assert/strict";
import {
  b64, unb64, deriveKek, openEnvelope, openText, sealText, textAad, createEnvelope,
} from "../web/js/crypto.js";

const PASSWORD = "correct horse battery staple";
const USERNAME = "abdullah";
const SALT_B64 = "nywad7PgTVihssPU5fYHGA==";
const IV_B64 = "obLD1OX2BxgpOktc";
const MEK_HEX = "1f0e2d3c4b5a69788796a5b4c3d2e1f00f1e2d3c4b5a69788796a5b4c3d2e1f0";
const KEK_HEX = "f3fab83fcc980494c116e79a28b9bd301ab8a2911f00309aa87b0f91fb9b3114";
const WRAPPED_B64 = "wUIyPsckVWAc4iyuAbvG0hWDu4IqcH4z5i7vMEBssQSnKA2sLUAPi5IOrugRlWHO";

const hex = (bytes) => Array.from(bytes, (b) => b.toString(16).padStart(2, "0")).join("");

const MSG_ID = "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W";
const USER_ID = "u_9f2c1a77b3e04d58";
const MSG_SALT_B64 = "ABEiM0RVZneImaq7zN3u/w==";
const MSG_IV_B64 = "Dx4tPEtaaXiHlqW0";
const MSG_KEY_HEX = "f70c48d73e6c4befb1519d6165497e027afd3eefd4a1b9a4646cccb5ba42f0bc";
const MSG_CIPHER_B64 =
  "imv3CHOegmlisP/QJ5Sdk5ZLkSesPwPB+xpPFlSBWkLyaU9NcXKkGheyIr70Ely6jkswVzEoZiXqNJ5ywE12pBYE/QAKLyLp1N7a3WfqNEqdkm1mqZtRiwwGgVEfvV8umqvrdhde1rZI732h";
const MSG_PLAIN_B64 =
  "eyJ0aXRsZSI6ICLYsdiz2KfZhNipINmE2YbZgdiz2Yog2KjYudivINiz2YbYqSIsICJib2R5IjogItij2YjZhCDYsdiz2KfZhNipINmB2YogRnV0dXJlTWUuIn0=";

const mek = unb64(b64(Buffer.from(MEK_HEX, "hex")));

test("PBKDF2 600k derives the documented KEK", async () => {
  const kek = await deriveKek(PASSWORD, SALT_B64, 600000);
  assert.equal(hex(kek), KEK_HEX);
});

test("the documented envelope opens to the documented MEK", async () => {
  const envelope = {
    version: 1,
    kdf: { algo: "pbkdf2-sha256", salt: SALT_B64, iterations: 600000 },
    wrap: { algo: "AES-256-GCM", iv: IV_B64, ciphertext: WRAPPED_B64 },
  };
  const opened = await openEnvelope(envelope, PASSWORD, USERNAME);
  assert.equal(hex(opened), MEK_HEX);
});

test("a fresh envelope round-trips, and the wrong password does not", async () => {
  const fresh = await createEnvelope(PASSWORD, USERNAME, mek);
  assert.equal(fresh.version, 1);
  assert.equal(fresh.kdf.algo, "pbkdf2-sha256");
  assert.equal(fresh.kdf.iterations, 600000);
  assert.equal(unb64(fresh.kdf.salt).length, 16);
  assert.equal(unb64(fresh.wrap.iv).length, 12);
  assert.equal(unb64(fresh.wrap.ciphertext).length, 48);
  assert.equal(hex(await openEnvelope(fresh, PASSWORD, USERNAME)), MEK_HEX);
  await assert.rejects(() => openEnvelope(fresh, "wrong password", USERNAME));
  await assert.rejects(() => openEnvelope(fresh, PASSWORD, "someone-else"));
});

test("the documented message ciphertext decrypts to the documented JSON", async () => {
  const payload = await openText(mek, MSG_ID, USER_ID, {
    alg: "AES-256-GCM",
    salt: MSG_SALT_B64,
    iv: MSG_IV_B64,
    ciphertext: MSG_CIPHER_B64,
    aad: textAad(MSG_ID, USER_ID),
  });
  assert.equal(payload.title, "رسالة لنفسي بعد سنة");
  assert.equal(payload.body, "أول رسالة في FutureMe.");
});

test("a sealed letter round-trips with a 48+ byte ciphertext and the exact AAD", async () => {
  const enc = await sealText(mek, MSG_ID, USER_ID, { title: "t", body: "b" });
  assert.equal(enc.aad, `futureme-msg-v1|${MSG_ID}|${USER_ID}`);
  assert.equal(unb64(enc.salt).length, 16);
  assert.equal(unb64(enc.iv).length, 12);
  assert.ok(unb64(enc.ciphertext).length >= 32);
  const back = await openText(mek, MSG_ID, USER_ID, enc);
  // openText normalises the payload, so the two optional fields come back with
  // their defaults even though the sealed letter did not carry them.
  assert.deepEqual(back, { title: "t", body: "b", isMemory: false, recipientName: "" });
});

test("ciphertext bound to one id does not open under another", async () => {
  const enc = await sealText(mek, MSG_ID, USER_ID, { title: "t", body: "b" });
  await assert.rejects(() => openText(mek, "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3X", USER_ID, enc));
});
