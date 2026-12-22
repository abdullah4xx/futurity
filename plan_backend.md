# FutureMe — Backend Build Spec
## Stage 1: accounts and identity (public Cloudflare Worker + D1)

- Document type: build instructions for a coding agent
- Owner: Abdullah (GitHub `abdullah4xx`)
- Status: stage 1 approved to build. Stages 2 to 5 appear here only as contracts that stage 1 must not break.
- Version 1.0, 22 December 2026

---

## 0. How to use this document

You are a coding agent. You have the repository and this document. You do not have the conversation that produced it, and you cannot ask the owner questions. Everything you need to build stage 1 is written below.

- Build exactly stage 1. Sections 6, 8 and 9 constrain later work; they are not tasks for now.
- Section 9 lists decisions that are closed. Do not reopen them, do not "improve" them, and do not add anything that contradicts them.
- Never write a secret value into any file, commit, log, test, README or chat message. Section 7 names the two secrets and says how the owner sets them.
- Cloudflare's free plan only. No paid service, no card, no R2, no email or SMS provider, no external database, no third-party auth.
- The Android app is not touched in this stage. Do not edit `app/`, the Gradle files, `public/` or `metadata.json`.
- Section 7 ends with a definition of done. That checklist, not your own judgement, decides whether the work is finished.

---

## 1. The system in plain words

FutureMe lets a person write a letter or record a voice note now and have it delivered later, to themselves or to someone they name. It exists as an Android app and a web page, with Telegram as an optional extra channel.

The backend is two Cloudflare Workers over one D1 database.

**The public Worker owns accounts and identity.** It is the only part of the system that knows who a person is. It creates accounts, verifies passwords, and issues a session token. Every later request from the app carries that token. Stage 1 is this worker and nothing else.

**The private Worker owns message storage** (stage 2, not built now). It never trusts a username sent by the app. Before touching any data it asks the public Worker whose token this is.

**Messages live in one private GitHub repository owned by the project**, one folder per user, and are encrypted on the device before they leave it. The server stores ciphertext it cannot read. The wrapping key for that ciphertext never reaches the server either; the server holds only a locked copy (the "envelope") that only the password can open.

**Signup needs an invite code** issued by the owner. There is no open registration.

Why the split exists: identity and letters fail differently. Losing the accounts service must not expose letters, and a bug in the letters service must not be able to impersonate an account. Keeping them in separate workers with the token as the only bridge keeps each one's blast radius small.

What stage 1 must produce: a Worker that creates an account from an invite code, signs a person in, hands out and checks session tokens, changes a password, and stores the (unreadable) key envelope that stage 3 fills in. Nothing about messages.

---

## 2. The repository, the branch, and where the worker goes

- Repository: `https://github.com/abdullah4xx/futureme` (public).
- Default branch: `main`.
- Start from commit: `2f378f87c2f80b4981b09ce87c234e4eab527ce0` — message "feat(auth): integrate biometric authentication and vault screen", 22 December 2026.

What is in the repo today: an Android app only. Kotlin and Jetpack Compose, package `com.aistudio.futureme.kvqmxr`, `minSdk 24`, `compileSdk 37`. It is a finished-looking interface running entirely on mock data: Room and DataStore are commented out of the Gradle build, so every account and every message lives in memory and dies with the process. There is no worker, no README, no LICENSE, and no CI. It already declares an interface `AuthRepository.signIn(username, password): Result<UserAccount>`, which is the app-side shape the login endpoint below will fill later.

Create one new top-level folder, `worker/`, at the repository root. Do not modify anything else at the root. Do not touch `app/`, `gradle/`, `build.gradle.kts`, `settings.gradle.kts`, `public/` or `metadata.json`.

```
worker/
  wrangler.toml            worker name, entry point, D1 binding, compatibility date
  package.json             wrangler as the only devDependency; scripts: dev, deploy, migrate
  .gitignore               node_modules, .wrangler, .dev.vars
  README.md                setup in English then Arabic; endpoints; curl examples
  migrations/
    0001_accounts.sql      the whole stage-1 schema
  src/
    index.js               default export, router, CORS/preflight, top-level error handling
    http.js                json()/err()/readJson(), request size limit, validation helpers
    crypto.js              sha256 hex, random tokens, PBKDF2, timing-safe compare, invite codes
    db.js                  ids, timestamps, userOut(), activity log, throttle helpers
    auth.js                signup, login, logout, me, password, requireAuth()
    keys.js                envelope validation and the GET/PUT key-envelope endpoints
    admin.js               invite management and the user list, behind the admin token
  test/
    helpers.test.mjs       node:test unit tests for pure helpers (no network, no D1)
    smoke.mjs              end-to-end script against a running worker (local or deployed)
```

Conventions:

- ES modules. Entry point is `export default { async fetch(request, env, ctx) }`. No router library, no framework, no runtime dependency at all: the Workers runtime and `env.DB` are everything.
- `wrangler` is a devDependency only. There is no build step; the source is deployed as written.
- Identifiers, comments and commit messages in English. The README is bilingual, English first then Arabic, because the owner reads Arabic.
- Small commits with clear messages (`feat(worker): signup with invite code`, `fix(worker): sliding session expiry`), not one giant commit.
- Nothing in this stage serves HTML. The worker answers JSON only.

---

## 3. The data model

One migration file, `worker/migrations/0001_accounts.sql`, containing exactly the SQL below. D1 is SQLite: integer timestamps are epoch milliseconds, booleans are 0 and 1, and there are no foreign-key constraints (D1 does not enforce them by default, so do not pretend it does).

```sql
-- FutureMe · 0001_accounts.sql
-- Accounts and identity only. Messages, the private worker and the GitHub
-- message repository come later; nothing here assumes how they are stored.

CREATE TABLE IF NOT EXISTS users (
  id             TEXT PRIMARY KEY,              -- "u_" + 16 hex
  username       TEXT NOT NULL,                 -- exactly as typed, for display
  username_lower TEXT NOT NULL UNIQUE,          -- the lookup key, always lowercase
  display_name   TEXT NOT NULL DEFAULT '',
  pass_hash      TEXT NOT NULL,                 -- PBKDF2-SHA256 output, hex
  pass_salt      TEXT NOT NULL,                 -- 16 random bytes, hex, one per user
  pass_algo      TEXT NOT NULL,                 -- "pbkdf2:<iterations>:<pepper 0|1>"
  invite_id      TEXT,                          -- invite_codes.id spent at signup
  created_at     INTEGER NOT NULL,
  updated_at     INTEGER NOT NULL,
  disabled       INTEGER NOT NULL DEFAULT 0,
  last_login_at  INTEGER
);

CREATE TABLE IF NOT EXISTS invite_codes (
  id         TEXT PRIMARY KEY,                  -- "inv_" + 12 hex
  code_hash  TEXT NOT NULL UNIQUE,              -- SHA-256 of the normalized code
  code_hint  TEXT NOT NULL,                     -- "FM-7K3Q-****" for admin lists
  note       TEXT NOT NULL DEFAULT '',          -- who it was made for, free text
  created_at INTEGER NOT NULL,
  expires_at INTEGER,                           -- NULL = never expires
  max_uses   INTEGER NOT NULL DEFAULT 1,
  uses       INTEGER NOT NULL DEFAULT 0,
  used_by    TEXT,                              -- users.id of the latest signup
  used_at    INTEGER,
  revoked_at INTEGER
);
CREATE INDEX IF NOT EXISTS idx_invites_state ON invite_codes (revoked_at, expires_at);

CREATE TABLE IF NOT EXISTS sessions (
  id           TEXT PRIMARY KEY,                -- SHA-256 of the token, never the token
  user_id      TEXT NOT NULL,
  created_at   INTEGER NOT NULL,
  expires_at   INTEGER NOT NULL,                -- sliding: refreshed on use
  last_seen_at INTEGER,
  ua           TEXT NOT NULL DEFAULT '',
  platform     TEXT NOT NULL DEFAULT 'app',     -- app | web | telegram
  revoked_at   INTEGER
);
CREATE INDEX IF NOT EXISTS idx_sessions_user ON sessions (user_id);
CREATE INDEX IF NOT EXISTS idx_sessions_exp  ON sessions (expires_at);

CREATE TABLE IF NOT EXISTS user_keys (
  user_id     TEXT PRIMARY KEY,
  envelope    TEXT NOT NULL,                    -- JSON, validated shape, never interpreted
  key_version INTEGER NOT NULL DEFAULT 1,
  created_at  INTEGER NOT NULL,
  updated_at  INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS user_settings (
  user_id    TEXT PRIMARY KEY,
  data       TEXT NOT NULL DEFAULT '{}',        -- JSON object, at most 8192 bytes, opaque to the server
  version    INTEGER NOT NULL DEFAULT 1,        -- incremented on every write
  updated_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS auth_throttle (
  key           TEXT PRIMARY KEY,               -- "login:<username>|<ip>", "signup:<ip>", "admin:<ip>"
  fails         INTEGER NOT NULL DEFAULT 0,
  window_start  INTEGER NOT NULL,
  blocked_until INTEGER
);

CREATE TABLE IF NOT EXISTS activity (
  id        INTEGER PRIMARY KEY AUTOINCREMENT,
  ts        INTEGER NOT NULL,
  user_id   TEXT,
  actor     TEXT NOT NULL DEFAULT 'api',        -- "api", "admin", or the username
  action    TEXT NOT NULL,                      -- signup | login | logout | password_changed
                                                -- | keys_set | invite_created | invite_revoked
  entity    TEXT,                               -- "user" | "invite" | "session"
  entity_id TEXT,
  detail    TEXT                                -- short JSON, never a secret or a password
);
CREATE INDEX IF NOT EXISTS idx_activity_ts ON activity (ts);
```

