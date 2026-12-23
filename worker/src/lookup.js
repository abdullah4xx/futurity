// Service only: does this username exist?
//
// The private worker asks before it links a Telegram chat to an account, so a
// typo is caught while the person is still in the chat rather than at the code
// step. The route is not for people: it needs the SERVICE_TOKEN that only the
// two workers hold, it answers one bit, and it never returns an account id.

import { json, err, readJson, validUsername } from "./http.js";
import { timingSafeEqualStr } from "./crypto.js";

export async function lookupUser(request, env) {
  const token = env.SERVICE_TOKEN;
  const given = request.headers.get("X-Service-Token") || "";
  if (!token || !timingSafeEqualStr(given, token)) return err("unauthorized");

  const parsed = await readJson(request);
  if (parsed.tooLarge) return err("too_large");
  if (parsed.bad) return err("bad_request");

  const username = validUsername(parsed.body.username);
  if (!username) return json({ valid: false, exists: false });

  const row = await env.DB.prepare(
    "SELECT username FROM users WHERE username_lower = ? AND disabled = 0"
  ).bind(username).first();

  return json({ valid: true, exists: Boolean(row), username: row ? row.username : username });
}
