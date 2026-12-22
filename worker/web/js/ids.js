// Message ids: "msg_" + 26 Crockford base32 characters (48-bit time + 80 random bits).
const ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";

function encodeTime(now, length) {
  let out = "";
  let time = now;
  for (let i = 0; i < length; i += 1) {
    out = ALPHABET[time % 32] + out;
    time = Math.floor(time / 32);
  }
  return out;
}

export function newMessageId(now = Date.now()) {
  const random = crypto.getRandomValues(new Uint8Array(16));
  let tail = "";
  for (let i = 0; i < 16; i += 1) tail += ALPHABET[random[i] % 32];
  return `msg_${encodeTime(now, 10)}${tail}`;
}

export const MESSAGE_ID_RE = /^msg_[0-9A-HJKMNP-TV-Z]{26}$/;
