// The public worker: entry, router, preflight, and the one place errors land.

import { json, err, preflight } from "./http.js";
import { requireAuth, signup, login, me, logout, changePassword, deleteAccount } from "./auth.js";
import { loginOptions, loginVerify, registerOptions, registerVerify, list as listPasskeys, remove as removePasskey } from "./passkeys.js";
import { putKeys, readKeys } from "./keys.js";
import { getSettings, putSettings } from "./settings.js";
import { createInvites, listInvites, revokeInvite, listUsers } from "./admin.js";
import { lookupUser } from "./lookup.js";
import { joinPage } from "./join.js";

const REVOKE_RE = /^\/admin\/invites\/(inv_[0-9a-f]{12})\/revoke$/;

// Android App Links: the join page and the app claim the same host, and this
// file is what makes the phone open the link in the app instead of a browser.
// The fingerprint is the Futurity release key, the same one the release
// workflow checks every APK against.
const ASSET_LINKS = [{
  relation: ["delegate_permission/common.handle_all_urls"],
  target: {
    namespace: "android_app",
    package_name: "com.futurity.app",
    sha256_cert_fingerprints: ["E0:56:51:06:A6:AE:F2:04:A4:B5:B5:83:9E:D9:A0:6E:53:40:FE:FB:A3:36:81:EB:3A:5C:CB:C5:90:FF:2D:74"],
  },
}];

// Only the three calls the vault page makes are forwarded. The proxy is not a
// tunnel: the path set is closed, and the private worker still resolves the
// caller from the bearer token itself.
const LETTERS_RE = /^\/letters\/(sync|messages\/[^/]+(\/voice)?)$/;

