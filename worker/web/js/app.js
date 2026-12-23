// Futurity web: the vault on the public worker. Sign up with an invite,
// sign in, seal a letter, watch the countdown, open what has arrived.
import { api, ApiError, readToken, writeToken, readCachedUser, writeCachedUser } from "./api.js";
import { createEnvelope, openEnvelope, newMek, sealText, openText, KdfUnsupported } from "./crypto.js";
import { newMessageId } from "./ids.js";

const $ = (id) => document.getElementById(id);

/* ── motion ──────────────────────────────────────────────────────────
   One vocabulary for the whole page, matching the tokens in the css:
   tap for a press, fast for a state flipping, move for something that
   travels, screen for a whole screen. Only transform and opacity are
   animated, so none of this costs a layout. */
const REDUCED = window.matchMedia("(prefers-reduced-motion: reduce)");
const EASE_OUT = "cubic-bezier(0.22, 1, 0.36, 1)";
const EASE_IN_OUT = "cubic-bezier(0.4, 0, 0.2, 1)";
const T_FAST = { duration: 160, easing: EASE_IN_OUT };
const T_MOVE = { duration: 260, easing: EASE_OUT };
const T_SCREEN = { duration: 380, easing: EASE_OUT };
const WIDE = window.matchMedia("(min-width: 1000px)");

function motion(el, frames, timing) {
  if (!el || typeof el.animate !== "function" || REDUCED.matches) return null;
  return el.animate(frames, { ...timing, fill: "none" });
}

// The mark turns a quarter only when something has been sealed: it is the
// vault turning, not a decoration.
function turnMark() {
  const mark = document.querySelector(".rail__brand .mark");
  motion(mark, [
    { transform: "rotate(0deg) scale(1)" },
    { transform: "rotate(90deg) scale(1.06)", offset: 0.7 },
    { transform: "rotate(90deg) scale(1)" },
  ], { duration: 420, easing: EASE_IN_OUT });
}
// The bar is the only way into the composer, so while the drawer is open the
// bar is not on screen at all: one door at a time, never two.
function setPanel(open) {
  $("panel").classList.toggle("is-open", open);
  document.body.classList.toggle("is-writing", open);
}

// A press is answered before the thing it started has finished.
function press(el) {
  motion(el, [{ transform: "scale(1)" }, { transform: "scale(0.986)" }], { duration: 110, easing: EASE_OUT });
}

const reducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

const state = {
  token: "",
  user: null,
  keys: null,
  mek: null,
  letters: [],
  loaded: new Map(),
  filter: "all",
  busy: false,
  cards: new Map(),
  rain: localStorage.getItem("futurity.rain") !== "off",
};

const ERRORS = {
  invalid_credentials: "Invalid username or password.",
  invalid_invite: "That invitation code is not valid.",
  invite_expired: "That invitation has expired.",
  invite_exhausted: "That invitation has already been used.",
  username_taken: "That username is taken.",
  weak_password: "Use at least 8 characters, and not just your username.",
  bad_request: "Something was missing. Check the fields and try again.",
  bad_payload: "The letter could not be sealed. Try again.",
  too_many_attempts: "Too many attempts. Wait a few minutes, then try again.",
  delivery_in_past: "That moment has already passed. Choose a future date.",
  not_editable: "This letter can no longer be changed.",
  message_not_found: "That letter is not in your vault.",
  unauthorized: "Your session has ended. Sign in again.",
  csrf: "Your session ended. Sign in again.",
  network: "No connection. Check your network and try again.",
  internal_error: "Something went wrong on the server. Try again.",
  storage_unavailable: "The vault is busy. Try again in a moment.",
  payload_too_large: "This letter is too long to seal.",
};

const say = (error) => ERRORS[error && error.code] || ERRORS[(error && error.message) || ""] || "Something went wrong. Try again.";

/* ── views ─────────────────────────────────────────────────────────── */

function show(view) {
  for (const id of ["view-auth", "view-signup", "view-unlock", "view-vault", "view-settings"]) {
    const el = $(id);
    const on = id === view;
    el.hidden = !on;
    if (on) motion(el, [{ opacity: 0, transform: "translateY(8px)" }, { opacity: 1, transform: "none" }], T_SCREEN);
  }
  window.scrollTo(0, 0);
  // the bar only has a height while it is on screen; measuring it while the
  // view is hidden would pin it to nothing
  if (view === "view-vault") requestAnimationFrame(growPill);
}

// The on-screen keyboard shrinks the visual viewport but not a fixed sheet, so
// the composer and reader follow the visible height instead of the layout one.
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

function setNote(el, text) {
  if (!text) {
    // a note that clears resolves out instead of blinking away
    if (!el.textContent) return;
    const out = motion(el, [{ opacity: 1 }, { opacity: 0 }], { duration: 110, easing: EASE_OUT });
    if (out) {
      out.onfinish = () => { el.textContent = ""; };
      return;
    }
    el.textContent = "";
    return;
  }
  el.textContent = text;
  motion(el, [{ opacity: 0, transform: "translateY(-4px)" }, { opacity: 1, transform: "none" }], T_FAST);
}

