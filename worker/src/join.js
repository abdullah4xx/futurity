// The join landing page: a link that carries an invite code.
//
// The link is not a second way in. It carries the same code the person would
// otherwise have typed, so signup's own rules decide everything: one use, the
// same expiry, and revoking a code kills its link at the same moment. Nothing
// here creates an account or spends an invite; the page only reads the row.

import { normalizeInvite, inviteShapeOk, sha256Hex, displayInvite } from "./crypto.js";
import { clientIp } from "./http.js";
import { throttleCheck, throttleFail } from "./db.js";

const JOIN_PATH_RE = /^\/join\/([^/]*)\/?$/;

const ORIGIN = "https://futurity.abdullah684u.workers.dev";

// A page view costs one lookup, so views are counted per IP. Reaching the limit
// answers with the same "not recognised" page an unknown code gets, so the
// limiter cannot be turned into a way to tell a real code from a guessed one.
const JOIN_LIMIT = 60;
const JOIN_WINDOW = 10 * 60 * 1000;
const RELEASES_URL = "https://github.com/abdullah4xx/futurity/releases/latest";

// "FM-7K3Q-9WXD", "fm 7k3q 9wxd", "7K3Q9WXD" all arrive at the same code.
export function joinCodeFromPath(path) {
  const m = JOIN_PATH_RE.exec(String(path || ""));
  if (!m) return null;
  let raw;
  try {
    raw = decodeURIComponent(m[1]);
  } catch (e) {
    return null;
  }
  const normalized = normalizeInvite(raw);
  return inviteShapeOk(normalized) ? normalized : null;
}

// Mirrors the order signup checks in: a code that is expired says expired even
// when it was also used, so the page and the signup form never disagree.
export async function inviteStatus(env, normalized) {
  const row = await env.DB.prepare(
    "SELECT id, uses, max_uses, revoked_at, expires_at FROM invite_codes WHERE code_hash = ?"
  ).bind(await sha256Hex(normalized)).first();
  if (!row) return "unknown";
  const now = Date.now();
  if (row.expires_at !== null && row.expires_at !== undefined && row.expires_at <= now) return "expired";
  if (row.revoked_at !== null && row.revoked_at !== undefined) return "revoked";
  if (row.uses >= row.max_uses) return "used";
  return "open";
}

const TEXT = {
  en: {
    brand: "Futurity",
    openTitle: "You are invited",
    openBody: "This link carries your invitation. The code is already applied when you create your account, so you never type it.",
    codeLabel: "Your invitation code",
    copy: "Copy code",
    copied: "Copied",
    web: "Continue in your browser",
    app: "Get the Android app",
    appNote: "Installed already? Open Futurity and the link fills the code in.",
    usedTitle: "This invitation has been used",
    usedBody: "Each code lets one person create an account, and this one has already done that. Ask for a new link.",
    expiredTitle: "This invitation has expired",
    expiredBody: "Invitation codes stop working after their expiry date. Ask for a new link.",
    revokedTitle: "This invitation was cancelled",
    revokedBody: "The person who made this code cancelled it. Ask for a new link.",
    unknownTitle: "This invitation is not recognised",
    unknownBody: "The code in this link is not on the server. Check the link, or ask for a new one.",
    badTitle: "This link is not an invitation",
    badBody: "A join link reads /join/FM-XXXX-XXXX. This one does not.",
    signIn: "Sign in",
    lang: "العربية",
    code: "en",
    switchTo: "ar",
    dir: "ltr",
  },
  ar: {
    brand: "Futurity",
    openTitle: "أنت مدعو",
    openBody: "الرابط ده شايل دعوتك. الكود بيتحط لوحده وقت إنشاء الحساب، مش هتحتاج تكتبه.",
    codeLabel: "رمز الدعوة",
    copy: "نسخ الرمز",
    copied: "تم النسخ",
    web: "أكمل من المتصفح",
    app: "نزّل تطبيق أندرويد",
    appNote: "التطبيق متثبت عندك؟ افتح Futurity والرابط هيملأ الكود.",
    usedTitle: "الدعوة دي اتستخدمت",
    usedBody: "كل كود بيفتح حساب واحد بس، والكود ده اتستخدم. اطلب رابط جديد.",
    expiredTitle: "انتهت صلاحية الدعوة",
    expiredBody: "أكواد الدعوة بتقف بعد تاريخ انتهائها. اطلب رابط جديد.",
    revokedTitle: "الدعوة دي اتلغت",
    revokedBody: "اللي عمل الكود لغاه. اطلب رابط جديد.",
    unknownTitle: "الدعوة دي غير معروفة",
    unknownBody: "الكود اللي في الرابط مش موجود على السيرفر. راجع الرابط أو اطلب واحد جديد.",
    badTitle: "الرابط ده مش دعوة",
    badBody: "رابط الدعوة بيكون بالشكل /join/FM-XXXX-XXXX. الرابط ده مش كده.",
    signIn: "تسجيل الدخول",
    lang: "English",
    code: "ar",
    switchTo: "en",
    dir: "rtl",
  },
};

