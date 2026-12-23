// Shared HTTP helpers for the private worker. Same shapes as the public one.

export const MAX_JSON = 131072; // the JSON limit here is wider than 16 KB because a
                                // text payload may carry up to 64 KB of ciphertext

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

export function preflight() {
  return new Response(null, { status: 204, headers: PREFLIGHT_HEADERS });
}

export async function readJson(request, max = MAX_JSON) {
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

// ---- binary helpers -----------------------------------------------------

export function toBase64(bytes) {
  const view = bytes instanceof Uint8Array ? bytes : new Uint8Array(bytes);
  let out = "";
  const chunk = 0x8000;
  for (let i = 0; i < view.length; i += chunk) {
    out += String.fromCharCode(...view.subarray(i, i + chunk));
  }
  return btoa(out);
}

export function fromBase64(b64) {
  const bin = atob(b64);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

export function fromBase64Url(value) {
  const b = String(value || "").replace(/-/g, "+").replace(/_/g, "/");
  return fromBase64(b + "=".repeat((4 - (b.length % 4)) % 4));
}

export const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));
