// Futurity Web Vault — full 4-theme, bilingual (EN/AR), end-to-end encrypted
// companion to the Android app, with live countdowns, Timeline, Insights,
// local drafts, password re-wrapping, backup export, and 2-way settings sync.
import { api, ApiError, readToken, writeToken, readCachedUser, writeCachedUser } from "./api.js";
import { createEnvelope, openEnvelope, newMek, sealText, openText, openVoice, KdfUnsupported } from "./crypto.js";
import { newMessageId } from "./ids.js";
import { STRINGS } from "./i18n.js";

const $ = (id) => document.getElementById(id);

const REDUCED_MQ = window.matchMedia("(prefers-reduced-motion: reduce)");
const WIDE_MQ = window.matchMedia("(min-width: 1000px)");
const EASE_OUT = "cubic-bezier(0.22, 1, 0.36, 1)";
const T_FAST = { duration: 160, easing: "cubic-bezier(0.4, 0, 0.2, 1)" };
const T_SCREEN = { duration: 360, easing: EASE_OUT };

const DRAFT_KEY = "futurity.compose.draft";
const LANG_KEY = "futurity.lang";
const THEME_KEY = "futurity.theme";
const RAIN_KEY = "futurity.rain";
const RAIN_INTENSITY_KEY = "futurity.rainIntensity";
const REDUCED_KEY = "futurity.reducedMotion";
const SYSFONT_KEY = "futurity.systemFont";

const MAX_AVATAR_DATA_URL_LEN = 6400;
const AVATAR_DATA_URL_RE = /^data:image\/(jpeg|jpg|png|webp);base64,[A-Za-z0-9+/=]+$/;
const INVITE_SHAPE = /^FM-[0-9A-Z]{4}-[0-9A-Z]{4}$/;

const THEME_META = {
  black_gold: { color: "#000000", scheme: "dark", rain: ["#9c7b32", "#c9a44c", "#e5c46d", "#fff0bd"], grain: "rgba(242, 240, 234, 0.024)" },
  white_gold: { color: "#faf7f0", scheme: "light", rain: ["#8f6a23", "#b58833", "#d1a64d", "#e5c46d"], grain: "rgba(107, 90, 62, 0.022)" },
  silver_black: { color: "#000000", scheme: "dark", rain: ["#747c88", "#a6aeb9", "#d3dae3", "#ffffff"], grain: "rgba(232, 237, 243, 0.022)" },
  white_silver: { color: "#f7f8fa", scheme: "light", rain: ["#5e6774", "#838c9a", "#a9b2bf", "#d1d7e0"], grain: "rgba(77, 85, 98, 0.02)" },
};

const RAIN_FACTORS = { SUBTLE: 0.55, BALANCED: 1.0, EXPRESSIVE: 1.55 };

const state = {
  token: "",
  user: null,
  keys: null,
  mek: null,
  letters: [],
  loaded: new Map(),
  filter: "all",
  sort: "soonest",
  search: "",
  tab: "vault",
  busy: false,
  lang: readPref(LANG_KEY, (navigator.language || "").toLowerCase().startsWith("ar") ? "ar" : "en"),
  theme: readPref(THEME_KEY, "black_gold"),
  rain: localStorage.getItem(RAIN_KEY) !== "off",
  rainIntensity: readPref(RAIN_INTENSITY_KEY, "BALANCED"),
  reducedMotion: localStorage.getItem(REDUCED_KEY) === "on",
  systemFont: localStorage.getItem(SYSFONT_KEY) === "on",
  notificationsEnabled: true,
  upcomingRemindersEnabled: true,
  updateNotificationsEnabled: true,
  settings: {},
  settingsVersion: 0,
  readerLetter: null,
  readerScale: 1,
  readerAudioUrl: "",
  countdownTimer: 0,
};

function readPref(key, fallback) {
  try { return localStorage.getItem(key) || fallback; } catch { return fallback; }
}
function savePref(key, val) {
  try { localStorage.setItem(key, val); } catch { /* ignore */ }
}

const S = () => STRINGS[state.lang === "ar" ? "ar" : "en"];
const isRtlLang = () => state.lang === "ar";
const isReduced = () => state.reducedMotion || REDUCED_MQ.matches;

function motion(el, frames, timing) {
  if (!el || typeof el.animate !== "function" || isReduced()) return null;
  return el.animate(frames, { ...timing, fill: "none" });
}

function say(error) {
  const dict = S().errors;
  const code = (error && error.code) || (error && error.message) || "";
  return dict[code] || dict.fallback;
}

function isArabicText(text) {
  return /[\u0600-\u06FF\u0750-\u077F]/.test(String(text || ""));
}

function dateFormatter(style = "long") {
  const locale = state.lang === "ar" ? "ar" : undefined;
  return new Intl.DateTimeFormat(locale, style === "long"
    ? { day: "numeric", month: "long", year: "numeric" }
    : { day: "numeric", month: "short", year: "numeric" });
}

/* ── Theme & Language Engine ──────────────────────────────────────── */

function applyTheme(themeKey) {
  const valid = THEME_META[themeKey] ? themeKey : "black_gold";
  state.theme = valid;
  savePref(THEME_KEY, valid);
  const meta = THEME_META[valid];
  document.documentElement.dataset.theme = valid;
  const tc = $("meta-theme-color");
  if (tc) tc.setAttribute("content", meta.color);
  const cs = $("meta-color-scheme");
  if (cs) cs.setAttribute("content", meta.scheme);
  document.querySelectorAll("[data-theme-choice]").forEach((btn) => {
    const on = btn.dataset.themeChoice === valid;
    btn.classList.toggle("is-active", on);
    btn.setAttribute("aria-checked", String(on));
  });
  paintGrain();
}

function applyDisplayPrefs() {
  document.documentElement.dataset.reducedMotion = String(state.reducedMotion);
  document.documentElement.dataset.systemFont = String(state.systemFont);
  $("settings-rain")?.setAttribute("aria-checked", String(state.rain));
  $("settings-reduced-motion")?.setAttribute("aria-checked", String(state.reducedMotion));
  $("settings-system-font")?.setAttribute("aria-checked", String(state.systemFont));
  $("settings-notif")?.setAttribute("aria-checked", String(state.notificationsEnabled));
  $("settings-reminders")?.setAttribute("aria-checked", String(state.upcomingRemindersEnabled));
  $("settings-updates-notif")?.setAttribute("aria-checked", String(state.updateNotificationsEnabled));
  document.querySelectorAll("[data-rain-intensity]").forEach((btn) => {
    btn.classList.toggle("is-active", btn.dataset.rainIntensity === state.rainIntensity);
  });
  document.querySelectorAll("[data-set-lang]").forEach((btn) => {
    btn.classList.toggle("is-active", btn.dataset.setLang === state.lang);
  });
}

function applyLanguage(lang) {
  const next = lang === "ar" ? "ar" : "en";
  state.lang = next;
  savePref(LANG_KEY, next);
  const dir = next === "ar" ? "rtl" : "ltr";
  document.documentElement.lang = next;
  document.documentElement.dir = dir;
  const s = S();

  document.querySelectorAll("[data-i18n]").forEach((el) => {
    const key = el.dataset.i18n;
    if (typeof s[key] === "string") el.textContent = s[key];
  });
  document.querySelectorAll("[data-i18n-placeholder]").forEach((el) => {
    const key = el.dataset.i18nPlaceholder;
    if (typeof s[key] === "string") el.setAttribute("placeholder", s[key]);
  });
  document.querySelectorAll("[data-action='toggle-lang']").forEach((btn) => {
    btn.setAttribute("aria-label", s.langSwitchLabel);
  });

  $("vault-sort-label").textContent = state.sort === "soonest" ? s.sortSoonest : s.sortLatest;
  updateComposeCounters();
  applyDisplayPrefs();
  if (state.user) {
    $("unlock-hello").textContent = s.welcomeBackName(profileDisplayName(state.user));
  }
  if (!$("view-vault").hidden) {
    render();
    renderTimeline();
    renderInsights();
    updateHeroCountdown();
  }
  if (!$("view-settings").hidden) {
    updateSettingsCounts();
  }
  updateEyeToggleLabels();
  paintInviteState();
}

/* ── Views & Helpers ──────────────────────────────────────────────── */

function show(viewId) {
  resetPasswordEyes();
  for (const id of ["view-auth", "view-signup", "view-unlock", "view-vault", "view-settings"]) {
    const el = $(id);
    const on = id === viewId;
    el.hidden = !on;
    if (on) motion(el, [{ opacity: 0, transform: "translateY(8px)" }, { opacity: 1, transform: "none" }], T_SCREEN);
  }
  window.scrollTo(0, 0);
}

function switchTab(tab) {
  if (tab === "settings") {
    openSettings();
    return;
  }
  state.tab = tab;
  ["vault", "timeline", "insights"].forEach((t) => {
    const el = $(`tab-${t}`);
    if (el) el.hidden = t !== tab;
  });
  document.querySelectorAll("[data-tab]").forEach((btn) => {
    btn.classList.toggle("is-active", btn.dataset.tab === tab);
  });
  if (tab === "vault") render();
  if (tab === "timeline") renderTimeline();
  if (tab === "insights") renderInsights();
}

function bindViewport() {
  const vv = window.visualViewport;
  if (!vv) return;
  const sync = () => {
    document.documentElement.style.setProperty("--vvh", `${Math.round(vv.height)}px`);
    document.documentElement.style.setProperty("--vvt", `${Math.round(vv.offsetTop)}px`);
  };
  sync();
  vv.addEventListener("resize", sync);
  vv.addEventListener("scroll", sync);
}

function setPanel(open) {
  $("panel").classList.toggle("is-open", open);
  document.body.classList.toggle("is-writing", open);
}

function setNote(el, text, isSuccess = false) {
  el.textContent = text || "";
  el.classList.toggle("is-success", Boolean(text && isSuccess));
  if (text) motion(el, [{ opacity: 0, transform: "translateY(-4px)" }, { opacity: 1, transform: "none" }], T_FAST);
}

function busy(button, on, label) {
  if (!button.dataset.origLabel) {
    const span = button.querySelector("span");
    button.dataset.origLabel = span ? span.textContent : button.textContent;
  }
  button.disabled = on;
  button.classList.toggle("btn--loading", on);
  const span = button.querySelector("span");
  if (span) span.textContent = on && label ? label : button.dataset.origLabel;
}

/* ── Boot ─────────────────────────────────────────────────────────── */

