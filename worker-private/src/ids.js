// Id and path validation, and the message file shape.
// Nothing here touches the network; every rule runs before any GitHub call.

export const MSG_RE = /^msg_[0-9A-HJKMNP-TV-Z]{26}$/;
export const USER_RE = /^u_[0-9a-f]{16}$/;

export const validMessageId = (id) => MSG_RE.test(String(id || ""));
export const validUserId = (id) => USER_RE.test(String(id || ""));

export function monthPath(createdAt) {
  const d = new Date(createdAt);
  const year = d.getUTCFullYear();
  const month = String(d.getUTCMonth() + 1).padStart(2, "0");
  return `${year}/${month}`;
}

export const messagePath = (userId, createdAt, id) =>
  `users/${userId}/messages/${monthPath(createdAt)}/${id}.json`;

export const voicePath = (userId, id) => `users/${userId}/voice/${id}.enc`;

export const profilePath = (userId) => `users/${userId}/profile.json`;

export const profileFile = (userId, username, createdAt) =>
  JSON.stringify({ v: 1, userId, username, createdAt });

const B64 = /^[A-Za-z0-9+/]+={0,2}$/;

function b64Len(value) {
  if (typeof value !== "string" || !B64.test(value)) return -1;
  try {
    return atob(value).length;
  } catch {
    return -1;
  }
}

export const aadForText = (id, userId) => `futureme-msg-v1|${id}|${userId}`;

// Validates the text message file from section 3.3 against the verified identity.
export function validateTextFile(body, { id, userId }) {
  if (body.id !== id) return { ok: false, error: "bad_payload" };
  if (body.userId !== userId) return { ok: false, error: "bad_payload" };
  if (body.type !== "text") return { ok: false, error: "bad_payload" };
  const enc = body.enc;
  if (!enc || typeof enc !== "object" || Array.isArray(enc)) return { ok: false, error: "bad_payload" };
  if (enc.alg !== "AES-256-GCM") return { ok: false, error: "bad_payload" };
  if (b64Len(enc.salt) !== 16) return { ok: false, error: "bad_payload" };
  if (b64Len(enc.iv) !== 12) return { ok: false, error: "bad_payload" };
  const ct = b64Len(enc.ciphertext);
  if (ct < 32) return { ok: false, error: "bad_payload" };
  if (ct > 65536) return { ok: false, error: "payload_too_large" };
  if (enc.aad !== aadForText(id, userId)) return { ok: false, error: "bad_payload" };
  if (body.meta !== undefined && body.meta !== null) {
    const meta = body.meta;
    if (typeof meta !== "object" || Array.isArray(meta)) return { ok: false, error: "bad_payload" };
    if (meta.clientVersion !== undefined && (typeof meta.clientVersion !== "string" || meta.clientVersion.length > 32)) {
      return { ok: false, error: "bad_payload" };
    }
    if (meta.sizeBytes !== undefined && meta.sizeBytes !== null) {
      if (!Number.isInteger(meta.sizeBytes) || meta.sizeBytes !== ct) return { ok: false, error: "bad_payload" };
    }
  }
  return { ok: true };
}

// The canonical file the worker stores: exactly the documented shape, no extras.
export function canonicalTextFile(body, { id, userId, createdAt, deliveryAt }) {
  const file = {
    v: 1,
    id,
    userId,
    type: "text",
    createdAt,
    deliveryAt,
    enc: {
      alg: "AES-256-GCM",
      salt: body.enc.salt,
      iv: body.enc.iv,
      ciphertext: body.enc.ciphertext,
      aad: aadForText(id, userId),
    },
  };
  if (body.meta && typeof body.meta === "object") {
    const meta = {};
    if (typeof body.meta.clientVersion === "string") meta.clientVersion = body.meta.clientVersion.slice(0, 32);
    if (Number.isInteger(body.meta.sizeBytes)) meta.sizeBytes = body.meta.sizeBytes;
    if (Object.keys(meta).length) file.meta = meta;
  }
  return file;
}

// The small JSON stored for a voice note (section 7.3).
export function canonicalVoiceFile({ id, userId, createdAt, deliveryAt, sizeBytes, durationMs, clientVersion }) {
  const file = {
    v: 1,
    id,
    userId,
    type: "voice",
    createdAt,
    deliveryAt,
    voice: { sizeBytes, durationMs },
  };
  if (typeof clientVersion === "string" && clientVersion) file.meta = { clientVersion: clientVersion.slice(0, 32) };
  return file;
}

// The FMV1 container from section 6.5.
export const VOICE_MAGIC = "FMV1";
export const VOICE_MAX_BYTES = 10 * 1024 * 1024;

export function validateVoiceContainer(bytes) {
  if (!(bytes instanceof Uint8Array)) return false;
  if (bytes.length < 36 + 16) return false;
  if (String.fromCharCode(bytes[0], bytes[1], bytes[2], bytes[3]) !== VOICE_MAGIC) return false;
  if (bytes[4] !== 1) return false;
  if (bytes[5] !== 0 || bytes[6] !== 0 || bytes[7] !== 0) return false;
  const cipherLength = bytes.length - 36;
  if (cipherLength < 16) return false;
  if (cipherLength > VOICE_MAX_BYTES) return false;
  return true;
}
