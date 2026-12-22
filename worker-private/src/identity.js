// Who is asking. The only place a user id is established, and it comes from the
// public worker through a service binding, never from the request body.

export async function identify(request, env) {
  const auth = request.headers.get("Authorization") || "";
  if (!/^Bearer\s+fm_[A-Za-z0-9_-]{43}$/.test(auth)) return { ok: false };
  let res;
  try {
    res = await env.IDENTITY.fetch("https://identity/auth/me", { headers: { Authorization: auth } });
  } catch (e) {
    return { ok: false };
  }
  if (res.status !== 200) return { ok: false };
  let body;
  try {
    body = await res.json();
  } catch (e) {
    return { ok: false };
  }
  if (!body || !body.user || !/^u_[0-9a-f]{16}$/.test(body.user.id)) return { ok: false };
  return {
    ok: true,
    userId: body.user.id,
    username: body.user.username,
    keysVersion: body.keys ? body.keys.version : 0,
  };
}