async function boot() {
  applyTheme(state.theme);
  applyLanguage(state.lang);
  applyDisplayPrefs();
  bindViewport();
  bindLangButtons();
  bindPasswordEyes();
  bindAuth();
  bindVault();
  bindPanel();
  bindSettings();
  bindShortcuts();

  const invited = inviteFromUrl();
  const token = readToken();
  if (!token) {
    if (invited) {
      show("view-signup");
      $("signup-invite").value = invited;
      paintInviteState();
      $("signup-username").focus();
      return;
    }
    show("view-auth");
    $("login-username").focus();
    return;
  }
  state.token = token;
  try {
    const res = await api.me(token);
    state.user = res.user;
    state.keys = res.keys;
    writeCachedUser(res.user);
    showUnlock();
  } catch (e) {
    writeToken("");
    writeCachedUser(null);
    show("view-auth");
  }
}

function bindLangButtons() {
  document.querySelectorAll("[data-action='toggle-lang']").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const next = state.lang === "ar" ? "en" : "ar";
      applyLanguage(next);
      if (state.token) await pushRemoteSettings({ language: next }).catch(() => {});
    });
  });
}

function buildEyeSvgNode() {
  const ns = "http://www.w3.org/2000/svg";
  const svg = document.createElementNS(ns, "svg");
  svg.setAttribute("viewBox", "0 0 24 24");
  svg.setAttribute("aria-hidden", "true");
  svg.setAttribute("class", "eye-svg");

  const aperture = document.createElementNS(ns, "g");
  aperture.setAttribute("class", "eye-aperture");

  const upper = document.createElementNS(ns, "path");
  upper.setAttribute("class", "eye-lid-upper");
  upper.setAttribute("d", "M 2.2 12 C 5.8 6.4, 18.2 6.4, 21.8 12");

  const lower = document.createElementNS(ns, "path");
  lower.setAttribute("class", "eye-lid-lower");
  lower.setAttribute("d", "M 2.2 12 C 5.8 17.6, 18.2 17.6, 21.8 12");

  const iris = document.createElementNS(ns, "circle");
  iris.setAttribute("class", "eye-iris");
  iris.setAttribute("cx", "12");
  iris.setAttribute("cy", "12");
  iris.setAttribute("r", "3.55");

  aperture.append(upper, lower, iris);

  const lashes = document.createElementNS(ns, "g");
  lashes.setAttribute("class", "eye-lashes");
  for (const [x1, y1, x2, y2] of [
    ["7.4", "14.5", "6.2", "17.4"],
    ["12", "15.2", "12", "18.3"],
    ["16.6", "14.5", "17.8", "17.4"],
  ]) {
    const line = document.createElementNS(ns, "line");
    line.setAttribute("x1", x1);
    line.setAttribute("y1", y1);
    line.setAttribute("x2", x2);
    line.setAttribute("y2", y2);
    lashes.appendChild(line);
  }

  svg.append(aperture, lashes);
  return svg;
}

function updateEyeToggleLabels() {
  const s = S();
  document.querySelectorAll(".eye-toggle").forEach((btn) => {
    const isOpen = btn.classList.contains("is-open");
    btn.setAttribute("aria-pressed", String(isOpen));
    btn.setAttribute("aria-label", isOpen ? s.hidePassword : s.showPassword);
  });
}

function resetPasswordEyes() {
  document.querySelectorAll(".eye-toggle").forEach((btn) => {
    const input = $(btn.dataset.eyeFor);
    if (input) input.type = "password";
    btn.classList.remove("is-open");
  });
  updateEyeToggleLabels();
}

function bindPasswordEyes() {
  document.querySelectorAll(".eye-toggle").forEach((btn) => {
    if (!btn.querySelector("svg")) {
      btn.appendChild(buildEyeSvgNode());
    }
    btn.addEventListener("click", () => {
      const input = $(btn.dataset.eyeFor);
      if (!input) return;
      const nextOpen = input.type === "password";
      input.type = nextOpen ? "text" : "password";
      btn.classList.toggle("is-open", nextOpen);
      updateEyeToggleLabels();
    });
  });
  updateEyeToggleLabels();
}

function showUnlock() {
  const name = profileDisplayName(state.user);
  $("unlock-hello").textContent = S().welcomeBackName(name);
  show("view-unlock");
  $("unlock-password").value = "";
  setNote($("unlock-note"), "");
  $("unlock-password").focus();
}

/* ── Auth ─────────────────────────────────────────────────────────── */

function bindAuth() {
  $("form-login").addEventListener("submit", onLogin);
  $("form-signup").addEventListener("submit", onSignup);
  $("form-unlock").addEventListener("submit", onUnlock);
  $("go-signup").addEventListener("click", () => {
    setNote($("login-note"), "");
    setNote($("signup-note"), "");
    show("view-signup");
    $("signup-invite").focus();
  });
  $("go-login").addEventListener("click", () => {
    setNote($("signup-note"), "");
    setNote($("login-note"), "");
    show("view-auth");
    $("login-username").focus();
  });
  $("unlock-switch").addEventListener("click", async () => {
    await api.logout(state.token).catch(() => {});
    forget();
    show("view-auth");
  });
  bindInviteKey();
  bindLiveValidation();
}

function paintInviteState() {
  const input = $("signup-invite");
  const keyEl = $("key");
  const stateEl = $("key-state");
  const hint = $("key-hint");
  if (!input || !keyEl || !stateEl || !hint) return;
  const s = S();
  const value = input.value.trim().toUpperCase();
  const full = value.replace(/-/g, "").length >= 10;
  const ok = INVITE_SHAPE.test(value);
  keyEl.classList.toggle("is-valid", ok);
  keyEl.classList.toggle("is-error", full && !ok);
  stateEl.textContent = ok ? s.inviteReady : full ? s.inviteCheck : value ? s.inviteAlmost : s.inviteWaiting;
  hint.textContent = full && !ok ? s.inviteHintBad : "";
  hint.classList.toggle("is-error", full && !ok);
}

// "fm 7k3q 9wxd", "7K3Q9WXD" and "FM-7K3Q-9WXD" all become FM-7K3Q-9WXD.
function formatInvite(raw) {
  let v = String(raw || "").toUpperCase().replace(/[^A-Z0-9]/g, "");
  if (v.length <= 2) return v;
  if (v.startsWith("FM")) v = v.slice(2);
  const body = v.slice(0, 8);
  const parts = ["FM"];
  if (body.length) parts.push(body.slice(0, 4));
  if (body.length > 4) parts.push(body.slice(4));
  return parts.join("-");
}

// A join link is /join/<code>, which lands here as ?invite=<code>. The code is
// applied to the signup form and taken out of the address bar, so it is not
// left in the URL, in history, or in a referrer.
function inviteFromUrl() {
  let url;
  try {
    url = new URL(window.location.href);
  } catch (e) {
    return "";
  }
  const raw = url.searchParams.get("invite");
  if (!raw) return "";
  url.searchParams.delete("invite");
  const query = url.searchParams.toString();
  try {
    window.history.replaceState({}, "", url.pathname + (query ? `?${query}` : "") + url.hash);
  } catch (e) {
    // A browser that refuses replaceState still gets the code in the field.
  }
  const formatted = formatInvite(raw);
  return INVITE_SHAPE.test(formatted) ? formatted : "";
}

function bindInviteKey() {
  const input = $("signup-invite");
  const format = formatInvite;
  input.addEventListener("input", () => {
    const atEnd = input.selectionStart === input.value.length;
    const next = format(input.value);
    if (next !== input.value) {
      input.value = next;
      if (atEnd) input.setSelectionRange(next.length, next.length);
    }
    paintInviteState();
  });
  input.addEventListener("blur", paintInviteState);
  paintInviteState();
}

function bindLiveValidation() {
  const rules = {
    "signup-username": (v) => (/^[a-z0-9][a-z0-9._-]{2,31}$/.test(v.trim().toLowerCase()) ? "" : S().usernameRule),
    "signup-password": (v) => (v.length >= 8 ? "" : S().passwordRule),
  };
  for (const [id, rule] of Object.entries(rules)) {
    const input = $(id);
    const hint = document.createElement("span");
    hint.className = "field__hint";
    hint.setAttribute("aria-live", "polite");
    input.closest(".field").append(hint);
    const check = () => {
      const problem = input.value.trim() ? rule(input.value) : "";
      hint.textContent = problem;
      input.closest(".field").classList.toggle("is-error", Boolean(problem));
    };
    input.addEventListener("input", check);
    input.addEventListener("blur", check);
  }
}

async function unlockWith(password, keys) {
  const username = String(state.user.username || "").toLowerCase();
  if (keys && keys.envelope) {
    state.keys = keys;
    state.mek = await openEnvelope(keys.envelope, password, username);
    return;
  }
  const fresh = await api.me(state.token);
  if (fresh.keys && fresh.keys.envelope) {
    state.keys = fresh.keys;
    state.mek = await openEnvelope(fresh.keys.envelope, password, username);
    return;
  }
  const mek = newMek();
  const envelope = await createEnvelope(password, username, mek);
  await api.putKeys(state.token, password, envelope);
  state.keys = { version: 1, envelope };
  state.mek = mek;
}

async function onLogin(event) {
  event.preventDefault();
  if (state.busy) return;
  const button = $("login-submit");
  const username = $("login-username").value.trim();
  const password = $("login-password").value;
  if (!username || !password) return setNote($("login-note"), S().authNeedBoth);
  state.busy = true;
  busy(button, true, S().opening);
  setNote($("login-note"), "");
  try {
    const res = await api.login(username, password);
    state.token = res.token;
    state.user = res.user;
    writeToken(res.token);
    writeCachedUser(res.user);
    await unlockWith(password, res.keys);
    enterVault();
  } catch (e) {
    setNote($("login-note"), e instanceof KdfUnsupported ? S().authArgonUnsupported : say(e));
  } finally {
    state.busy = false;
    busy(button, false, "");
  }
}


/* ── Passkeys ─────────────────────────────────────────────────────── */

const pkSupported = !!(window.PublicKeyCredential && navigator.credentials && navigator.credentials.create && navigator.credentials.get);
const pkB64 = (buf) => {
  const b = new Uint8Array(buf);
  let s = "";
  for (let i = 0; i < b.length; i++) s += String.fromCharCode(b[i]);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
};
const pkUnb64 = (v) => {
  const s = String(v).replace(/-/g, "+").replace(/_/g, "/");
  const p = s.length % 4 ? s + "=".repeat(4 - (s.length % 4)) : s;
  const bin = atob(p);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
};