function busy(button, on, label) {
  // keep the markup, not just the words: the primary buttons carry a sun cap
  if (!button.dataset.label) button.dataset.label = button.innerHTML;
  button.disabled = on;
  button.classList.toggle("btn--loading", on);
  button.innerHTML = on && label ? `<span>${label}</span>` : button.dataset.label;
  // the word changes, it does not snap: the same 160ms the rest of the page
  // uses for a state flip
  const face = button.firstElementChild;
  if (face) motion(face, [{ opacity: 0.35 }, { opacity: 1 }], T_FAST);
}

/* ── boot ──────────────────────────────────────────────────────────── */

async function boot() {
  paintGrain();
  bindViewport();
  bindAuth();
  bindVault();
  bindPanel();

  const token = readToken();
  if (!token) {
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

function showUnlock() {
  const name = (state.user && (state.user.displayName || state.user.username)) || "back";
  $("unlock-hello").textContent = `Welcome back, ${name}`;
  show("view-unlock");
  $("unlock-password").value = "";
  setNote($("unlock-note"), "");
  $("unlock-password").focus();
}

/* ── auth ──────────────────────────────────────────────────────────── */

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

// The invitation is the one thing that makes this account possible, so it gets
// its own block and its own state line instead of a fourth input in a column.
const INVITE_SHAPE = /^FM-[0-9A-Z]{4}-[0-9A-Z]{4}$/;

function bindInviteKey() {
  const input = $("signup-invite");
  const key = $("key");
  const state = $("key-state");
  const hint = $("key-hint");
  const rest = "";

  const format = (raw) => {
    let v = raw.toUpperCase().replace(/[^A-Z0-9]/g, "");
    if (v.length <= 2) return v;
    if (v.startsWith("FM")) v = v.slice(2);
    const body = v.slice(0, 8);
    const parts = ["FM"];
    if (body.length) parts.push(body.slice(0, 4));
    if (body.length > 4) parts.push(body.slice(4));
    return parts.join("-");
  };

  const paint = () => {
    const value = input.value.trim().toUpperCase();
    const full = value.replace(/-/g, "").length >= 10;
    const ok = INVITE_SHAPE.test(value);
    key.classList.toggle("is-valid", ok);
    key.classList.toggle("is-error", full && !ok);
    state.textContent = ok ? "Ready" : full ? "Check it" : value ? "Almost" : "Waiting";
    hint.textContent = full && !ok ? "That code is not the right shape. It reads FM-XXXX-XXXX." : rest;
    hint.classList.toggle("is-error", full && !ok);
  };

  input.addEventListener("input", () => {
    const atEnd = input.selectionStart === input.value.length;
    const next = format(input.value);
    if (next !== input.value) {
      input.value = next;
      if (atEnd) input.setSelectionRange(next.length, next.length);
    }
    paint();
  });
  input.addEventListener("blur", paint);
  paint();
}

// Google's mobile form guidance: tell the person what is wrong while they type,
// not after a round trip. Only fields with content are judged.
const LIVE_RULES = {
  "signup-username": (value) =>
    /^[a-z0-9][a-z0-9._-]{2,31}$/.test(value.trim().toLowerCase())
      ? ""
      : "3-32 characters: letters, numbers, dot, dash or underscore.",
  "signup-password": (value) => (value.length >= 8 ? "" : "At least 8 characters."),
};

function bindLiveValidation() {
  for (const [id, rule] of Object.entries(LIVE_RULES)) {
    const input = $(id);
    const hint = document.createElement("span");
    hint.className = "field__hint";
    hint.setAttribute("aria-live", "polite");
    input.closest(".field").append(hint);
    const check = () => {
      const value = input.value;
      const problem = value.trim() ? rule(value) : "";
      hint.textContent = problem;
      input.closest(".field").classList.toggle("is-error", Boolean(problem));
    };
    input.addEventListener("input", check);
    input.addEventListener("blur", check);
  }
}

async function onLogin(event) {
  event.preventDefault();
  const button = $("login-submit");
  if (state.busy) return;
  const username = $("login-username").value.trim();
  const password = $("login-password").value;
  if (!username || !password) {
    setNote($("login-note"), "Please enter both your username and password.");
    return;
  }
  state.busy = true;
  busy(button, true, "Opening…");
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
    setNote($("login-note"), say(e));
  } finally {
    state.busy = false;
    busy(button, false, "");
  }
}

// Derives the KEK from the typed password, unwraps the MEK, and on a fresh
// account builds the envelope once (the app has no signup screen; this is it).
async function unlockWith(password, keys) {
  const username = String(state.user.username || "").toLowerCase();
  if (keys && keys.envelope) {
    state.mek = await openEnvelope(keys.envelope, password, username);
    return;
  }
  const fresh = await api.me(state.token);
  if (fresh.keys && fresh.keys.envelope) {
    state.mek = await openEnvelope(fresh.keys.envelope, password, username);
    return;
  }
  const mek = newMek();
  const envelope = await createEnvelope(password, username, mek);
  await api.putKeys(state.token, password, envelope);
  state.mek = mek;
}

async function onSignup(event) {
  event.preventDefault();
  const button = $("signup-submit");
  if (state.busy) return;
  const username = $("signup-username").value.trim();
  const password = $("signup-password").value;
  const inviteCode = $("signup-invite").value.trim();
  if (!username || !password || !inviteCode) {
    setNote($("signup-note"), "A username, a password and an invitation code are needed.");
    return;
  }
  if (password.length < 8 || password.toLowerCase() === username.toLowerCase()) {
    setNote($("signup-note"), "Use at least 8 characters, and not just your username.");
    return;
  }
  state.busy = true;
  busy(button, true, "Sealing…");
  setNote($("signup-note"), "");
  try {
    const mek = newMek();
    const envelope = await createEnvelope(password, username.toLowerCase(), mek);
    const res = await api.signup({
      username,
      password,
      inviteCode,
      keyEnvelope: envelope,
    });
    state.token = res.token;
    state.user = res.user;
    state.mek = mek;
    writeToken(res.token);
    writeCachedUser(res.user);
    $("signup-password").value = "";
    $("signup-invite").value = "";
    $("key").classList.remove("is-valid", "is-error");
    $("key-state").textContent = "Waiting";
    toast("Your vault is open.");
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
  const button = $("unlock-submit");
  if (state.busy) return;
  const password = $("unlock-password").value;
  if (!password) {
    setNote($("unlock-note"), "Enter your password.");
    return;
  }
  state.busy = true;
  busy(button, true, "Opening…");
  setNote($("unlock-note"), "");
  try {
    await unlockWith(password, state.keys);
    enterVault();
  } catch (e) {
    if (e instanceof KdfUnsupported) {
      setNote($("unlock-note"), "This account's key was made on the phone with Argon2, which this page cannot open yet. Sign in on the app.");
    } else if (e instanceof ApiError) {
      setNote($("unlock-note"), say(e));
    } else {
      setNote($("unlock-note"), "That password does not open this vault.");
    }
  } finally {
    state.busy = false;
    busy(button, false, "");
  }
}

function forget() {
  state.token = "";
  state.user = null;
  state.keys = null;
  state.mek = null;
  state.letters = [];
  state.loaded.clear();
  writeToken("");
  writeCachedUser(null);
}

function enterVault() {
  $("unlock-password").value = "";
  $("login-password").value = "";
  const user = state.user || readCachedUser() || {};
  $("account-name").textContent = user.displayName || user.username || "You";
  $("account-username").textContent = `@${user.username || ""}`;
  $("account-initial").textContent = String(user.displayName || user.username || "F").trim().charAt(0).toUpperCase();
  show("view-vault");
  loadLetters();
}

/* ── the vault ─────────────────────────────────────────────────────── */

const dateFmt = new Intl.DateTimeFormat(undefined, { day: "numeric", month: "long", year: "numeric" });
const shortDate = new Intl.DateTimeFormat(undefined, { day: "numeric", month: "short", year: "numeric" });

function bindVault() {
  // The bar is the page's one write surface: you type in it, and the cap
  // carries what you wrote into the drawer, where the only thing left to
  // decide is when it arrives.
  const pillInput = $("pill-input");
  pillInput.addEventListener("input", growPill);
  pillInput.addEventListener("keydown", (e) => {
    if (e.key === "Enter" && !e.shiftKey && !e.isComposing) {
      e.preventDefault();
      openCompose({ focus: "when" });
    }
  });
  $("pill-send").addEventListener("click", () => openCompose({ focus: "when" }));
  $("pill-title").addEventListener("click", () => openCompose({ focus: "title" }));
  $("rail-settings").addEventListener("click", openSettings);
  $("settings-back").addEventListener("click", () => {
    show("view-vault");
    render();
  });
  // every node on the vine opens the row it stands for; none of them is
  // decoration and none of them lies about what it can do
  for (const row of document.querySelectorAll(".vine__row")) {
    row.addEventListener("click", () => openSettingRow(row.dataset.row));
  }
  $("setting-close").addEventListener("click", closePanel);
  $("signout").addEventListener("click", () => {
    confirmDialog({
      title: "Sign out?",
      body: "Your current session will close. Your letters stay sealed until you return.",
      confirm: "Sign out",
      onConfirm: async () => {
        await api.logout(state.token).catch(() => {});
        forget();
        show("view-auth");
      },
    });
  });
}

function setSettingValue(key, text) {
  const el = document.querySelector(`[data-value="${key}"]`);
  if (el) el.textContent = text;
}

function openSettings() {
  const user = state.user || {};
  const handle = user.username ? `@${user.username}` : "—";
  setSettingValue("account", handle);
  setSettingValue("appearance", `Black & Gold · ${REDUCED.matches ? "Reduced" : "Balanced"}`);
  setSettingValue("connection", navigator.onLine ? "Connected" : "Offline");
  show("view-settings");
  // the vine is drawn from where the nodes actually landed, so it follows
  // the type size and the window instead of a picture of a previous layout
  requestAnimationFrame(drawVine);
  if (document.fonts && document.fonts.ready) document.fonts.ready.then(drawVine);
}

// The curve is the app's: a crescent that sweeps in from the starburst,
// bulges left through the middle rows and closes again at the bottom. It is
// one path through the node centres, so it stays true at any width.
function drawVine() {
  const vine = $("vine");
  if (!vine || vine.offsetParent === null) return;
  const box = vine.getBoundingClientRect();
  const nodes = [...vine.querySelectorAll(".vine__node")].map((n) => {
    const r = n.getBoundingClientRect();
    return { x: r.left - box.left + r.width / 2, y: r.top - box.top + r.height / 2 };
  });
  if (nodes.length < 2) return;
  const pts = [{ x: nodes[0].x, y: nodes[0].y - 30 }, ...nodes, { x: nodes[nodes.length - 1].x, y: nodes[nodes.length - 1].y + 34 }];
  let d = `M ${pts[0].x.toFixed(1)} ${pts[0].y.toFixed(1)}`;
  for (let i = 1; i < pts.length; i++) {
    const a = pts[i - 1];
    const b = pts[i];
    const dy = (b.y - a.y) * 0.52;
    d += ` C ${a.x.toFixed(1)} ${(a.y + dy).toFixed(1)} ${b.x.toFixed(1)} ${(b.y - dy).toFixed(1)} ${b.x.toFixed(1)} ${b.y.toFixed(1)}`;
  }
  $("vine-path").setAttribute("d", d);
  const last = nodes[nodes.length - 1];
  const spark = $("vine-spark");
  spark.style.left = `${last.x - 7}px`;
  spark.style.top = `${last.y + 26}px`;
}

// One row's detail. Everything here is the page's real state; a row the web
// cannot honour says so in one line instead of showing a control that would
// do nothing.
function openSettingRow(key) {
  const user = state.user || {};
  const handle = user.username ? `@${user.username}` : "—";
  const host = $("setting-body");
  host.innerHTML = "";
  const add = (tag, cls, text) => {
    const n = document.createElement(tag);
    if (cls) n.className = cls;
    if (text != null) n.textContent = text;
    host.append(n);
    return n;
  };
  const sealed = state.letters.filter(isUpcoming).length;
  const opened = state.letters.length - sealed;

  if (key === "account") {
    $("setting-title").textContent = "Account";
    const who = add("div", "setting__who");
    const av = document.createElement("div");
    av.className = "avatar";
    av.textContent = String(user.displayName || user.username || "F").trim().charAt(0).toUpperCase();
    who.append(av);
    const names = document.createElement("div");
    names.className = "rail__who";
    const name = document.createElement("span");
    name.className = "setting__name";
    name.textContent = user.displayName || user.username || "—";
    const sub = document.createElement("span");
    sub.className = "setting__handle";
    sub.textContent = handle;
    names.append(name, sub);
    who.append(names);
    add("p", "setting__line", state.letters.length ? `${sealed} sealed, ${opened} opened` : "Nothing sealed yet");
    add("p", "setting__line setting__line--quiet", "Your password is the only key. It cannot be reset.");
    const out = add("button", "btn btn--block", "Sign out");
    out.type = "button";
    out.addEventListener("click", () => {
      closePanel();
      $("signout").click();
    });
  } else if (key === "delivery") {
    $("setting-title").textContent = "Delivery Channels";
    add("p", "setting__line", "Letters arrive in this vault, and nowhere else. There is no address or device to connect here.");
    add("p", "setting__line setting__line--quiet", "The app can also deliver a letter to your phone.");
  } else if (key === "appearance") {
    $("setting-title").textContent = "Appearance & Motion";
    const row = add("div", "setting__switch");
    const copy = document.createElement("div");
    copy.className = "settings__copy";
    const label = document.createElement("span");
    label.className = "settings__label";
    label.textContent = "Golden Rain";
    const body = document.createElement("span");
    body.className = "setting__line setting__line--quiet";
    body.textContent = "Localized gold dust on save and reveal";
    copy.append(label, body);
    const sw = document.createElement("button");
    sw.className = "switch";
    sw.type = "button";
    sw.setAttribute("role", "switch");
    sw.setAttribute("aria-checked", String(state.rain));
    sw.setAttribute("aria-label", "Golden Rain");
    sw.innerHTML = '<span class="switch__knob"></span>';
    sw.addEventListener("click", () => {
      state.rain = !state.rain;
      localStorage.setItem("futurity.rain", state.rain ? "on" : "off");
      sw.setAttribute("aria-checked", String(state.rain));
    });
    row.append(copy, sw);
    add("p", "setting__line", `Motion follows this device. It reports ${REDUCED.matches ? "it wants less" : "no preference"}.`);
    add("p", "setting__line setting__line--quiet", "Black & Gold is the only theme.");
  } else if (key === "language") {
    $("setting-title").textContent = "Language";
    add("p", "setting__line", "This page is written in English.");
    add("p", "setting__line setting__line--quiet", "The app also reads and writes in Arabic.");
  } else if (key === "notifications") {
    $("setting-title").textContent = "Notifications";
    add("p", "setting__line", "This page does not send notifications.");
    add("p", "setting__line setting__line--quiet", "The app can tell you when a letter has arrived.");
  } else if (key === "backup") {
    $("setting-title").textContent = "Cloud Backup";
    add("p", "setting__line", "Every letter is stored on the server the moment it is sealed, so there is no separate backup to set up here.");
    add("p", "setting__line setting__line--quiet", "The app also keeps a copy on your phone.");
  } else if (key === "connection") {
    $("setting-title").textContent = "Connection";
    add("p", "setting__line", `Signed in as ${handle} on ${location.host}.`);
    add("p", "setting__line setting__line--quiet", "The page talks to this server only. There is no other connection to configure.");
  } else {
    $("setting-title").textContent = "Updates";
    add("p", "setting__line", "This page is served live. It updates the next time it is deployed.");
    add("p", "setting__line setting__line--quiet", "The app updates from its store.");
  }
  showPane("setting");
  setPanel(true);
}

// quiet: the vault is already on screen and only its contents changed, so
// it does not go back to "Opening the vault…" and the letters it already
// shows do not fly in again.
async function loadLetters({ quiet = false } = {}) {
  const list = $("letters");
  if (!quiet) {
    list.innerHTML = "";
    const loading = document.createElement("p");
    loading.className = "vault__loading";
    loading.textContent = "Opening the vault…";
    list.append(loading);
  }
  try {
    const res = await api.sync(state.token);
    state.letters = (res.messages || []).filter((m) => !m.deleted && m.status !== "deleted");
    render();
    await hydrateDelivered();
  } catch (e) {
    if (e.code === "unauthorized") {
      forget();
      show("view-auth");
      return;
    }
    list.innerHTML = "";
    const note = document.createElement("p");
    note.className = "vault__loading";
    note.textContent = say(e);
    list.append(note);
  }
}

const isUpcoming = (m) => m.status === "upcoming" || m.deliveryAt > Date.now();

// A delivered letter's title lives inside its ciphertext, so it is fetched and
// opened here — only for letters whose moment has already come.
async function hydrateDelivered() {
  const pending = state.letters.filter((m) => !isUpcoming(m) && !state.loaded.has(m.id));
  if (!pending.length) return;
  await Promise.allSettled(
    pending.map(async (m) => {
      const res = await api.message(state.token, m.id);
      const opened = await openText(state.mek, m.id, state.user.id, res.text.enc);
      state.loaded.set(m.id, opened);
    })
  );
  render();
}

function render() {
  const upcoming = state.letters.filter(isUpcoming).sort((a, b) => a.deliveryAt - b.deliveryAt);
  const delivered = state.letters.filter((m) => !isUpcoming(m)).sort((a, b) => b.deliveryAt - a.deliveryAt);

  const sub = upcoming.length ? `${upcoming.length} sealed` : delivered.length ? `${delivered.length} opened` : "";
  $("vault-sub").textContent = sub;
  $("vault-sub").hidden = !sub;

  renderFilters(upcoming.length, delivered.length);

  const list = $("letters");
  const shown =
    state.filter === "upcoming" ? upcoming : state.filter === "delivered" ? delivered : [...upcoming, ...delivered];

  $("vault-empty").hidden = shown.length > 0;
  list.hidden = shown.length === 0;

  // A letter keeps one card for its whole life on this screen. The card is
  // not rebuilt when the list refreshes, so an entrance that is playing is
  // never cancelled and a card that is already there never enters twice.
  const keep = new Set(shown.map((letter) => letter.id));
  for (const [id, entry] of state.cards) {
    if (keep.has(id)) continue;
    entry.el.remove();
    state.cards.delete(id);
  }

  const order = [];
  shown.forEach((letter, index) => {
    let entry = state.cards.get(letter.id);
    if (!entry) {
      entry = { el: makeCardEl(), sig: "" };
      state.cards.set(letter.id, entry);
      paintCard(entry.el, letter);
      entry.sig = cardSignature(letter);
      entry.el.style.animationDelay = `${Math.min(index, 6) * 70}ms`;
    } else if (entry.sig !== cardSignature(letter)) {
      // same letter, new state (sealed became delivered): the node stays,
      // only what it shows changes
      paintCard(entry.el, letter);
      entry.sig = cardSignature(letter);
    }
    order.push(entry.el);
  });

  // the list only holds cards: the loading line and an error note are not
  // cards, and leaving them under a rendered list is a second scrollbar of
  // words under the letters
  for (const child of [...list.children]) {
    if (!order.includes(child)) child.remove();
  }

  // place the cards without touching the ones already in the right place:
  // moving a node restarts its animation, so only out-of-place ones move
  order.forEach((el, index) => {
    if (list.children[index] !== el) list.insertBefore(el, list.children[index] || null);
  });
}

function cardSignature(letter) {
  const opened = state.loaded.get(letter.id);
  return [
    isUpcoming(letter) ? "sealed" : "open",
    letter.status || "",
    letter.deliveryAt,
    opened ? opened.title : "",
    opened ? firstLine(opened.body) : "",
  ].join("|");
}

// One card element, made once per letter, with the listeners that outlive
// whatever it is showing.
function makeCardEl() {
  const el = document.createElement("article");
  el.className = "card";
  el.addEventListener("pointerdown", () => press(el));
  el.addEventListener("click", (event) => {
    const letter = el.__letter;
    if (!letter) return;
    if (event.target.closest("[data-act='delete']")) return; // its own handler
    if (isUpcoming(letter)) return;
    openLetter(letter, el);
  });
  el.addEventListener("keydown", (event) => {
    const letter = el.__letter;
    if (!letter || isUpcoming(letter)) return;
    if (event.key === "Enter" || event.key === " ") {
      event.preventDefault();
      openLetter(letter, el);
    }
  });
  return el;
}

function paintCard(el, letter) {
  const fresh = isUpcoming(letter) ? sealedCard(letter) : openedCard(letter);
  el.__letter = letter;
  el.className = fresh.className;
  el.tabIndex = fresh.tabIndex;
  if (fresh.hasAttribute("role")) el.setAttribute("role", fresh.getAttribute("role"));
  else el.removeAttribute("role");
  el.replaceChildren(...fresh.childNodes);
}

function renderFilters(upcomingCount, deliveredCount) {
  const nav = $("filters");
  nav.innerHTML = "";
  const rows = [
    ["all", "All", upcomingCount + deliveredCount],
    ["upcoming", "Upcoming", upcomingCount],
    ["delivered", "Delivered", deliveredCount],
  ];
  for (const [key, label, count] of rows) {
    const button = document.createElement("button");
    button.type = "button";
    button.className = `chip${state.filter === key ? " is-active" : ""}`;
    button.textContent = label;
    const n = document.createElement("span");
    n.className = "chip__n";
    n.textContent = String(count);
    button.append(n);
    button.addEventListener("click", () => {
      state.filter = key;
      render();
    });
    nav.append(button);
  }
}

function sealedCard(letter) {
  const card = document.createElement("article");
  card.className = "card";

  const top = document.createElement("div");
  top.className = "card__top";
  const redacted = document.createElement("div");
  redacted.className = "redacted";
  redacted.setAttribute("aria-label", "Sealed letter, contents hidden until it opens");
  const seed = hash(letter.id);
  for (const width of [86, 62 + (seed % 18), 44 + (seed % 26)]) {
    const line = document.createElement("i");
    line.style.width = `${width}%`;
    redacted.append(line);
  }
  top.append(redacted);

  const trash = document.createElement("button");
  trash.type = "button";
  trash.className = "icon-btn card__trash";
  trash.dataset.act = "delete";
  trash.setAttribute("aria-label", "Delete sealed capsule");
  const mask = document.createElement("span");
  mask.className = "icon-mask icon-mask--trash";
  trash.append(mask);
  trash.addEventListener("click", () => askDelete(letter));
  top.append(trash);
  card.append(top);

  const meta = document.createElement("div");
  meta.className = "card__meta";
  const pill = document.createElement("span");
  pill.className = "pill pill--upcoming";
  // the word names the state where the content would be, so the redaction
  // never reads as something still arriving
  pill.textContent = "Sealed";
  const when = document.createElement("span");
  when.className = "card__when";
  const lock = document.createElement("span");
  lock.className = "icon-mask icon-mask--lock";
  const bold = document.createElement("b");
  bold.textContent = dateFmt.format(letter.deliveryAt);
  when.append(lock, `Opens `, bold);
  meta.append(pill, when);
  card.append(meta);

  const track = document.createElement("div");
  track.className = "progress";
  track.setAttribute("role", "progressbar");
  track.setAttribute("aria-label", "Time passed until this letter opens");
  const fill = document.createElement("i");
  track.append(fill);
  card.append(track);

  const span = Math.max(1, letter.deliveryAt - letter.createdAt);
  const progress = Math.min(1, Math.max(0, (Date.now() - letter.createdAt) / span));
  requestAnimationFrame(() => {
    fill.style.width = `${Math.round(progress * 1000) / 10}%`;
  });
  return card;
}

function openedCard(letter) {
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
  title.textContent = (opened && opened.title) || "Sealed letter";
  const preview = document.createElement("p");
  preview.className = "card__preview";
  preview.textContent = opened ? firstLine(opened.body) : "Time has come — open it";
  if (isArabic(title.textContent)) {
    title.classList.add("is-rtl");
    title.dir = "rtl";
  }
  if (isArabic(preview.textContent)) {
    preview.classList.add("is-rtl");
    preview.dir = "rtl";
  }
  text.append(title, preview);
  top.append(icon, text);
  card.append(top);

  const meta = document.createElement("div");
  meta.className = "card__open-meta";
  const when = document.createElement("span");
  when.className = "card__when";
  when.textContent = `Delivered ${shortDate.format(letter.deliveryAt)}`;
  const open = document.createElement("span");
  open.className = "card__when";
  open.textContent = "Open →";
  meta.append(when, open);
  card.append(meta);

  return card;
}

const isArabic = (text) => /[\u0600-\u06FF\u0750-\u077F]/.test(String(text || ""));

const firstLine = (body) => String(body || "").replace(/\s+/g, " ").trim().slice(0, 90);

function hash(value) {
  let h = 0;
  for (let i = 0; i < value.length; i += 1) h = (h * 31 + value.charCodeAt(i)) % 100000;
  return h;
}

/* ── compose ───────────────────────────────────────────────────────── */

function bindPanel() {
  $("compose-close").addEventListener("click", closePanel);
  $("reader-close").addEventListener("click", closePanel);
  $("form-compose").addEventListener("submit", onSeal);
  $("compose-body").addEventListener("input", () => {
    $("compose-count").textContent = `${$("compose-body").value.length} characters`;
  });
  for (const chip of document.querySelectorAll("#compose-chips .chip")) {
    chip.addEventListener("click", () => {
      const months = Number(chip.dataset.months || 12);
      const when = new Date();
      when.setMonth(when.getMonth() + months);
      $("compose-date").value = isoDate(when);
      for (const other of document.querySelectorAll("#compose-chips .chip")) other.classList.remove("is-active");
      chip.classList.add("is-active");
    });
  }
  resetDelivery();
  document.addEventListener("keydown", (event) => {
    if (event.key === "Escape") {
      if (!$("dialog-scrim").hidden) hideDialog();
      else closePanel();
    }
  });
}

function resetDelivery() {
  const now = new Date();
  $("compose-date").min = isoDate(now);
  $("compose-time").value = "09:00";
  const year = new Date();
  year.setFullYear(year.getFullYear() + 1);
  $("compose-date").value = isoDate(year);
  for (const chip of document.querySelectorAll("#compose-chips .chip")) chip.classList.remove("is-active");
}

const isoDate = (date) => {
  const pad = (n) => String(n).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
};

// The pill grows upward: the bar's bottom is pinned, so a line of text
// raises the top and nothing else on the screen moves.
function growPill() {
  const ta = $("pill-input");
  ta.style.height = "auto";
  const h = ta.scrollHeight;
  if (!h) return;
  ta.style.height = Math.min(h, 132) + "px";
}

function openCompose({ focus = "title" } = {}) {
  // what was typed in the bar comes with it, rather than being typed twice
  const typed = $("pill-input").value;
  if (typed.trim() && !$("compose-body").value.trim()) $("compose-body").value = typed;
  showPane("compose");
  setPanel(true);
  setNote($("compose-note"), "");
  if (focus === "when") $("compose-date").focus();
  else if (window.innerWidth >= 1000) $("compose-title").focus();
  else $("compose-body").focus();
}

function showPane(which) {
  const panes = { compose: $("panel-compose"), reader: $("panel-reader"), setting: $("panel-setting") };
  const next = panes[which] || panes.compose;
  for (const [name, pane] of Object.entries(panes)) pane.hidden = name !== which;
  motion(next, [{ opacity: 0, transform: "translateY(6px)" }, { opacity: 1, transform: "none" }], T_FAST);
}

// One action per control: the close button closes the panel, it does not
// step back to a screen the person did not ask for.
let paneSwap = 0;
function closePanel() {
  // whatever is in the drawer stays in the bar, so closing a letter you did
  // not seal does not throw away what you wrote
  if (!$("panel-compose").hidden) {
    $("pill-input").value = $("compose-body").value;
    growPill();
  }
  setPanel(false);
  releaseCard();
  if ($("panel-reader").hidden && $("panel-setting").hidden) {
    showPane("compose");
    return;
  }
  // a letter being read leaves with the sheet. Swapping the pane the moment
  // the close is pressed yanks the letter out from under the slide, so the
  // swap waits until the sheet is off screen and cannot be seen.
  clearTimeout(paneSwap);
  paneSwap = setTimeout(() => {
    if (!$("panel").classList.contains("is-open")) showPane("compose");
  }, reducedMotion ? 0 : 380);
}

// the card that opened the letter stepped back; closing the letter is the
// moment it comes forward again
function releaseCard() {
  const card = state.openCard;
  state.openCard = null;
  if (!card || !card.isConnected) return;
  motion(card, [{ opacity: 0.3, transform: "scale(0.985)" }, { opacity: 1, transform: "none" }], T_FAST);
}

async function onSeal(event) {
  event.preventDefault();
  const button = $("compose-submit");
  if (state.busy) return;
  const title = $("compose-title").value.trim();
  const body = $("compose-body").value.trim();
  const date = $("compose-date").value;
  const time = $("compose-time").value || "09:00";
  const deliveryAt = date ? new Date(`${date}T${time}`).getTime() : NaN;

  if (!body) {
    setNote($("compose-note"), "Write a few words before sealing this capsule.");
    $("compose-body").focus();
    return;
  }
  if (!Number.isFinite(deliveryAt) || deliveryAt < Date.now() + 60000) {
    setNote($("compose-note"), "Please choose a delivery date in the future.");
    $("compose-date").focus();
    return;
  }

  state.busy = true;
  busy(button, true, "Sealing…");
  setNote($("compose-note"), "");
  try {
    const createdAt = Date.now();
    const id = newMessageId(createdAt);
    const enc = await sealText(state.mek, id, state.user.id, { title, body });
    await api.putMessage(state.token, id, {
      v: 1,
      id,
      userId: state.user.id,
      type: "text",
      createdAt,
      deliveryAt,
      enc,
      meta: { clientVersion: "web-1" },
    });
    $("compose-title").value = "";
    $("compose-body").value = "";
    $("pill-input").value = "";
    growPill();
    resetDelivery();
    $("compose-count").textContent = "0 characters";
    $("compose-note").textContent = "";
    rainBurst(46, $("pill"));
    turnMark();
    toast("Sealed inside your vault.");
    setPanel(false);
    showPane("compose");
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

/* ── reader ────────────────────────────────────────────────────────── */

async function openLetter(letter, fromCard) {
  const panel = $("panel");
  const wasOpen = panel.classList.contains("is-open");
  showPane("reader");
  setPanel(true);
  // Continuity: the thing that opened should be visibly the thing it became.
  // On a phone the sheet rises from the card's own place in the list; on a
  // desktop it travels in from the edge the reader lives on.
  if (!wasOpen && fromCard) {
    if (WIDE.matches) {
      motion(panel, [{ transform: "translateX(48px)", opacity: 0.55 }, { transform: "none", opacity: 1 }], T_MOVE);
    } else {
      const top = Math.max(0, fromCard.getBoundingClientRect().top);
      motion(panel, [{ transform: `translateY(${top}px)`, opacity: 0.6 }, { transform: "none", opacity: 1 }], T_MOVE);
    }
    motion(fromCard, [{ opacity: 1, transform: "none" }, { opacity: 0.3, transform: "scale(0.985)" }], T_FAST);
    state.openCard = fromCard;
  }
  $("reader-title").textContent = "";
  $("reader-body").textContent = "Opening…";
  $("reader-meta").textContent = "";
  $("reader-type").textContent = "Letter";
  try {
    if (!state.loaded.has(letter.id)) {
      const res = await api.message(state.token, letter.id);
      const opened = await openText(state.mek, letter.id, state.user.id, res.text.enc);
      state.loaded.set(letter.id, opened);
    }
    const opened = state.loaded.get(letter.id);
    $("reader-title").textContent = opened.title || "";
    $("reader-body").textContent = opened.body;
    const rtl = isArabic(`${opened.title} ${opened.body}`);
    for (const el of [$("reader-title"), $("reader-body")]) {
      el.classList.toggle("is-rtl", rtl);
      el.dir = rtl ? "rtl" : "ltr";
    }
    $("reader-meta").textContent = `Written ${dateFmt.format(letter.createdAt)} · Opened ${dateFmt.format(letter.deliveryAt)}`;
    const article = document.querySelector(".letter");
    article.classList.remove("is-revealed");
    void article.offsetWidth;
    article.classList.add("is-revealed");
    rainBurst(46, article);
  } catch (e) {
    $("reader-body").textContent = say(e);
  }
}

/* ── delete, dialog, toast ─────────────────────────────────────────── */

function askDelete(letter) {
  confirmDialog({
    title: "Delete sealed capsule?",
    body: `This letter was set to open on ${dateFmt.format(letter.deliveryAt)}. It will be permanently removed from your vault.`,
    confirm: "Delete",
    onConfirm: async () => {
      try {
        await api.deleteMessage(state.token, letter.id);
        toast("Capsule deleted.");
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
  $("dialog-confirm").textContent = confirm;
  dialogAction = onConfirm;
  const scrim = $("dialog-scrim");
  scrim.hidden = false;
  // the same two beats as everything else: the scrim resolves in, the card
  // rises the last few pixels, so the question arrives rather than appears.
  motion(scrim, [{ opacity: 0 }, { opacity: 1 }], T_FAST);
  motion(scrim.querySelector(".dialog"), [{ opacity: 0, transform: "translateY(6px) scale(0.985)" }, { opacity: 1, transform: "none" }], T_FAST);
  $("dialog-confirm").focus();
}

function hideDialog() {
  const scrim = $("dialog-scrim");
  dialogAction = null;
  const out = motion(scrim, [{ opacity: 1 }, { opacity: 0 }], { duration: 110, easing: EASE_OUT });
  motion(scrim.querySelector(".dialog"), [{ opacity: 1, transform: "none" }, { opacity: 0, transform: "scale(0.99)" }], { duration: 110, easing: EASE_OUT });
  if (!out) {
    scrim.hidden = true;
    return;
  }
  out.onfinish = () => { scrim.hidden = true; };
  out.oncancel = () => { scrim.hidden = true; };
}

$("dialog-cancel").addEventListener("click", hideDialog);
$("dialog-confirm").addEventListener("click", async () => {
  const action = dialogAction;
  hideDialog();
  if (action) await action();
});
$("dialog-scrim").addEventListener("click", (event) => {
  if (event.target === $("dialog-scrim")) hideDialog();
});

let toastTimer = 0;
function toast(message) {
  const el = $("toast");
  el.textContent = message;
  el.classList.add("is-shown");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.remove("is-shown"), 2600);
}

/* ── atmosphere: grain, and gold dust on the moments that matter ───── */

function paintGrain() {
  const canvas = $("grain");
  const ratio = Math.min(2, window.devicePixelRatio || 1);
  const width = Math.floor(window.innerWidth * ratio);
  const height = Math.floor(window.innerHeight * ratio);
  canvas.width = width;
  canvas.height = height;
  const ctx = canvas.getContext("2d");
  ctx.clearRect(0, 0, width, height);
  const dots = Math.min(4200, Math.round((width * height) / 900));
  ctx.fillStyle = "rgba(242, 240, 234, 0.024)";
  for (let i = 0; i < dots; i += 1) {
    ctx.fillRect(Math.random() * width, Math.random() * height, ratio, ratio);
  }
}

const RAIN_SHADES = ["#9c7b32", "#c9a44c", "#e5c46d", "#fff0bd"];

// GoldenRain.kt: a "controlled localized cascade around a saved capsule
// confirmation", not a full-screen shower. The particles start in a band
// around the thing that caused them.
function rainBurst(count = 46, origin = null) {
  if (reducedMotion || !state.rain) return;
  const canvas = $("rain");
  const ratio = Math.min(2, window.devicePixelRatio || 1);
  canvas.width = Math.floor(window.innerWidth * ratio);
  canvas.height = Math.floor(window.innerHeight * ratio);
  const ctx = canvas.getContext("2d");
  ctx.scale(ratio, ratio);
  const width = window.innerWidth;
  const height = window.innerHeight;
  const box = origin && origin.isConnected ? origin.getBoundingClientRect() : null;
  const bandLeft = box ? Math.max(0, box.left - 24) : 0;
  const bandRight = box ? Math.min(width, box.right + 24) : width;
  const bandTop = box ? Math.max(0, box.top - 30) : 0;
  const particles = Array.from({ length: count }, () => ({
    x: bandLeft + Math.random() * Math.max(40, bandRight - bandLeft),
    y: bandTop - 10 - Math.random() * 140,
    size: 0.8 + Math.random() * 1.8,
    speed: 90 + Math.random() * 190,
    drift: (Math.random() - 0.5) * 40,
    shade: RAIN_SHADES[Math.floor(Math.random() * RAIN_SHADES.length)],
    life: 0.6 + Math.random() * 0.5,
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
window.addEventListener("resize", drawVine);
boot();
