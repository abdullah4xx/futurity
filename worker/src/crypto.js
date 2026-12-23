// Hashing, tokens, password derivation and invite codes.
// Nothing here ever logs or returns a secret.

const enc = new TextEncoder();

export const hex = (buf) =>
  [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, "0")).join("");

export const fromHex = (h) => Uint8Array.from(String(h).match(/../g).map((x) => parseInt(x, 16)));

export const b64u = (bytes) =>
  btoa(String.fromCharCode(...new Uint8Array(bytes)))
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/, "");

export const sha256Hex = async (s) => hex(await crypto.subtle.digest("SHA-256", enc.encode(s)));

export const newToken = () => "fm_" + b64u(crypto.getRandomValues(new Uint8Array(32)));

export const TOKEN_RE = /^fm_[A-Za-z0-9_-]{43}$/;

export function timingSafeEqualStr(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

export function randomHex(bytes) {
  return hex(crypto.getRandomValues(new Uint8Array(bytes)));
}

async function derive(env, password, saltHex, iterations, usePepper) {
  let material = enc.encode(password);
  if (usePepper && env.PASS_PEPPER) {
    const key = await crypto.subtle.importKey(
      "raw", enc.encode(env.PASS_PEPPER), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
    material = new Uint8Array(await crypto.subtle.sign("HMAC", key, material));
  }
  const key = await crypto.subtle.importKey("raw", material, "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits(
    { name: "PBKDF2", salt: fromHex(saltHex), iterations, hash: "SHA-256" }, key, 256);
  return hex(bits);
}

const iterationsOf = (env) => {
  const n = Number(env.PBKDF2_ITER);
  return Number.isFinite(n) && n >= 10000 && n <= 500000 ? Math.round(n) : 100000;
};

export async function makePassword(env, password) {
  const salt = randomHex(16);
  const iterations = iterationsOf(env);
  const usePepper = !!env.PASS_PEPPER;
  const hash = await derive(env, password, salt, iterations, usePepper);
  return { salt, hash, algo: `pbkdf2:${iterations}:${usePepper ? 1 : 0}` };
}

// The parameters always come from the stored row, never from the environment,
// so changing PBKDF2_ITER or the pepper later cannot lock anyone out.
export async function checkPassword(env, password, row) {
  const [scheme, iters, pepperFlag] = String(row.pass_algo || "").split(":");
  if (scheme !== "pbkdf2" || !row.pass_salt || !row.pass_hash) return false;
  const hash = await derive(env, password, row.pass_salt, Number(iters) || 100000, pepperFlag === "1");
  return timingSafeEqualStr(hash, row.pass_hash);
}

// Hashed against for an unknown username so login timing does not reveal which
// usernames exist.
export const DUMMY_ROW = {
  pass_salt: "0".repeat(32),
  pass_hash: "0".repeat(64),
  pass_algo: "pbkdf2:100000:0",
};

// ---- invite codes -------------------------------------------------------

export const ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"; // Crockford: no I, L, O, U

export function newInviteCode() {
  const bytes = crypto.getRandomValues(new Uint8Array(8));
  const chars = [...bytes].map((b) => ALPHABET[b % 32]); // 256 % 32 === 0, so no bias
  return `FM-${chars.slice(0, 4).join("")}-${chars.slice(4).join("")}`;
}

// Uppercase, spaces and hyphens removed, and the display prefix dropped, so
// "FM-7K3Q-9WXD", "fm 7k3q 9wxd" and "7K3Q9WXD" all normalize to the same code.
export function normalizeInvite(raw) {
  let code = String(raw || "").toUpperCase().replace(/[\s-]/g, "");
  if (code.length === 10 && code.startsWith("FM")) code = code.slice(2);
  return code;
}

export const inviteShapeOk = (c) => /^[0-9ABCDEFGHJKMNPQRSTVWXYZ]{8}$/.test(c);

export const codeHint = (code) => `FM-${code.slice(3, 7)}-****`;

// The normalised eight characters written the way a person reads them:
// "7K3Q9WXD" becomes "FM-7K3Q-9WXD".
export const displayInvite = (code) => `FM-${String(code).slice(0, 4)}-${String(code).slice(4)}`;