if (pkSupported) $("login-passkey").hidden = false;

$("login-passkey").addEventListener("click", async () => {
  const note = $("login-note");
  const button = $("login-passkey");
  setNote(note, "");
  button.disabled = true;
  try {
    const options = await api.passkeyLoginOptions($("login-username").value.trim());
    const pk = options.publicKey;
    pk.challenge = pkUnb64(pk.challenge);
    pk.allowCredentials = (pk.allowCredentials || []).map((c) => ({ type: c.type, id: pkUnb64(c.id) }));
    const assertion = await navigator.credentials.get({ publicKey: pk });
    const response = assertion.response;
    const result = await api.passkeyLoginVerify({
      challengeId: options.challengeId,
      credentialId: pkB64(assertion.rawId),
      clientDataJSON: pkB64(response.clientDataJSON),
      authenticatorData: pkB64(response.authenticatorData),
      signature: pkB64(response.signature),
    });
    state.token = result.token;
    state.user = result.user;
    writeToken(result.token);
    writeCachedUser(result.user);
    state.keys = result.keys;
    // The password is what unwraps the vault key in this browser, so the passkey
    // gets you in and the password opens the vault itself.
    showUnlock();
    setNote($("unlock-note"), S().passkeyVaultNote);
  } catch (e) {
    const code = e && e.code;
    setNote(note, code === "passkey_unknown" || code === "challenge_expired" ? S().passkeyNote : S().passkeyFailed);
  } finally {
    button.disabled = false;
  }
});

async function loadPasskeys() {
  const box = $("passkey-list");
  if (!box) return;
  box.textContent = "";
  try {
    const res = await api.passkeys(state.token);
    const items = res.passkeys || [];
    if (!items.length) {
      box.textContent = S().passkeyNone;
      return;
    }
    for (const item of items) {
      const row = document.createElement("div");
      row.className = "field";
      const label = document.createElement("span");
      label.className = "field__label";
      label.textContent = item.label || "passkey";
      const remove = document.createElement("button");
      remove.type = "button";
      remove.className = "btn btn--ghost";
      remove.textContent = S().passkeyRemove;
      remove.addEventListener("click", async () => {
        if (!confirm(S().passkeyConfirmRemove)) return;
        try { await api.removePasskey(state.token, item.id); loadPasskeys(); } catch (e) { /* ignore */ }
      });
      row.appendChild(label);
      row.appendChild(remove);
      box.appendChild(row);
    }
  } catch (e) {
    box.textContent = S().passkeyNone;
  }
}

$("passkey-add").addEventListener("click", async () => {
  const button = $("passkey-add");
  const note = $("passkey-note");
  setNote(note, "");
  if (!pkSupported) return;
  button.disabled = true;
  try {
    const options = await api.passkeyRegisterOptions(state.token);
    const pk = options.publicKey;
    pk.challenge = pkUnb64(pk.challenge);
    pk.user = { id: pkUnb64(pk.user.id), name: pk.user.name, displayName: pk.user.displayName };
    pk.excludeCredentials = (pk.excludeCredentials || []).map((c) => ({ type: c.type, id: pkUnb64(c.id) }));
    const credential = await navigator.credentials.create({ publicKey: pk });
    const response = credential.response;
    const spki = response.getPublicKey ? response.getPublicKey() : null;
    if (!spki) throw new Error("no public key");
    await api.passkeyRegisterVerify(state.token, {
      challengeId: options.challengeId,
      credentialId: pkB64(credential.rawId),
      clientDataJSON: pkB64(response.clientDataJSON),
      authenticatorData: pkB64(response.getAuthenticatorData ? response.getAuthenticatorData() : response.authenticatorData),
      publicKey: pkB64(spki),
      alg: response.getPublicKeyAlgorithm ? response.getPublicKeyAlgorithm() : -7,
      label: (navigator.platform || "device").slice(0, 40),
    });
    setNote(note, S().passkeyAdded);
    loadPasskeys();
  } catch (e) {
    setNote(note, S().passkeyFailed);
  } finally {
    button.disabled = false;
  }
});

async function onSignup(event) {
  event.preventDefault();
  if (state.busy) return;
  const button = $("signup-submit");
  const username = $("signup-username").value.trim();
  const password = $("signup-password").value;
  const inviteCode = $("signup-invite").value.trim();
  if (!username || !password || !inviteCode) return setNote($("signup-note"), S().authNeedAllSignup);
  if (password.length < 8 || password.toLowerCase() === username.toLowerCase()) {
    return setNote($("signup-note"), S().authWeakPass);
  }
  state.busy = true;
  busy(button, true, S().sealing);
  setNote($("signup-note"), "");
  try {
    const mek = newMek();
    const envelope = await createEnvelope(password, username.toLowerCase(), mek);
    const res = await api.signup({ username, password, inviteCode, keyEnvelope: envelope });
    state.token = res.token;
    state.user = res.user;
    state.keys = { version: 1, envelope };
    state.mek = mek;
    writeToken(res.token);
    writeCachedUser(res.user);
    $("signup-password").value = "";
    $("signup-invite").value = "";
    paintInviteState();
    toast(S().vaultOpenedToast);
    enterVault();
  } catch (e) {
    setNote($("signup-note"), say(e));
  } finally {
    state.busy = false;
    busy(button, false, "");
  }
}

async function onUnlock(event) {
  event.preventDefault();
  if (state.busy) return;
  const button = $("unlock-submit");
  const password = $("unlock-password").value;
  if (!password) return setNote($("unlock-note"), S().authEnterPass);
  state.busy = true;
  busy(button, true, S().opening);
  setNote($("unlock-note"), "");
  try {
    await unlockWith(password, state.keys);
    enterVault();
  } catch (e) {
    if (e instanceof KdfUnsupported) setNote($("unlock-note"), S().authArgonUnsupported);
    else if (e instanceof ApiError) setNote($("unlock-note"), say(e));
    else setNote($("unlock-note"), S().authWrongPass);
  } finally {
    state.busy = false;
    busy(button, false, "");
  }
}

function forget() {
  clearInterval(state.countdownTimer);
  state.countdownTimer = 0;
  state.token = "";
  state.user = null;
  state.keys = null;
  state.mek = null;
  state.letters = [];
  state.loaded.clear();
  state.settings = {};
  state.settingsVersion = 0;
  state.readerLetter = null;
  revokeReaderAudio();
  writeToken("");
  writeCachedUser(null);
}

function revokeReaderAudio() {
  const audio = $("reader-audio");
  if (audio) {
    audio.pause();
    audio.removeAttribute("src");
    audio.hidden = true;
  }
  if (state.readerAudioUrl) {
    URL.revokeObjectURL(state.readerAudioUrl);
    state.readerAudioUrl = "";
  }
}

/* ── Remote Settings & Avatar Sync ────────────────────────────────── */

function safeAvatarUrl(raw) {
  if (typeof raw !== "string") return "";
  const trimmed = raw.trim();
  if (!trimmed || trimmed.length > MAX_AVATAR_DATA_URL_LEN) return "";
  return AVATAR_DATA_URL_RE.test(trimmed) ? trimmed : "";
}

function profileDisplayName(user = state.user) {
  const synced = state.settings && typeof state.settings.profileName === "string"
    ? state.settings.profileName.trim()
    : "";
  if (synced) return synced;
  const fallback = user || readCachedUser() || {};
  return fallback.displayName || fallback.username || "—";
}

function paintAvatar(el, user) {
  if (!el) return;
  const src = safeAvatarUrl(state.settings && state.settings.profileAvatar);
  const label = profileDisplayName(user);
  const initial = String(label === "—" ? "F" : label).trim().charAt(0).toUpperCase();
  el.replaceChildren();
  if (src) {
    const img = document.createElement("img");
    img.src = src;
    img.alt = label || "Profile";
    el.append(img);
  } else {
    el.textContent = initial;
  }
}

function syncAvatarViews() {
  const user = state.user || readCachedUser() || {};
  paintAvatar($("account-initial"), user);
  paintAvatar($("settings-initial"), user);
  const removeBtn = $("settings-avatar-remove");
  if (removeBtn) removeBtn.hidden = !safeAvatarUrl(state.settings && state.settings.profileAvatar);
}

function syncProfileViews() {
  const user = state.user || readCachedUser() || {};
  const display = profileDisplayName(user);
  const handle = user.username ? `@${user.username}` : "@—";
  const accName = $("account-name");
  if (accName) accName.textContent = display;
  const accUser = $("account-username");
  if (accUser) accUser.textContent = handle;
  const setName = $("settings-name");
  if (setName) setName.textContent = display;
  const setUser = $("settings-username");
  if (setUser) setUser.textContent = handle;
  const unlockHello = $("unlock-hello");
  if (unlockHello && state.user) unlockHello.textContent = S().welcomeBackName(display);

  const nameInput = $("settings-profile-name");
  if (nameInput && document.activeElement !== nameInput) {
    nameInput.value = (state.settings && typeof state.settings.profileName === "string")
      ? state.settings.profileName
      : (user.displayName || "");
  }
  const bioInput = $("settings-profile-bio");
  if (bioInput && document.activeElement !== bioInput) {
    bioInput.value = (state.settings && typeof state.settings.profileBio === "string")
      ? state.settings.profileBio
      : "";
  }
  syncAvatarViews();
}

function applyRemoteSettings(obj) {
  if (!obj || typeof obj !== "object") return;
  if (obj.theme && THEME_META[obj.theme]) applyTheme(obj.theme);
  if (obj.language === "ar" || obj.language === "en") applyLanguage(obj.language);
  if (typeof obj.goldenRainEnabled === "boolean") {
    state.rain = obj.goldenRainEnabled;
    savePref(RAIN_KEY, state.rain ? "on" : "off");
  }
  if (obj.rainIntensity && RAIN_FACTORS[obj.rainIntensity]) {
    state.rainIntensity = obj.rainIntensity;
    savePref(RAIN_INTENSITY_KEY, state.rainIntensity);
  }
  if (typeof obj.reducedMotion === "boolean") {
    state.reducedMotion = obj.reducedMotion;
    savePref(REDUCED_KEY, state.reducedMotion ? "on" : "off");
  }
  if (typeof obj.useSystemFont === "boolean") {
    state.systemFont = obj.useSystemFont;
    savePref(SYSFONT_KEY, state.systemFont ? "on" : "off");
  }
  if (typeof obj.notificationsEnabled === "boolean") state.notificationsEnabled = obj.notificationsEnabled;
  if (typeof obj.upcomingRemindersEnabled === "boolean") state.upcomingRemindersEnabled = obj.upcomingRemindersEnabled;
  if (typeof obj.updateNotificationsEnabled === "boolean") state.updateNotificationsEnabled = obj.updateNotificationsEnabled;
  applyDisplayPrefs();
  syncProfileViews();
}

