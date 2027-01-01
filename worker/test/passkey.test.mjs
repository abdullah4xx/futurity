// Checks the WebAuthn crypto the worker relies on: a real P-256 key verifies,
// a tampered signature does not, and ASN.1 DER signatures from a browser are
// converted to the raw r||s form WebCrypto wants.
import test from "node:test";
import assert from "node:assert/strict";
import nodeCrypto from "node:crypto";
import { derToRaw, importKey, verifyParams, b64url, unb64url } from "../src/passkeys.js";

const subtle = globalThis.crypto.subtle;

async function makeKey() {
  const pair = await subtle.generateKey({ name: "ECDSA", namedCurve: "P-256" }, true, ["sign", "verify"]);
  const spki = await subtle.exportKey("spki", pair.publicKey);
  return { pair, spki: b64url(spki) };
}

test("base64url round trips", () => {
  const bytes = globalThis.crypto.getRandomValues(new Uint8Array(48));
  const round = unb64url(b64url(bytes));
  assert.deepEqual(Array.from(round), Array.from(bytes));
  assert.ok(!b64url(bytes).includes("="));
});

test("a signature from the matching key verifies", async () => {
  const { pair, spki } = await makeKey();
  const data = new TextEncoder().encode("authenticatorData || sha256(clientDataJSON)");
  const sig = new Uint8Array(await subtle.sign({ name: "ECDSA", hash: "SHA-256" }, pair.privateKey, data));
  const key = await importKey(spki, -7);
  const ok = await subtle.verify(verifyParams(-7), key, sig, data);
  assert.equal(ok, true);
});

test("a tampered signature fails", async () => {
  const { pair, spki } = await makeKey();
  const data = new TextEncoder().encode("payload");
  const sig = new Uint8Array(await subtle.sign({ name: "ECDSA", hash: "SHA-256" }, pair.privateKey, data));
  sig[10] ^= 0xff;
  const key = await importKey(spki, -7);
  const ok = await subtle.verify(verifyParams(-7), key, sig, data);
  assert.equal(ok, false);
});

test("DER signatures convert to raw r||s and still verify", async () => {
  const { privateKey } = nodeCrypto.generateKeyPairSync("ec", { namedCurve: "prime256v1" });
  const der = nodeCrypto.sign("sha256", Buffer.from("webauthn-payload"), { key: privateKey, dsaEncoding: "der" });
  const raw = derToRaw(new Uint8Array(der));
  assert.equal(raw.length, 64);
  const jwk = privateKey.export({ format: "jwk" });
  const pub = await subtle.importKey("jwk", { kty: "EC", crv: "P-256", x: jwk.x, y: jwk.y }, { name: "ECDSA", namedCurve: "P-256" }, false, ["verify"]);
  const ok = await subtle.verify({ name: "ECDSA", hash: "SHA-256" }, pub, raw, new TextEncoder().encode("webauthn-payload"));
  assert.equal(ok, true);
});

test("raw signatures pass through untouched", async () => {
  const raw = new Uint8Array(64).fill(7);
  assert.deepEqual(Array.from(derToRaw(raw)), Array.from(raw));
});

test("a key from another curve does not import as P-256", async () => {
  const other = await subtle.generateKey({ name: "ECDSA", namedCurve: "P-384" }, true, ["sign", "verify"]);
  const spki = b64url(await subtle.exportKey("spki", other.publicKey));
  await assert.rejects(() => importKey(spki, -7));
});