Why each table and column exists:

**users** — one row per person, and the only identity record in the system.
- `id` is opaque and generated by the server. Nothing outside the database should ever build one from a pattern; treat it as an unguessable string.
- `username` keeps what the person typed so it can be shown back to them; `username_lower` is what every lookup uses and what the UNIQUE constraint protects. Two people cannot be "Abdullah" and "abdullah".
- `display_name` is optional decoration. It defaults to the username and is never used for login.
- `pass_hash`, `pass_salt`, `pass_algo` are the password verifier (section 5). `pass_algo` carries the iteration count and whether a pepper was used, so the parameters can be raised later without invalidating existing accounts: an old row keeps verifying with its own recorded parameters.
- `invite_id` records which code let this account in. It is the audit trail for "who invited this person".
- `disabled` is a kill switch for an account that must stop working without being deleted. Stage 1 has no endpoint that sets it; the admin path sets it by SQL if it is ever needed.
- `last_login_at` is for the owner's admin listing, not for security decisions.

**invite_codes** — the only door into signup.
- The plaintext code is never stored. `code_hash` is the SHA-256 of the normalized code (section 5), which is enough to look a code up when someone presents it and useless if the database leaks.
- `code_hint` keeps the first block (`FM-7K3Q-****`) so the owner can tell codes apart in a list without the database being able to reproduce them.
- `expires_at` NULL means the code never expires; `max_uses` allows a multi-use code (default 1); `uses` counts successful signups; `used_by` and `used_at` record the latest one.
- `revoked_at` kills a code without deleting its history. A revoked code fails even if it has uses left.

**sessions** — one row per signed-in device or browser.
- `id` is the SHA-256 of the token, never the token. A database leak therefore yields no usable session.
- `expires_at` slides forward on use (section 5), so an active device is never logged out and an abandoned token dies.
- `platform` says which client created it (`app`, `web`, `telegram`). It is recorded now because the Telegram channel will later sign in through the same table, and adding the column later would mean a migration for no reason.
- `revoked_at` allows a single session to be killed (logout) without deleting the row, so the audit trail survives.

**user_keys** — the encryption envelope from stage 3, stored from stage 1.
- `envelope` is one JSON document, validated for shape and size but never interpreted, decrypted or derived from. Keeping it as a single JSON column rather than one column per KDF field is deliberate: it lets the device add a recovery wrapper, change the KDF, or bump the format without a database migration, and it keeps the accounts layer from ever needing to understand cryptography.
- `key_version` increments on every replacement so a device can tell whether the envelope it holds is stale.
- A user with no row here simply has no envelope yet. Stage 3 refuses to store a message until one exists.

**user_settings** — the account's preferences, so a new phone gets them back without any other service.
- `data` is one JSON object, at most 8192 bytes serialized. The server validates that it is an object of that size and stores the text verbatim: it never reads a field out of it, never validates its keys and never interprets its values. The app owns the shape, which means adding a preference never needs a migration.
- `version` increments on every write and is what `PUT /settings` compares against, so a second device cannot silently overwrite a newer choice.
- `updated_at` is for display and for the app to decide whether it needs to pull.
- This table holds preferences only, never content and never secrets: no message text, no recipient names, no password, no envelope, no key material. It is stored in clear, so anything that must stay private does not belong here.

**auth_throttle** — brute-force protection, one row per watched key.
- `fails` counts failures inside the current window; `window_start` is when that window began; `blocked_until` is set when the limit is crossed and is what the request path checks first.

**activity** — an append-only log of the events the owner may need to explain later (who signed up, when a password changed, which invite was made or revoked). `detail` holds a short JSON string and must never contain a password, a token, a hash, a salt or a code.

---

## 4. The HTTP API

### 4.1 Conventions that apply to every endpoint

- Every response is JSON with `Content-Type: application/json; charset=utf-8` and `Cache-Control: no-store`. No HTML, no redirects, no plain text.
- Request bodies are JSON objects, maximum 16 KB. A body over the limit gets `413 too_large`; a body that is not a JSON object gets `400 bad_request`. Missing body on a POST is treated as `{}` and then fails validation like any other bad input.
- All timestamps in and out are integer epoch milliseconds.
- Success bodies are objects. A trivial success is `{"ok":true}`.
- Failure bodies are exactly `{"error":"<code>"}` with the HTTP status from the table below. Never add a stack trace, a SQL error, a field value or an internal message to a response. `429` responses also carry `Retry-After: <seconds>`.
- Authentication is either `Authorization: Bearer fm_...` (the app) or the cookie `fm_session` (the web page, later). Both are the same session row. A request with both uses the header.
- Any endpoint that requires authentication and does not get a valid one answers `401 unauthorized`, whether the token is missing, unknown, expired or revoked. Do not distinguish those cases in the response.
- A request authenticated by cookie, with a method other than GET/HEAD, must carry an `Origin` header equal to the worker's own origin, or it gets `403 csrf`. Requests authenticated by header are not subject to this check (they cannot be forged by a browser).
- The client IP for throttling is `CF-Connecting-IP` only. Never `X-Forwarded-For`.
- Paths are matched exactly. `/auth/me/` and `/AUTH/ME` are `404`. Unknown paths are `404 not_found`; a known path with the wrong method is `405 method_not_allowed`.
- `OPTIONS` on any path returns `204` with `Access-Control-Allow-Methods: GET,POST,PUT,DELETE,OPTIONS` and `Access-Control-Allow-Headers: Authorization,Content-Type,X-Admin-Token`. There is no `Access-Control-Allow-Origin` in this stage: the app is not a browser, and the web page will later be served by this same worker, so no cross-origin access is needed. Do not add a wildcard.

### 4.2 Error codes

| Code | HTTP | Meaning |
|---|---|---|
| `bad_request` | 400 | Body missing, not an object, or a required field missing or the wrong type. |
| `weak_password` | 400 | Password shorter than 8 or longer than 128 characters, or equal to the username. |
| `invalid_invite` | 400 | Invite code is unknown, or malformed after normalization. |
| `invite_expired` | 400 | Invite code exists but its `expires_at` has passed. |
| `invite_exhausted` | 400 | Invite code exists but is revoked, or its uses are used up. |
| `bad_envelope` | 400 | The key envelope failed the structural validation in section 6. |
| `unauthorized` | 401 | No valid session for an endpoint that needs one. |
| `invalid_credentials` | 401 | Wrong username or wrong password. The same code for both. |
| `admin_unauthorized` | 401 | Missing or wrong `X-Admin-Token`. |
| `account_disabled` | 403 | The account exists and the password was right, but `disabled = 1`. |
| `csrf` | 403 | Cookie-authenticated write without a matching `Origin`. |
| `username_taken` | 409 | The username is already in use. |
| `key_envelope_required` | 409 | A password change on an account that has keys, sent without a new envelope. |
| `settings_conflict` | 409 | The `ifVersion` sent with a settings write is older than the stored version. |
| `method_not_allowed` | 405 | Path exists, method does not. |
| `not_found` | 404 | No such path, or no such invite id. |
| `too_large` | 413 | Request body over 16 KB. |
| `too_many_attempts` | 429 | Throttled (section 5). |
| `internal_error` | 500 | Anything uncaught. Log the real error server-side, return only this code. |