async function loadRemoteSettings() {
  if (!state.token) return;
  try {
    const res = await api.getSettings(state.token);
    state.settings = (res && res.settings && typeof res.settings === "object") ? res.settings : {};
    state.settingsVersion = Number.isInteger(res && res.version) ? res.version : 0;
    applyRemoteSettings(state.settings);
  } catch { /* stay responsive offline */ }
}

async function pushRemoteSettings(patch) {
  if (!state.token) return;
  const pill = $("settings-sync-pill");
  if (pill) pill.textContent = S().syncingSettings;
  const attempt = async () => {
    const next = { ...(state.settings || {}), ...patch };
    const byteLen = new TextEncoder().encode(JSON.stringify(next)).length;
    if (byteLen > 8192) throw new Error("payload_too_large");
    const res = await api.putSettings(state.token, next, state.settingsVersion);
    state.settings = next;
    state.settingsVersion = Number.isInteger(res && res.version) ? res.version : state.settingsVersion + 1;
  };
  try {
    await attempt();
  } catch (e) {
    if (e && e.code === "settings_conflict") {
      await loadRemoteSettings();
      await attempt();
    } else {
      throw e;
    }
  } finally {
    if (pill) pill.textContent = S().syncedBadge;
  }
}

async function compressAvatarFile(file) {
  const url = URL.createObjectURL(file);
  try {
    const img = await new Promise((resolve, reject) => {
      const el = new Image();
      el.onload = () => resolve(el);
      el.onerror = reject;
      el.src = url;
    });
    const side = Math.min(img.naturalWidth || img.width, img.naturalHeight || img.height);
    const sx = Math.max(0, Math.floor(((img.naturalWidth || img.width) - side) / 2));
    const sy = Math.max(0, Math.floor(((img.naturalHeight || img.height) - side) / 2));
    const canvas = document.createElement("canvas");
    const ctx = canvas.getContext("2d");
    const steps = [[160, 0.78], [144, 0.70], [128, 0.62], [112, 0.54], [96, 0.46], [80, 0.38], [64, 0.32], [56, 0.26]];
    let out = "";
    for (const [dim, q] of steps) {
      canvas.width = dim;
      canvas.height = dim;
      ctx.clearRect(0, 0, dim, dim);
      ctx.drawImage(img, sx, sy, side, side, 0, 0, dim, dim);
      out = canvas.toDataURL("image/jpeg", q);
      if (out.length <= 6000) return out;
    }
    return out.length <= 6000 ? out : "";
  } finally {
    URL.revokeObjectURL(url);
  }
}

/* ── Enter Vault ──────────────────────────────────────────────────── */

function enterVault() {
  $("unlock-password").value = "";
  $("login-password").value = "";
  const user = state.user || readCachedUser() || {};
  $("account-name").textContent = profileDisplayName(user);
  $("account-username").textContent = user.username ? `@${user.username}` : "@—";
  syncProfileViews();
  show("view-vault");
  switchTab("vault");
  loadLetters();
  loadRemoteSettings();
  startCountdownTicker();
}

/* ── Vault Controls ───────────────────────────────────────────────── */

function bindVault() {
  $("fab").addEventListener("click", openCompose);
  $("rail-settings").addEventListener("click", openSettings);
  $("rail-refresh").addEventListener("click", async () => {
    const btn = $("rail-refresh");
    btn.classList.add("is-spinning");
    await loadLetters({ quiet: true });
    await loadRemoteSettings();
    btn.classList.remove("is-spinning");
    toast(S().syncedToast);
  });

  document.querySelectorAll("[data-tab]").forEach((btn) => {
    btn.addEventListener("click", () => switchTab(btn.dataset.tab));
  });

  $("vault-search").addEventListener("input", (event) => {
    state.search = event.target.value.trim().toLowerCase();
    render();
  });

  $("vault-sort-btn").addEventListener("click", () => {
    state.sort = state.sort === "soonest" ? "latest" : "soonest";
    $("vault-sort-label").textContent = state.sort === "soonest" ? S().sortSoonest : S().sortLatest;
    render();
  });

  $("signout").addEventListener("click", () => {
    confirmDialog({
      title: S().signOutConfirmTitle,
      body: S().signOutConfirmBody,
      confirm: S().signOut,
      onConfirm: async () => {
        await api.logout(state.token).catch(() => {});
        forget();
        show("view-auth");
      },
    });
  });
}

function bindShortcuts() {
  document.addEventListener("keydown", (event) => {
    if (event.key === "Escape") {
      if (!$("delete-account-scrim").hidden) hideDeleteAccountDialog();
      else if (!$("dialog-scrim").hidden) hideDialog();
      else if ($("panel").classList.contains("is-open")) closePanel();
      return;
    }
    if ($("view-vault").hidden) return;
    const tag = (document.activeElement && document.activeElement.tagName) || "";
    const typing = tag === "INPUT" || tag === "TEXTAREA";
    if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === "k") {
      event.preventDefault();
      switchTab("vault");
      $("vault-search").focus();
      return;
    }
    if (!typing && event.key === "/") {
      event.preventDefault();
      switchTab("vault");
      $("vault-search").focus();
      return;
    }
    if (!typing && event.key.toLowerCase() === "n") {
      event.preventDefault();
      openCompose();
    }
  });
}

/* ── Data Loading ─────────────────────────────────────────────────── */

const isUpcoming = (m) => m.status === "upcoming" || m.deliveryAt > Date.now();
const isVoice = (m) => m.type === "voice";
const isMemoryMsg = (m) => {
  const opened = state.loaded.get(m.id);
  return Boolean(opened && opened.isMemory);
};

async function loadLetters({ quiet = false } = {}) {
  const list = $("letters");
  if (!quiet) {
    list.replaceChildren();
    const loading = document.createElement("p");
    loading.className = "vault__loading";
    loading.textContent = S().openingVault;
    list.append(loading);
  }
  try {
    const res = await api.sync(state.token);
    state.letters = (res.messages || []).filter((m) => !m.deleted && m.status !== "deleted");
    render();
    updateHeroCountdown();
    await hydrateDelivered();
    renderTimeline();
    renderInsights();
  } catch (e) {
    if (e.code === "unauthorized") {
      forget();
      show("view-auth");
      return;
    }
    list.replaceChildren();
    const note = document.createElement("p");
    note.className = "vault__loading";
    note.textContent = say(e);
    list.append(note);
  }
}

async function hydrateDelivered() {
  const pending = state.letters.filter((m) => !isVoice(m) && !isUpcoming(m) && !state.loaded.has(m.id));
  if (!pending.length) return;
  await Promise.allSettled(
    pending.map(async (m) => {
      const res = await api.message(state.token, m.id);
      if (res && res.text && res.text.enc) {
        const opened = await openText(state.mek, m.id, state.user.id, res.text.enc);
        state.loaded.set(m.id, opened);
      }
    })
  );
  render();
}

/* ── Hero Live Countdown ──────────────────────────────────────────── */

function startCountdownTicker() {
  clearInterval(state.countdownTimer);
  state.countdownTimer = setInterval(() => {
    if (!$("view-vault").hidden && state.tab === "vault") updateHeroCountdown();
  }, 1000);
}

function updateHeroCountdown() {
  const hero = $("hero-card");
  if (!hero) return;
  const upcoming = state.letters.filter(isUpcoming).sort((a, b) => a.deliveryAt - b.deliveryAt);
  if (!upcoming.length) {
    hero.hidden = true;
    return;
  }
  const next = upcoming[0];
  const now = Date.now();
  const rem = Math.max(0, next.deliveryAt - now);
  const days = Math.floor(rem / 86400000);
  const hours = Math.floor((rem % 86400000) / 3600000);
  const mins = Math.floor((rem % 3600000) / 60000);
  const secs = Math.floor((rem % 60000) / 1000);

  hero.hidden = false;
  $("cd-days").textContent = String(days).padStart(2, "0");
  $("cd-hours").textContent = String(hours).padStart(2, "0");
  $("cd-mins").textContent = String(mins).padStart(2, "0");
  $("cd-secs").textContent = String(secs).padStart(2, "0");

  const span = Math.max(1, next.deliveryAt - next.createdAt);
  const pct = Math.min(100, Math.max(0, Math.round(((now - next.createdAt) / span) * 1000) / 10));
  $("hero-progress-fill").style.width = `${pct}%`;
  const s = S();
  $("hero-meta").textContent = `${s.heroOpensOn(dateFormatter("long").format(next.deliveryAt))} · ${s.heroElapsed(Math.round(pct))}`;
}

/* ── Filters & Rendering ──────────────────────────────────────────── */

function renderFilterGroup(container, rows) {
  if (!container) return;
  container.replaceChildren();
  for (const [key, label, count] of rows) {
    const button = document.createElement("button");
    button.type = "button";
    button.className = `chip${state.filter === key ? " is-active" : ""}`;
    const spanLabel = document.createElement("span");
    spanLabel.textContent = label;
    const spanCount = document.createElement("span");
    spanCount.className = "chip__n";
    spanCount.textContent = String(count);
    button.append(spanLabel, spanCount);
    button.addEventListener("click", () => {
      state.filter = key;
      render();
    });
    container.append(button);
  }
}