async function proxyLetters(request, env, path) {
  if (!env.LETTERS) return err("internal_error");
  const url = new URL(request.url);
  const headers = new Headers();
  const authorization = request.headers.get("Authorization");
  if (authorization) headers.set("Authorization", authorization);
  const contentType = request.headers.get("Content-Type");
  if (contentType) headers.set("Content-Type", contentType);

  const init = { method: request.method, headers, redirect: "manual" };
  if (request.method !== "GET" && request.method !== "HEAD") init.body = await request.arrayBuffer();

  const upstream = await env.LETTERS.fetch(`https://letters${path}${url.search}`, init);
  return new Response(upstream.body, {
    status: upstream.status,
    headers: {
      "Content-Type": upstream.headers.get("Content-Type") || "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
      "Referrer-Policy": "no-referrer",
    },
  });
}

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    const p = url.pathname;
    const method = request.method;

    try {
      if (method === "OPTIONS") return preflight();

      if (p === "/") {
        if (method !== "GET") return err("method_not_allowed");
        return json({ service: "futurity-accounts", version: 1, time: Date.now() });
      }
      // ---- service only ------------------------------------------------
      // The private worker asks whether a username exists before it links a
      // Telegram chat to it. Not a public route: SERVICE_TOKEN is required.
      if (p === "/internal/user-lookup") {
        if (method !== "POST") return err("method_not_allowed");
        return await lookupUser(request, env);
      }
      if (p === "/health") {
        if (method !== "GET") return err("method_not_allowed");
        return json({ ok: true, time: Date.now() });
      }
      if (p === "/config") {
        if (method !== "GET") return err("method_not_allowed");
        if (!env.PRIVATE_BASE_URL) return err("internal_error");
        return json({
          privateBaseUrl: env.PRIVATE_BASE_URL,
          minAppVersion: env.MIN_APP_VERSION || "1.0.0",
        });
      }

      if (p === "/.well-known/assetlinks.json") {
        if (method !== "GET") return err("method_not_allowed");
        return json(ASSET_LINKS);
      }

      // A link that carries an invite code. GET only, and it never spends the
      // code: the page reads the row, signup is still the only thing that uses it.
      if (p === "/join" || p.startsWith("/join/")) {
        if (method !== "GET") return err("method_not_allowed");
        return await joinPage(request, env);
      }

      if (p === "/auth/signup") {
        if (method !== "POST") return err("method_not_allowed");
        return await signup(request, env, ctx);
      }
      if (p === "/auth/login") {
        if (method !== "POST") return err("method_not_allowed");
        return await login(request, env, ctx);
      }
      if (p === "/auth/passkey/login/options") {
        if (method !== "POST") return err("method_not_allowed");
        return await loginOptions(request, env);
      }
      if (p === "/auth/passkey/login/verify") {
        if (method !== "POST") return err("method_not_allowed");
        return await loginVerify(request, env);
      }

      // ---- everything below needs a session ------------------------------
      if (p === "/auth/passkey/register/options") {
        if (method !== "POST") return err("method_not_allowed");
        const a = await requireAuth(request, env, ctx);
        if (!a.ok) return a.csrf ? err("csrf") : err("unauthorized");
        return await registerOptions(request, env, a);
      }
      if (p === "/auth/passkey/register/verify") {
        if (method !== "POST") return err("method_not_allowed");
        const a = await requireAuth(request, env, ctx);
        if (!a.ok) return a.csrf ? err("csrf") : err("unauthorized");
        return await registerVerify(request, env, a);
      }
      if (p === "/auth/passkey") {
        const a = await requireAuth(request, env, ctx);
        if (!a.ok) return a.csrf ? err("csrf") : err("unauthorized");
        if (method === "GET") return await listPasskeys(request, env, a);
        if (method === "POST") return await removePasskey(request, env, a);
        return err("method_not_allowed");
      }
      if (p === "/auth/me") {
        if (method !== "GET") return err("method_not_allowed");
        const auth = await requireAuth(request, env, ctx);
        if (!auth.ok) return auth.csrf ? err("csrf") : err("unauthorized");
        return await me(request, env, ctx, auth);
      }
      if (p === "/auth/logout") {
        if (method !== "POST") return err("method_not_allowed");
        const auth = await requireAuth(request, env, ctx);
        if (!auth.ok) return auth.csrf ? err("csrf") : err("unauthorized");
        return await logout(request, env, ctx, auth);
      }
      if (p === "/auth/password") {
        if (method !== "POST") return err("method_not_allowed");
        const auth = await requireAuth(request, env, ctx);
        if (!auth.ok) return auth.csrf ? err("csrf") : err("unauthorized");
        return await changePassword(request, env, ctx, auth);
      }
      if (p === "/auth/delete") {
        if (method !== "POST") return err("method_not_allowed");
        const auth = await requireAuth(request, env, ctx);
        if (!auth.ok) return auth.csrf ? err("csrf") : err("unauthorized");
        return await deleteAccount(request, env, ctx, auth);
      }
      if (p === "/auth/keys") {
        const auth = await requireAuth(request, env, ctx);
        if (!auth.ok) return auth.csrf ? err("csrf") : err("unauthorized");
        if (method === "PUT") return await putKeys(request, env, ctx, auth);
        if (method === "GET") return await readKeys(request, env, ctx, auth);
        return err("method_not_allowed");
      }
      if (p === "/settings") {
        const auth = await requireAuth(request, env, ctx);
        if (!auth.ok) return auth.csrf ? err("csrf") : err("unauthorized");
        if (method === "GET") return await getSettings(request, env, ctx, auth);
        if (method === "PUT") return await putSettings(request, env, ctx, auth);
        return err("method_not_allowed");
      }

      // ---- the vault page's letters, forwarded to the private worker -----
      if (p.startsWith("/letters/")) {
        if (!LETTERS_RE.test(p)) return err("not_found");
        return await proxyLetters(request, env, p.slice("/letters".length));
      }

      // ---- admin ---------------------------------------------------------
      if (p === "/admin/invites") {
        if (method === "POST") return await createInvites(request, env, ctx);
        if (method === "GET") return await listInvites(request, env, ctx);
        return err("method_not_allowed");
      }
      const revoke = REVOKE_RE.exec(p);
      if (revoke) {
        if (method !== "POST") return err("method_not_allowed");
        return await revokeInvite(request, env, revoke[1], ctx);
      }
      if (p === "/admin/users") {
        if (method !== "GET") return err("method_not_allowed");
        return await listUsers(request, env, ctx);
      }

      return err("not_found");
    } catch (e) {
      // The message only, never a body, a token, a password or a ciphertext.
      console.error("unhandled", e && e.message ? e.message : "error");
      return err("internal_error");
    }
  },
};