Two shapes appear throughout the document and are defined once here.

`user` — what the API ever says about a person:

```json
{ "id": "u_9f2c1a77b3e04d58", "username": "abdullah", "displayName": "Abdullah", "createdAt": 1766422800000 }
```

`keys` — the encryption envelope holder, `null` when the account has none:

```json
{ "version": 1, "envelope": { "version": 1, "kdf": { "...": "..." }, "wrap": { "...": "..." } } }
```

`pass_hash`, `pass_salt`, `pass_algo`, session ids and invite `code_hash` never appear in any response.

### 4.3 Endpoints

---

#### GET /

No auth. A deployment sanity check.

Response `200`:

```json
{ "service": "futureme-accounts", "version": 1, "time": 1766422800000 }
```

---

#### GET /health

No auth.

Response `200`:

```json
{ "ok": true, "time": 1766422800000 }
```

No database call. This endpoint must answer even if D1 is unreachable.

---

#### POST /auth/signup

No auth. Rate limited: `signup:<ip>`, 5 attempts per hour.

Request:

```json
{
  "username": "abdullah",
  "password": "correct horse battery",
  "inviteCode": "FM-7K3Q-9WXD",
  "displayName": "Abdullah",
  "keyEnvelope": null
}
```

- `username` required, string, validated as in section 5.
- `password` required, string, 8 to 128 characters, not equal to the username ignoring case.
- `inviteCode` required, string, normalized and hashed as in section 5.
- `displayName` optional, string, trimmed, 1 to 64 characters, default is the username as typed.
- `keyEnvelope` optional, object or null. Present from stage 3 onwards; when present it is validated as in section 6 and stored. Stage 1 clients send nothing.

Response `201`:

```json
{
  "user": { "id": "u_9f2c1a77b3e04d58", "username": "abdullah", "displayName": "Abdullah", "createdAt": 1766422800000 },
  "token": "fm_7Qm2...43chars",
  "keys": null
}
```

Signup signs the person in: it creates a session and returns its token, so the app does not need a second call. `keys` is the stored envelope if one was sent, otherwise `null`.

Errors: `bad_request`, `weak_password`, `invalid_invite`, `invite_expired`, `invite_exhausted`, `username_taken`, `bad_envelope`, `too_many_attempts`, `too_large`, `internal_error`.

Order of checks, and this order is a requirement because it decides what an attacker learns and what a race can break:

1. Validate the body shape and the username and password format. (`bad_request`, `weak_password`)
2. Normalize the invite code, hash it, load the invite row. (`invalid_invite`)
3. Check the invite is usable: not revoked, not expired, `uses < max_uses`. (`invite_expired`, `invite_exhausted`)
4. Check `username_lower` is not already taken. (`username_taken`)
5. Spend the invite with a guarded update:
   ```sql
   UPDATE invite_codes
      SET uses = uses + 1, used_by = ?, used_at = ?
    WHERE id = ? AND revoked_at IS NULL AND uses < max_uses
      AND (expires_at IS NULL OR expires_at > ?)
   ```
   If `meta.changes` is not 1, another request spent the last use first: answer `invite_exhausted`. This guarded update, not the check in step 3, is what makes a single-use code single-use.
6. Hash the password (section 5).
7. Insert the user row. If the insert fails on the unique `username_lower` constraint, release the invite again with `UPDATE invite_codes SET uses = uses - 1, used_by = NULL, used_at = NULL WHERE id = ?` and answer `username_taken`. This compensating update is required: without it a lost race burns a code.
8. Create the session, write the `activity` rows for `signup` and `invite_used`, and return `201`.

---

#### POST /auth/login

No auth. Rate limited: `login:<username>|<ip>`, 8 failures per 15 minutes.

Request:

```json
{ "username": "abdullah", "password": "correct horse battery", "platform": "app" }
```

- `platform` optional, one of `app`, `web`, `telegram`, default `app`. Anything else is `bad_request`.

Response `200`:

```json
{
  "user": { "id": "u_9f2c1a77b3e04d58", "username": "abdullah", "displayName": "Abdullah", "createdAt": 1766422800000 },
  "token": "fm_7Qm2...43chars",
  "keys": { "version": 1, "envelope": { "...": "..." } },
  "session": { "createdAt": 1766422800000, "expiresAt": 1769014800000, "platform": "app" }
}
```

`keys` is returned on login because a new device needs the envelope to open its own copy of the message key with the password the person just typed. This is the only reason the envelope is readable at all, and it is unreadable without that password.

Errors: `bad_request`, `invalid_credentials`, `account_disabled`, `too_many_attempts`, `too_large`, `internal_error`.

Behaviour: a blocked throttle key answers `too_many_attempts` before the password is checked. A wrong username and a wrong password both answer `invalid_credentials` after the same amount of work; do not skip the hash for an unknown username, or the timing tells an attacker which usernames exist (hash a dummy password in that case). A successful login clears the throttle row for that key, updates `last_login_at`, and writes an `activity` row.

When `platform` is `web`, the response also sets the cookie `fm_session` with the same token: `HttpOnly; Secure; SameSite=Lax; Path=/; Max-Age=2592000`. For `app` and `telegram`, no cookie.

---

#### GET /auth/me

Auth required.

Response `200`:

```json
{
  "user": { "id": "u_9f2c1a77b3e04d58", "username": "abdullah", "displayName": "Abdullah", "createdAt": 1766422800000 },
  "keys": { "version": 1, "envelope": { "...": "..." } },
  "session": { "createdAt": 1766422800000, "expiresAt": 1769014800000, "platform": "app" }
}
```

This is the endpoint stage 2's private worker will call, through a Cloudflare service binding, to learn who is asking. It must therefore stay cheap and exact: it answers `200` only for a valid session of a non-disabled account, and `401` for everything else. `disabled = 1` answers `401` here (not `403`): to the outside, a disabled account is indistinguishable from an unknown token.

Preferences are deliberately not part of this response. They live at `GET /settings` (below), so this endpoint stays the small, cheap identity check that stage 2 depends on.

Errors: `unauthorized`, `internal_error`.

---

#### POST /auth/logout

Auth required.

Request:

```json
{ "all": false }
```

`all` optional boolean, default `false`. `false` revokes only the session that made the request. `true` revokes every session of the account, including this one.

Response `200`: `{ "ok": true }`, and for cookie sessions also clears the cookie (`fm_session=; Max-Age=0`).

Errors: `unauthorized`, `bad_request`, `internal_error`.

---

#### POST /auth/password

Auth required.

Request:

```json
{ "current": "old password", "new": "new password", "keyEnvelope": { "...": "..." } }
```

- `current` required. Wrong value is `invalid_credentials` (401), and counts toward the login throttle key for this username.
- `new` required, 8 to 128 characters, not equal to the username. Same rules as signup. (`weak_password`)
- `keyEnvelope` optional in shape, mandatory in effect: if the account has a row in `user_keys` and this field is missing or null, the answer is `409 key_envelope_required` and nothing changes. When present it is validated as in section 6 and replaces the stored envelope in the same database operation as the password.

Response `200`: `{ "ok": true }`. The session that made the request stays valid; every other session of the account is revoked.

Errors: `unauthorized`, `bad_request`, `invalid_credentials`, `weak_password`, `key_envelope_required`, `bad_envelope`, `too_many_attempts`, `internal_error`.

Why the envelope is mandatory here: the envelope is the message key wrapped with a key derived from the password. Changing the password without rewrapping makes the old envelope unopenable and every stored letter unreadable forever. The client has the old and the new password in hand at this moment, so it is the only moment the rewrapping can happen. Refusing the change is the safe failure.

---

#### PUT /auth/keys