function render() {
  const s = S();
  const upcomingAll = state.letters.filter(isUpcoming);
  const deliveredAll = state.letters.filter((m) => !isUpcoming(m));
  const memoriesAll = state.letters.filter(isMemoryMsg);
  const voiceAll = state.letters.filter(isVoice);

  const sub = upcomingAll.length && deliveredAll.length
    ? s.subMixed(upcomingAll.length, deliveredAll.length)
    : upcomingAll.length
      ? s.subSealed(upcomingAll.length)
      : deliveredAll.length
        ? s.subOpened(deliveredAll.length)
        : "";
  $("vault-sub").textContent = sub;
  $("vault-sub").hidden = !sub;

  const rows = [
    ["all", s.filterAll, state.letters.length],
    ["upcoming", s.filterUpcoming, upcomingAll.length],
    ["delivered", s.filterDelivered, deliveredAll.length],
    ["memories", s.filterMemories, memoriesAll.length],
  ];
  if (voiceAll.length > 0) rows.push(["voice", s.filterVoice, voiceAll.length]);
  renderFilterGroup($("filters"), rows);
  renderFilterGroup($("mobile-filters"), rows);

  let pool = state.letters.slice();
  if (state.filter === "upcoming") pool = upcomingAll.slice();
  else if (state.filter === "delivered") pool = deliveredAll.slice();
  else if (state.filter === "memories") pool = memoriesAll.slice();
  else if (state.filter === "voice") pool = voiceAll.slice();

  if (state.search) {
    pool = pool.filter((m) => {
      const opened = state.loaded.get(m.id);
      if (!opened) return false;
      const haystack = `${opened.title} ${opened.body} ${opened.recipientName || ""}`.toLowerCase();
      return haystack.includes(state.search);
    });
  }

  pool.sort((a, b) => state.sort === "soonest" ? a.deliveryAt - b.deliveryAt : b.deliveryAt - a.deliveryAt);

  const list = $("letters");
  const empty = $("vault-empty");
  empty.hidden = pool.length > 0;
  list.hidden = pool.length === 0;
  if (!pool.length) {
    $("empty-title").textContent = state.search || state.filter !== "all" ? s.noMatches : s.vaultQuiet;
    $("empty-body").textContent = state.search || state.filter !== "all" ? s.noMatchesBody : s.vaultQuietBody;
  }

  list.replaceChildren();
  pool.forEach((letter, idx) => {
    const card = isVoice(letter)
      ? voiceCard(letter)
      : isUpcoming(letter)
        ? sealedCard(letter)
        : openedCard(letter);
    card.style.animationDelay = `${Math.min(idx, 6) * 50}ms`;
    list.append(card);
  });
}

function makeTrashButton(letter) {
  const trash = document.createElement("button");
  trash.type = "button";
  trash.className = "icon-btn card__trash";
  trash.setAttribute("aria-label", S().deleteSealedLabel);
  const mask = document.createElement("span");
  mask.className = "icon-mask icon-mask--trash";
  trash.append(mask);
  trash.addEventListener("click", (e) => {
    e.stopPropagation();
    askDelete(letter);
  });
  return trash;
}

function sealedCard(letter) {
  const s = S();
  const card = document.createElement("article");
  card.className = "card";

  const top = document.createElement("div");
  top.className = "card__top";
  const redacted = document.createElement("div");
  redacted.className = "redacted";
  redacted.setAttribute("aria-label", s.sealedRedactedLabel);
  const seed = hash(letter.id);
  for (const width of [86, 62 + (seed % 18), 44 + (seed % 26)]) {
    const line = document.createElement("i");
    line.style.width = `${width}%`;
    redacted.append(line);
  }
  top.append(redacted, makeTrashButton(letter));
  card.append(top);

  const meta = document.createElement("div");
  meta.className = "card__meta";
  const badges = document.createElement("div");
  badges.className = "card__badges";
  const pill = document.createElement("span");
  pill.className = "pill pill--upcoming";
  pill.textContent = s.sealed;
  badges.append(pill);

  const daysLeft = Math.ceil((letter.deliveryAt - Date.now()) / 86400000);
  const when = document.createElement("span");
  when.className = "card__when";
  const lock = document.createElement("span");
  lock.className = "icon-mask icon-mask--lock";
  const bold = document.createElement("b");
  bold.textContent = dateFormatter("short").format(letter.deliveryAt);
  when.append(lock, bold, ` · ${s.inDays(daysLeft)}`);
  meta.append(badges, when);
  card.append(meta);

  const track = document.createElement("div");
  track.className = "progress";
  track.setAttribute("role", "progressbar");
  track.setAttribute("aria-label", s.sealedProgressLabel);
  const fill = document.createElement("i");
  track.append(fill);
  card.append(track);

  const span = Math.max(1, letter.deliveryAt - letter.createdAt);
  const progress = Math.min(1, Math.max(0, (Date.now() - letter.createdAt) / span));
  requestAnimationFrame(() => { fill.style.width = `${Math.round(progress * 1000) / 10}%`; });
  return card;
}

function voiceCard(letter) {
  const s = S();
  const upcoming = isUpcoming(letter);
  const card = document.createElement("article");
  card.className = "card";

  const top = document.createElement("div");
  top.className = "card__open-top";
  const iconWrap = document.createElement("div");
  iconWrap.className = "card__voice-icon";
  const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
  svg.setAttribute("viewBox", "0 0 24 24");
  const use = document.createElementNS("http://www.w3.org/2000/svg", "use");
  use.setAttribute("href", "#ic-mic");
  svg.append(use);
  iconWrap.append(svg);

  const text = document.createElement("div");
  text.className = "card__open-text";
  const title = document.createElement("h3");
  title.className = "card__title";
  const secs = Math.max(0, Math.round((letter.durationMs || 0) / 1000));
  const mm = Math.floor(secs / 60);
  const ss = String(secs % 60).padStart(2, "0");
  title.textContent = secs > 0 ? `${s.voice} · ${mm}:${ss}` : s.voice;
  const note = document.createElement("p");
  note.className = "card__voice-note";
  note.textContent = upcoming ? s.voiceSealedNote : s.voiceOpenedNote;
  text.append(title, note);
  top.append(iconWrap, text, makeTrashButton(letter));
  card.append(top);

  const meta = document.createElement("div");
  meta.className = "card__open-meta";
  const badge = document.createElement("span");
  badge.className = `pill ${upcoming ? "pill--upcoming" : "pill--voice"}`;
  badge.textContent = upcoming ? s.sealed : s.voice;
  const when = document.createElement("span");
  when.className = "card__when";
  when.textContent = `${upcoming ? s.opensPrefix : s.deliveredPrefix} ${dateFormatter("short").format(letter.deliveryAt)}`;
  meta.append(badge, when);
  card.append(meta);
  if (!upcoming) {
    card.classList.add("card--open");
    card.tabIndex = 0;
    card.setAttribute("role", "button");
    card.addEventListener("click", () => openVoiceLetter(letter));
    card.addEventListener("keydown", (event) => {
      if (event.key === "Enter" || event.key === " ") {
        event.preventDefault();
        openVoiceLetter(letter);
      }
    });
  }
  return card;
}

function openedCard(letter) {
  const s = S();
  const opened = state.loaded.get(letter.id);
  const card = document.createElement("article");
  card.className = "card card--open";
  card.tabIndex = 0;
  card.setAttribute("role", "button");

  const top = document.createElement("div");
  top.className = "card__open-top";
  const icon = document.createElement("span");
  icon.className = "icon-mask icon-mask--envelope";

  const text = document.createElement("div");
  text.className = "card__open-text";
  const title = document.createElement("h3");
  title.className = "card__title";
  title.textContent = (opened && opened.title) || s.defaultLetterTitle;
  if (isArabicText(title.textContent)) title.dir = "rtl";
  text.append(title);

  if (opened && opened.recipientName) {
    const rec = document.createElement("span");
    rec.className = "card__recipient";
    rec.textContent = `${s.toPrefix}: ${opened.recipientName}`;
    text.append(rec);
  }

  const preview = document.createElement("p");
  preview.className = "card__preview";
  preview.textContent = opened ? firstLine(opened.body) : s.openingCard;
  if (isArabicText(preview.textContent)) preview.dir = "rtl";
  text.append(preview);

  top.append(icon, text);
  card.append(top);

  const meta = document.createElement("div");
  meta.className = "card__open-meta";
  const badges = document.createElement("div");
  badges.className = "card__badges";
  const openBadge = document.createElement("span");
  openBadge.className = "pill pill--delivered";
  openBadge.textContent = s.delivered;
  badges.append(openBadge);
  if (opened && opened.isMemory) {
    const memBadge = document.createElement("span");
    memBadge.className = "pill pill--memory";
    memBadge.textContent = s.memory;
    badges.append(memBadge);
  }

  const when = document.createElement("span");
  when.className = "card__when";
  when.textContent = `${dateFormatter("short").format(letter.deliveryAt)} · ${s.openAction} ${isRtlLang() ? "←" : "→"}`;
  meta.append(badges, when);
  card.append(meta);

  card.addEventListener("click", () => openLetter(letter));
  card.addEventListener("keydown", (event) => {
    if (event.key === "Enter" || event.key === " ") {
      event.preventDefault();
      openLetter(letter);
    }
  });
  return card;
}

/* ── Timeline ─────────────────────────────────────────────────────── */

function renderTimeline() {
  const container = $("timeline-list");
  if (!container) return;
  const s = S();
  container.replaceChildren();
  if (!state.letters.length) {
    const p = document.createElement("p");
    p.className = "vault__loading";
    p.textContent = s.vaultQuiet;
    container.append(p);
    return;
  }
  const sorted = state.letters.slice().sort((a, b) => b.deliveryAt - a.deliveryAt);
  const groups = new Map();
  const locale = state.lang === "ar" ? "ar" : undefined;
  const monthFmt = new Intl.DateTimeFormat(locale, { month: "long", year: "numeric" });
  for (const m of sorted) {
    const label = monthFmt.format(m.deliveryAt);
    if (!groups.has(label)) groups.set(label, []);
    groups.get(label).push(m);
  }
  for (const [label, items] of groups.entries()) {
    const group = document.createElement("div");
    group.className = "tl-group";
    const head = document.createElement("h2");
    head.className = "tl-group__label";
    head.textContent = label;
    const list = document.createElement("div");
    list.className = "tl-items";
    for (const m of items) {
      const opened = state.loaded.get(m.id);
      const upcoming = isUpcoming(m);
      const row = document.createElement("div");
      row.className = `tl-item${upcoming ? "" : " is-open"}`;
      const copy = document.createElement("div");
      copy.className = "tl-item__copy";
      const title = document.createElement("span");
      title.className = "tl-item__title";
      title.textContent = isVoice(m)
        ? s.voice
        : upcoming
          ? s.sealed
          : ((opened && opened.title) || s.defaultLetterTitle);
      const meta = document.createElement("span");
      meta.className = "tl-item__meta";
      meta.textContent = dateFormatter("short").format(m.deliveryAt);
      copy.append(title, meta);
      const pill = document.createElement("span");
      pill.className = `pill ${upcoming ? "pill--upcoming" : isVoice(m) ? "pill--voice" : "pill--delivered"}`;
      pill.textContent = upcoming ? s.sealed : s.delivered;
      row.append(copy, pill);
      if (!upcoming && !isVoice(m)) {
        row.addEventListener("click", () => openLetter(m));
      }
      list.append(row);
    }
    group.append(head, list);
    container.append(group);
  }
}