export function joinLanguage(request) {
  const url = new URL(request.url);
  const asked = (url.searchParams.get("lang") || "").toLowerCase();
  if (asked === "ar" || asked === "en") return asked;
  const header = String(request.headers.get("Accept-Language") || "").toLowerCase();
  return /(^|,)\s*ar\b/.test(header) ? "ar" : "en";
}

const escapeHtml = (value) =>
  String(value).replace(/[&<>"']/g, (ch) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
  })[ch]);

function shell({ t, status, title, body, extra = "", code = "" }) {
  const origin = ORIGIN;
  const other = `/join/${code ? encodeURIComponent(code) : ""}?lang=${t.switchTo}`;
  const html = `<!doctype html>
<html lang="${t.code}" dir="${t.dir}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<meta name="robots" content="noindex, nofollow">
<meta name="theme-color" content="#000000">
<title>${escapeHtml(title)} · ${escapeHtml(t.brand)}</title>
<style>
  :root { color-scheme: dark; }
  * { box-sizing: border-box; }
  body {
    margin: 0; min-height: 100dvh; display: flex; align-items: center; justify-content: center;
    padding: 32px 22px; background: #000;
    background-image: radial-gradient(120% 70% at 50% 0%, rgba(156, 123, 50, 0.22), transparent 60%);
    color: #f2f0ea; font-family: ui-sans-serif, system-ui, -apple-system, "Segoe UI", Roboto, sans-serif;
  }
  main { width: 100%; max-width: 420px; text-align: center; }
  .mark { width: 54px; height: 54px; margin: 0 auto 22px; display: block; }
  .wordmark { margin: 0 0 26px; font-size: 20px; letter-spacing: 0.32em; text-transform: uppercase; color: #e5c46d; font-weight: 500; }
  h1 { margin: 0 0 12px; font-size: 26px; line-height: 1.25; font-weight: 600; letter-spacing: 0.01em; }
  p { margin: 0 0 22px; font-size: 14.5px; line-height: 1.6; color: #b9b4a8; }
  .code {
    display: flex; align-items: center; justify-content: center; gap: 12px;
    margin: 0 0 26px; padding: 16px 18px; border-radius: 16px;
    border: 1px solid rgba(229, 196, 109, 0.38); background: rgba(28, 25, 18, 0.72);
  }
  .code__value { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 21px; letter-spacing: 0.14em; color: #f7e7b8; direction: ltr; }
  .code__label { display: block; font-size: 11px; letter-spacing: 0.14em; text-transform: uppercase; color: #8d8778; margin-bottom: 6px; }
  .code button {
    border: 1px solid rgba(229, 196, 109, 0.4); background: transparent; color: #e5c46d;
    border-radius: 10px; padding: 8px 12px; font-size: 12px; cursor: pointer; font-family: inherit;
  }
  .actions { display: grid; gap: 12px; }
  a.btn {
    display: block; padding: 15px 18px; border-radius: 999px; text-decoration: none;
    font-size: 15px; font-weight: 600; letter-spacing: 0.02em;
  }
  a.btn--primary { background: linear-gradient(180deg, #e5c46d, #b58833); color: #17130a; }
  a.btn--ghost { border: 1px solid rgba(229, 196, 109, 0.4); color: #e5c46d; }
  .note { margin: 18px 0 0; font-size: 12.5px; color: #8d8778; }
  .top { position: fixed; inset-inline-end: 16px; top: 16px; }
  .top a { color: #8d8778; text-decoration: none; font-size: 12.5px; letter-spacing: 0.06em; }
  footer { margin: 34px 0 0; font-size: 11.5px; color: #5f5a50; }
</style>
</head>
<body>
<div class="top"><a href="${escapeHtml(other)}">${escapeHtml(t.lang)}</a></div>
<main>
  <svg class="mark" viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="#e5c46d" stroke-width="1.1" stroke-linecap="round">
    <circle cx="12" cy="12" r="4.2"></circle>
    ${Array.from({ length: 12 }, (_, i) => {
      const a = (i * Math.PI) / 6;
      const x1 = (12 + Math.cos(a) * 6.4).toFixed(2);
      const y1 = (12 + Math.sin(a) * 6.4).toFixed(2);
      const x2 = (12 + Math.cos(a) * 9.6).toFixed(2);
      const y2 = (12 + Math.sin(a) * 9.6).toFixed(2);
      return `<line x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}"></line>`;
    }).join("\n    ")}
  </svg>
  <p class="wordmark">${escapeHtml(t.brand)}</p>
  <h1>${escapeHtml(title)}</h1>
  <p>${escapeHtml(body)}</p>
  ${extra}
  <footer>${escapeHtml(origin.replace("https://", ""))}</footer>
