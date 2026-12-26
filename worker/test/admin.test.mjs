// The admin gate, the invite calls, and the owner rule, against a fake D1.
// node --test test/
//
// The fake database answers only the statements these four handlers issue. If a
// handler starts using a statement it does not know, the fake throws instead of
// pretending to work, so the suite fails loudly.

import test from "node:test";
import assert from "node:assert/strict";

import { createInvites, listInvites, revokeInvite, listUsers } from "../src/admin.js";
import { isOwnerUsername, OWNER_USERNAME } from "../src/owner.js";
import { newToken, sha256Hex } from "../src/crypto.js";

// ---- the fake database --------------------------------------------------

class FakeStatement {
  constructor(db, sql, args = []) {
    this.db = db;
    this.sql = sql.replace(/\s+/g, " ").trim();
    this.args = args;
  }

  bind(...args) {
    return new FakeStatement(this.db, this.sql, args);
  }

  async first() {
    return this.db.selectFirst(this.sql, this.args);
  }

  async all() {
    return { results: this.db.selectAll(this.sql, this.args) };
  }

  async run() {
    return { success: true, meta: { changes: this.db.execute(this.sql, this.args) } };
  }
}

class FakeDB {
  constructor({ users = [], sessions = [], invites = [] } = {}) {
    this.users = new Map(users.map((u) => [u.id, { disabled: 0, display_name: "", created_at: 1, ...u }]));
    this.sessions = new Map(sessions.map((s) => [s.id, { revoked_at: null, platform: "app", ...s }]));
    this.invites = invites.map((i) => ({ revoked_at: null, used_at: null, used_by: null, ...i }));
    this.throttle = new Map();
    this.activity = [];
    this.statements = 0;
  }

  prepare(sql) {
    this.statements += 1;
    return new FakeStatement(this, sql);
  }

  // -- reads --------------------------------------------------------------

  selectFirst(sql, args) {
    if (/FROM sessions s JOIN users u/.test(sql)) {
      const session = this.sessions.get(args[0]);
      if (!session || session.revoked_at) return null;
      const user = this.users.get(session.user_id);
      return {
        id: session.id,
        user_id: session.user_id,
        created_at: session.created_at,
        expires_at: session.expires_at,
        platform: session.platform,
        disabled: user ? user.disabled : 1,
      };
    }
    if (/SELECT username_lower FROM users WHERE id = \?/.test(sql)) {
      const user = this.users.get(args[0]);
      return user ? { username_lower: user.username_lower } : null;
    }
    if (/FROM auth_throttle WHERE key = \?/.test(sql)) {
      const row = this.throttle.get(args[0]);
      return row ? { ...row } : null;
    }
    if (/SELECT id FROM invite_codes WHERE id = \?/.test(sql)) {
      const row = this.invites.find((i) => i.id === args[0]);
      return row ? { id: row.id } : null;
    }
    throw new Error(`fake DB: unhandled first() for ${sql}`);
  }

  selectAll(sql, args) {
    if (/FROM invite_codes/.test(sql)) {
      const rows = [...this.invites].sort((a, b) => b.created_at - a.created_at);
      if (/WHERE revoked_at IS NULL AND uses < max_uses/.test(sql)) {
        return rows.filter((r) => !r.revoked_at && r.uses < r.max_uses);
      }
      const limit = args[args.length - 2];
      const offset = args[args.length - 1];
      return rows.slice(offset, offset + limit);
    }
    if (/FROM users u ORDER BY/.test(sql)) {
      const rows = [...this.users.values()];
      const limit = args[args.length - 2];
      const offset = args[args.length - 1];
      return rows.slice(offset, offset + limit).map((u) => ({
        id: u.id,
        username: u.username,
        display_name: u.display_name,
        created_at: u.created_at,
        last_login_at: null,
        disabled: u.disabled,
        key_rows: 0,
        live_sessions: 0,
      }));
    }
    throw new Error(`fake DB: unhandled all() for ${sql}`);
  }

  // -- writes -------------------------------------------------------------