/* ── Insights ─────────────────────────────────────────────────────── */

function renderInsights() {
  const grid = $("stats-grid");
  const bar = $("balance-bar");
  const legend = $("balance-legend");
  if (!grid || !bar || !legend) return;
  const s = S();

  const total = state.letters.length;
  const sealed = state.letters.filter(isUpcoming).length;
  const opened = total - sealed;
  const memories = state.letters.filter(isMemoryMsg).length;
  const voice = state.letters.filter(isVoice).length;

  let words = 0;
  for (const [, val] of state.loaded.entries()) {
    words += countWords(val.body);
  }
  const longestSpan = state.letters.reduce((max, m) => Math.max(max, m.deliveryAt - m.createdAt), 0);
  const nextUpcoming = state.letters.filter(isUpcoming).sort((a, b) => a.deliveryAt - b.deliveryAt)[0];

  const cards = [
    [total, s.statTotal, true],
    [sealed, s.statSealed, false],
    [opened, s.statDelivered, false],
    [memories, s.statMemories, false],
    [voice, s.statVoice, false],
    [words.toLocaleString(state.lang === "ar" ? "ar" : undefined), s.statWords, false],
    [longestSpan > 0 ? formatSpan(longestSpan) : s.statNone, s.statLongest, false],
    [nextUpcoming ? dateFormatter("short").format(nextUpcoming.deliveryAt) : s.statNone, s.statNext, false],
  ];

  grid.replaceChildren();
  for (const [val, label, accent] of cards) {
    const c = document.createElement("div");
    c.className = `stat-card${accent ? " stat-card--accent" : ""}`;
    const vEl = document.createElement("strong");
    vEl.className = "stat-card__value";
    vEl.textContent = String(val);
    const lEl = document.createElement("span");
    lEl.className = "stat-card__label";
    lEl.textContent = label;
    c.append(vEl, lEl);
    grid.append(c);
  }

  bar.replaceChildren();
  legend.replaceChildren();
  const safeTotal = Math.max(1, sealed + opened + voice);
  const segs = [
    ["balance-seg--sealed", sealed, s.filterUpcoming],
    ["balance-seg--opened", Math.max(0, opened - voice), s.filterDelivered],
    ["balance-seg--voice", voice, s.filterVoice],
  ];
  for (const [cls, count, label] of segs) {
    if (count <= 0) continue;
    const seg = document.createElement("div");
    seg.className = `balance-seg ${cls}`;
    seg.style.width = `${(count / safeTotal) * 100}%`;
    bar.append(seg);

    const item = document.createElement("span");
    const dot = document.createElement("i");
    dot.className = cls;
    item.append(dot, `${label}: ${count}`);
    legend.append(item);
  }
}

/* ── Compose & Auto-Saved Local Drafts ────────────────────────────── */

function bindPanel() {
  $("compose-close").addEventListener("click", closePanel);
  $("reader-close").addEventListener("click", closePanel);
  $("form-compose").addEventListener("submit", onSeal);

  const onDraftInput = () => {
    updateComposeCounters();
    saveDraft();
  };
  ["compose-title", "compose-recipient", "compose-body"].forEach((id) => {
    $(id).addEventListener("input", onDraftInput);
  });

  $("compose-body").addEventListener("keydown", (event) => {
    if ((event.ctrlKey || event.metaKey) && event.key === "Enter") {
      event.preventDefault();
      $("form-compose").requestSubmit();
    }
  });

  $("compose-memory").addEventListener("click", () => {
    const next = $("compose-memory").getAttribute("aria-checked") !== "true";
    $("compose-memory").setAttribute("aria-checked", String(next));
    saveDraft();
  });

  $("compose-clear-draft").addEventListener("click", () => {
    clearDraft();
    $("compose-title").value = "";
    $("compose-recipient").value = "";
    $("compose-body").value = "";
    $("compose-memory").setAttribute("aria-checked", "false");
    updateComposeCounters();
    $("compose-draft-status").textContent = "";
    $("compose-clear-draft").hidden = true;
  });

  for (const chip of document.querySelectorAll("#compose-chips .chip")) {
    chip.addEventListener("click", () => {
      let when = new Date();
      if (chip.dataset.preset === "newyear") {
        when = new Date(when.getFullYear() + 1, 0, 1);
      } else {
        when.setMonth(when.getMonth() + Number(chip.dataset.months || 12));
      }
      $("compose-date").value = isoDate(when);
      document.querySelectorAll("#compose-chips .chip").forEach((c) => c.classList.remove("is-active"));
      chip.classList.add("is-active");
    });
  }

  // Reader actions
  $("reader-font-dec").addEventListener("click", () => adjustReaderScale(-0.1));
  $("reader-font-inc").addEventListener("click", () => adjustReaderScale(0.1));
  $("reader-copy").addEventListener("click", copyCurrentLetter);
  $("reader-print").addEventListener("click", () => window.print());
  $("reader-download").addEventListener("click", downloadCurrentLetter);
  $("reader-delete").addEventListener("click", () => {
    if (state.readerLetter) askDelete(state.readerLetter);
  });

  resetDelivery();
  restoreDraft();
}

function adjustReaderScale(delta) {
  state.readerScale = Math.min(1.5, Math.max(0.8, Math.round((state.readerScale + delta) * 10) / 10));
  document.documentElement.style.setProperty("--reader-scale", String(state.readerScale));
}

function updateComposeCounters() {
  const body = $("compose-body").value;
  $("compose-count").textContent = S().charWords(body.length, countWords(body));
}

function saveDraft() {
  const title = $("compose-title").value;
  const recipient = $("compose-recipient").value;
  const body = $("compose-body").value;
  const isMemory = $("compose-memory").getAttribute("aria-checked") === "true";
  if (!title.trim() && !recipient.trim() && !body.trim()) {
    clearDraft();
    $("compose-draft-status").textContent = "";
    $("compose-clear-draft").hidden = true;
    return;
  }
  try {
    localStorage.setItem(DRAFT_KEY, JSON.stringify({ title, recipient, body, isMemory }));
    $("compose-draft-status").textContent = S().draftSaved;
    $("compose-clear-draft").hidden = false;
  } catch { /* ignore */ }
}

function restoreDraft() {
  try {
    const raw = localStorage.getItem(DRAFT_KEY);
    if (!raw) return;
    const d = JSON.parse(raw);
    if (!d || typeof d !== "object") return;
    $("compose-title").value = String(d.title || "");
    $("compose-recipient").value = String(d.recipient || "");
    $("compose-body").value = String(d.body || "");
    $("compose-memory").setAttribute("aria-checked", String(Boolean(d.isMemory)));
    if (d.title || d.recipient || d.body) {
      $("compose-draft-status").textContent = S().draftRestored;
      $("compose-clear-draft").hidden = false;
      updateComposeCounters();
    }
  } catch { /* ignore */ }
}

function clearDraft() {
  try { localStorage.removeItem(DRAFT_KEY); } catch { /* ignore */ }
}

function resetDelivery() {
  const now = new Date();
  $("compose-date").min = isoDate(now);
  $("compose-time").value = "09:00";
  const year = new Date();
  year.setFullYear(year.getFullYear() + 1);
  $("compose-date").value = isoDate(year);
  document.querySelectorAll("#compose-chips .chip").forEach((c) => c.classList.remove("is-active"));
}

function openCompose() {
  showPane("compose");
  setPanel(true);
  setNote($("compose-note"), "");
  updateComposeCounters();
  if (WIDE_MQ.matches) $("compose-title").focus();
  else $("compose-body").focus();
}

function showPane(which) {
  $("panel-compose").hidden = which !== "compose";
  $("panel-reader").hidden = which !== "reader";
}

function closePanel() {
  revokeReaderAudio();
  setPanel(false);
}

async function onSeal(event) {
  event.preventDefault();
  if (state.busy) return;
  const button = $("compose-submit");
  const title = $("compose-title").value.trim();
  const recipientName = $("compose-recipient").value.trim();
  const body = $("compose-body").value.trim();
  const isMemory = $("compose-memory").getAttribute("aria-checked") === "true";
  const date = $("compose-date").value;
  const time = $("compose-time").value || "09:00";
  const deliveryAt = date ? new Date(`${date}T${time}`).getTime() : NaN;

  if (!body) {
    setNote($("compose-note"), S().composeNeedBody);
    return $("compose-body").focus();
  }
  if (!Number.isFinite(deliveryAt) || deliveryAt < Date.now() + 60000) {
    setNote($("compose-note"), S().composeNeedFuture);
    return $("compose-date").focus();
  }

  state.busy = true;
  busy(button, true, S().sealing);
  setNote($("compose-note"), "");
  try {
    const createdAt = Date.now();
    const id = newMessageId(createdAt);
    const payload = { title, body, isMemory };
    if (recipientName) payload.recipientName = recipientName;
    const enc = await sealText(state.mek, id, state.user.id, payload);
    await api.putMessage(state.token, id, {
      v: 1,
      id,
      userId: state.user.id,
      type: "text",
      createdAt,
      deliveryAt,
      enc,
      meta: { clientVersion: "web-2" },
    });
    clearDraft();
    $("compose-title").value = "";
    $("compose-recipient").value = "";
    $("compose-body").value = "";
    $("compose-memory").setAttribute("aria-checked", "false");
    $("compose-draft-status").textContent = "";
    $("compose-clear-draft").hidden = true;
    resetDelivery();
    updateComposeCounters();
    rainBurst(50, $("fab"));
    toast(S().sealedToast);
    setPanel(false);
    await loadLetters({ quiet: true });
  } catch (e) {
    if (e.code === "unauthorized") {
      forget();
      show("view-auth");
      return;
    }
    setNote($("compose-note"), say(e));
  } finally {
    state.busy = false;
    busy(button, false, "");
  }
}

/* ── Reader ───────────────────────────────────────────────────────── */

