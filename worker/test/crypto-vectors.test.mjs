// The worked examples from section 6 of the build spec, reproduced byte for
// byte with node:crypto. A correct client implementation reproduces these too,
// which is how the app's crypto is checked before it touches the backend.
import test from "node:test";
import assert from "node:assert/strict";
import { pbkdf2Sync, hkdfSync, createCipheriv, createDecipheriv } from "node:crypto";

const hexToBuf = (h) => Buffer.from(h, "hex");
const b64 = (buf) => Buffer.from(buf).toString("base64");

const PASSWORD = "correct horse battery staple";
const USERNAME_LOWER = "abdullah";
const KDF_SALT = hexToBuf("9f2c1a77b3e04d58a1b2c3d4e5f60718");
const MEK = hexToBuf("1f0e2d3c4b5a69788796a5b4c3d2e1f00f1e2d3c4b5a69788796a5b4c3d2e1f0");
const WRAP_IV = hexToBuf("a1b2c3d4e5f60718293a4b5c");
const WRAP_AAD = `futureme-key-v1|${USERNAME_LOWER}`;

const MESSAGE_ID = "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W";
const USER_ID = "u_9f2c1a77b3e04d58";

function gcmEncrypt(key, iv, plaintext, aad) {
  const cipher = createCipheriv("aes-256-gcm", key, iv);
  cipher.setAAD(Buffer.from(aad, "utf8"));
  return Buffer.concat([cipher.update(plaintext), cipher.final(), cipher.getAuthTag()]);
}

function gcmDecrypt(key, iv, ciphertext, aad) {
  const tag = ciphertext.subarray(ciphertext.length - 16);
  const body = ciphertext.subarray(0, ciphertext.length - 16);
  const decipher = createDecipheriv("aes-256-gcm", key, iv);
  decipher.setAAD(Buffer.from(aad, "utf8"));
  decipher.setAuthTag(tag);
  return Buffer.concat([decipher.update(body), decipher.final()]);
}

test("6.3 the KEK and the wrapped MEK, PBKDF2 variant", () => {
  const kek = pbkdf2Sync(PASSWORD, KDF_SALT, 600000, 32, "sha256");
  assert.equal(kek.toString("hex"),
    "f3fab83fcc980494c116e79a28b9bd301ab8a2911f00309aa87b0f91fb9b3114");

  const wrapped = gcmEncrypt(kek, WRAP_IV, MEK, WRAP_AAD);
  assert.equal(b64(wrapped),
    "wUIyPsckVWAc4iyuAbvG0hWDu4IqcH4z5i7vMEBssQSnKA2sLUAPi5IOrugRlWHO");
  assert.equal(wrapped.length, 48, "32 bytes of key plus the 16-byte tag");

  // and the other direction: unwrapping returns exactly the MEK
  assert.equal(gcmDecrypt(kek, WRAP_IV, wrapped, WRAP_AAD).toString("hex"), MEK.toString("hex"));
});

test("6.3 the AAD binds the envelope to the username", () => {
  const kek = pbkdf2Sync(PASSWORD, KDF_SALT, 600000, 32, "sha256");
  const wrapped = gcmEncrypt(kek, WRAP_IV, MEK, WRAP_AAD);
  assert.throws(() => gcmDecrypt(kek, WRAP_IV, wrapped, "futureme-key-v1|someone-else"));
});

test("6.4 the per-message key and ciphertext", () => {
  const salt = hexToBuf("00112233445566778899aabbccddeeff");
  const key = Buffer.from(hkdfSync("sha256", MEK, salt, Buffer.from("futureme-msg-v1"), 32));
  assert.equal(key.toString("hex"),
    "f70c48d73e6c4befb1519d6165497e027afd3eefd4a1b9a4646cccb5ba42f0bc");

  const plaintext = Buffer.from(
    "eyJ0aXRsZSI6ICLYsdiz2KfZhNipINmE2YbZgdiz2Yog2KjYudivINiz2YbYqSIsICJib2R5IjogItij2YjZhCDYsdiz2KfZhNipINmB2YogRnV0dXJlTWUuIn0=",
    "base64");
  assert.deepEqual(JSON.parse(plaintext.toString("utf8")), {
    title: "رسالة لنفسي بعد سنة",
    body: "أول رسالة في FutureMe.",
  });

  const aad = `futureme-msg-v1|${MESSAGE_ID}|${USER_ID}`;
  const iv = hexToBuf("0f1e2d3c4b5a69788796a5b4");
  const ciphertext = gcmEncrypt(key, iv, plaintext, aad);
  assert.equal(b64(ciphertext),
    "imv3CHOegmlisP/QJ5Sdk5ZLkSesPwPB+xpPFlSBWkLyaU9NcXKkGheyIr70Ely6jkswVzEoZiXqNJ5ywE12pBYE/QAKLyLp1N7a3WfqNEqdkm1mqZtRiwwGgVEfvV8umqvrdhde1rZI732h");

  const back = gcmDecrypt(key, iv, ciphertext, aad);
  assert.equal(JSON.parse(back.toString("utf8")).title, "رسالة لنفسي بعد سنة");
});

test("6.5 the voice key and the FMV1 header", () => {
  const salt = hexToBuf("ffeeddccbbaa99887766554433221100");
  const key = Buffer.from(hkdfSync("sha256", MEK, salt, Buffer.from("futureme-voice-v1"), 32));
  assert.equal(key.toString("hex"),
    "f6fa77c5b97d5b23b4eacc04a5f0637b69157aff4793adc8422aba37e2c918ec");

  const iv = hexToBuf("112233445566778899aabbcc");
  const header = Buffer.concat([Buffer.from("FMV1", "utf8"), Buffer.from([1, 0, 0, 0]), salt, iv]);
  assert.equal(header.length, 36);
  assert.equal(header.toString("hex"),
    "464d563101000000ffeeddccbbaa99887766554433221100112233445566778899aabbcc");

  // The example's plaintext is not published, so the container is checked by
  // round-tripping: same key, same AAD, ciphertext plus tag.
  const aad = `futureme-voice-v1|${MESSAGE_ID}|${USER_ID}`;
  const ciphertext = gcmEncrypt(key, iv, Buffer.alloc(128), aad);
  assert.equal(ciphertext.length, 144);
  assert.deepEqual(gcmDecrypt(key, iv, ciphertext, aad), Buffer.alloc(128));
  assert.throws(() => gcmDecrypt(key, iv, ciphertext, `futureme-voice-v1|${MESSAGE_ID}|u_0000000000000000`));
});