  execute(sql, args) {
    if (/INSERT INTO auth_throttle/.test(sql)) {
      const [key, fails, windowStart, blockedUntil] = args;
      this.throttle.set(key, { fails, window_start: windowStart, blocked_until: blockedUntil });
      return 1;
    }
    if (/UPDATE auth_throttle/.test(sql)) {
      const [fails, windowStart, blockedUntil, key] = args;
      this.throttle.set(key, { fails, window_start: windowStart, blocked_until: blockedUntil });
      return 1;
    }
    if (/INSERT INTO invite_codes/.test(sql)) {
      const [id, code_hash, code_hint, note, created_at, expires_at] = args;
      this.invites.push({
        id, code_hash, code_hint, note, created_at, expires_at,
        max_uses: 1, uses: 0, used_by: null, used_at: null, revoked_at: null,
      });
      return 1;
    }
    if (/UPDATE invite_codes SET revoked_at/.test(sql)) {
      const [at, id] = args;
      const row = this.invites.find((i) => i.id === id);
      if (!row) return 0;
      row.revoked_at = row.revoked_at || at;
      return 1;
    }
    if (/UPDATE sessions SET expires_at/.test(sql)) {
      const [expiresAt, lastSeenAt, id] = args;
      const session = this.sessions.get(id);
      if (!session) return 0;
      session.expires_at = expiresAt;
      session.last_seen_at = lastSeenAt;
      return 1;
    }
    if (/INSERT INTO activity/.test(sql)) {
      this.activity.push(args);
      return 1;
    }
    throw new Error(`fake DB: unhandled run() for ${sql}`);
  }
}

// ---- helpers ------------------------------------------------------------

const IP = "203.0.113.7";
const ctx = { waitUntil() {} };

async function signIn(db, { username, id = "u_owner01" }) {
  const token = newToken();
  const sessionId = await sha256Hex(token);
  db.users.set(id, { id, username, username_lower: username.toLowerCase(), disabled: 0 });
  db.sessions.set(sessionId, {
    id: sessionId, user_id: id, created_at: Date.now() - 1000,
    expires_at: Date.now() + 30 * 24 * 3600 * 1000, revoked_at: null, platform: "app",
  });
  return token;
}