async function openVoiceLetter(letter) {
  state.readerLetter = letter;
  revokeReaderAudio();
  showPane("reader");
  setPanel(true);
  const s = S();
  const secs = Math.max(0, Math.round((letter.durationMs || 0) / 1000));
  const mm = Math.floor(secs / 60);
  const ss = String(secs % 60).padStart(2, "0");
  $("reader-type").textContent = s.readerVoice;
  $("reader-title").textContent = secs > 0 ? `${s.voice} · ${mm}:${ss}` : s.voice;
  $("reader-body").textContent = s.voiceDecrypting;
  $("reader-recipient").hidden = true;
  $("reader-memory-badge").hidden = true;
  $("reader-copy").hidden = true;
  $("reader-print").hidden = true;
  $("reader-download").hidden = true;
  $("reader-meta").textContent = "";

  try {
    const encrypted = await api.voiceBytes(state.token, letter.id);
    const plain = await openVoice(state.mek, letter.id, state.user.id, encrypted);
    const blob = new Blob([plain], { type: "audio/mp4" });
    state.readerAudioUrl = URL.createObjectURL(blob);
    const audio = $("reader-audio");
    audio.src = state.readerAudioUrl;
    audio.hidden = false;
    $("reader-body").textContent = "";
    const span = formatSpan(Math.max(0, letter.deliveryAt - letter.createdAt));
    $("reader-meta").textContent = `${s.writtenPrefix} ${dateFormatter("long").format(letter.createdAt)} · ${s.deliveredPrefix} ${dateFormatter("long").format(letter.deliveryAt)} · ${s.waitedLabel(span)}`;
    rainBurst(36, $("reader-article"));
  } catch {
    $("reader-body").textContent = s.voicePlayError;
  }
}

async function openLetter(letter) {
  state.readerLetter = letter;
  revokeReaderAudio();
  showPane("reader");
  setPanel(true);
  const s = S();
  $("reader-copy").hidden = false;
  $("reader-print").hidden = false;
  $("reader-download").hidden = false;
  $("reader-title").textContent = "";
  $("reader-body").textContent = s.readerOpening;
  $("reader-meta").textContent = "";
  $("reader-recipient").hidden = true;
  $("reader-memory-badge").hidden = true;
  $("reader-type").textContent = s.readerLetter;

  try {
    if (!state.loaded.has(letter.id)) {
      const res = await api.message(state.token, letter.id);
      const opened = await openText(state.mek, letter.id, state.user.id, res.text.enc);
      state.loaded.set(letter.id, opened);
    }
    const opened = state.loaded.get(letter.id);
    $("reader-title").textContent = opened.title || s.defaultLetterTitle;
    $("reader-body").textContent = opened.body;
    const rtl = isArabicText(`${opened.title} ${opened.body}`);
    $("reader-title").dir = rtl ? "rtl" : "ltr";
    $("reader-body").dir = rtl ? "rtl" : "ltr";
    $("reader-body").classList.toggle("is-rtl", rtl);
    if (opened.recipientName) {
      $("reader-recipient").textContent = `${s.toPrefix}: ${opened.recipientName}`;
      $("reader-recipient").hidden = false;
    }
    if (opened.isMemory) {
      $("reader-memory-badge").hidden = false;
      $("reader-type").textContent = s.readerMemory;
    }
    const span = formatSpan(Math.max(0, letter.deliveryAt - letter.createdAt));
    $("reader-meta").textContent = `${s.writtenPrefix} ${dateFormatter("long").format(letter.createdAt)} · ${s.deliveredPrefix} ${dateFormatter("long").format(letter.deliveryAt)} · ${s.waitedLabel(span)}`;
    rainBurst(42, $("reader-article"));
  } catch (e) {
    $("reader-body").textContent = say(e);
  }
}

async function copyCurrentLetter() {
  const letter = state.readerLetter;
  const opened = letter && state.loaded.get(letter.id);
  if (!opened) return;
  const text = [opened.title, opened.recipientName ? `${S().toPrefix}: ${opened.recipientName}` : "", "", opened.body].filter((x, i) => i === 2 || x).join("\n");
  try {
    await navigator.clipboard.writeText(text);
    toast(S().readerCopied);
  } catch { /* ignore */ }
}

function downloadCurrentLetter() {
  const letter = state.readerLetter;
  const opened = letter && state.loaded.get(letter.id);
  if (!opened) return;
  const s = S();
  const content = [
    opened.title || s.defaultLetterTitle,
    opened.recipientName ? `${s.toPrefix}: ${opened.recipientName}` : "",
    `${s.writtenPrefix}: ${dateFormatter("long").format(letter.createdAt)}`,
    `${s.deliveredPrefix}: ${dateFormatter("long").format(letter.deliveryAt)}`,
    "----------------------------------------",
    "",
    opened.body,
  ].filter((line, idx) => idx >= 4 || line).join("\n");
  const blob = new Blob([content], { type: "text/plain;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `futurity-${(opened.title || "letter").replace(/[^a-z0-9\u0600-\u06FF_-]+/gi, "-").slice(0, 40)}.txt`;
  a.click();
  URL.revokeObjectURL(url);
}

/* ── Settings ─────────────────────────────────────────────────────── */

function bindSettings() {
  $("settings-back").addEventListener("click", () => {
    show("view-vault");
    render();
  });

  // Avatar
  const pickAvatar = () => $("settings-avatar-input").click();
  $("settings-avatar-btn").addEventListener("click", pickAvatar);
  $("settings-avatar-change").addEventListener("click", pickAvatar);
  $("settings-avatar-input").addEventListener("change", async (event) => {
    const file = event.target.files && event.target.files[0];
    event.target.value = "";
    if (!file) return;
    try {
      const dataUrl = await compressAvatarFile(file);
      if (!dataUrl) return toast(S().photoBad);
      await pushRemoteSettings({ profileAvatar: dataUrl });
      syncAvatarViews();
      toast(S().photoSynced);
    } catch (e) {
      toast(say(e));
    }
  });
  $("settings-avatar-remove").addEventListener("click", async () => {
    try {
      await pushRemoteSettings({ profileAvatar: "" });
      syncAvatarViews();
      toast(S().photoRemoved);
    } catch (e) {
      toast(say(e));
    }
  });

  // Synced display name & bio
  $("form-profile").addEventListener("submit", onSaveProfile);

  // Themes
  document.querySelectorAll("[data-theme-choice]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const next = btn.dataset.themeChoice;
      applyTheme(next);
      rainBurst(26, btn);
      await pushRemoteSettings({ theme: next }).catch(() => {});
    });
  });

  // Language segmented
  document.querySelectorAll("[data-set-lang]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const next = btn.dataset.setLang;
      applyLanguage(next);
      await pushRemoteSettings({ language: next }).catch(() => {});
    });
  });

  // Rain & intensity
  $("settings-rain").addEventListener("click", async () => {
    state.rain = !state.rain;
    savePref(RAIN_KEY, state.rain ? "on" : "off");
    applyDisplayPrefs();
    if (state.rain) rainBurst(32, $("settings-rain"));
    await pushRemoteSettings({ goldenRainEnabled: state.rain }).catch(() => {});
  });
  document.querySelectorAll("[data-rain-intensity]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      state.rainIntensity = btn.dataset.rainIntensity;
      savePref(RAIN_INTENSITY_KEY, state.rainIntensity);
      applyDisplayPrefs();
      if (state.rain) rainBurst(36, btn);
      await pushRemoteSettings({ rainIntensity: state.rainIntensity }).catch(() => {});
    });
  });

  // Reduced motion & system font
  $("settings-reduced-motion").addEventListener("click", async () => {
    state.reducedMotion = !state.reducedMotion;
    savePref(REDUCED_KEY, state.reducedMotion ? "on" : "off");
    applyDisplayPrefs();
    await pushRemoteSettings({ reducedMotion: state.reducedMotion }).catch(() => {});
  });
  $("settings-system-font").addEventListener("click", async () => {
    state.systemFont = !state.systemFont;
    savePref(SYSFONT_KEY, state.systemFont ? "on" : "off");
    applyDisplayPrefs();
    await pushRemoteSettings({ useSystemFont: state.systemFont }).catch(() => {});
  });

  // Synced notification toggles
  const bindNotifToggle = (id, key) => {
    $(id).addEventListener("click", async () => {
      state[key] = !state[key];
      applyDisplayPrefs();
      await pushRemoteSettings({ [key]: state[key] }).catch(() => {});
    });
  };
  bindNotifToggle("settings-notif", "notificationsEnabled");
  bindNotifToggle("settings-reminders", "upcomingRemindersEnabled");
  bindNotifToggle("settings-updates-notif", "updateNotificationsEnabled");

  // Change password (client-side envelope re-wrap)
  $("form-password").addEventListener("submit", onChangePassword);
  loadPasskeys();

  // Export JSON backup
  $("settings-export").addEventListener("click", exportOpenedJson);

  // Server health probe
  $("server-test-btn").addEventListener("click", probeServer);

  // Sessions
  $("settings-signout").addEventListener("click", () => $("signout").click());
  $("settings-signout-all").addEventListener("click", () => {
    confirmDialog({
      title: S().signOutAllConfirmTitle,
      body: S().signOutAllConfirmBody,
      confirm: S().signOutAll,
      onConfirm: async () => {
        await api.logout(state.token, true).catch(() => {});
        forget();
        show("view-auth");
      },
    });
  });

  // Real account deletion
  $("settings-delete-account").addEventListener("click", openDeleteAccountDialog);
  $("delete-account-cancel").addEventListener("click", hideDeleteAccountDialog);
  $("delete-account-scrim").addEventListener("click", (e) => {
    if (e.target === $("delete-account-scrim")) hideDeleteAccountDialog();
  });
  $("form-delete-account").addEventListener("submit", onConfirmDeleteAccount);
}

async function onSaveProfile(event) {
  event.preventDefault();
  if (state.busy) return;
  const s = S();
  const button = $("settings-profile-save");
  const note = $("profile-note");
  const profileName = $("settings-profile-name").value.trim().slice(0, 80);
  const profileBio = $("settings-profile-bio").value.trim().slice(0, 200);
  state.busy = true;
  busy(button, true, s.savingProfile);
  setNote(note, "");
  try {
    await pushRemoteSettings({ profileName, profileBio });
    syncProfileViews();
    setNote(note, s.profileSaved, true);
  } catch (e) {
    setNote(note, e && e.message === "payload_too_large" ? s.profileTooLarge : say(e));
  } finally {
    state.busy = false;
    busy(button, false, "");
  }
}

function openDeleteAccountDialog() {
  $("delete-account-password").value = "";
  setNote($("delete-account-note"), "");
  const scrim = $("delete-account-scrim");
  scrim.hidden = false;
  motion(scrim, [{ opacity: 0 }, { opacity: 1 }], T_FAST);
  $("delete-account-password").focus();
}

