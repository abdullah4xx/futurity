// One place that talks to the worker. The page is served by the public worker,
// so every call is same-origin: /auth/*, /health, /config, and /settings on
// this worker; /letters/* proxied to the private worker with the bearer token.

const TOKEN_KEY = "futurity.token";
const USER_KEY = "futurity.user";

export class ApiError extends Error {
  constructor(code, status) {
    super(code);
    this.code = code;
    this.status = status;
  }
}

export function readToken() {
  try {
    return localStorage.getItem(TOKEN_KEY) || "";
  } catch (e) {
    return "";
  }
}

export function writeToken(token) {
  try {
    if (token) localStorage.setItem(TOKEN_KEY, token);
    else localStorage.removeItem(TOKEN_KEY);
  } catch (e) {
    /* private mode: session stays in memory */
  }
}

export function readCachedUser() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || "null");
  } catch (e) {
    return null;
  }
}

export function writeCachedUser(user) {
  try {
    if (user) localStorage.setItem(USER_KEY, JSON.stringify(user));
    else localStorage.removeItem(USER_KEY);
  } catch (e) {
    /* ignore */
  }
}

async function call(path, { method = "GET", body, token, timeout = 30000 } = {}) {
  const headers = { Accept: "application/json" };
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers["Content-Type"] = "application/json";
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeout);
  let response;
  try {
    response = await fetch(path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      credentials: "omit",
      cache: "no-store",
      signal: controller.signal,
    });
  } catch (e) {
    clearTimeout(timer);
    throw new ApiError("network", 0);
  }
  clearTimeout(timer);
  let payload = null;
  try {
    payload = await response.json();
  } catch (e) {
    payload = null;
  }
  if (!response.ok) {
    throw new ApiError((payload && payload.error) || "internal_error", response.status);
  }
  return payload;
}

export const api = {
  health: async () => {
    const start = performance.now();
    const res = await call("/health", { timeout: 10000 });
    return { ...res, latencyMs: Math.max(1, Math.round(performance.now() - start)) };
  },
  config: () => call("/config", { timeout: 10000 }),
  login: (username, password) =>
    call("/auth/login", { method: "POST", body: { username, password, platform: "web" } }),
  signup: (payload) => call("/auth/signup", { method: "POST", body: payload }),
  passkeyLoginOptions: (username) =>
    call("/auth/passkey/login/options", { method: "POST", body: { username: username || "" } }),
  passkeyLoginVerify: (payload) =>
    call("/auth/passkey/login/verify", { method: "POST", body: payload }),
  passkeyRegisterOptions: (token) =>
    call("/auth/passkey/register/options", { method: "POST", token, body: {} }),
  passkeyRegisterVerify: (token, payload) =>
    call("/auth/passkey/register/verify", { method: "POST", token, body: payload }),
  passkeys: (token) => call("/auth/passkey", { token }),
  removePasskey: (token, id) =>
    call("/auth/passkey", { method: "POST", token, body: id ? { id } : {} }),
  me: (token) => call("/auth/me", { token }),
  logout: (token, all = false) =>
    call("/auth/logout", { method: "POST", body: all ? { all: true } : {}, token }),
  deleteAccount: (token, password) =>
    call("/auth/delete", { method: "POST", token, body: { password } }),
  changePassword: (token, current, next, keyEnvelope) =>
    call("/auth/password", {
      method: "POST",
      token,
      body: keyEnvelope ? { current, new: next, keyEnvelope } : { current, new: next },
    }),
  putKeys: (token, current, keyEnvelope) =>
    call("/auth/keys", { method: "PUT", token, body: { current, keyEnvelope } }),
  getSettings: (token) => call("/settings", { token }),
  putSettings: (token, settings, ifVersion) =>
    call("/settings", { method: "PUT", token, body: { settings, ifVersion } }),
  sync: (token) => call("/letters/sync", { token }),
  message: (token, id) => call(`/letters/messages/${encodeURIComponent(id)}`, { token }),
  voiceBytes: async (token, id) => {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 45000);
    let response;
    try {
      response = await fetch(`/letters/messages/${encodeURIComponent(id)}/voice`, {
        method: "GET",
        headers: { Authorization: `Bearer ${token}`, Accept: "application/octet-stream" },
        credentials: "omit",
        cache: "no-store",
        signal: controller.signal,
      });
    } catch {
      clearTimeout(timer);
      throw new ApiError("network", 0);
    }
    clearTimeout(timer);
    if (!response.ok) throw new ApiError(response.status === 401 ? "unauthorized" : "message_not_found", response.status);
    return new Uint8Array(await response.arrayBuffer());
  },
  putMessage: (token, id, file) =>
    call(`/letters/messages/${encodeURIComponent(id)}`, { method: "PUT", token, body: file }),
  deleteMessage: (token, id) =>
    call(`/letters/messages/${encodeURIComponent(id)}`, { method: "DELETE", token }),
};