</main>
</body>
</html>`;
  return new Response(html, {
    status,
    headers: {
      "Content-Type": "text/html; charset=utf-8",
      "Cache-Control": "no-store",
      "Referrer-Policy": "no-referrer",
      "X-Robots-Tag": "noindex, nofollow",
      "X-Content-Type-Options": "nosniff",
      "Content-Security-Policy":
        "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; img-src data:; form-action 'none'; base-uri 'none'",
    },
  });
}

export async function joinPage(request, env) {
  const url = new URL(request.url);
  const t = TEXT[joinLanguage(request)];
  const origin = ORIGIN;

  const gateKey = `join:${clientIp(request)}`;
  const gate = await throttleCheck(env, gateKey);
  if (gate.blocked) {
    return shell({ t, status: 429, title: t.unknownTitle, body: t.unknownBody, extra: signInLink(t, origin) });
  }
  await throttleFail(env, gateKey, JOIN_LIMIT, JOIN_WINDOW);

  const normalized = joinCodeFromPath(url.pathname);
  if (!normalized) {
    return shell({ t, status: 404, title: t.badTitle, body: t.badBody, extra: signInLink(t, origin) });
  }

  const status = await inviteStatus(env, normalized);
  if (status !== "open") {
    const copy = {
      used: [t.usedTitle, t.usedBody],
      expired: [t.expiredTitle, t.expiredBody],
      revoked: [t.revokedTitle, t.revokedBody],
      unknown: [t.unknownTitle, t.unknownBody],
    }[status] || [t.unknownTitle, t.unknownBody];
    return shell({ t, status: 410, title: copy[0], body: copy[1], extra: signInLink(t, origin), code: normalized });
  }

  const display = displayInvite(normalized);
  const signupHref = `${origin}/?invite=${encodeURIComponent(display)}`;
  const extra = `
  <div class="code">
    <div>
      <span class="code__label">${escapeHtml(t.codeLabel)}</span>
      <span class="code__value" id="code">${escapeHtml(display)}</span>
    </div>
    <button type="button" id="copy" data-copied="${escapeHtml(t.copied)}">${escapeHtml(t.copy)}</button>
  </div>
  <div class="actions">
    <a class="btn btn--primary" href="${escapeHtml(signupHref)}">${escapeHtml(t.web)}</a>
    <a class="btn btn--ghost" href="${escapeHtml(RELEASES_URL)}">${escapeHtml(t.app)}</a>
  </div>
  <p class="note">${escapeHtml(t.appNote)}</p>
  <script>
    document.getElementById("copy").addEventListener("click", function () {
      var code = document.getElementById("code").textContent;
      var done = function () { this.textContent = this.dataset.copied; };
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(code).then(done.bind(this), function () {});
      } else {
        var area = document.createElement("textarea");
        area.value = code; document.body.appendChild(area); area.select();
        try { document.execCommand("copy"); done.call(this); } catch (e) {}
        document.body.removeChild(area);
      }
    });
  </script>`;
  return shell({ t, status: 200, title: t.openTitle, body: t.openBody, extra, code: normalized });
}

function signInLink(t, origin) {
  return `<div class="actions"><a class="btn btn--ghost" href="${escapeHtml(origin)}/">${escapeHtml(t.signIn)}</a></div>`;
}