function call(path, { method = "GET", token, adminToken, body, ip = IP } = {}) {
  const headers = { "CF-Connecting-IP": ip };
  if (token) headers.Authorization = `Bearer ${token}`;
  if (adminToken) headers["X-Admin-Token"] = adminToken;
  if (body !== undefined) headers["Content-Type"] = "application/json";
  return new Request(`https://futurity.example${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
}

async function body(response) {
  return await response.json();
}

// ---- the owner rule -----------------------------------------------------

test("the owner rule: one account, and nothing near it", () => {
  assert.equal(OWNER_USERNAME, "abdullahf1f5bb");
  for (const name of ["abdullahf1f5bb", "AbdullahF1F5BB", "  abdullahf1f5bb  "]) {
    assert.equal(isOwnerUsername(name), true, name);
  }
  // A name that merely starts with his does not carry the admin gate.
  for (const name of ["abdullah", "abdullah2", "abdullah4xx", "abdullahf1f5b",
                      "notabdullahf1f5bb", "someone", "", null, undefined, 42]) {
    assert.equal(isOwnerUsername(name), false, String(name));
  }
  // A deployment can move the owner with one variable, and only that name counts.
  assert.equal(isOwnerUsername("someone", "someone"), true);
  assert.equal(isOwnerUsername("abdullahf1f5bb", "someone"), false);
});

// ---- the session branch of the gate ------------------------------------

test("the gate: a signed-in owner may create a code", async () => {
  const db = new FakeDB();
  const token = await signIn(db, { username: "abdullahf1f5bb" });

  const response = await createInvites(call("/admin/invites", { method: "POST", token, body: {} }), { DB: db }, ctx);

  assert.equal(response.status, 201);
  const payload = await body(response);
  assert.equal(payload.invites.length, 1);
  assert.match(payload.invites[0].code, /^FM-[0-9A-HJKMNP-TV-Z]{4}-[0-9A-HJKMNP-TV-Z]{4}$/);
  assert.equal(db.invites.length, 1, "the code is stored");
  assert.equal(db.invites[0].code_hint, `FM-${payload.invites[0].code.slice(3, 7)}-****`);
  assert.notEqual(db.invites[0].code_hash, payload.invites[0].code, "the plaintext is never stored");
});

test("the gate: a signed-in account that is not the owner is refused", async () => {
  const db = new FakeDB();
  const token = await signIn(db, { username: "someoneelse", id: "u_other1" });

  const response = await createInvites(call("/admin/invites", { method: "POST", token, body: {} }), { DB: db }, ctx);

  assert.equal(response.status, 401);
  assert.deepEqual(await body(response), { error: "admin_unauthorized" });
  assert.equal(db.invites.length, 0, "nothing was created");
});

test("the gate: no session and no header is refused", async () => {
  const db = new FakeDB();
  const response = await listInvites(call("/admin/invites"), { DB: db }, ctx);
  assert.equal(response.status, 401);
  assert.deepEqual(await body(response), { error: "admin_unauthorized" });
});

test("the gate: the X-Admin-Token path still works without a session", async () => {
  const db = new FakeDB();
  const response = await createInvites(
    call("/admin/invites", { method: "POST", adminToken: "the-admin-token", body: {} }),
    { DB: db, ADMIN_TOKEN: "the-admin-token" },
    ctx,
  );
  assert.equal(response.status, 201);
  assert.equal(db.invites.length, 1);
});

test("the gate: a wrong admin token with no session is refused", async () => {
  const db = new FakeDB();
  const response = await createInvites(
    call("/admin/invites", { method: "POST", adminToken: "wrong", body: {} }),
    { DB: db, ADMIN_TOKEN: "the-admin-token" },
    ctx,
  );
  assert.equal(response.status, 401);
  assert.equal(db.invites.length, 0);
});

// ---- the calls themselves ----------------------------------------------

test("create: a refused create answers with an error and creates nothing", async () => {
  const db = new FakeDB();
  const token = await signIn(db, { username: "abdullahf1f5bb" });

  const badCount = await createInvites(
    call("/admin/invites", { method: "POST", token, body: { count: 0 } }), { DB: db }, ctx,
  );
  assert.equal(badCount.status, 400);
  assert.deepEqual(await body(badCount), { error: "bad_request" });

  const longNote = await createInvites(
    call("/admin/invites", { method: "POST", token, body: { note: "x".repeat(201) } }), { DB: db }, ctx,
  );
  assert.equal(longNote.status, 400);

  assert.equal(db.invites.length, 0, "a refused create never fabricates a code");
});

test("create: expiresInDays is honoured and null means no expiry", async () => {
  const db = new FakeDB();
  const token = await signIn(db, { username: "abdullahf1f5bb" });

  const thirty = await createInvites(call("/admin/invites", { method: "POST", token, body: {} }), { DB: db }, ctx);
  const forever = await createInvites(
    call("/admin/invites", { method: "POST", token, body: { expiresInDays: null } }), { DB: db }, ctx,
  );

  assert.equal(thirty.status, 201);
  assert.equal(forever.status, 201);
  const foreverId = (await body(forever)).invites[0].id;
  const thirtyId = (await body(thirty)).invites[0].id;
  assert.equal(db.invites.find((i) => i.id === foreverId).expires_at, null);
  assert.ok(db.invites.find((i) => i.id === thirtyId).expires_at > Date.now() + 29 * 86400000);
});

test("list: the server returns the hint and never the plaintext", async () => {
  const db = new FakeDB();
  const token = await signIn(db, { username: "abdullahf1f5bb" });
  await createInvites(call("/admin/invites", { method: "POST", token, body: {} }), { DB: db }, ctx);

  const response = await listInvites(call("/admin/invites?state=all", { token }), { DB: db }, ctx);
  assert.equal(response.status, 200);
  const payload = await body(response);
  assert.equal(payload.invites.length, 1);
  assert.match(payload.invites[0].hint, /^FM-[0-9A-HJKMNP-TV-Z]{4}-\*{4}$/);
  assert.equal(payload.invites[0].code, undefined, "a list row carries no plaintext code");
});

test("list: an empty table answers an empty list, not an error", async () => {
  const db = new FakeDB();
  const token = await signIn(db, { username: "abdullahf1f5bb" });
  const response = await listInvites(call("/admin/invites?state=all", { token }), { DB: db }, ctx);
  assert.equal(response.status, 200);
  assert.deepEqual(await body(response), { invites: [], count: 0 });
});

test("revoke: the row reflects the server's answer", async () => {
  const db = new FakeDB();
  const token = await signIn(db, { username: "abdullahf1f5bb" });
  const created = await body(await createInvites(call("/admin/invites", { method: "POST", token, body: {} }), { DB: db }, ctx));
  const id = created.invites[0].id;

  const ok = await revokeInvite(call(`/admin/invites/${id}/revoke`, { method: "POST", token }), { DB: db }, id, ctx);
  assert.equal(ok.status, 200);
  assert.deepEqual(await body(ok), { ok: true });
  assert.ok(db.invites[0].revoked_at > 0, "revoked_at is written");

  const again = await revokeInvite(call(`/admin/invites/${id}/revoke`, { method: "POST", token }), { DB: db }, id, ctx);
  assert.equal(again.status, 200, "revoking twice is idempotent");

  const missing = await revokeInvite(
    call("/admin/invites/inv_000000000000/revoke", { method: "POST", token }), { DB: db }, "inv_000000000000", ctx,
  );
  assert.equal(missing.status, 404);
  assert.deepEqual(await body(missing), { error: "not_found" });
});

test("revoke: a non-owner cannot revoke", async () => {
  const db = new FakeDB();
  const ownerToken = await signIn(db, { username: "abdullahf1f5bb" });
  const created = await body(await createInvites(call("/admin/invites", { method: "POST", token: ownerToken, body: {} }), { DB: db }, ctx));
  const strangerToken = await signIn(db, { username: "someoneelse", id: "u_other2" });

  const response = await revokeInvite(
    call(`/admin/invites/${created.invites[0].id}/revoke`, { method: "POST", token: strangerToken }),
    { DB: db }, created.invites[0].id, ctx,
  );
  assert.equal(response.status, 401);
  assert.equal(db.invites[0].revoked_at, null, "the row is untouched");
});

test("users: the list is behind the same gate", async () => {
  const db = new FakeDB();
  const ownerToken = await signIn(db, { username: "abdullahf1f5bb" });
  const ok = await listUsers(call("/admin/users", { token: ownerToken }), { DB: db }, ctx);
  assert.equal(ok.status, 200);
  assert.equal((await body(ok)).count, 1);

  const strangerToken = await signIn(db, { username: "someoneelse", id: "u_other3" });
  const refused = await listUsers(call("/admin/users", { token: strangerToken }), { DB: db }, ctx);
  assert.equal(refused.status, 401);
});

// ---- the throttle counts failures only ---------------------------------

test("throttle: successful owner calls never spend the budget", async () => {
  const db = new FakeDB();
  const token = await signIn(db, { username: "abdullahf1f5bb" });

  for (let i = 0; i < 30; i += 1) {
    const response = await createInvites(call("/admin/invites", { method: "POST", token, body: {} }), { DB: db }, ctx);
    assert.equal(response.status, 201, `call ${i + 1} is allowed`);
  }
  assert.equal(db.throttle.get(`admin:${IP}`), undefined, "no failure was ever recorded");
  assert.equal(db.invites.length, 30);
});

test("throttle: the twenty-first failure in an hour is blocked", async () => {
  const db = new FakeDB();

  for (let i = 0; i < 20; i += 1) {
    const response = await createInvites(
      call("/admin/invites", { method: "POST", adminToken: "wrong", body: {} }),
      { DB: db, ADMIN_TOKEN: "the-admin-token" },
      ctx,
    );
    assert.equal(response.status, 401, `failure ${i + 1} is answered as unauthorized`);
  }

  const blocked = await createInvites(
    call("/admin/invites", { method: "POST", adminToken: "wrong", body: {} }),
    { DB: db, ADMIN_TOKEN: "the-admin-token" },
    ctx,
  );
  assert.equal(blocked.status, 429);
  assert.deepEqual(await body(blocked), { error: "too_many_attempts" });
  assert.ok(Number(blocked.headers.get("Retry-After")) > 0);

  const ownerToken = await signIn(db, { username: "abdullahf1f5bb" });
  const ownerBlocked = await createInvites(
    call("/admin/invites", { method: "POST", token: ownerToken, body: {} }), { DB: db }, ctx,
  );
  assert.equal(ownerBlocked.status, 429, "a blocked address is blocked for everyone until the window turns");
});
