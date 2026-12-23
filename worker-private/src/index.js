// The private worker: entry, router, cron handler, and the one place errors land.

import { json, err, preflight } from "./http.js";
import { syncMessages } from "./sync.js";
import { putText, putVoice, getMessage, getVoice, patchMessage, deleteMessage, wipeAccount } from "./messages.js";
import {
  createLink, getLink, deleteLink, webhook, telegramSetup, telegramSetupStatus,
} from "./telegram.js";
import { deliveryTick } from "./delivery.js";

const MESSAGE_RE = /^\/messages\/(msg_[0-9A-HJKMNP-TV-Z]{26})(\/voice)?$/;
const LOOSE_MESSAGE_RE = /^\/messages\/([^/]+)(\/voice)?$/;

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    const p = url.pathname;
    const method = request.method;

    try {
      if (method === "OPTIONS") return preflight();

      if (p === "/health") {
        if (method !== "GET") return err("method_not_allowed");
        return json({ ok: true, time: Date.now() });
      }
      if (p === "/") {
        if (method !== "GET") return err("method_not_allowed");
        return json({ service: "futurity-private", version: 1, time: Date.now() });
      }

      if (p === "/sync" || p === "/messages") {
        if (method !== "GET") return err("method_not_allowed");
        return await syncMessages(request, env);
      }

      const m = MESSAGE_RE.exec(p);
      if (m) {
        const id = m[1];
        if (m[2]) {
          if (method === "PUT") return await putVoice(request, env, id);
          if (method === "GET") return await getVoice(request, env, id);
        } else {
          if (method === "PUT") return await putText(request, env, id);
          if (method === "GET") return await getMessage(request, env, id);
          if (method === "PATCH") return await patchMessage(request, env, id);
          if (method === "DELETE") return await deleteMessage(request, env, id);
        }
        return err("method_not_allowed");
      }
      // A message path whose id does not match the pattern is a client error,
      // not a missing route.
      if (LOOSE_MESSAGE_RE.test(p)) return err("id_invalid");

      if (p === "/telegram/link") {
        if (method === "POST") return await createLink(request, env);
        if (method === "GET") return await getLink(request, env);
        if (method === "DELETE") return await deleteLink(request, env);
        return err("method_not_allowed");
      }
      if (p === "/telegram/webhook") {
        if (method !== "POST") return err("method_not_allowed");
        return await webhook(request, env);
      }
      // One-time setup, run by the owner with the admin token: registers the
      // command menu, and the webhook when asked to. Never called by Telegram.
      if (p === "/telegram/setup") {
        if (method === "POST") return await telegramSetup(request, env);
        if (method === "GET") return await telegramSetupStatus(request, env);
        return err("method_not_allowed");
      }

      if (p === "/account/wipe") {
        if (method !== "POST") return err("method_not_allowed");
        return await wipeAccount(request, env);
      }

      return err("not_found");
    } catch (e) {
      console.error("unhandled", e && e.message ? e.message : "error");
      return err("internal_error");
    }
  },

  async scheduled(event, env, ctx) {
    ctx.waitUntil(deliveryTick(env));
  },
};
