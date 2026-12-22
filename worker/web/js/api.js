// One place that talks to the worker. The page is served by the public worker,
// so every call is same-origin: /auth/* and /settings on this worker,
// /letters/* proxied to the private worker with the same bearer token.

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
    /* private mode: the session simply does not survive a reload */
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
  login: (username, password) => call("/auth/login", { method: "POST", body: { username, password, platform: "web" } }),
  signup: (payload) => call("/auth/signup", { method: "POST", body: payload }),
  me: (token) => call("/auth/me", { token }),
  logout: (token) => call("/auth/logout", { method: "POST", body: {}, token }),
  putKeys: (token, current, keyEnvelope) =>
    call("/auth/keys", { method: "PUT", token, body: { current, keyEnvelope } }),
  sync: (token) => call("/letters/sync", { token }),
  message: (token, id) => call(`/letters/messages/${encodeURIComponent(id)}`, { token }),
  putMessage: (token, id, file) => call(`/letters/messages/${encodeURIComponent(id)}`, { method: "PUT", token, body: file }),
  deleteMessage: (token, id) => call(`/letters/messages/${encodeURIComponent(id)}`, { method: "DELETE", token }),
};
