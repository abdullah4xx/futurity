// The public worker: entry, router, preflight, and the one place errors land.

import { json, err, preflight } from "./http.js";
import { requireAuth, signup, login, me, logout, changePassword } from "./auth.js";
import { putKeys, readKeys } from "./keys.js";
import { getSettings, putSettings } from "./settings.js";
import { createInvites, listInvites, revokeInvite, listUsers } from "./admin.js";

const REVOKE_RE = /^\/admin\/invites\/(inv_[0-9a-f]{12})\/revoke$/;

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    const p = url.pathname;
    const method = request.method;

    try {
      if (method === "OPTIONS") return preflight();

      if (p === "/") {
        if (method !== "GET") return err("method_not_allowed");
        return json({ service: "futureme-accounts", version: 1, time: Date.now() });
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

      if (p === "/auth/signup") {
        if (method !== "POST") return err("method_not_allowed");
        return await signup(request, env, ctx);
      }
      if (p === "/auth/login") {
        if (method !== "POST") return err("method_not_allowed");
        return await login(request, env, ctx);
      }

      // ---- everything below needs a session ------------------------------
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

      // ---- admin ---------------------------------------------------------
      if (p === "/admin/invites") {
        if (method === "POST") return await createInvites(request, env);
        if (method === "GET") return await listInvites(request, env);
        return err("method_not_allowed");
      }
      const revoke = REVOKE_RE.exec(p);
      if (revoke) {
        if (method !== "POST") return err("method_not_allowed");
        return await revokeInvite(request, env, revoke[1]);
      }
      if (p === "/admin/users") {
        if (method !== "GET") return err("method_not_allowed");
        return await listUsers(request, env);
      }

      return err("not_found");
    } catch (e) {
      // The message only, never a body, a token, a password or a ciphertext.
      console.error("unhandled", e && e.message ? e.message : "error");
      return err("internal_error");
    }
  },
};
