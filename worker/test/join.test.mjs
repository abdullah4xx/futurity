// The join landing page and the code it carries.
// node --test test/
//
// The page reads one row and never writes: an invite is spent by /auth/signup
// and by nothing else. The fake database fails the test if a write arrives.

import test from "node:test";
import assert from "node:assert/strict";

import { joinPage, joinCodeFromPath, inviteStatus, joinLanguage } from "../src/join.js";
import { displayInvite, sha256Hex, newInviteCode, normalizeInvite } from "../src/crypto.js";

// ---- the fake database --------------------------------------------------

class FakeDB {
  constructor(invites = []) {
    this.invites = invites;
    this.writes = [];
  }

  prepare(sql) {
    const text = sql.replace(/\s+/g, " ").trim();
    if (/^(INSERT|UPDATE|DELETE)/i.test(text)) this.writes.push(text);
    const db = this;
    return {
      bind(...args) {
        return {
          async first() {
            if (!/FROM invite_codes WHERE code_hash = \?/.test(text)) {
              throw new Error(`unexpected read: ${text}`);
            }
            return db.invites.find((i) => i.code_hash === args[0]) || null;
          },
          async all() { throw new Error(`unexpected read: ${text}`); },
          async run() { throw new Error(`unexpected write: ${text}`); },
        };
      },
    };
  }
}

const DAY = 24 * 60 * 60 * 1000;

async function openInvite(overrides = {}) {
  const code = normalizeInvite(newInviteCode());
  return {
    code,
    display: displayInvite(code),
    row: {
      id: "inv_000000000000",
      code_hash: await sha256Hex(code),
      uses: 0,
      max_uses: 1,
      revoked_at: null,
      expires_at: Date.now() + 30 * DAY,
      ...overrides,
    },
  };
}

const get = (path, headers = {}) =>
  new Request(`https://futurity.abdullah684u.workers.dev${path}`, { headers });

// ---- the code in the link ----------------------------------------------

test("a join path carries the code in every spelling the form accepts", () => {
  const expected = "7K3Q9WXD";
  for (const path of [
    "/join/FM-7K3Q-9WXD",
    "/join/fm-7k3q-9wxd",
    "/join/FM-7K3Q-9WXD/",
    "/join/7K3Q9WXD",
    "/join/FM%2D7K3Q%2D9WXD",
    "/join/fm%207k3q%209wxd",
  ]) {
    assert.equal(joinCodeFromPath(path), expected, path);
  }
});

test("a join path that is not a code is refused, never guessed at", () => {
  for (const path of [
    "/join/",
    "/join",
    "/join/FM-7K3Q",
    "/join/FM-7K3Q-9WXD-EXTRA",
    "/join/FM-7K3Q-9WXI", // I is not in the alphabet
    "/join/%E0%A4%A",
    "/joiner/FM-7K3Q-9WXD",
    "",
    null,
  ]) {
    assert.equal(joinCodeFromPath(path), null, String(path));
  }
});

test("the displayed code is the eight characters, read the way the form writes them", () => {
  assert.equal(displayInvite("7K3Q9WXD"), "FM-7K3Q-9WXD");
  assert.equal(displayInvite("ABCD1234"), "FM-ABCD-1234");
});

test("the page speaks Arabic when the browser asks for it", () => {
  assert.equal(joinLanguage(get("/join/FM-7K3Q-9WXD", { "Accept-Language": "ar-EG,ar;q=0.9" })), "ar");
  assert.equal(joinLanguage(get("/join/FM-7K3Q-9WXD", { "Accept-Language": "en-GB,en;q=0.9" })), "en");
  assert.equal(joinLanguage(get("/join/FM-7K3Q-9WXD?lang=ar", { "Accept-Language": "en" })), "ar");
});

// ---- what the page says -------------------------------------------------

test("an open code gets a page that hands the code to signup", async () => {
  const { code, display, row } = await openInvite();
  const db = new FakeDB([row]);
  const res = await joinPage(get(`/join/${display}`), { DB: db });

  assert.equal(res.status, 200);
  assert.equal(res.headers.get("Cache-Control"), "no-store");
  assert.match(res.headers.get("Content-Type"), /text\/html/);
  const body = await res.text();
  assert.ok(body.includes(display), "the code is on the page");
  assert.ok(body.includes(`/?invite=${display}`), "the signup link carries it");
  assert.ok(body.includes("https://github.com/abdullah4xx/futurity/releases/latest"), "the app link is there");
  assert.deepEqual(db.writes, [], "reading the page never spends the invite");
  assert.equal(await inviteStatus({ DB: db }, code), "open");
});

test("a used code gets a used page, not a way in", async () => {
  const { display, row } = await openInvite({ uses: 1 });
  const res = await joinPage(get(`/join/${display}`), { DB: new FakeDB([row]) });
  assert.equal(res.status, 410);
  const body = await res.text();
  assert.match(body, /has been used/i);
  assert.ok(!body.includes(`/?invite=`), "no signup link for a spent code");
});

test("a revoked code gets a cancelled page", async () => {
  const { display, row } = await openInvite({ revoked_at: Date.now() });
  const res = await joinPage(get(`/join/${display}`), { DB: new FakeDB([row]) });
  assert.equal(res.status, 410);
  assert.match(await res.text(), /cancelled/i);
});

test("an expired code gets an expired page, even when it was also used", async () => {
  const { display, row } = await openInvite({ expires_at: Date.now() - 1000, uses: 1 });
  const res = await joinPage(get(`/join/${display}`), { DB: new FakeDB([row]) });
  assert.equal(res.status, 410);
  assert.match(await res.text(), /expired/i);
});

test("a well-shaped code that is not on the server gets an unknown page", async () => {
  const res = await joinPage(get("/join/FM-7K3Q-9WXD"), { DB: new FakeDB([]) });
  assert.equal(res.status, 410);
  assert.match(await res.text(), /not recognised/i);
});

test("a link that is not a code gets a 404 page that echoes nothing", async () => {
  const res = await joinPage(get("/join/hello-world"), { DB: new FakeDB([]) });
  assert.equal(res.status, 404);
  const body = await res.text();
  assert.match(body, /not an invitation/i);
  assert.ok(!body.includes("hello-world"), "the path is not reflected into the page");
});

test("the code is escaped, not interpolated raw", async () => {
  // A code can only be eight alphabet characters, so this is defence in depth:
  // the shape check runs before any interpolation.
  const res = await joinPage(get("/join/%3Cscript%3E"), { DB: new FakeDB([]) });
  const body = await res.text();
  assert.equal(res.status, 404);
  assert.ok(!body.includes("<script>alert"));
});

test("the Arabic page is Arabic and still carries the code", async () => {
  const { display, row } = await openInvite();
  const res = await joinPage(get(`/join/${display}`, { "Accept-Language": "ar" }), { DB: new FakeDB([row]) });
  const body = await res.text();
  assert.match(body, /dir="rtl"/);
  assert.ok(body.includes(display));
});