Auth required. Idempotent replacement.

Request:

```json
{ "current": "the account password", "keyEnvelope": { "...": "..." } }
```

- `current` required, verified against the password hash. This is deliberate: a stolen token must not be able to plant an envelope the thief controls, because that would lock the real owner out of their own letters.
- `keyEnvelope` required, validated as in section 6.

Response `200`:

```json
{ "ok": true, "keys": { "version": 2, "envelope": { "...": "..." } } }
```

If the account had no keys, the new row gets `key_version = 1`. If it had, the stored `key_version` is incremented and returned. Errors: `unauthorized`, `bad_request`, `invalid_credentials`, `bad_envelope`, `too_many_attempts`, `internal_error`.

This endpoint exists in stage 1 so that enabling encryption on an existing account, or rotating the envelope, never needs a new endpoint or a schema change.

---

#### GET /settings

Auth required.

Response `200`:

```json
{ "settings": { "language": "ar", "theme": "black_gold", "notifications": true }, "version": 4, "updatedAt": 1766422800000 }
```

An account that has never written settings gets `200` with `{ "settings": {}, "version": 0, "updatedAt": null }`. Not a `404`: an empty preferences object is a true answer for a new account, and it means the app never has to special-case the first launch.

Errors: `unauthorized`, `internal_error`.

---

#### PUT /settings

Auth required.

Request:

```json
{ "settings": { "language": "ar", "theme": "black_gold" }, "ifVersion": 4 }
```

- `settings` required, a JSON object, at most 8192 bytes serialized. Opaque to the server: it stores the text and never looks inside. Over 8192 bytes is `bad_request`; the 16 KB body limit from section 4.1 still applies first and answers `too_large`.
- `ifVersion` optional integer. When present and not equal to the stored `version`, the answer is `409 settings_conflict` and nothing changes. When absent, the write is unconditional, last write wins.

Response `200`:

```json
{ "ok": true, "version": 5, "updatedAt": 1766422800000 }
```

Errors: `bad_request`, `too_large`, `unauthorized`, `settings_conflict`, `internal_error`.

Why this is not folded into `/auth/me`: that endpoint is the identity check the private worker will call on every message request, and it must stay small and cheap. Preferences are a different concern with a different write pattern, so they get their own two routes and their own row, and a settings write can never turn into an identity operation.

Two rules the app must follow, and the README must repeat: settings are stored in clear, so nothing private goes in them (no letter text, no recipient name); and the password, the envelope and any key material never go here, even though the server would store the bytes.

---

#### POST /admin/invites

Auth: header `X-Admin-Token` must equal `env.ADMIN_TOKEN`, compared in constant time. Rate limited: `admin:<ip>`, 20 requests per hour.

Request:

```json
{ "count": 1, "expiresInDays": 30, "note": "for my brother" }
```

- `count` optional integer 1 to 20, default 1.
- `expiresInDays` optional integer 1 to 365, default 30; `null` means the code never expires.
- `note` optional string, up to 200 characters.

Response `201`:

```json
{
  "invites": [
    { "id": "inv_4c1d9e77a2b0", "code": "FM-7K3Q-9WXD", "note": "for my brother", "expiresAt": 1769014800000 }
  ]
}
```

The plaintext `code` appears here and nowhere else, ever. The database holds only its hash and hint. If the owner loses a code before it is used, they create a new one and revoke the old.

Errors: `admin_unauthorized`, `bad_request`, `too_many_attempts`, `internal_error`.

---

#### GET /admin/invites

Auth: `X-Admin-Token`. Query: `state` (`unused` | `used` | `all`, default `all`), `limit` (1 to 100, default 50), `offset` (default 0).

Response `200`:

```json
{
  "invites": [
    {
      "id": "inv_4c1d9e77a2b0", "hint": "FM-7K3Q-****", "note": "for my brother",
      "maxUses": 1, "uses": 1, "usedBy": "u_9f2c1a77b3e04d58", "usedAt": 1766422800000,
      "createdAt": 1766336400000, "expiresAt": 1769014800000, "revokedAt": null
    }
  ],
  "count": 1
}
```

`unused` means not revoked, not expired, `uses < max_uses`. Errors: `admin_unauthorized`, `bad_request`, `internal_error`.

---

#### POST /admin/invites/{id}/revoke

Auth: `X-Admin-Token`.

Response `200`: `{ "ok": true }`. Sets `revoked_at` to now, which is idempotent: revoking twice is still `200`.

Errors: `admin_unauthorized`, `not_found` (no such id), `internal_error`.

---

#### GET /admin/users

Auth: `X-Admin-Token`. Query: `limit` (1 to 100, default 50), `offset` (default 0).

Response `200`:

```json
{
  "users": [
    {
      "id": "u_9f2c1a77b3e04d58", "username": "abdullah", "displayName": "Abdullah",
      "createdAt": 1766422800000, "lastLoginAt": 1766422800000,
      "disabled": false, "hasKeys": true, "sessions": 2
    }
  ],
  "count": 1
}
```

`sessions` counts live, unrevoked, unexpired sessions. `hasKeys` says whether a `user_keys` row exists. No hashes, no envelopes, no tokens.

Errors: `admin_unauthorized`, `bad_request`, `internal_error`.

---

## 5. Security requirements

These are requirements, not suggestions. Where a number appears, use that number.

### 5.1 Usernames

- Pattern: `^[a-z0-9][a-z0-9._-]{2,31}$` after lowercasing and trimming. That is 3 to 32 characters, starting with a letter or digit, and only lowercase letters, digits, dot, underscore and hyphen.
- Stored twice: `username` exactly as typed (trimmed), `username_lower` lowercased. All lookups use `username_lower`.
- Reserved, refused with `username_taken` so they cannot be claimed: `admin`, `administrator`, `root`, `system`, `futureme`, `support`, `help`, `api`, `www`, `me`, `null`, `undefined`, `test`.
- Display name: trimmed, 1 to 64 characters, default the username as typed. No other validation; it is never used for authentication or lookup.

### 5.2 Passwords

- Length 8 to 128 characters, any characters. No composition rules (no forced digits or symbols): length is what matters and rules only push people towards `Password1!`.
- Refuse a password equal to the username, ignoring case, with `weak_password`.
- Hashing: PBKDF2-HMAC-SHA256, 32-byte output, 16-byte random salt per user, 100,000 iterations by default.
  - Iterations come from `env.PBKDF2_ITER` when it is a number between 10,000 and 500,000; otherwise 100,000. This exists because the Workers free plan limits CPU per request; if a login ever fails with a CPU error (1102), the owner lowers this value and new accounts use it. Existing accounts keep working because their iteration count is recorded in `pass_algo`.
  - Optional pepper: when `env.PASS_PEPPER` is set, the password bytes are first passed through HMAC-SHA256 with the pepper as the key, and the result is what PBKDF2 runs on. This means a leaked database alone is not enough to start cracking passwords. The pepper never leaves the worker.
  - `pass_algo` is `pbkdf2:<iterations>:<1|0>`, the last digit saying whether the pepper was applied. Verification reads the parameters from this string, not from the environment, so changing the environment never locks anyone out.
- Comparison is constant time (`timingSafeEqual` over the hex strings). Never `===` on a hash.
- An unknown username must still cost one hash: hash the submitted password against a fixed dummy salt and return `invalid_credentials`. This keeps login timing from revealing which usernames exist.
- The password is never logged, never written to `activity`, never echoed in an error, and never stored anywhere except as `pass_hash`/`pass_salt`/`pass_algo`.

### 5.3 Session tokens

- Format: the literal prefix `fm_` followed by 32 random bytes encoded as base64url without padding (43 characters). Total 46 characters. Generate with `crypto.getRandomValues`, never `Math.random`.
- Stored as `sessions.id = sha256_hex(token)`. The plaintext token exists only in the response that created it and in the client's storage.
- Lifetime: 30 days, sliding. On every authenticated request, if `expires_at - now` is less than 15 days, set `expires_at = now + 30 days` and update `last_seen_at`. Do the update without blocking the response (`ctx.waitUntil`).
- Revocation is immediate: a revoked or expired session answers `401` on the next request. Deleting a user's rows is never the mechanism; set `revoked_at`.
- Expired and revoked sessions are cleaned up opportunistically (one `DELETE FROM sessions WHERE expires_at < ?` per login, wrapped so a failure never breaks the login).
- A password change revokes every session of that account except the one that made the request. `logout {all:true}` revokes all of them.
- Tokens are never logged, never in a URL, and never in `activity`.

