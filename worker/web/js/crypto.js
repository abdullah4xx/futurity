// Futurity web crypto. Exactly the shapes in plan_backend.md section 6.
// Runs in the browser and in Node 18+ (both expose globalThis.crypto.subtle).

const encoder = new TextEncoder();
const decoder = new TextDecoder();

export const PBKDF2_ITERATIONS = 600000;
export const KEY_AAD_PREFIX = "futureme-key-v1";
export const MSG_INFO = "futureme-msg-v1";
export const VOICE_INFO = "futureme-voice-v1";
const VOICE_HEADER = new Uint8Array([70, 77, 86, 49, 1, 0, 0, 0]);

export function b64(bytes) {
  const view = bytes instanceof Uint8Array ? bytes : new Uint8Array(bytes);
  let binary = "";
  const chunk = 0x8000;
  for (let i = 0; i < view.length; i += chunk) {
    binary += String.fromCharCode.apply(null, view.subarray(i, i + chunk));
  }
  return btoa(binary);
}

export function unb64(value) {
  const binary = atob(String(value || ""));
  const out = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i += 1) out[i] = binary.charCodeAt(i);
  return out;
}

export function randomBytes(length) {
  return crypto.getRandomValues(new Uint8Array(length));
}

const aesKey = (raw) => crypto.subtle.importKey("raw", raw, "AES-GCM", false, ["encrypt", "decrypt"]);

export async function deriveKek(password, salt, iterations) {
  const material = await crypto.subtle.importKey("raw", encoder.encode(password), "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits(
    { name: "PBKDF2", salt: salt instanceof Uint8Array ? salt : unb64(salt), iterations, hash: "SHA-256" },
    material,
    256
  );
  return new Uint8Array(bits);
}

// The MEK is the only key that opens a person's letters, so it is generated
// once, wrapped under the password, and never written anywhere else.
export function newMek() {
  return randomBytes(32);
}

export async function createEnvelope(password, usernameLower, mek) {
  const salt = randomBytes(16);
  const iv = randomBytes(12);
  const kek = await deriveKek(password, salt, PBKDF2_ITERATIONS);
  const wrapped = await crypto.subtle.encrypt(
    { name: "AES-GCM", iv, additionalData: encoder.encode(`${KEY_AAD_PREFIX}|${usernameLower}`) },
    await aesKey(kek),
    mek
  );
  return {
    version: 1,
    kdf: { algo: "pbkdf2-sha256", salt: b64(salt), iterations: PBKDF2_ITERATIONS },
    wrap: { algo: "AES-256-GCM", iv: b64(iv), ciphertext: b64(new Uint8Array(wrapped)) },
    createdAt: Date.now(),
  };
}

export class KdfUnsupported extends Error {}
export class WrongPassword extends Error {}

export async function openEnvelope(envelope, password, usernameLower) {
  if (!envelope || !envelope.kdf || !envelope.wrap) throw new WrongPassword("envelope_missing");
  if (envelope.kdf.algo !== "pbkdf2-sha256") throw new KdfUnsupported(envelope.kdf.algo);
  const kek = await deriveKek(password, envelope.kdf.salt, envelope.kdf.iterations);
  try {
    const mek = await crypto.subtle.decrypt(
      {
        name: "AES-GCM",
        iv: unb64(envelope.wrap.iv),
        additionalData: encoder.encode(`${KEY_AAD_PREFIX}|${usernameLower}`),
      },
      await aesKey(kek),
      unb64(envelope.wrap.ciphertext)
    );
    return new Uint8Array(mek);
  } catch (e) {
    throw new WrongPassword("envelope_closed");
  }
}

async function domainKey(mek, salt, info) {
  const material = await crypto.subtle.importKey("raw", mek, "HKDF", false, ["deriveKey"]);
  return crypto.subtle.deriveKey(
    { name: "HKDF", hash: "SHA-256", salt, info: encoder.encode(info) },
    material,
    { name: "AES-GCM", length: 256 },
    false,
    ["encrypt", "decrypt"]
  );
}

const messageKey = (mek, salt) => domainKey(mek, salt, MSG_INFO);

export const textAad = (id, userId) => `${MSG_INFO}|${id}|${userId}`;

// The plaintext is UTF-8 JSON: { title, body }. Nothing else leaves the page.
export async function sealText(mek, id, userId, payload) {
  const salt = randomBytes(16);
  const iv = randomBytes(12);
  const key = await messageKey(mek, salt);
  const aad = textAad(id, userId);
  const ciphertext = await crypto.subtle.encrypt(
    { name: "AES-GCM", iv, additionalData: encoder.encode(aad) },
    key,
    encoder.encode(JSON.stringify(payload))
  );
  return { alg: "AES-256-GCM", salt: b64(salt), iv: b64(iv), ciphertext: b64(new Uint8Array(ciphertext)), aad };
}

export async function openText(mek, id, userId, block) {
  if (!block || block.alg !== "AES-256-GCM") throw new Error("bad_enc");
  const aad = textAad(id, userId);
  if (block.aad !== aad) throw new Error("bad_aad");
  const key = await messageKey(mek, unb64(block.salt));
  const plain = await crypto.subtle.decrypt(
    { name: "AES-GCM", iv: unb64(block.iv), additionalData: encoder.encode(aad) },
    key,
    unb64(block.ciphertext)
  );
  const value = JSON.parse(decoder.decode(plain));
  return {
    title: String(value.title || ""),
    body: String(value.body || ""),
    isMemory: value.isMemory === true,
    recipientName: typeof value.recipientName === "string" ? value.recipientName.trim() : "",
  };
}

export async function openVoice(mek, id, userId, container) {
  const bytes = container instanceof Uint8Array ? container : new Uint8Array(container);
  if (bytes.length < 52 || bytes.length > 10 * 1024 * 1024) throw new Error("bad_voice");
  for (let i = 0; i < VOICE_HEADER.length; i += 1) {
    if (bytes[i] !== VOICE_HEADER[i]) throw new Error("bad_voice");
  }
  const salt = bytes.subarray(8, 24);
  const iv = bytes.subarray(24, 36);
  const ciphertext = bytes.subarray(36);
  const key = await domainKey(mek, salt, VOICE_INFO);
  const aad = `${VOICE_INFO}|${id}|${userId}`;
  const plain = await crypto.subtle.decrypt(
    { name: "AES-GCM", iv, additionalData: encoder.encode(aad) },
    key,
    ciphertext
  );
  return new Uint8Array(plain);
}
