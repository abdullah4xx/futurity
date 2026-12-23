// The few hashes the private worker needs. No secret is ever logged.

const enc = new TextEncoder();

export const hex = (buf) =>
  [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, "0")).join("");

export const sha256Hex = async (s) => hex(await crypto.subtle.digest("SHA-256", enc.encode(s)));

export function timingSafeEqualStr(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

export const ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"; // Crockford: no I, L, O, U

export function newLinkCode() {
  const bytes = crypto.getRandomValues(new Uint8Array(8));
  return [...bytes].map((b) => ALPHABET[b % 32]).join("");
}

export const normalizeCode = (raw) => String(raw || "").toUpperCase().replace(/[\s-]/g, "");

export const codeShapeOk = (c) => /^[0-9ABCDEFGHJKMNPQRSTVWXYZ]{8}$/.test(c);