function hideDeleteAccountDialog() {
  $("delete-account-password").value = "";
  setNote($("delete-account-note"), "");
  $("delete-account-scrim").hidden = true;
}

async function onConfirmDeleteAccount(event) {
  event.preventDefault();
  if (state.busy) return;
  const s = S();
  const password = $("delete-account-password").value;
  const note = $("delete-account-note");
  const button = $("delete-account-confirm");
  if (!password) {
    setNote(note, s.deleteAccountNeedPass);
    $("delete-account-password").focus();
    return;
  }
  state.busy = true;
  busy(button, true, s.deletingAccount);
  setNote(note, "");
  try {
    await api.deleteAccount(state.token, password);
    hideDeleteAccountDialog();
    forget();
    show("view-auth");
    toast(s.deleteAccountDone);
  } catch (e) {
    if (e.code === "unauthorized") {
      hideDeleteAccountDialog();
      forget();
      show("view-auth");
      return;
    }
    setNote(note, say(e));
  } finally {
    state.busy = false;
    busy(button, false, "");
  }
}

function updateSettingsCounts() {
  const sealed = state.letters.filter(isUpcoming).length;
  const voice = state.letters.filter(isVoice).length;
  const opened = Math.max(0, state.letters.length - sealed - voice);
  $("settings-count").textContent = S().lettersSummary(sealed, opened, voice);
}

function openSettings() {
  setNote($("pass-note"), "");
  setNote($("profile-note"), "");
  applyDisplayPrefs();
  syncProfileViews();
  updateSettingsCounts();
  show("view-settings");
  loadRemoteSettings();
  probeServer();
}

async function onChangePassword(event) {
  event.preventDefault();
  if (state.busy) return;
  const s = S();
  const current = $("pass-current").value;
  const next = $("pass-new").value;
  const confirm = $("pass-confirm").value;
  if (!current || !next) return setNote($("pass-note"), s.passNeedBoth);
  if (next !== confirm) return setNote($("pass-note"), s.passMismatch);
  if (next.length < 8 || next.toLowerCase() === String((state.user && state.user.username) || "").toLowerCase()) {
    return setNote($("pass-note"), s.authWeakPass);
  }
  if (!state.mek) return setNote($("pass-note"), s.passChangeNoKey);

  const button = $("pass-submit");
  state.busy = true;
  busy(button, true, s.updatingPassword);
  setNote($("pass-note"), "");
  try {
    const usernameLower = String(state.user.username || "").toLowerCase();
    const envelope = await createEnvelope(next, usernameLower, state.mek);
    await api.changePassword(state.token, current, next, envelope);
    state.keys = { version: ((state.keys && state.keys.version) || 1) + 1, envelope };
    $("pass-current").value = "";
    $("pass-new").value = "";
    $("pass-confirm").value = "";
    setNote($("pass-note"), s.passChanged, true);
    rainBurst(36, button);
  } catch (e) {
    setNote($("pass-note"), say(e));
  } finally {
    state.busy = false;
    busy(button, false, "");
  }
}

async function probeServer() {
  const dot = $("server-dot");
  const text = $("server-status-text");
  const priv = $("server-private-url");
  dot.classList.remove("is-online", "is-offline");
  text.textContent = S().serverChecking;
  try {
    const h = await api.health();
    dot.classList.add("is-online");
    text.textContent = S().serverOnline(h.latencyMs);
    const cfg = await api.config().catch(() => null);
    if (cfg && cfg.privateBaseUrl) {
      priv.textContent = `${S().serverPrivate}: ${cfg.privateBaseUrl}`;
      priv.hidden = false;
    }
  } catch {
    dot.classList.add("is-offline");
    text.textContent = S().serverOffline;
    priv.hidden = true;
  }
}

function exportOpenedJson() {
  const s = S();
  const openedRows = [];
  for (const m of state.letters) {
    if (isUpcoming(m) || isVoice(m)) continue;
    const dec = state.loaded.get(m.id);
    if (!dec) continue;
    openedRows.push({
      id: m.id,
      createdAt: new Date(m.createdAt).toISOString(),
      deliveryAt: new Date(m.deliveryAt).toISOString(),
      title: dec.title,
      recipientName: dec.recipientName || "",
      isMemory: Boolean(dec.isMemory),
      body: dec.body,
    });
  }
  if (!openedRows.length) return toast(s.exportEmpty);
  const blob = new Blob([JSON.stringify({ exportedAt: new Date().toISOString(), count: openedRows.length, letters: openedRows }, null, 2)], {
    type: "application/json;charset=utf-8",
  });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `futurity-vault-backup-${isoDate(new Date())}.json`;
  a.click();
  URL.revokeObjectURL(url);
  toast(s.exportDone);
}

/* ── Delete, Dialog, Toast ────────────────────────────────────────── */

function askDelete(letter) {
  const s = S();
  const upcoming = isUpcoming(letter);
  confirmDialog({
    title: s.deleteTitle,
    body: upcoming ? s.deleteBody(dateFormatter("long").format(letter.deliveryAt)) : s.deleteOpenBody,
    confirm: s.deleteConfirm,
    onConfirm: async () => {
      try {
        await api.deleteMessage(state.token, letter.id);
        state.loaded.delete(letter.id);
        if (state.readerLetter && state.readerLetter.id === letter.id) closePanel();
        toast(s.deletedToast);
        await loadLetters({ quiet: true });
      } catch (e) {
        toast(say(e));
      }
    },
  });
}

let dialogAction = null;
function confirmDialog({ title, body, confirm, onConfirm }) {
  $("dialog-title").textContent = title;
  $("dialog-body").textContent = body;
  $("dialog-cancel").textContent = S().keepIt;
  $("dialog-confirm").textContent = confirm;
  dialogAction = onConfirm;
  const scrim = $("dialog-scrim");
  scrim.hidden = false;
  motion(scrim, [{ opacity: 0 }, { opacity: 1 }], T_FAST);
  $("dialog-confirm").focus();
}

function hideDialog() {
  dialogAction = null;
  $("dialog-scrim").hidden = true;
}

$("dialog-cancel").addEventListener("click", hideDialog);
$("dialog-confirm").addEventListener("click", async () => {
  const action = dialogAction;
  hideDialog();
  if (action) await action();
});
$("dialog-scrim").addEventListener("click", (e) => {
  if (e.target === $("dialog-scrim")) hideDialog();
});

let toastTimer = 0;
function toast(message) {
  const el = $("toast");
  el.textContent = message;
  el.classList.add("is-shown");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.remove("is-shown"), 2600);
}

/* ── Utilities ────────────────────────────────────────────────────── */

const isoDate = (date) => {
  const pad = (n) => String(n).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
};
const firstLine = (body) => String(body || "").replace(/\s+/g, " ").trim().slice(0, 120);
const countWords = (text) => {
  const t = String(text || "").trim();
  return t ? t.split(/\s+/).length : 0;
};
function formatSpan(ms) {
  const s = S();
  const hours = Math.floor(ms / 3600000);
  const days = Math.floor(hours / 24);
  if (days >= 365) return s.durationYears(Math.round(days / 365));
  if (days >= 30) return s.durationMonths(Math.round(days / 30));
  if (days >= 1) return s.durationDays(days);
  if (hours >= 1) return s.durationHours(hours);
  return s.durationSoon;
}
function hash(value) {
  let h = 0;
  for (let i = 0; i < value.length; i += 1) h = (h * 31 + value.charCodeAt(i)) % 100000;
  return h;
}

/* ── Atmosphere: Grain & Theme-Matched Metallic Rain ──────────────── */

function paintGrain() {
  const canvas = $("grain");
  if (!canvas) return;
  const ratio = Math.min(2, window.devicePixelRatio || 1);
  const width = Math.floor(window.innerWidth * ratio);
  const height = Math.floor(window.innerHeight * ratio);
  canvas.width = width;
  canvas.height = height;
  const ctx = canvas.getContext("2d");
  ctx.clearRect(0, 0, width, height);
  const dots = Math.min(3600, Math.round((width * height) / 1000));
  const meta = THEME_META[state.theme] || THEME_META.black_gold;
  ctx.fillStyle = meta.grain;
  for (let i = 0; i < dots; i += 1) {
    ctx.fillRect(Math.random() * width, Math.random() * height, ratio, ratio);
  }
}

function rainBurst(baseCount = 42, origin = null) {
  if (isReduced() || !state.rain) return;
  const factor = RAIN_FACTORS[state.rainIntensity] || 1.0;
  const count = Math.round(baseCount * factor);
  const meta = THEME_META[state.theme] || THEME_META.black_gold;
  const canvas = $("rain");
  const ratio = Math.min(2, window.devicePixelRatio || 1);
  canvas.width = Math.floor(window.innerWidth * ratio);
  canvas.height = Math.floor(window.innerHeight * ratio);
  const ctx = canvas.getContext("2d");
  ctx.scale(ratio, ratio);
  const width = window.innerWidth;
  const height = window.innerHeight;
  const box = origin && origin.isConnected ? origin.getBoundingClientRect() : null;
  const bandLeft = box ? Math.max(0, box.left - 32) : 0;
  const bandRight = box ? Math.min(width, box.right + 32) : width;
  const bandTop = box ? Math.max(0, box.top - 24) : 0;
  const particles = Array.from({ length: count }, () => ({
    x: bandLeft + Math.random() * Math.max(50, bandRight - bandLeft),
    y: bandTop - 10 - Math.random() * 130,
    size: 0.9 + Math.random() * 1.9,
    speed: 90 + Math.random() * 180,
    drift: (Math.random() - 0.5) * 42,
    shade: meta.rain[Math.floor(Math.random() * meta.rain.length)],
    life: 0.6 + Math.random() * 0.55,
  }));
  const started = performance.now();
  const tick = (now) => {
    const elapsed = (now - started) / 1000;
    ctx.clearRect(0, 0, width, height);
    let alive = false;
    for (const p of particles) {
      const y = p.y + p.speed * elapsed;
      if (y > height + 20) continue;
      alive = true;
      const fade = Math.max(0, 1 - elapsed / p.life);
      ctx.globalAlpha = fade * 0.85;
      ctx.fillStyle = p.shade;
      ctx.beginPath();
      ctx.arc(p.x + Math.sin(elapsed * 2 + p.drift) * 6, y, p.size, 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.globalAlpha = 1;
    if (alive && elapsed < 1.8) requestAnimationFrame(tick);
    else ctx.clearRect(0, 0, width, height);
  };
  requestAnimationFrame(tick);
}

window.addEventListener("resize", paintGrain);
boot();