### 5.4 Invite codes

- Alphabet: Crockford base32 without the ambiguous letters: `0123456789ABCDEFGHJKMNPQRSTVWXYZ` (no I, L, O, U). 8 random characters from `crypto.getRandomValues`.
- Displayed and typed as `FM-XXXX-XXXX`. Normalization before hashing: uppercase, remove spaces and hyphens, then require exactly 8 characters all from the alphabet; anything else is `invalid_invite`.
- Stored: `code_hash = sha256_hex(normalized_code)` in `invite_codes.code_hash` (UNIQUE), plus `code_hint` = the first four characters with a mask, e.g. `FM-7K3Q-****`. The plaintext code is returned exactly once, by the admin create endpoint.
- Validity: `revoked_at IS NULL` AND (`expires_at IS NULL` OR `expires_at > now`) AND `uses < max_uses`. Anything else fails: expired is `invite_expired`, revoked or used up is `invite_exhausted`.
- Spending is the guarded `UPDATE` in section 4.3, never a read-then-write. A code with `max_uses = 1` can only ever produce one account, even under concurrent signups.
- Default lifetime is 30 days; `null` means no expiry, and the admin endpoint can set either.
- An invite code is not a secret the system depends on for confidentiality: it only gates registration. Treat it as sensitive anyway: no logging of plaintext codes, no codes in `activity.detail`.

### 5.5 Throttling

Three keys, all in `auth_throttle`, all checked before the expensive work:

| Key | Limit | Window | On exceed |
|---|---|---|---|
| `login:<username_lower>\|<ip>` | 8 failures | 15 minutes | `429 too_many_attempts`, `Retry-After` = seconds left |
| `signup:<ip>` | 5 attempts | 60 minutes | `429 too_many_attempts`, `Retry-After` = seconds left |
| `admin:<ip>` | 20 requests | 60 minutes | `429 too_many_attempts`, `Retry-After` = seconds left |

- For login, a "failure" is `invalid_credentials` or a wrong `current` password. A success deletes the row.
- For signup, an "attempt" is any request that reaches the invite check, whether or not it succeeds. This is what stops someone guessing invite codes.
- `blocked_until` is set to `window_start + window` when the count crosses the limit. If `window_start` is older than the window, the counter resets.
- A throttle write failure must never fail the request; wrap it. A throttle read failure must not open the door: if the table cannot be read, allow the request (availability over a perfect lockout) but log it.
- `Retry-After` is an integer number of seconds, minimum 1.

### 5.6 Transport, headers, limits

- HTTPS only; Cloudflare terminates it. No HTTP fallback.
- Every response: `Cache-Control: no-store`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`.
- Request body limit 16 KB, enforced while reading, not after: check `Content-Length` when present and cap the read itself. A password change with a key envelope is the largest legitimate body and is far below the limit.
- The admin token is compared in constant time. A missing or wrong one is `admin_unauthorized`; do not fall back to a user session, and do not accept it in a query string.
- `env.ADMIN_TOKEN` and `env.PASS_PEPPER` come from `wrangler secret put` (section 7). If either is missing, the endpoints that need it must fail closed: admin endpoints answer `admin_unauthorized`, and password hashing runs without a pepper but records `0` in `pass_algo`.
- No CORS wildcard (section 4.1).
- Never put a secret, a token, a password or a code in a log line, a test fixture, a README example or a commit. Examples in the README use placeholders like `$ADMIN_TOKEN` and `$BASE`.

---

## 6. The encryption contract (stage 3)

Stage 1 does not encrypt anything. It must, however, store the envelope in the shape below and enforce the two rules that make encryption possible later without touching the accounts layer. Build the validation and the endpoints now; build no cryptography on the server, ever.

### 6.1 What the device does

1. Generates a **master key** (MEK): 32 random bytes from the platform CSPRNG, once per account, on the device. It never leaves the device unencrypted.
2. Derives a **key-encryption key** (KEK) from the account password:
   - preferred: Argon2id with `m = 65536` KiB, `t = 3`, `p = 1`, 16-byte random salt;
   - fallback where Argon2 is unavailable: PBKDF2-HMAC-SHA256 with 600,000 iterations and a 16-byte random salt.
   The choice and its parameters are recorded in the envelope, so the server never needs to know which was used.
3. Wraps the MEK with the KEK: AES-256-GCM, a fresh random 12-byte IV, additional authenticated data (AAD) = the ASCII string `futureme-key-v1|<username_lower>`. The ciphertext includes the 16-byte GCM tag. The AAD binds the envelope to the account, so an envelope copied to another account fails to open.
4. Sends the envelope to the server, and sends nothing else: no MEK, no KEK, no password-derived value other than the wrapped blob.

### 6.2 The envelope

```json
{
  "version": 1,
  "kdf": { "algo": "argon2id", "salt": "<base64 16 bytes>", "m": 65536, "t": 3, "p": 1 },
  "wrap": { "algo": "AES-256-GCM", "iv": "<base64 12 bytes>", "ciphertext": "<base64 48 bytes>" },
  "createdAt": 1766422800000
}
```

The PBKDF2 variant replaces the `kdf` object with:

```json
{ "algo": "pbkdf2-sha256", "salt": "<base64 16 bytes>", "iterations": 600000 }
```

### 6.3 What the server validates, and what it must never do

Validate, and reject with `bad_envelope`:

- The whole envelope is an object, at most 4096 bytes serialized, and `version` is exactly `1`.
- `kdf.algo` is `argon2id` or `pbkdf2-sha256`.
- `kdf.salt` is valid base64 decoding to 16 to 32 bytes.
- For `argon2id`: `m` is an integer 8192 to 262144 and a multiple of 1024, `t` is 1 to 10, `p` is 1 to 4. For `pbkdf2-sha256`: `iterations` is an integer 100000 to 2000000.
- `wrap.algo` is exactly `AES-256-GCM`, `wrap.iv` decodes to exactly 12 bytes, `wrap.ciphertext` decodes to 48 to 64 bytes.
- `createdAt`, when present, is an integer.

The server must never: derive a key, decrypt, encrypt, attempt to open the envelope, log its contents, put it in `activity`, or expose it to any account other than the one that owns it. It stores the JSON text verbatim in `user_keys.envelope` and returns it verbatim.

### 6.4 The rules stage 1 must enforce now

1. **Signup accepts an optional envelope** and stores it. Accounts created before the app can produce one simply have no row in `user_keys`.
2. **A password change on an account that has an envelope must carry the rewrapped envelope in the same request**, or be refused with `409 key_envelope_required` and change nothing. This is the rule that keeps letters readable across a password change; a client that cannot rewrap (it has no MEK on that device) cannot change the password from that device.
3. **Replacing the envelope requires the current password** (`PUT /auth/keys`), so a stolen token cannot plant an envelope it controls and lock the owner out.
4. **No endpoint returns another user's envelope**, and no admin endpoint returns any envelope at all.

### 6.5 What stage 3 will add on top, so stage 1 does not block it

- Message content and voice files are encrypted on the device with keys derived from the MEK (for example HKDF-SHA256 with a per-message random salt), never with the password directly, so changing the password does not re-encrypt the archive.
- The private Worker stores ciphertext and metadata only. It can see who wrote what and when, and never the content.
- The accounts layer needs no change: same tables, same endpoints, same envelope column. That is the point of building the envelope now.

---

## 7. D1 setup and deployment

Everything below is run by the owner from the `worker/` folder. Write these commands into `worker/README.md` exactly, in this order, in English and then Arabic.

### 7.1 `worker/wrangler.toml`

```toml
name = "futureme"
main = "src/index.js"
compatibility_date = "2026-12-01"

[[d1_databases]]
binding = "DB"
database_name = "futureme-db"
database_id = "PUT-THE-ID-FROM-WRANGLER-HERE"
migrations_dir = "migrations"

