// Shared HTTP helpers for the public worker.
// Every response is JSON, never cached, and never carries an internal message.

export const MAX_BODY = 16 * 1024;

const JSON_HEADERS = {
  "Content-Type": "application/json; charset=utf-8",
  "Cache-Control": "no-store",
  "X-Content-Type-Options": "nosniff",
  "Referrer-Policy": "no-referrer",
};

export const PREFLIGHT_HEADERS = {
  "Access-Control-Allow-Methods": "GET,POST,PUT,PATCH,DELETE,OPTIONS",
  "Access-Control-Allow-Headers": "Authorization,Content-Type,X-Admin-Token,X-FutureMe-Meta",
  "Cache-Control": "no-store",
  "X-Content-Type-Options": "nosniff",
  "Referrer-Policy": "no-referrer",
};

// The status every error code answers with (section 4.2 of the build spec).
const STATUS = {
  bad_request: 400,
  bad_payload: 400,
  id_invalid: 400,
  delivery_in_past: 400,
  weak_password: 400,
  invalid_invite: 400,
  invite_expired: 400,
  invite_exhausted: 400,
  bad_envelope: 400,
  telegram_code_invalid: 400,
  unauthorized: 401,
  invalid_credentials: 401,
  admin_unauthorized: 401,
  account_disabled: 403,
  csrf: 403,
  not_found: 404,
  message_not_found: 404,
  method_not_allowed: 405,
  username_taken: 409,
  key_envelope_required: 409,
  settings_conflict: 409,
  not_editable: 409,
  telegram_not_linked: 409,
  too_large: 413,
  payload_too_large: 413,
  too_many_attempts: 429,
  internal_error: 500,
  storage_misconfigured: 500,
  storage_unavailable: 502,
  storage_rejected: 502,
  storage_busy: 503,
};

export function json(body, status = 200, headers = {}) {
  return new Response(JSON.stringify(body), { status, headers: { ...JSON_HEADERS, ...headers } });
}

export function err(code, status, headers = {}) {
  return json({ error: code }, status || STATUS[code] || 500, headers);
}

export function retryAfter(seconds) {
  return { "Retry-After": String(Math.max(1, Math.ceil(Number(seconds) || 1))) };
}

export function preflight() {
  return new Response(null, { status: 204, headers: PREFLIGHT_HEADERS });
}

// Reads a JSON object body without ever buffering more than `max` bytes.
export async function readJson(request, max = MAX_BODY) {
  const declared = Number(request.headers.get("Content-Length") || 0);
  if (declared && declared > max) return { tooLarge: true };
  const raw = await request.text();
  if (raw.length > max) return { tooLarge: true };
  if (!raw.trim()) return { body: {} };
  let body;
  try {
    body = JSON.parse(raw);
  } catch {
    return { bad: true };
  }
  if (!body || typeof body !== "object" || Array.isArray(body)) return { bad: true };
  return { body };
}

// ---- validation helpers -------------------------------------------------

export const USERNAME_RE = /^[a-z0-9][a-z0-9._-]{2,31}$/;

export const RESERVED_USERNAMES = new Set([
  "admin", "administrator", "root", "system", "futureme", "futurity", "support", "help",
  "api", "www", "me", "null", "undefined", "test",
]);

// Returns the lowercased username when it is acceptable, otherwise null.
export function validUsername(raw) {
  if (typeof raw !== "string") return null;
  const lower = raw.trim().toLowerCase();
  if (!USERNAME_RE.test(lower)) return null;
  return lower;
}

export function reservedUsername(lower) {
  return RESERVED_USERNAMES.has(lower);
}

// 8 to 128 characters, and never equal to the username ignoring case.
export function validPassword(password, usernameLower) {
  if (typeof password !== "string") return false;
  if (password.length < 8 || password.length > 128) return false;
  if (usernameLower && password.toLowerCase() === String(usernameLower).toLowerCase()) return false;
  return true;
}

export function validDisplayName(raw, fallback) {
  if (raw === undefined || raw === null) return fallback;
  if (typeof raw !== "string") return null;
  const trimmed = raw.trim();
  if (trimmed.length < 1 || trimmed.length > 64) return null;
  return trimmed;
}

export function cookieValue(request, name) {
  const header = request.headers.get("Cookie") || "";
  for (const part of header.split(";")) {
    const [k, ...rest] = part.trim().split("=");
    if (k === name) return rest.join("=");
  }
  return "";
}

export function sessionCookie(token, maxAgeSeconds = 2592000) {
  return `fm_session=${token}; HttpOnly; Secure; SameSite=Lax; Path=/; Max-Age=${maxAgeSeconds}`;
}

export function clearedCookie() {
  return "fm_session=; HttpOnly; Secure; SameSite=Lax; Path=/; Max-Age=0";
}

export function clientIp(request) {
  return request.headers.get("CF-Connecting-IP") || "0.0.0.0";
}
