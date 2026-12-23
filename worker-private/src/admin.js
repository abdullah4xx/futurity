// The admin token, compared in constant time. Fails closed when it is not set,
// exactly like the public worker's admin gate.

import { timingSafeEqualStr } from "./crypto.js";

export function adminAuthorized(request, env) {
  const token = env.ADMIN_TOKEN;
  if (!token) return false;
  return timingSafeEqualStr(request.headers.get("X-Admin-Token") || "", token);
}