[vars]
PBKDF2_ITER = "100000"
```

There is no `[assets]` block and no `public/` folder in this stage. When the web page arrives in stage 5 it is added with `[assets]` and `run_worker_first` covering `/auth/*` and the admin paths, because a static asset layer that answers first turns every API route into a 404.

`database_id` is not a secret; it is safe in the repo. The two secrets below are not.

### 7.2 Commands, in order

```bash
cd worker
npm install

# 1. Log in to Cloudflare (opens a browser; skip if already logged in)
npx wrangler login

# 2. Create the database, then paste the printed id into wrangler.toml
npx wrangler d1 create futureme-db

# 3. Apply the schema locally (for `wrangler dev`)
npx wrangler d1 migrations apply futureme-db --local

# 4. Apply the schema to the real database
npx wrangler d1 migrations apply futureme-db --remote

# 5. Two secrets. Generate each value with: openssl rand -hex 32
#    Never paste these values into a file, a chat, a commit or this document.
npx wrangler secret put PASS_PEPPER
npx wrangler secret put ADMIN_TOKEN

# 6. Deploy
npx wrangler deploy
```

`wrangler deploy` prints the URL, `https://futureme.<account-subdomain>.workers.dev`. Deployment is manual, from `worker/`, every time. Do not connect Cloudflare's GitHub auto-deploy: on the owner's other project it silently replaced a working worker with the static page and broke the API.

For local development: `npx wrangler dev`, with a `.dev.vars` file next to `wrangler.toml` holding `PASS_PEPPER=...` and `ADMIN_TOKEN=...`. `.dev.vars` is in `.gitignore` and never committed.

### 7.3 Smoke tests

`worker/test/smoke.mjs` runs against a base URL from `BASE_URL` and an admin token from `ADMIN_TOKEN`, and exits non-zero on the first failure. It must cover, in this order:

1. `GET /health` returns `ok: true`.
2. `POST /auth/signup` with a made-up code returns `400 invalid_invite`.
3. `POST /admin/invites` without the admin header returns `401 admin_unauthorized`.
4. `POST /admin/invites` with the header returns one code.
5. `POST /auth/signup` with that code returns `201`, a `token` starting `fm_`, and `keys: null`.
6. The same code again returns `400 invite_exhausted`.
7. `POST /auth/signup` with a second code and the same username returns `409 username_taken`.
8. `GET /auth/me` with the token returns the same user; without it returns `401`.
9. `POST /auth/login` with the right password returns a new token; with the wrong password returns `401 invalid_credentials`.
10. Eight wrong logins in a row make the ninth return `429 too_many_attempts`.
11. `POST /auth/password` with a wrong `current` returns `401`; with the right `current` returns `200`, and the old token for the other session now returns `401` on `/auth/me`.
12. `PUT /auth/keys` with a valid envelope returns `version: 1`; repeating it returns `version: 2`; `POST /auth/password` without an envelope now returns `409 key_envelope_required`.
13. `GET /settings` on a fresh account returns `200` with `version: 0` and `{}`; `PUT /settings` with `ifVersion: 0` returns `version: 1`; repeating the same `ifVersion: 0` returns `409 settings_conflict`; `PUT /settings` without `ifVersion` succeeds and bumps the version.
14. `GET /admin/users` lists the account with `hasKeys: true`.
15. `POST /admin/invites/{id}/revoke` returns `200`; the revoked code then fails signup with `invite_exhausted`.
16. An unknown path returns `404 not_found`; `GET /auth/signup` returns `405 method_not_allowed`; `OPTIONS /auth/login` returns `204`.

`worker/test/helpers.test.mjs` covers the pure functions with `node --test`: username validation, invite normalization (dashes, spaces, lowercase input, ambiguous letters rejected), envelope validation (each bound, each rejection), token format, and the `pass_algo` round trip.

### 7.4 Definition of done

The stage is finished when all of these are true:

- `worker/` exists at the repo root and nothing outside it changed.
- `migrations/0001_accounts.sql` matches section 3, and `wrangler d1 migrations apply --local` runs clean on a fresh database.
- Every endpoint in section 4 exists, with the documented request, response and error codes.
- `node --test worker/test/helpers.test.mjs` passes.
- `node worker/test/smoke.mjs` passes against a local `wrangler dev`, and its output is included in the final report.
- `worker/README.md` is bilingual, English then Arabic, with the section 7.2 commands, the endpoint list, curl examples using `$BASE` and `$ADMIN_TOKEN` placeholders, and a short "what this stage does not do" section.
- No secret, token, password, hash, salt or invite code appears anywhere in the repo, including tests and examples.
- Nothing in `app/`, the Gradle files, `public/` or `metadata.json` was modified.
- The final report states what was built, what was tested, the commit hashes, and anything that deviates from this document and why.

---

## 8. Out of scope for this stage

Do not build, stub, scaffold, "prepare the folder for", or leave a TODO for any of the following. They are separate stages with their own spec. If you find yourself writing a messages table, stop.

- **Messages**: no create, read, list, schedule or delete endpoints, no `messages` table, no delivery logic, no voice handling, no statistics.
- **The private Worker**: not created, not stubbed, not mentioned in `wrangler.toml`. Stage 2 owns it.
- **The GitHub message repository**: nothing reads or writes it in this stage.
- **Google Drive, Google sign-in, and any OAuth project**: dropped by the owner on 22 December 2026. Do not reintroduce Drive, a Google account as a second identity, or an OAuth client as an "obvious next step"; there is nothing left for them to do. Settings that were going to be backed up to Drive now live in D1 with the account (section 4.3), which is simpler and needs no new service.
- **The Telegram bot**: nothing, and see 8.1.
- **The web page**: this worker returns JSON only. No HTML, no assets, no `public/` folder, no `[assets]` block.
- **The Android app**: no changes to `app/`, Gradle, package name, signing or dependencies. Wiring the app's login screen to `/auth/login` is app work after the worker exists.
- **Password reset and recovery**: no endpoint, no email, no security questions. See 9.2, open point A.
- **Admin UI**: no page. See 9.2, open point B.
- **Email, SMS, push notifications**: none.
- **`/openapi.json`**: not required. The web page in stage 5 will be built against this document, not a generated schema.
- **Paid anything**: no R2, no Workers paid features, no Durable Objects, no Queues, no third-party auth or database.

### 8.1 The Telegram promise, and why plaintext intake is forbidden

The product promise is that only the person's own devices can read what they wrote. A normal Telegram bot breaks that promise on the first message: the message arrives at Telegram's servers, is delivered to the bot in plaintext, and is read by the bot's code before anything is encrypted or stored. Encrypting the copy that goes to the repository afterwards does not undo that, and deleting the Telegram copy after saving does not undo it either, because the bot already saw the content. The stored ciphertext would be beside the point.

So the recorded decision is:

- **Stage 1 builds no bot and no Telegram code at all.**
- **When the bot is built, it sends content-free reminders and links only**: "you have a letter arriving today", a link that opens FutureMe and asks the person to sign in. It never receives, forwards or stores message text or voice.
- **Direct intake through the bot (typing a letter to the bot, or sending a voice note to it) waits for a separate explicit decision by the owner** about what the bot is allowed to see, taken with this trade-off in front of him. Until that decision exists, a bot that accepts content is a bug, not a feature.

Write that paragraph into `worker/README.md` under "What this stage does not do", so a later agent reading the repo cannot helpfully add plaintext intake.

### 8.2 What deletion means, and what it does not

Stage 1 stores no messages, but the wording is fixed here so no later stage drifts into a promise the storage cannot keep.

- Deleting a message **cancels its future delivery and hides it** from the app, the web page and every channel. It sets a deleted flag; it does not promise the bytes are gone.
- The messages live in a Git repository, and **Git keeps history**: a deleted message's earlier revision can remain in the repository's history, in clones and in backups. No screen, README, store listing or marketing text may claim the content was erased, shredded, or made unrecoverable from storage. The honest sentence is: "deleting a letter stops it from ever being delivered and hides it from the app".
- **A scheduled delivery rechecks the deleted flag immediately before it sends**, not when it was scheduled. A letter deleted one minute before its time is not delivered.
- **A delete made offline promises nothing until it syncs.** Until the server has the deletion, the delivery can still happen. The app must show the pending state rather than a completed deletion.
- What the encryption does buy is real: the bytes left in history are ciphertext, and without the key they are unreadable. Say that, and only that.

---

## 9. Decisions already made, and the two open points

### 9.1 Closed decisions — do not reopen these

1. **One independent account per person.** No shared password, no family or household grouping, no account switching inside one login. The app's current mock model (an owner with related members) is replaced by this, not modelled by the worker.
2. **An invite code is required to sign up.** The owner issues codes. There is no open registration and no self-serve path in.
3. **Shape, learnt from the owner's other project (GlassTodo), not its code**: the worker lives inside the same repository in a `worker/` folder, data lives in D1, deployment is manual from `worker/`, and clients authenticate with a token in the `Authorization` header. GlassTodo now has real per-user accounts with per-user isolation, and that isolation is the part worth copying. Copy none of its code, data, secrets, names or the old shared-password behaviour.
4. **The accounts layer knows nothing about messages.** Stage 1 stores an opaque, unreadable key envelope and no content of any kind. Encryption arrives in stage 3 without changing the account tables or endpoints.
5. **Two workers, split by responsibility**: the public one owns identity, the private one owns storage and checks identity through the public one. The private worker never trusts a username sent by the app.
6. **Cloudflare's free plan only.** No paid service, no card, no R2, no external database.
7. **The Android app is not modified in this stage.**
8. **English identifiers and comments; the README is bilingual, English then Arabic.** The owner reads Arabic and the project is Arabic-first for its users.
9. **No secret, token, password, hash, salt or invite code is ever written into the repository.** Secrets are set with `wrangler secret put` by the owner.
10. **A password change on an account with keys carries the rewrapped envelope in the same request, or is refused.**
11. **The Telegram bot never receives message content** (section 8.1).
12. **Deletion cancels delivery and hides; it does not claim erasure** (section 8.2).
13. **No Google Drive, no Google sign-in, no OAuth project.** The owner cut all three on 22 December 2026. Preferences that were going to be backed up to Drive now live in D1 with the account, one small JSON blob per user (`user_settings`), read on sign-in and written when something changes. Messages stay in the private repository and the keys stay on the device; neither moves.

### 9.2 The two open points

The owner has not answered these two yet. They are written here as recorded decisions with a default, so the build is not blocked and nothing is silently assumed. If an answer arrives before the work starts, follow the answer; otherwise build the default and say in the final report that the default was used.

**Open point A — password recovery.**

- The question: the message key is born on the device and never reaches the server. If the person forgets their password, nobody, including the project, can open their letters. Two options: (a) accept that, with no recovery at all; (b) at signup the device also produces a 12-word recovery phrase the person writes down, which wraps a second copy of the message key and is stored with the account.
- Default to build if nobody answers: **(a), no recovery.** Concretely: no reset endpoint, no recovery phrase, no `recovery` field in the envelope, and one honest paragraph in the README saying a forgotten password means the letters cannot be read by anyone. Do not add a "reset password" endpoint to be helpful: a reset that cannot rewrap the envelope silently destroys the archive, which is worse than refusing.
- Why it costs nothing to leave open: the envelope is a single JSON document, so option (b) is added later as an extra `recovery` object inside it. No migration, no endpoint change, no change to the account tables.

**Open point B — an admin screen for invite codes.**

- The question: does the owner want a small page to create, list and revoke invite codes, or is curl enough?
- Default to build if nobody answers: **no page.** The four admin endpoints exist and are protected by `X-Admin-Token`, and the README carries the curl commands. A page added later needs no API change, which is exactly why the endpoints are specified now.

---

## Appendix A — reference notes for the tricky parts

These are notes, not the final code. Follow them where they are precise; they exist because each one hides a mistake that is expensive later.

### A.1 Reading a body safely

```js
const MAX_BODY = 16 * 1024;

export async function readJson(request) {
  const declared = Number(request.headers.get("Content-Length") || 0);
  if (declared && declared > MAX_BODY) return { tooLarge: true };
  const raw = await request.text();
  if (raw.length > MAX_BODY) return { tooLarge: true };
  if (!raw.trim()) return { body: {} };
  let body;
  try { body = JSON.parse(raw); } catch { return { bad: true }; }
  if (!body || typeof body !== "object" || Array.isArray(body)) return { bad: true };
  return { body };
}
```

### A.2 Hashing, tokens, comparison

```js
const enc = new TextEncoder();
const hex = (buf) => [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, "0")).join("");
const fromHex = (h) => Uint8Array.from(h.match(/../g).map((x) => parseInt(x, 16)));
const b64u = (bytes) => btoa(String.fromCharCode(...bytes))
  .replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");

export const sha256Hex = async (s) => hex(await crypto.subtle.digest("SHA-256", enc.encode(s)));
export const newToken = () => "fm_" + b64u(crypto.getRandomValues(new Uint8Array(32)));

export function timingSafeEqualStr(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

async function derive(env, password, saltHex, iterations, usePepper) {
  let material = enc.encode(password);
  if (usePepper && env.PASS_PEPPER) {
    const key = await crypto.subtle.importKey(
      "raw", enc.encode(env.PASS_PEPPER), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
    material = new Uint8Array(await crypto.subtle.sign("HMAC", key, material));
  }
  const key = await crypto.subtle.importKey("raw", material, "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits(
    { name: "PBKDF2", salt: fromHex(saltHex), iterations, hash: "SHA-256" }, key, 256);
  return hex(bits);
}

const iterationsOf = (env) => {
  const n = Number(env.PBKDF2_ITER);
  return Number.isFinite(n) && n >= 10000 && n <= 500000 ? Math.round(n) : 100000;
};

export async function makePassword(env, password) {
  const salt = hex(crypto.getRandomValues(new Uint8Array(16)));
  const iterations = iterationsOf(env);
  const usePepper = !!env.PASS_PEPPER;
  const hash = await derive(env, password, salt, iterations, usePepper);
  return { salt, hash, algo: `pbkdf2:${iterations}:${usePepper ? 1 : 0}` };
}

export async function checkPassword(env, password, row) {
  const [scheme, iters, pepperFlag] = String(row.pass_algo || "").split(":");
  if (scheme !== "pbkdf2" || !row.pass_salt || !row.pass_hash) return false;
  const iterations = Number(iters) || 100000;
  const hash = await derive(env, password, row.pass_salt, iterations, pepperFlag === "1");
  return timingSafeEqualStr(hash, row.pass_hash);
}
```

For an unknown username, call `checkPassword` against a fixed dummy row so the timing matches:

```js
const DUMMY = { pass_salt: "00000000000000000000000000000000", pass_hash: "0".repeat(64), pass_algo: "pbkdf2:100000:0" };
```

### A.3 Sessions

```js
const SESSION_TTL = 30 * 24 * 3600 * 1000;
const REFRESH_BELOW = 15 * 24 * 3600 * 1000;

async function createSession(env, userId, request, platform) {
  const token = newToken();
  const id = await sha256Hex(token);
  const now = Date.now();
  await env.DB.prepare(
    "INSERT INTO sessions (id, user_id, created_at, expires_at, last_seen_at, ua, platform) VALUES (?, ?, ?, ?, ?, ?, ?)"
  ).bind(id, userId, now, now + SESSION_TTL, now,
         String(request.headers.get("User-Agent") || "").slice(0, 200), platform).run();
  return token;
}

// returns { ok, userId, sessionId, platform, via } — never throws
async function requireAuth(request, env, ctx) {
  const m = /^Bearer\s+(fm_[A-Za-z0-9_-]{43})$/.exec(request.headers.get("Authorization") || "");
  const cookie = m ? "" : cookieValue(request, "fm_session");
  const token = m ? m[1] : cookie;
  const via = m ? "header" : "cookie";
  if (!token) return { ok: false };
  if (via === "cookie" && !["GET", "HEAD"].includes(request.method)) {
    const origin = request.headers.get("Origin");
    if (!origin || origin !== new URL(request.url).origin) return { ok: false, csrf: true };
  }
  const id = await sha256Hex(token);
  const row = await env.DB.prepare(
    `SELECT s.id, s.user_id, s.expires_at, s.platform, u.username, u.disabled
       FROM sessions s JOIN users u ON u.id = s.user_id
      WHERE s.id = ? AND s.revoked_at IS NULL`
  ).bind(id).first();
  if (!row || row.disabled || row.expires_at <= Date.now()) return { ok: false };
  const now = Date.now();
  if (row.expires_at - now < REFRESH_BELOW) {
    ctx.waitUntil(env.DB.prepare("UPDATE sessions SET expires_at = ?, last_seen_at = ? WHERE id = ?")
      .bind(now + SESSION_TTL, now, id).run());
  }
  return { ok: true, userId: row.user_id, sessionId: id, platform: row.platform, via };
}
```

The token regex `^Bearer\s+(fm_[A-Za-z0-9_-]{43})$` is what makes a malformed header a clean `401` instead of a database lookup.

### A.4 Invite codes

```js
const ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"; // Crockford, no I L O U

const newInviteCode = () => {
  const bytes = crypto.getRandomValues(new Uint8Array(8));
  const chars = [...bytes].map((b) => ALPHABET[b % 32]); // 256 % 32 === 0, so no bias
  return `FM-${chars.slice(0, 4).join("")}-${chars.slice(4).join("")}`;
};

const normalizeInvite = (raw) => String(raw || "").toUpperCase().replace(/[\s-]/g, "");
const inviteShapeOk = (c) => /^[0-9ABCDEFGHJKMNPQRSTVWXYZ]{8}$/.test(c);
```

`code_hint` is `"FM-" + chars.slice(0, 4).join("") + "-****"`. Store `sha256Hex(normalized)` in `code_hash`.

### A.5 Envelope validation

```js
const B64 = /^[A-Za-z0-9+/]+={0,2}$/;
const bytesOf = (s) => (B64.test(s) ? atob(s).length : -1);

function validateEnvelope(env0) {
  if (!env0 || typeof env0 !== "object" || Array.isArray(env0)) return false;
  if (JSON.stringify(env0).length > 4096) return false;
  if (env0.version !== 1) return false;
  const k = env0.kdf, w = env0.wrap;
  if (!k || !w || typeof k !== "object" || typeof w !== "object") return false;
  const salt = bytesOf(k.salt);
  if (salt < 16 || salt > 32) return false;
  if (k.algo === "argon2id") {
    const { m, t, p } = k;
    if (!Number.isInteger(m) || m < 8192 || m > 262144 || m % 1024 !== 0) return false;
    if (!Number.isInteger(t) || t < 1 || t > 10) return false;
    if (!Number.isInteger(p) || p < 1 || p > 4) return false;
  } else if (k.algo === "pbkdf2-sha256") {
    if (!Number.isInteger(k.iterations) || k.iterations < 100000 || k.iterations > 2000000) return false;
  } else return false;
  if (w.algo !== "AES-256-GCM") return false;
  if (bytesOf(w.iv) !== 12) return false;
  const ct = bytesOf(w.ciphertext);
  if (ct < 48 || ct > 64) return false;
  if (env0.createdAt !== undefined && !Number.isInteger(env0.createdAt)) return false;
  return true;
}
```

Return `bad_envelope` for every rejection. Never log the envelope, and never put it in `activity`.

### A.6 Router shape

```js
export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    const p = url.pathname;
    const method = request.method;
    try {
      if (method === "OPTIONS") return new Response(null, { status: 204, headers: PREFLIGHT });
      if (p === "/" && method === "GET") return json({ service: "futureme-accounts", version: 1, time: Date.now() });
      if (p === "/health" && method === "GET") return json({ ok: true, time: Date.now() });
      if (p === "/auth/signup") return method === "POST" ? signup(request, env) : err("method_not_allowed", 405);
      // ... one branch per endpoint in section 4 ...
      return err("not_found", 404);
    } catch (e) {
      console.error("unhandled", e && e.message ? e.message : "error");
      return err("internal_error", 500);
    }
  },
};
```

Every branch returns a `Response`. No branch may throw: `json()` and `err()` are the only constructors. `console.error` gets a message, never a body, a token or a password.

---

## Appendix B — curl walkthrough for the README

```bash
BASE=https://futureme.<account-subdomain>.workers.dev
ADMIN_TOKEN=<the value set with wrangler secret put ADMIN_TOKEN>

# 1. Is it alive
curl -s "$BASE/health"

# 2. Make an invite (the code is printed once; save it)
curl -s -X POST "$BASE/admin/invites" \
  -H "X-Admin-Token: $ADMIN_TOKEN" -H "content-type: application/json" \
  -d '{"count":1,"expiresInDays":30,"note":"first account"}'

# 3. Sign up with it
curl -s -X POST "$BASE/auth/signup" -H "content-type: application/json" \
  -d '{"username":"abdullah","password":"<a long password>","inviteCode":"FM-XXXX-XXXX","displayName":"Abdullah"}'

# 4. Who am I
curl -s "$BASE/auth/me" -H "Authorization: Bearer fm_<token from step 3>"

# 5. Sign in on another device
curl -s -X POST "$BASE/auth/login" -H "content-type: application/json" \
  -d '{"username":"abdullah","password":"<the same password>","platform":"app"}'

# 6. Change the password (no keys yet, so no envelope is required)
curl -s -X POST "$BASE/auth/password" -H "Authorization: Bearer fm_<token>" \
  -H "content-type: application/json" -d '{"current":"<old>","new":"<new>"}'

# 7. Preferences
curl -s "$BASE/settings" -H "Authorization: Bearer fm_<token>"
curl -s -X PUT "$BASE/settings" -H "Authorization: Bearer fm_<token>" \
  -H "content-type: application/json" \
  -d '{"settings":{"language":"ar","theme":"black_gold"},"ifVersion":0}'

# 8. Who has signed up
curl -s "$BASE/admin/users" -H "X-Admin-Token: $ADMIN_TOKEN"

# 9. Kill a code
curl -s -X POST "$BASE/admin/invites/<invite id>/revoke" -H "X-Admin-Token: $ADMIN_TOKEN"
```

Expected failures worth showing in the README, because they are the behaviour the owner will meet: signup without a code (`invalid_invite`), a code used twice (`invite_exhausted`), a wrong password (`invalid_credentials`), a missing token (`unauthorized`), the ninth wrong login in a row (`too_many_attempts`).

---

## Appendix C — ملخص بالعربي (للمالك، وليس تعليمات للوكيل)

- المطلوب في هذه المرحلة: الـWorker العام بس. حسابات وهوية. مفيش رسائل ولا تخزين رسائل ولا بوت تيليجرام.
- التسجيل بكود دعوة انت اللي بتصدره، وكل واحد ليه حساب مستقل بكلمة سر خاصة. مفيش كلمة سر واحدة للكل.
- الـWorker جوه نفس الريبو في فولدر `worker`، البيانات على D1، والنشر يدوي من الفولدر ده.
- التطبيق بياخد توكن بعد الدخول ويبعته في الهيدر مع كل طلب. السيرفر هو اللي بيحدد صاحب الطلب، مش اسم المستخدم اللي التطبيق بيبعته.
- التشفير مش في المرحلة دي، بس مكان المفتاح الملفوف (envelope) موجود من دلوقتي، وتغيير كلمة السر مستحيل يعدي من غير ما الـenvelope يتلفلف من جديد، وإلا الرسائل تبقى مشفرة للأبد.
- الحذف معناه إلغاء التسليم وإخفاء الرسالة، مش محو البايتات من تاريخ الريبو.
- بوت تيليجرام في المرحلة دي مش هيستقبل نص ولا صوت، لأن البوت بيشوف المحتوى قبل أي تشفير. البوت هينبّه بروابط تفتح التطبيق، والاستقبال المباشر قرار منفصل ليك.
- جوجل درايف وتسجيل الدخول بجوجل اتشالوا خلاص بقرارك. الإعدادات بقت محفوظة في قاعدة البيانات مع الحساب، فلو غيّرت التليفون وسجلت دخول تاني هتلاقيها زي ما هي. الرسائل في الريبو الخاص والمفاتيح على جهازك، ومفيش حاجة منهم اتنقلت.
- نقطتين لسه محتاجين قرارك ومكتوبين في المستند كافتراض واضح: استرجاع كلمة السر بعد نسيانها، وهل عايز صفحة لإدارة أكواد الدعوة ولا curl كفاية.
