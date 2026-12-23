# FutureMe — Backend Build Spec

> The product is Futurity. The old name still appears throughout this document
> only because the spec was written before the rename; the two repository names
> are updated, everything else is left as written.

One build. Accounts, sessions, message and voice storage, encryption, delivery, and the Telegram channel. This document is the whole job.

- Owner: Abdullah (GitHub `abdullah4xx`)
- Version 2.0, 22 December 2026
- Read section 0 before anything else. It is the only rule that can get the work rejected outright.

---

## 0. The one rule that outranks everything: do not touch the app's design

The Android app in this repository already has its design. The owner spent days on it: the screens, the matte-black and gold theme, the four theme styles, the fonts, the spacing, the animations, the Arabic and English strings, the layout of every screen. **None of it changes. Not one pixel, not one word, not one padding value.**

Your work is the layer underneath the screens: networking, local storage, state, keys, sync. That is all.

Specifically:

**You may create and edit**
- Everything under `worker/` and `worker-private/`.
- New files under `app/src/main/java/com/example/data/` and `app/src/main/java/com/example/core/`.
- `app/src/main/java/com/example/data/repository/RepositoryContracts.kt` — signatures only, so the repositories can be asynchronous.
- `app/src/main/java/com/example/ui/state/FutureMeViewModel.kt` — only the repository construction at line 71 and the call sites that touch it, so they match the new signatures. No new state field that a screen would have to display, no route changes, no text.
- `app/src/main/java/com/example/data/mock/LocalMockDataStore.kt` and the tests that touch it, so the project still compiles and the existing tests still pass.
- `app/build.gradle.kts` and `gradle/libs.versions.toml` to add the dependencies you need (OkHttp, Room, DataStore, WorkManager, security-crypto, kotlinx-serialization or Moshi). Do not change `applicationId`, `namespace`, `minSdk`, `compileSdk`, signing, or anything the AI Studio build needs.
- `AndroidManifest.xml` only if a permission is genuinely missing (for example `INTERNET`). Say so in your report.

**You may not touch**
- Any file under `app/src/main/java/com/example/ui/` except the two named files above, and even there only the lines described.
- Any file under `app/src/main/res/` (strings, colors, fonts, themes, drawables, icons).
- `MainActivity.kt`.
- `AppStrings.kt`, `Theme.kt`, `Color.kt`, `Type.kt`, `DesignTokens.kt`.
- The package name, the app name, the icon, the splash, the onboarding, the navigation graph.

**If a screen cannot work without changing, you stop.** You write in your report: which screen, what it needs, and the smallest possible change, and you wait. You do not redesign it, you do not add a field to it, you do not "improve" it while you are in there. A visual change is a rejection of the whole delivery, and it is expensive to find late.

One consequence you must respect and must not work around: the app's login screen has a username field and a password field and no invite-code field, because signing up happens on the web page, not in the app. So the app signs in only. Do not add a signup screen, do not add an invite field to the login screen, do not change the login button. Account creation belongs to the web page, which is built against the same endpoints.

The owner has since decided that the app carries the other half of invites: an **owner-only Invite Codes panel** in Settings, the last row of the Settings list. It creates a code, shows that one code in plaintext with copy and share, and lists the existing codes with their status and a revoke action. The list carries only the masked hint (`FM-XXXX-****`), because the server prints a code once, so only the just-created code is copyable. It calls `POST /admin/invites`, `GET /admin/invites?state=all` and `POST /admin/invites/{id}/revoke` with the owner's session token, and it never invents a code when a call fails. The admin gate accepts that session only for the account the owner rule names (`isOwnerUsername()` in `worker/src/owner.js`, mirrored by `OwnerRule.kt` in the app), and it still accepts `X-Admin-Token` for curl.

---

## 1. What is being built

FutureMe lets a person write a letter or record a voice note now and have it delivered at a date they choose. It is an Android app, a web page, and a Telegram channel, over one backend.

The backend is two Cloudflare Workers over two D1 databases, plus one private GitHub repository.

**The public Worker (`futurity`) owns identity.** It creates accounts from invite codes, verifies passwords, issues session tokens, stores each account's preferences, and stores the locked envelope that holds that account's encryption key. It never touches a letter.

**The private Worker (`futurity-private`) owns letters.** It stores messages and voice notes in the private repository, keeps the index that makes them listable and deliverable, runs the delivery clock, and runs the Telegram reminders. Before it does anything for a person it asks the public Worker whose token this is. It never trusts a user id or username sent by the app.

**The private GitHub repository is the content store.** One folder per account, one file per message, encrypted on the device before it is uploaded. The Workers hold ciphertext they cannot open, and the key that opens it never leaves the device.

**The D1 index is not the content store.** It holds what the system must know to work: who owns a message, when it is due, whether it is deleted, and which repository blob holds its ciphertext. Content lives in the repository; the index points at it. This exists because GitHub's API cannot be scanned cheaply on a schedule, and because a person's list of letters must be one indexed query, not a directory walk.

**Signup needs an invite code the owner issues.** There is no open registration.

**Nothing delivers content to a channel.** At the delivery time the message becomes visible in the app and the person gets a content-free nudge ("a letter is due, open FutureMe") through Telegram if they linked it. No email, no WhatsApp, no Telegram message body, ever: any channel that receives content receives it in plaintext, which would break the promise below.

**The promise:** only the person's own devices can read what they wrote. The server stores ciphertext, the index holds timestamps and flags, and the key is wrapped with a key derived from the password on the device. That is why every decision in section 6 is a rule rather than a preference.

What the finished system must do, end to end: create an account with an invite code, sign in on the app, write a text letter, record a voice note, schedule both, see them listed, delete one before it is due and watch it not arrive, receive a content-free Telegram nudge on the due date, open the letter on a second device, change the password and still read every letter, and sign out everywhere.

---

## 2. Repositories, workers, and the complete file tree

### 2.1 The Android repository

- `https://github.com/abdullah4xx/futurity`, branch `main`, start from commit `2f378f87c2f80b4981b09ce87c234e4eab527ce0`.
- Today it is the Android app only. Package `com.aistudio.futureme.kvqmxr`, `namespace com.example`, `minSdk 24`, `compileSdk 37`, Kotlin with Jetpack Compose. Room, DataStore, OkHttp, Retrofit and Moshi are commented out of the Gradle build, so every account and message currently lives in memory in `LocalMockDataStore` and dies with the process. There is no README and no LICENSE.
- You add `worker/` and `worker-private/` at the root, and the app's data layer described in section 9.

```
futurity/                                  (the repo, branch main)
├── app/                                   the Android app — design untouched (section 0)
│   └── src/main/java/com/example/
│       ├── data/
│       │   ├── model/Models.kt            existing models, unchanged
│       │   ├── repository/RepositoryContracts.kt   signatures become suspend
│       │   ├── mock/LocalMockDataStore.kt          kept compiling, no longer used at runtime
│       │   ├── remote/
│       │   │   ├── ApiClient.kt            OkHttp client, base URLs, auth header, error mapping
│       │   │   ├── PublicApi.kt            /auth/*, /settings, /config
│       │   │   ├── PrivateApi.kt           /messages/*, /sync, /telegram/*
│       │   │   ├── Dto.kt                  request/response bodies, JSON (de)serialization
│       │   │   └── ApiResult.kt            success / http error / network error, with the error code
│       │   ├── local/
│       │   │   ├── FutureMeDatabase.kt     Room database
│       │   │   ├── MessageEntity.kt        one row per message
│       │   │   ├── MessageDao.kt           queries the repository needs
│       │   │   └── OutboxEntity.kt         pending uploads and deletes
│       │   ├── crypto/
│       │   │   ├── KeyVault.kt             Keystore + EncryptedSharedPreferences: token, wrapped MEK
│       │   │   ├── Envelope.kt             build/parse the key envelope, wrap/unwrap the MEK
│       │   │   └── MessageCipher.kt        encrypt/decrypt text payloads and voice files
│       │   ├── sync/
│       │   │   ├── SyncWorker.kt           pulls /sync, applies changes
│       │   │   ├── UploadWorker.kt         pushes queued text and voice
│       │   │   └── Scheduler.kt            WorkManager scheduling, backoff, constraints
│       │   └── repository/
│       │       ├── RemoteAuthRepository.kt
│       │       ├── RemoteMessageRepository.kt
│       │       ├── RemotePreferencesRepository.kt
│       │       └── RepositoryContainer.kt  builds the four repositories, replaces line 71 of the ViewModel
│       └── ui/state/FutureMeViewModel.kt   line 71 and call sites only
├── worker/                                public worker (identity)
└── worker-private/                        private worker (letters)
```

### 2.2 The public worker

```
worker/
├── wrangler.toml
├── package.json
├── .gitignore
├── README.md                     setup, both workers, endpoints, curl, the rules this system keeps
├── migrations/
│   └── 0001_accounts.sql
├── src/
│   ├── index.js                  entry, router, preflight, top-level error handling
│   ├── http.js                   json(), err(), readJson(), validation helpers
│   ├── crypto.js                 sha256, tokens, PBKDF2, constant-time compare, invite codes
│   ├── db.js                     ids, userOut(), activity log, throttle
│   ├── auth.js                   signup, login, logout, me, password
│   ├── keys.js                   envelope validation, GET/PUT keys
│   ├── settings.js               GET/PUT settings
│   └── admin.js                  invites and the user list behind the admin token
└── test/
    ├── helpers.test.mjs          node:test, pure functions
    └── smoke.mjs                 end-to-end against a running worker
```

### 2.3 The private worker

```
worker-private/
├── wrangler.toml                 name futurity-private, D1 binding, service binding IDENTITY -> futurity, cron
├── package.json
├── .gitignore
├── migrations/
│   └── 0001_messages.sql
├── src/
│   ├── index.js                  entry, router, cron handler, top-level error handling
│   ├── http.js                   shared helpers (same shapes as the public worker)
│   ├── identity.js               verify a token through the IDENTITY service binding
│   ├── github.js                 the only module that talks to the GitHub API (section 7)
│   ├── messages.js               PUT/GET/PATCH/DELETE message and voice endpoints
│   ├── sync.js                   GET /sync
│   ├── delivery.js               the cron tick and the notification queue
│   ├── telegram.js               link endpoints, the webhook, reminder sending
│   └── ids.js                    id and path validation, ULID checks
└── test/
    ├── paths.test.mjs            path and id validation, message file shape
    └── smoke.mjs                 end-to-end against both workers
```

### 2.4 The private content repository

- `https://github.com/abdullah4xx/futurity-private`, **private**, branch `main`, created once by the owner with a one-line README commit.
- Layout and example paths are in section 3.3.
- The Workers reach it with a fine-grained personal access token, scoped to this one repository, `Contents: Read and write`. It lives in a Worker secret and nowhere else.

---

## 3. The data model

Three stores: the accounts database, the messages index, and the content repository. They are separate on purpose. Losing the accounts database must not expose letters, and a bug in the letters side must not be able to impersonate an account.

### 3.1 The accounts database — `futureme-db` (public worker)

`worker/migrations/0001_accounts.sql`, exactly this:

```sql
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
  note       TEXT NOT NULL DEFAULT '',
  created_at INTEGER NOT NULL,
  expires_at INTEGER,                           -- NULL = never expires
  max_uses   INTEGER NOT NULL DEFAULT 1,
  uses       INTEGER NOT NULL DEFAULT 0,
  used_by    TEXT,
  used_at    INTEGER,
  revoked_at INTEGER
);
CREATE INDEX IF NOT EXISTS idx_invites_state ON invite_codes (revoked_at, expires_at);

CREATE TABLE IF NOT EXISTS sessions (
  id           TEXT PRIMARY KEY,                -- SHA-256 of the token, never the token
  user_id      TEXT NOT NULL,
  created_at   INTEGER NOT NULL,
  expires_at   INTEGER NOT NULL,                -- sliding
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
  data       TEXT NOT NULL DEFAULT '{}',        -- JSON object, at most 8192 bytes, opaque
  version    INTEGER NOT NULL DEFAULT 1,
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
  actor     TEXT NOT NULL DEFAULT 'api',
  action    TEXT NOT NULL,                      -- signup | login | logout | password_changed | keys_set
                                                -- | invite_created | invite_revoked
  entity    TEXT,
  entity_id TEXT,
  detail    TEXT                                -- short JSON, never a secret
);
CREATE INDEX IF NOT EXISTS idx_activity_ts ON activity (ts);
```

Why each piece exists:

- `users` is the only identity record. `id` is opaque and server-generated. `username` keeps what the person typed for display; `username_lower` is the lookup key and the UNIQUE constraint, so "Abdullah" and "abdullah" cannot both exist. `display_name` is decoration and never used for login. `pass_hash`/`pass_salt`/`pass_algo` are the password verifier; `pass_algo` carries the iteration count and pepper flag so the parameters can be raised later without invalidating old rows. `invite_id` is the audit trail for who let this account in. `disabled` is a kill switch with no endpoint: the owner sets it by SQL if it is ever needed.
- `invite_codes` is the only door in. The plaintext code is never stored: `code_hash` is enough to look one up and useless if the database leaks. `code_hint` lets the owner tell codes apart in a list without the database being able to reproduce them. `expires_at` NULL means no expiry, `max_uses` allows multi-use codes, `revoked_at` kills a code without erasing its history.
- `sessions` is one row per signed-in device or browser. `id` is the SHA-256 of the token, never the token, so a database leak yields no usable session. `expires_at` slides on use. `platform` is recorded now because the Telegram channel signs in through the same table. `revoked_at` kills one session without losing the row.
- `user_keys` holds the encryption envelope: one JSON document, validated for shape and size, never interpreted, decrypted or derived from. One JSON column rather than one column per KDF field is deliberate: the device can add a recovery wrapper or change the KDF with no migration, and the accounts layer never needs to understand cryptography. `key_version` increments on every replacement so a device can tell whether its copy is stale. No row means the account has no envelope yet; the app creates one at its first sign-in (section 6.6).
- `user_settings` holds preferences so a new phone gets them back with no other service. `data` is one JSON object, at most 8192 bytes, stored verbatim; the server never reads a field out of it. `version` increments on every write and is what a conditional write compares against, so a second device cannot silently overwrite a newer choice. Preferences only: no letter text, no recipient name, no password, no key material. It is stored in clear.
- `auth_throttle` is the brute-force counter: one row per watched key, with the failure count, the window start, and the block expiry.
- `activity` is append-only and holds the events the owner may need to explain later. `detail` is short JSON and must never contain a password, a token, a hash, a salt or an invite code.

### 3.2 The messages index — `futureme-msg-db` (private worker)

`worker-private/migrations/0001_messages.sql`, exactly this:

```sql
CREATE TABLE IF NOT EXISTS messages (
  id             TEXT PRIMARY KEY,              -- "msg_" + 26 Crockford chars, generated by the app
  user_id        TEXT NOT NULL,                 -- from the identity check, never from the request body
  type           TEXT NOT NULL,                 -- text | voice
  status         TEXT NOT NULL,                 -- upcoming | delivered | deleted
  delivery_at    INTEGER NOT NULL,              -- when it becomes visible
  delivered_at   INTEGER,
  created_at     INTEGER NOT NULL,              -- from the client, clamped to now + 5 minutes
  updated_at     INTEGER NOT NULL,
  deleted_at     INTEGER,
  text_path      TEXT,                          -- repo path of the message JSON
  text_sha       TEXT,                          -- git blob sha of that file
  voice_path     TEXT,                          -- repo path of the .enc file
  voice_sha      TEXT,                          -- git blob sha of the audio
  voice_bytes    INTEGER,                       -- size of the encrypted file
  voice_duration_ms INTEGER,
  rev            INTEGER NOT NULL DEFAULT 1,    -- increments on every accepted change
  delete_pending INTEGER NOT NULL DEFAULT 0     -- 1 while the repo delete still has to happen
);
CREATE INDEX IF NOT EXISTS idx_msg_user_delivery ON messages (user_id, status, delivery_at);
CREATE INDEX IF NOT EXISTS idx_msg_due           ON messages (status, delivery_at);
CREATE INDEX IF NOT EXISTS idx_msg_user_updated  ON messages (user_id, updated_at);

CREATE TABLE IF NOT EXISTS telegram_links (
  user_id   TEXT PRIMARY KEY,
  chat_id   TEXT NOT NULL,
  tg_username TEXT NOT NULL DEFAULT '',
  linked_at INTEGER NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS idx_tg_chat ON telegram_links (chat_id);

CREATE TABLE IF NOT EXISTS telegram_link_codes (
  code_hash  TEXT PRIMARY KEY,                  -- SHA-256 of the 8-char code
  user_id    TEXT NOT NULL,
  created_at INTEGER NOT NULL,
  expires_at INTEGER NOT NULL,
  used_at    INTEGER
);

CREATE TABLE IF NOT EXISTS notifications (
  id         INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id    TEXT NOT NULL,
  message_id TEXT NOT NULL,
  kind       TEXT NOT NULL,                     -- delivered
  created_at INTEGER NOT NULL,
  sent_at    INTEGER,
  attempts   INTEGER NOT NULL DEFAULT 0,
  last_error TEXT
);
CREATE INDEX IF NOT EXISTS idx_notif_pending ON notifications (sent_at, created_at);

CREATE TABLE IF NOT EXISTS write_quota (
  user_id      TEXT NOT NULL,
  window_start INTEGER NOT NULL,               -- start of the rolling hour, ms
  writes       INTEGER NOT NULL DEFAULT 0,
  PRIMARY KEY (user_id, window_start)
);

CREATE TABLE IF NOT EXISTS storage_state (
  key        TEXT PRIMARY KEY,                  -- "github"
  blocked_until INTEGER NOT NULL DEFAULT 0,     -- epoch ms, set when GitHub rate-limits us
  last_error TEXT,
  updated_at INTEGER NOT NULL
);
```

Why each piece exists:

- `messages` is the index, not the content. It answers three questions fast: what does this person have, what is due now, and what changed since a given moment. `user_id` always comes from the verified token, never from the body, which is what stops one account from reading another's letters. `status` is the whole lifecycle (section 8.1). `delivery_at` is the only scheduling fact. `text_path`/`text_sha` and `voice_path`/`voice_sha` point into the repository; the sha is stored because reading a blob by sha is a single GitHub call and does not need a directory lookup. `rev` increments on every accepted change so a client can tell a stale copy from a fresh one. `delete_pending` is the retry flag for the repository delete, because the database delete must not be blocked by a GitHub failure.
- `telegram_links` maps one chat to one account, one row per account. `chat_id` is unique, so two accounts cannot claim the same chat.
- `telegram_link_codes` holds short-lived, single-use codes that connect a chat to an account. Only the hash is stored.
- `notifications` is the outbox for content-free nudges. A row is created in the same transaction as the delivery status change and marked `sent_at` when Telegram accepts it, so a failed send is retried without ever re-delivering a message.
- `write_quota` counts writes per account per hour so a looping or malicious client cannot burn the GitHub token's quota. One row per account per hour window; the limit is 60 writes.
- `storage_state` holds one row, `github`, with the time until which GitHub has told us to stop (rate limit) and the last error. Every GitHub call checks it first; this is what stops a retry storm from burning the token's quota.

### 3.3 The content repository — `abdullah4xx/futurity-private`

One folder per account, one file per message, one file per voice note. Nothing else, and no index files: the index lives in D1, and a second index inside Git would be a second source of truth that drifts.

```
futurity-private/
├── README.md
└── users/
    └── u_9f2c1a77b3e04d58/
        ├── profile.json
        ├── messages/
        │   └── 2026/
        │       └── 12/
        │           └── msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W.json
        └── voice/
            └── msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W.enc
```

Real example paths:

- `users/u_9f2c1a77b3e04d58/messages/2026/12/msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W.json`
- `users/u_9f2c1a77b3e04d58/voice/msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W.enc`
- `users/u_9f2c1a77b3e04d58/profile.json`

Path rules, all enforced by `src/ids.js` before any GitHub call:

- `user_id` must match `^u_[0-9a-f]{16}$`.
- message id must match `^msg_[0-9A-HJKMNP-TV-Z]{26}$` (Crockford base32, no I, L, O, U).
- The month folder in the path is derived from `createdAt` in UTC, `YYYY/MM`. It is cosmetic and never read back: reads always use the path stored in D1.
- The message id is generated **by the app**, not the server. That is what makes an upload idempotent: a retry writes the same path, and the server can recognise it as the same message.
- One file per message rather than one file per conversation per day (the shape sketched in the product document): a per-message file makes a write idempotent, a delete precise, and two devices writing at once conflict-free. The grouping the sketch wanted is what the D1 index provides.

`profile.json` is written once, when the account's first message is stored:

```json
{ "v": 1, "userId": "u_9f2c1a77b3e04d58", "username": "abdullah", "createdAt": 1766422800000 }
```

A message file, exactly this shape (the `enc` block is defined in section 6.4):

```json
{
  "v": 1,
  "id": "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W",
  "userId": "u_9f2c1a77b3e04d58",
  "type": "text",
  "createdAt": 1766422800000,
  "deliveryAt": 1798000000000,
  "enc": {
    "alg": "AES-256-GCM",
    "salt": "ABEiM0RVZneImaq7zN3u/w==",
    "iv": "Dx4tPEtaaXiHlqW0",
    "ciphertext": "imv3CHOegmlisP/QJ5Sdk5ZLkSesPwPB+xpPFlSBWkLyaU9NcXKkGheyIr70Ely6jkswVzEoZiXqNJ5ywE12pBYE/QAKLyLp1N7a3WfqNEqdkm1mqZtRiwwGgVEfvV8umqvrdhde1rZI732h",
    "aad": "futureme-msg-v1|msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W|u_9f2c1a77b3e04d58"
  },
  "meta": { "clientVersion": "1.0.0", "sizeBytes": 108 }
}
```

Rules for that file:

- It contains **no** title, no recipient, no plaintext of any kind. `type`, the two timestamps, the ids and the size are the only things a server or anyone with repository access can learn.
- `deleted` is not written into the file. Deletion is a D1 flag plus the file's removal; a stale copy of the file must never be able to resurrect a deleted letter.
- `v` is the file format version, always `1` for now. A reader that does not recognise `v` refuses to open the file and says so; it never guesses.
- The worker validates the file it is given: it must parse, `id` and `userId` must match the path and the verified identity, `type` must be `text`, `enc.alg` must be `AES-256-GCM`, `enc.salt` must decode to 16 bytes, `enc.iv` to 12 bytes, `enc.ciphertext` to 32 to 65536 bytes, and `enc.aad` must equal the canonical string built from the id and user id. A file that fails is rejected with `bad_payload` and nothing is written.

---

## 4. The public worker API

### 4.1 Conventions that apply to every endpoint, both workers

- Every response is JSON with `Content-Type: application/json; charset=utf-8` and `Cache-Control: no-store`. No HTML, no redirects, no plain text.
- Request bodies are JSON objects, maximum 16 KB on the public worker. A body over the limit is `413 too_large`; a body that is not a JSON object is `400 bad_request`. A missing body on a POST is treated as `{}` and then fails validation like any other bad input. The private worker's voice upload is the one binary endpoint and is described in section 5.
- All timestamps in and out are integer epoch milliseconds.
- Failure bodies are exactly `{"error":"<code>"}` with the status from the table below. Never add a stack trace, a SQL error, a field value or an internal message. `429` and `503` also carry `Retry-After: <seconds>`.
- Authentication is `Authorization: Bearer fm_...` (the app, and the private worker forwarding a token) or the cookie `fm_session` (the web page). Both are the same session row. A request with both uses the header.
- An endpoint that requires authentication and does not get a valid one answers `401 unauthorized`, whether the token is missing, unknown, expired or revoked. Do not distinguish those cases.
- A request authenticated by cookie, with a method other than GET/HEAD, must carry an `Origin` header equal to the worker's own origin, or it gets `403 csrf`. Header-authenticated requests are not subject to this (a browser cannot forge them).
- The client IP for throttling is `CF-Connecting-IP` only. Never `X-Forwarded-For`.
- Paths are matched exactly. Unknown path is `404 not_found`; a known path with the wrong method is `405 method_not_allowed`.
- `OPTIONS` on any path returns `204` with `Access-Control-Allow-Methods: GET,POST,PUT,PATCH,DELETE,OPTIONS` and `Access-Control-Allow-Headers: Authorization,Content-Type,X-Admin-Token,X-FutureMe-Meta`. No `Access-Control-Allow-Origin`: the app is not a browser, and the web page is served by this same worker, so nothing cross-origin is needed. Do not add a wildcard.
- Every response carries `X-Content-Type-Options: nosniff` and `Referrer-Policy: no-referrer`.

### 4.2 Every error code, both workers

| Code | HTTP | Meaning |
|---|---|---|
| `bad_request` | 400 | Body missing, not an object, a required field missing, or the wrong type. |
| `bad_payload` | 400 | A message file or its `enc` block failed validation (section 3.3, section 6.4). |
| `id_invalid` | 400 | A message id or user id does not match its pattern. |
| `delivery_in_past` | 400 | `deliveryAt` is more than 5 minutes before now. |
| `weak_password` | 400 | Password shorter than 8 or longer than 128 characters, or equal to the username. |
| `invalid_invite` | 400 | Invite code unknown or malformed after normalization. |
| `invite_expired` | 400 | Invite code exists but its `expires_at` has passed. |
| `invite_exhausted` | 400 | Invite code is revoked, or its uses are used up. |
| `bad_envelope` | 400 | The key envelope failed the validation in section 6.2. |
| `telegram_code_invalid` | 400 | The Telegram link code is unknown, expired or already used. |
| `unauthorized` | 401 | No valid session for an endpoint that needs one. |
| `invalid_credentials` | 401 | Wrong username or wrong password. The same code for both. |
| `admin_unauthorized` | 401 | Missing or wrong `X-Admin-Token`. |
| `account_disabled` | 403 | Password was right, but the account is disabled. |
| `csrf` | 403 | Cookie-authenticated write without a matching `Origin`. |
| `not_found` | 404 | No such path, or no such invite id. |
| `message_not_found` | 404 | No such message for this account. |
| `method_not_allowed` | 405 | Path exists, method does not. |
| `username_taken` | 409 | The username is already in use. |
| `key_envelope_required` | 409 | Password change on an account that has keys, without a new envelope. |
| `settings_conflict` | 409 | `ifVersion` is older than the stored settings version. |
| `not_editable` | 409 | Changing a message that is no longer `upcoming`. |
| `telegram_not_linked` | 409 | Unlinking a chat that is not linked. |
| `too_large` | 413 | JSON body over 16 KB. |
| `payload_too_large` | 413 | Voice file over 10 MB, or text payload over 64 KB. |
| `too_many_attempts` | 429 | Throttled (section 10). |
| `internal_error` | 500 | Anything uncaught. Log the real error, return only this code. |
| `storage_unavailable` | 502 | GitHub was unreachable or returned 5xx after the retries in section 7.5. |
| `storage_rejected` | 502 | GitHub rejected the write with a 422 that a retry cannot fix. |
| `storage_busy` | 503 | GitHub rate limit. `Retry-After` is set from the reset time. |

Two shapes are used throughout and are defined once here.

`user`:

```json
{ "id": "u_9f2c1a77b3e04d58", "username": "abdullah", "displayName": "Abdullah", "createdAt": 1766422800000 }
```

`keys` — the encryption envelope holder, `null` when the account has none:

```json
{ "version": 1, "envelope": { "version": 1, "kdf": { "...": "..." }, "wrap": { "...": "..." } } }
```

`pass_hash`, `pass_salt`, `pass_algo`, session ids and invite `code_hash` never appear in any response.

### 4.3 Endpoints

#### GET /

No auth. Deployment sanity check.

```json
{ "service": "futurity-accounts", "version": 1, "time": 1766422800000 }
```

#### GET /health

No auth, no database call. Must answer even if D1 is down.

```json
{ "ok": true, "time": 1766422800000 }
```

#### GET /config

No auth. The app reads this once at launch so the private worker's address is not baked into the APK.

```json
{ "privateBaseUrl": "https://futurity-private.<account-subdomain>.workers.dev", "minAppVersion": "1.0.0" }
```

Both values come from `[vars]` in `wrangler.toml`. If `PRIVATE_BASE_URL` is unset the endpoint answers `500 internal_error`; a worker that does not know where letters live cannot pretend it does.

#### POST /auth/signup

No auth. Rate limited: `signup:<ip>`, 5 attempts per hour.

Request:

```json
{
  "username": "abdullah",
  "password": "correct horse battery staple",
  "inviteCode": "FM-7K3Q-9WXD",
  "displayName": "Abdullah",
  "keyEnvelope": null
}
```

- `username` required, validated as in section 10.1.
- `password` required, 8 to 128 characters, not equal to the username ignoring case.
- `inviteCode` required, normalized and hashed as in section 10.4.
- `displayName` optional, trimmed, 1 to 64 characters, defaults to the username as typed.
- `keyEnvelope` optional, object or null; when present it is validated as in section 6.2 and stored. The app sends it: the device builds the envelope during signup on the web page, or on the first sign-in if the account has none yet.

Response `201`:

```json
{
  "user": { "id": "u_9f2c1a77b3e04d58", "username": "abdullah", "displayName": "Abdullah", "createdAt": 1766422800000 },
  "token": "fm_7Qm2...43chars",
  "keys": null,
  "session": { "createdAt": 1766422800000, "expiresAt": 1769014800000, "platform": "app" }
}
```

Signup signs the person in: it creates a session and returns its token, so no second call is needed. `keys` echoes what was stored.

Errors: `bad_request`, `weak_password`, `invalid_invite`, `invite_expired`, `invite_exhausted`, `username_taken`, `bad_envelope`, `too_many_attempts`, `too_large`, `internal_error`.

Order of checks, which is a requirement because it decides what an attacker learns and what a race can break:

1. Validate the body shape, the username and the password. (`bad_request`, `weak_password`)
2. Normalize the invite code, hash it, load the row. (`invalid_invite`)
3. Check the invite is usable: not revoked, not expired, `uses < max_uses`. (`invite_expired`, `invite_exhausted`)
4. Check `username_lower` is free. (`username_taken`)
5. Spend the invite with a guarded update:
   ```sql
   UPDATE invite_codes
      SET uses = uses + 1, used_by = ?, used_at = ?
    WHERE id = ? AND revoked_at IS NULL AND uses < max_uses
      AND (expires_at IS NULL OR expires_at > ?)
   ```
   If `meta.changes` is not 1, another request spent the last use first: answer `invite_exhausted`. This guarded update, not the check in step 3, is what makes a single-use code single-use.
6. Hash the password (section 10.2).
7. Insert the user. If the insert fails on the unique `username_lower` constraint, release the invite with `UPDATE invite_codes SET uses = uses - 1, used_by = NULL, used_at = NULL WHERE id = ?` and answer `username_taken`. This compensating update is required: without it a lost race burns a code.
8. Store the envelope if one was sent, create the session, write `activity` rows for `signup` and `invite_used`, return `201`.

#### POST /auth/login

No auth. Rate limited: `login:<username>|<ip>`, 8 failures per 15 minutes.

Request:

```json
{ "username": "abdullah", "password": "correct horse battery staple", "platform": "app" }
```

`platform` optional, one of `app`, `web`, `telegram`, default `app`.

Response `200`:

```json
{
  "user": { "id": "u_9f2c1a77b3e04d58", "username": "abdullah", "displayName": "Abdullah", "createdAt": 1766422800000 },
  "token": "fm_7Qm2...43chars",
  "keys": { "version": 1, "envelope": { "...": "..." } },
  "session": { "createdAt": 1766422800000, "expiresAt": 1769014800000, "platform": "app" }
}
```

`keys` comes back on login because a new device needs the envelope to open its copy of the message key with the password the person just typed. That envelope is unreadable without that password, which is why returning it is safe.

Errors: `bad_request`, `invalid_credentials`, `account_disabled`, `too_many_attempts`, `too_large`, `internal_error`.

Behaviour: a blocked key answers `too_many_attempts` before the password is checked. A wrong username and a wrong password both answer `invalid_credentials` after the same work: for an unknown username, hash against a fixed dummy row so the timing does not reveal which usernames exist. A success clears the throttle row, updates `last_login_at`, writes an `activity` row. When `platform` is `web`, the response also sets `fm_session` (`HttpOnly; Secure; SameSite=Lax; Path=/; Max-Age=2592000`); for `app` and `telegram` no cookie is set.

#### GET /auth/me

Auth required.

```json
{
  "user": { "id": "u_9f2c1a77b3e04d58", "username": "abdullah", "displayName": "Abdullah", "createdAt": 1766422800000 },
  "keys": { "version": 1, "envelope": { "...": "..." } },
  "session": { "createdAt": 1766422800000, "expiresAt": 1769014800000, "platform": "app" }
}
```

This is also the endpoint the private worker calls, through its service binding, to learn who is asking. It must stay cheap and exact: `200` only for a valid session of a non-disabled account, `401` for everything else. A disabled account answers `401` here, not `403`: to the outside it is indistinguishable from an unknown token. Preferences are deliberately not in this response; they live at `GET /settings`.

Errors: `unauthorized`, `internal_error`.

#### POST /auth/logout

Auth required.

```json
{ "all": false }
```

`all` optional boolean, default `false`. `false` revokes only this session; `true` revokes every session of the account, including this one. Response `200` `{"ok":true}` and, for cookie sessions, a cleared cookie (`fm_session=; Max-Age=0`).

Errors: `unauthorized`, `bad_request`, `internal_error`.

#### POST /auth/password

Auth required.

```json
{ "current": "old password", "new": "new password", "keyEnvelope": { "...": "..." } }
```

- `current` required; a wrong value is `invalid_credentials` (401) and counts toward the login throttle for this username.
- `new` required, same rules as signup. (`weak_password`)
- `keyEnvelope` optional in shape, mandatory in effect: if the account has a row in `user_keys` and this is missing or null, the answer is `409 key_envelope_required` and nothing changes. When present it is validated as in section 6.2 and written in the same database operation as the password.

Response `200` `{"ok":true}`. The session that made the request stays valid; every other session of the account is revoked.

Errors: `unauthorized`, `bad_request`, `invalid_credentials`, `weak_password`, `key_envelope_required`, `bad_envelope`, `too_many_attempts`, `internal_error`.

Why the envelope is mandatory: it holds the message key wrapped with a key derived from the password. Changing the password without rewrapping makes the stored envelope unopenable and every letter unreadable forever. The client holds the old and the new password at exactly this moment, which is the only moment rewrapping can happen. Refusing the change is the safe failure.

#### PUT /auth/keys

Auth required. Idempotent replacement.

```json
{ "current": "the account password", "keyEnvelope": { "...": "..." } }
```

- `current` required and verified against the password hash. Deliberate: a stolen token must not be able to plant an envelope the thief controls, because that would lock the real owner out of their own letters.
- `keyEnvelope` required, validated as in section 6.2.

Response `200`:

```json
{ "ok": true, "keys": { "version": 2, "envelope": { "...": "..." } } }
```

If the account had no keys the row starts at `key_version = 1`; otherwise the stored version increments. Errors: `unauthorized`, `bad_request`, `invalid_credentials`, `bad_envelope`, `too_many_attempts`, `internal_error`.

The app calls this once, right after a successful sign-in, when `/auth/login` returned `keys: null`: it builds the envelope with the password the person just typed and stores it. From then on the account has keys.

#### GET /settings

Auth required.

```json
{ "settings": { "language": "ar", "theme": "black_gold", "notifications": true }, "version": 4, "updatedAt": 1766422800000 }
```

An account that has never written settings gets `200` with `{"settings":{},"version":0,"updatedAt":null}`. Not a `404`: an empty preferences object is a true answer for a new account, and the app then has no first-launch special case.

Errors: `unauthorized`, `internal_error`.

#### PUT /settings

Auth required.

```json
{ "settings": { "language": "ar", "theme": "black_gold" }, "ifVersion": 4 }
```

- `settings` required, a JSON object, at most 8192 bytes serialized. Opaque: the server stores the text and never looks inside. Over 8192 bytes is `bad_request`; the 16 KB body limit still applies first and answers `too_large`.
- `ifVersion` optional integer. When present and not equal to the stored `version`, the answer is `409 settings_conflict` and nothing changes. When absent, the write is unconditional.

Response `200`:

```json
{ "ok": true, "version": 5, "updatedAt": 1766422800000 }
```

Errors: `bad_request`, `too_large`, `unauthorized`, `settings_conflict`, `internal_error`.

Why not folded into `/auth/me`: that endpoint is the identity check the private worker calls on every request and must stay small. Preferences have a different write pattern, so they get their own routes, and a settings write can never become an identity operation.

Two rules for the app, repeated in the README: settings are stored in clear, so nothing private goes in them (no letter text, no recipient name); and the password, the envelope and any key material never go there, even though the server would store the bytes.

#### POST /admin/invites

Auth: `X-Admin-Token` equal to `env.ADMIN_TOKEN`, compared in constant time. Rate limited: `admin:<ip>`, 20 requests per hour.

```json
{ "count": 1, "expiresInDays": 30, "note": "for my brother" }
```

`count` optional 1 to 20, default 1. `expiresInDays` optional 1 to 365, default 30; `null` means never expires. `note` optional, up to 200 characters.

Response `201`:

```json
{
  "invites": [
    { "id": "inv_4c1d9e77a2b0", "code": "FM-7K3Q-9WXD", "note": "for my brother", "expiresAt": 1769014800000 }
  ]
}
```

The plaintext `code` appears here and nowhere else, ever. If the owner loses a code before it is used, they create a new one and revoke the old.

Errors: `admin_unauthorized`, `bad_request`, `too_many_attempts`, `internal_error`.

#### GET /admin/invites

Auth: `X-Admin-Token`. Query: `state` (`unused` | `used` | `all`, default `all`), `limit` (1 to 100, default 50), `offset`.

```json
{
  "invites": [
    { "id": "inv_4c1d9e77a2b0", "hint": "FM-7K3Q-****", "note": "for my brother",
      "maxUses": 1, "uses": 1, "usedBy": "u_9f2c1a77b3e04d58", "usedAt": 1766422800000,
      "createdAt": 1766336400000, "expiresAt": 1769014800000, "revokedAt": null }
  ],
  "count": 1
}
```

`unused` means not revoked, not expired, `uses < max_uses`. Errors: `admin_unauthorized`, `bad_request`, `internal_error`.

#### POST /admin/invites/{id}/revoke

Auth: `X-Admin-Token`. Response `200` `{"ok":true}`, idempotent. Errors: `admin_unauthorized`, `not_found`, `internal_error`.

#### GET /admin/users

Auth: `X-Admin-Token`. Query: `limit` (1 to 100, default 50), `offset`.

```json
{
  "users": [
    { "id": "u_9f2c1a77b3e04d58", "username": "abdullah", "displayName": "Abdullah",
      "createdAt": 1766422800000, "lastLoginAt": 1766422800000,
      "disabled": false, "hasKeys": true, "sessions": 2 }
  ],
  "count": 1
}
```

`sessions` counts live, unrevoked, unexpired sessions. `hasKeys` says whether a `user_keys` row exists. No hashes, no envelopes, no tokens. Errors: `admin_unauthorized`, `bad_request`, `internal_error`.

#### POST /internal/user-lookup

Not for people. The private worker asks this before it links a Telegram chat to an account, so a mistyped username is caught while the person is still in the chat. Auth: `X-Service-Token` equal to `env.SERVICE_TOKEN`, compared in constant time; there is no other way in, and the route fails closed when the secret is unset.

Body `{"username":"abdullah"}`. Response `200 {"valid":true,"exists":true,"username":"abdullah"}`; `valid:false` when the name could never exist, `exists:false` when no live account has it. It answers one bit and never returns an account id, an email or a hash. Errors: `unauthorized`, `bad_request`, `internal_error`.

---

## 5. The private worker API

### 5.1 Identity, and why nothing here trusts the body

Every endpoint except `GET /health` and `POST /telegram/webhook` starts by resolving the caller:

```js
// src/identity.js
export async function identify(request, env) {
  const auth = request.headers.get("Authorization") || "";
  if (!/^Bearer\s+fm_[A-Za-z0-9_-]{43}$/.test(auth)) return { ok: false };
  const res = await env.IDENTITY.fetch("https://identity/auth/me", {
    headers: { Authorization: auth },
  });
  if (res.status !== 200) return { ok: false };
  const body = await res.json();
  if (!body || !body.user || !/^u_[0-9a-f]{16}$/.test(body.user.id)) return { ok: false };
  return { ok: true, userId: body.user.id, username: body.user.username, keysVersion: body.keys ? body.keys.version : 0 };
}
```

- `IDENTITY` is a Cloudflare service binding to the public worker, declared in `worker-private/wrangler.toml`. It never leaves Cloudflare and cannot be reached from the internet.
- A `401` from this function is returned to the caller as `401 unauthorized`. Nothing else is revealed.
- **`userId` comes from this call and from nowhere else.** A `userId` in a request body, a header, or a path is ignored, and if one is present and does not match the token's user, the request is rejected with `bad_payload`. This is the single rule that keeps one person's letters away from another person's account.
- Write endpoints are limited to 60 writes per rolling hour per account, counted in `write_quota`. Over the limit is `429 too_many_attempts` with `Retry-After`. This protects the GitHub token's quota from a looping client.

### 5.2 `PUT /messages/{id}` — create or replace a text message

Auth required. Idempotent by id. Body is the message file from section 3.3.

```json
{
  "v": 1,
  "id": "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W",
  "userId": "u_9f2c1a77b3e04d58",
  "type": "text",
  "createdAt": 1766422800000,
  "deliveryAt": 1798000000000,
  "enc": {
    "alg": "AES-256-GCM",
    "salt": "ABEiM0RVZneImaq7zN3u/w==",
    "iv": "Dx4tPEtaaXiHlqW0",
    "ciphertext": "imv3CHOegmlisP/QJ5Sdk5ZLkSesPwPB+xpPFlSBWkLyaU9NcXKkGheyIr70Ely6jkswVzEoZiXqNJ5ywE12pBYE/QAKLyLp1N7a3WfqNEqdkm1mqZtRiwwGgVEfvV8umqvrdhde1rZI732h",
    "aad": "futureme-msg-v1|msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W|u_9f2c1a77b3e04d58"
  },
  "meta": { "clientVersion": "1.0.0", "sizeBytes": 108 }
}
```

Validation, all before any GitHub call:

- `id` in the path must match `^msg_[0-9A-HJKMNP-TV-Z]{26}$` and must equal `body.id`. (`id_invalid`)
- `body.userId`, if present, must equal the token's user id. (`bad_payload`)
- `body.v` must be `1`; `body.type` must be `text`. (`bad_payload`)
- `deliveryAt` must be an integer, not more than 5 minutes before now, and not more than 100 years after now. (`delivery_in_past`, `bad_request`)
- `createdAt` must be an integer; the server replaces it with `now` if it is more than 5 minutes in the future or before 2000-01-01.
- `enc` must satisfy section 6.4 exactly. (`bad_payload`)
- `meta` optional; `clientVersion` a string up to 32 characters; `sizeBytes` an integer that, if present, must equal the decoded ciphertext length.

Then, in this order:

1. If a row exists for this id and it belongs to another user, answer `404 message_not_found`. Never `403`: another account's message must not be confirmed to exist.
2. If a row exists with `status != 'upcoming'`, answer `409 not_editable`. A delivered or deleted letter is immutable.
3. Write the file to the repository (section 7.2). The file path is derived from `userId`, `createdAt` and `id`; nothing else in the path.
4. Upsert the row: insert with `status = 'upcoming'` when `deliveryAt > now`, otherwise `status = 'delivered'` and `delivered_at = now`. On replace, increment `rev`, update `delivery_at`, `text_path`, `text_sha`, `updated_at`. If the message becomes delivered on this write, create a `notifications` row in the same batch.
5. Answer.

Response `200` (or `201` when the row is new):

```json
{
  "id": "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W",
  "type": "text",
  "status": "upcoming",
  "deliveryAt": 1798000000000,
  "createdAt": 1766422800000,
  "updatedAt": 1766422800123,
  "rev": 1,
  "repoPath": "users/u_9f2c1a77b3e04d58/messages/2026/12/msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W.json"
}
```

Errors: `unauthorized`, `id_invalid`, `bad_payload`, `delivery_in_past`, `bad_request`, `message_not_found`, `not_editable`, `payload_too_large` (text ciphertext over 64 KB), `too_many_attempts`, `storage_unavailable`, `storage_rejected`, `storage_busy`, `internal_error`.

A retried identical write returns `200` with the existing row and makes no commit: the repository write is skipped when the blob sha of the payload equals the stored `text_sha` (section 7.6).

### 5.3 `PUT /messages/{id}/voice` — create or replace a voice message

Auth required. Idempotent by id. This is the one endpoint whose body is not JSON.

Headers:

```
Authorization: Bearer fm_...
Content-Type: application/octet-stream
Content-Length: <bytes of the .enc file>
X-FutureMe-Meta: <base64url of the JSON below>
```

`X-FutureMe-Meta`, decoded:

```json
{ "v": 1, "type": "voice", "createdAt": 1766422800000, "deliveryAt": 1798000000000, "durationMs": 42000, "clientVersion": "1.0.0" }
```

Body: the encrypted voice file from section 6.5, binary, at most 10 MB. The worker must check `Content-Length` before reading and refuse over the limit without buffering.

Validation: id pattern; meta parses and its `type` is `voice`; `deliveryAt` rules as above; the body starts with the 4 bytes `FMV1`, byte 4 is `1`, bytes 5 to 7 are zero, the salt is 16 bytes, the IV is 12 bytes, and the remaining ciphertext is at least 16 bytes and at most 10 MB. Anything else is `bad_payload`. Over 10 MB is `payload_too_large`.

Then: write the `.enc` blob and the small message JSON (type `voice`, no `enc` block, a `voice` block with `sizeBytes` and `durationMs`) in **one commit** (section 7.3), upsert the row with `type = 'voice'`, `voice_path`, `voice_sha`, `voice_bytes`, `voice_duration_ms`, `text_path`, `text_sha`, status as in 5.2.

Response `200`/`201`:

```json
{
  "id": "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W",
  "type": "voice",
  "status": "upcoming",
  "deliveryAt": 1798000000000,
  "createdAt": 1766422800000,
  "updatedAt": 1766422800123,
  "rev": 1,
  "repoPath": "users/u_9f2c1a77b3e04d58/messages/2026/12/msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W.json",
  "voicePath": "users/u_9f2c1a77b3e04d58/voice/msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W.enc",
  "voiceBytes": 180,
  "durationMs": 42000
}
```

Errors: as 5.2, plus `payload_too_large`.

### 5.4 `GET /messages/{id}` — one message, with its text ciphertext

Auth required. Response `200`:

```json
{
  "id": "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W",
  "type": "text",
  "status": "delivered",
  "deliveryAt": 1798000000000,
  "deliveredAt": 1798000000120,
  "createdAt": 1766422800000,
  "updatedAt": 1798000000120,
  "rev": 2,
  "text": {
    "v": 1,
    "id": "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W",
    "userId": "u_9f2c1a77b3e04d58",
    "type": "text",
    "createdAt": 1766422800000,
    "deliveryAt": 1798000000000,
    "enc": { "alg": "AES-256-GCM", "salt": "...", "iv": "...", "ciphertext": "...", "aad": "..." },
    "meta": { "clientVersion": "1.0.0", "sizeBytes": 108 }
  },
  "voice": null
}
```

The `text` object is the file fetched from the repository by `text_sha` and returned verbatim; the worker never parses the `enc` block beyond the validation it did on write. For a voice message, `text` is the small message JSON and `voice` is `{"path": "...", "sizeBytes": 180, "durationMs": 42000}`.

Errors: `unauthorized`, `id_invalid`, `message_not_found`, `storage_unavailable`, `storage_busy`, `internal_error`.

### 5.5 `GET /messages/{id}/voice` — the encrypted audio

Auth required. Response `200` with `Content-Type: application/octet-stream`, `Content-Length`, `ETag: "<blob sha>"`, `Cache-Control: no-store`, and the raw `.enc` bytes exactly as stored. `404 message_not_found` if the message is not a voice message or belongs to another account. Errors: `unauthorized`, `id_invalid`, `message_not_found`, `storage_unavailable`, `storage_busy`.

The bytes are ciphertext. The worker never inspects them beyond the header check it did on upload.

### 5.6 `PATCH /messages/{id}` — move the delivery time

Auth required. Only while `status = 'upcoming'`.

```json
{ "deliveryAt": 1808000000000 }
```

Rules: integer, not more than 5 minutes in the past, not more than 100 years ahead. The new time must still be in the future; a time in the past is `delivery_in_past`, not an instant delivery. Response `200` with the same shape as 5.2 and `rev` incremented. Errors: `unauthorized`, `id_invalid`, `bad_request`, `delivery_in_past`, `not_editable`, `message_not_found`, `too_many_attempts`, `internal_error`.

The file in the repository is **not** rewritten for a time change: the delivery time lives in the index. This is deliberate, it avoids a commit per edit, and it keeps the ciphertext immutable.

### 5.7 `DELETE /messages/{id}` — cancel and hide

Auth required.

Response `200`:

```json
{ "ok": true, "id": "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W", "status": "deleted" }
```

Behaviour, in this order:

1. Set `status = 'deleted'`, `deleted_at = now`, `delete_pending = 1`, increment `rev`. This single update is what cancels the delivery: the delivery tick (section 8.2) only ever selects `status = 'upcoming'`.
2. Try to delete the files from the repository (section 7.4). On success clear `delete_pending`, `text_path`, `text_sha`, `voice_path`, `voice_sha`. On failure leave `delete_pending = 1`; the cron retries it. **The delete is not reported as failed because of a storage problem**: from the person's point of view the letter is cancelled the moment step 1 lands.
3. Delete any pending `notifications` rows for this message.
4. Answer `200` even if step 2 failed. `404 message_not_found` for an id that is not this account's, or that was never here.

Deleting twice is idempotent: the second call returns `200` with `status: "deleted"`.

Errors: `unauthorized`, `id_invalid`, `message_not_found`, `too_many_attempts`, `internal_error`.

### 5.8 `GET /sync` — what changed since

Auth required. Query: `since` (epoch ms, default `0`), `limit` (1 to 200, default 100).

Response `200`:

```json
{
  "serverTime": 1766422800000,
  "messages": [
    { "id": "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W", "type": "text", "status": "upcoming",
      "deliveryAt": 1798000000000, "deliveredAt": null, "createdAt": 1766422800000,
      "updatedAt": 1766422800123, "rev": 1, "deleted": false,
      "voiceBytes": null, "durationMs": null },
    { "id": "msg_01JQ8Z4M2C7P9R1T3V5W7X9Y0Z", "type": "voice", "status": "deleted",
      "deliveryAt": 0, "deliveredAt": null, "createdAt": 1766422900000,
      "updatedAt": 1766423000000, "rev": 3, "deleted": true,
      "voiceBytes": 180, "durationMs": 42000 }
  ],
  "nextSince": 1766423000000,
  "hasMore": false
}
```

- Rows are ordered by `updated_at` ascending, tie-broken by `id`. `nextSince` is the `updated_at` of the last row returned, and the client stores it.
- Deleted messages are returned as tombstones (`deleted: true`, `status: "deleted"`) forever, so a device that was offline for a month still learns about the deletion. The rows are tiny and there are few.
- No ciphertext in this response. The app fetches a message body only when it is opened, which keeps sync small on a phone.
- `hasMore: true` means call again with `since = nextSince`.

Errors: `unauthorized`, `bad_request`, `internal_error`.

### 5.9 Telegram

The bot is a notification channel, never an intake channel. Read section 8.3 before writing any of this.

**`POST /telegram/link`** — auth required. Creates a one-time code.

Response `201`:

```json
{ "code": "AB12CD34", "deepLink": "https://t.me/futureme_bot?start=AB12CD34", "expiresAt": 1766423400000 }
```

The code is 8 Crockford characters, stored only as a SHA-256 hash, valid 10 minutes, single use. Creating a new code deletes the account's previous unused codes.

**`GET /telegram/link`** — auth required.

```json
{ "linked": true, "tgUsername": "abdullah_4_s", "linkedAt": 1766422800000, "remindersPaused": false }
```

or `{ "linked": false }`. The app polls this after showing the deep link. `remindersPaused` is the chat's own switch, set by `/pause` and `/resume` in the bot; the app reads it and does not have to act on it.

**`DELETE /telegram/link`** — auth required. Removes the row. Response `200 {"ok":true}`. `409 telegram_not_linked` if there was none.

**`POST /telegram/webhook`** — called by Telegram, not by a person. Authentication is the header `X-Telegram-Bot-Api-Secret-Token` equal to `env.TELEGRAM_WEBHOOK_SECRET`, compared in constant time; a mismatch is `401 unauthorized`. The endpoint must be fast: Telegram retries slow webhooks and eventually disables them.

**The first run is a conversation, in three steps.** Nothing is stored about a chat until it answers.

1. `/start` with no stored language answers in both languages and offers two buttons, `lang:ar` and `lang:en`. The tap arrives as a `callback_query`, which is why `setWebhook` asks for `["message","callback_query"]`. The choice is written to `telegram_chats.lang`, the buttons are removed from that message, and the chat's own command menu is registered with `setMyCommands` and `scope: {type:"chat"}` so the menu is in the chosen language whatever the Telegram app itself is set to.
2. The bot asks for the Futurity username. Any plain text is taken as the answer: it is normalised the way the app normalises it, then checked with `POST /internal/user-lookup` on the public worker through the service binding. A bad shape, an unknown name and an unreachable lookup each get their own reply and another try; a name that exists is written to `telegram_chats.app_username`.
3. The bot asks for the code from the app. A plain text of eight Crockford characters is taken as the code: it is hashed, looked up, and checked against the username the chat gave, because the code row carries the username of the account that asked for it. A code for another account is refused by name; an expired or used code says so. A match writes `telegram_links` (with `app_username`) and marks the code used.

A `t.me` deep link arrives as `/start <code>`: the hash is kept in `telegram_chats.pending_code_hash` and used at the end of step 3, so a deep link still links without a second code. Once a chat has finished, every reply is in its language only; before the choice, replies carry both.

| Command | What it does |
|---|---|
| `/start` | Runs the three steps above, or says the chat is already linked. |
| `/status` | The account name, the Telegram handle, whether reminders are on, how many capsules are waiting and when the next one opens. |
| `/letters` | Up to ten sealed capsules with their type and open time, plus a line saying the bot has no titles and no contents. Never a body. |
| `/pause` | Sets `telegram_links.paused_at`. The delivery tick then sends nothing to this chat and leaves its notifications pending, so a reminder is not lost. |
| `/resume` | Clears `paused_at`. Owed reminders go out on the next tick. |
| `/username` | Shows the saved name, or changes it with an argument. Moving to another account unlinks the chat and asks for a fresh code. |
| `/language` | Offers the two buttons again and switches the language and the chat's menu. |
| `/help` | The command list in the chat's language. Works without a link. |
| `/unlink` | Removes the chat's link and keeps the username for the next time. |

A message that is not a command and not an answer to the current step gets one line, in the chat's language, that lists the commands and says capsules are written in the app; the body is never stored, logged, forwarded or echoed. Only `chat.type === "private"` is served: a group would show one person's capsules to everyone, and a code sent there would link the wrong chat.

All times are shown in `DISPLAY_TZ` (default `Africa/Cairo`), both as a moment and as a distance ("in 12 days"). The nudge itself is sent in the chat's language, from `telegram_chats.lang`.

**Capsule intake (built, switched off).** A text or a voice note sent to a linked chat can become a capsule: the bot asks when it should open, reads the answer back, saves, then deletes his message and its own working messages, leaving one short line. The answer is parsed in Arabic (`بكرة`, `الجمعة الجاية`, `5 يناير`, `بعد أسبوع`, `بكرة الساعة 6`) by `worker-private/src/when.js`, which refuses a time that has already gone instead of moving it. The chat's draft lives in `telegram_drafts` only until the capsule is saved, cancelled, or an hour passes. `BOT_CAPSULE_INTAKE` gates the whole flow and is `off` today.

The save is one function, `sealAndSaveCapsule` in `worker-private/src/intake.js`, and it refuses for now. A capsule must be ciphertext the account's device can open, and the worker holds no such key, so this feature needs one decision before it can store anything: a per-account public key the worker can seal with but not read (an app release), or plaintext storage (the promise given up). The flow around the seam is finished and tested; nothing is deleted when the save refuses.

**`POST /telegram/setup`** — admin only (`X-Admin-Token`, compared in constant time, `401 admin_unauthorized` otherwise). Registers the command menu with `setMyCommands` for the default locale, `en` and `ar`. Body `{"webhook":true}` also calls `setWebhook` with `env.TELEGRAM_WEBHOOK_URL` and `env.TELEGRAM_WEBHOOK_SECRET`, `allowed_updates: ["message","callback_query"]`; without the URL it answers `400 webhook_url_missing`. `503 bot_token_missing` when `TELEGRAM_BOT_TOKEN` is not set. Safe to run more than once.

**`GET /telegram/setup`** — admin only. Reports the live menu per language and the webhook state (`getWebhookInfo`). The token never appears in either response.

Errors: `unauthorized` (bad secret), `admin_unauthorized`, `internal_error`. Everything else answers `200 {"ok":true}` so Telegram stops retrying; a 4xx from us makes Telegram retry the same update.

---

## 6. Encryption

The whole promise rests on this section. Every value here is a rule. The worked examples are real: a correct implementation reproduces those exact bytes, and that is how you test yours before you touch the app.

### 6.1 The three keys

| Key | Where it is born | Where it lives | What it opens |
|---|---|---|---|
| Password | the person | never stored anywhere | nothing directly; it derives the KEK |
| KEK (key-encryption key) | derived on the device from the password + salt | never leaves the device, never stored | the envelope, which yields the MEK |
| MEK (master key) | 32 random bytes on the device, once per account | only inside the envelope on the server; in memory on an unlocked device; optionally wrapped by the Android Keystore | every message and voice key |

- The MEK is generated once, by the first device that signs in to a fresh account.
- The KEK is derived fresh on every unlock and thrown away when the app locks. It is never written to disk.
- The server never sees the password, the KEK or the MEK. It sees the envelope, which is the MEK encrypted under the KEK.

### 6.2 The key envelope

Stored in `user_keys.envelope`, exactly this JSON (the `argon2id` variant):

```json
{
  "version": 1,
  "kdf": { "algo": "argon2id", "salt": "nywad7PgTVihssPU5fYHGA==", "m": 65536, "t": 3, "p": 1 },
  "wrap": { "algo": "AES-256-GCM", "iv": "obLD1OX2BxgpOktc", "ciphertext": "O5kTZLt1OtRsG9y0D2gnbkAcMLgYNJl1aHDqYSFuXJiP5AaqggduHekAd70XXFDu" },
  "createdAt": 1766422800000
}
```

The `pbkdf2-sha256` variant, for platforms where Argon2 is unavailable:

```json
{
  "version": 1,
  "kdf": { "algo": "pbkdf2-sha256", "salt": "nywad7PgTVihssPU5fYHGA==", "iterations": 600000 },
  "wrap": { "algo": "AES-256-GCM", "iv": "obLD1OX2BxgpOktc", "ciphertext": "wUIyPsckVWAc4iyuAbvG0hWDu4IqcH4z5i7vMEBssQSnKA2sLUAPi5IOrugRlWHO" },
  "createdAt": 1766422800000
}
```

Rules:

- **Argon2id** is the default: `m = 65536` KiB (64 MiB), `t = 3`, `p = 1`, 32-byte output, 16-byte random salt.
- **PBKDF2-HMAC-SHA256** is the fallback: 600,000 iterations, 32-byte output, 16-byte random salt.
- The wrap is **AES-256-GCM** with a fresh random 12-byte IV and additional authenticated data (AAD) equal to the ASCII string `futureme-key-v1|<username_lower>`. The ciphertext field includes the 16-byte GCM tag, so it is always 48 bytes for a 32-byte MEK.
- The AAD binds the envelope to the username: an envelope copied onto another account fails to open instead of silently succeeding.
- All binary fields are standard base64 with padding.

Server-side validation (reject with `bad_envelope`): the object is at most 4096 bytes serialized; `version` is exactly `1`; `kdf.algo` is `argon2id` or `pbkdf2-sha256`; `kdf.salt` decodes to 16 to 32 bytes; for argon2id `m` is an integer 8192 to 262144 and a multiple of 1024, `t` is 1 to 10, `p` is 1 to 4; for pbkdf2 `iterations` is an integer 100000 to 2000000; `wrap.algo` is exactly `AES-256-GCM`; `wrap.iv` decodes to exactly 12 bytes; `wrap.ciphertext` decodes to 48 to 64 bytes; `createdAt`, if present, is an integer.

The server never derives, wraps, unwraps, decrypts, or logs the envelope. It validates the shape and stores the text.

### 6.3 Worked example: wrapping and unwrapping the MEK

These are real values. Build a test around them.

```
password        = "correct horse battery staple"
username_lower  = "abdullah"
salt (16 bytes) = 9f2c1a77b3e04d58a1b2c3d4e5f60718   (base64: nywad7PgTVihssPU5fYHGA==)
MEK  (32 bytes) = 1f0e2d3c4b5a69788796a5b4c3d2e1f00f1e2d3c4b5a69788796a5b4c3d2e1f0
iv   (12 bytes) = a1b2c3d4e5f60718293a4b5c             (base64: obLD1OX2BxgpOktc)
AAD             = "futureme-key-v1|abdullah"
```

With **PBKDF2-HMAC-SHA256, 600,000 iterations**:

```
KEK (32 bytes)  = f3fab83fcc980494c116e79a28b9bd301ab8a2911f00309aa87b0f91fb9b3114
wrapped (48 B)  = wUIyPsckVWAc4iyuAbvG0hWDu4IqcH4z5i7vMEBssQSnKA2sLUAPi5IOrugRlWHO
```

With **Argon2id, m=65536, t=3, p=1**:

```
KEK (32 bytes)  = 389a115a149586026a2f95d9e149a0ae64dc5b62adc76fd656db1d285d58d575
wrapped (48 B)  = O5kTZLt1OtRsG9y0D2gnbkAcMLgYNJl1aHDqYSFuXJiP5AaqggduHekAd70XXFDu
```

Unwrapping with either KEK must return exactly `1f0e2d3c...e1f0`. If your implementation does not, the parameters or the AAD are wrong, and nothing else in this document will work until it does. A second device does exactly this: derive the KEK from the typed password and the salt in the envelope, decrypt `wrap.ciphertext` with `wrap.iv` and the AAD, and hold the MEK in memory.

### 6.4 Message payload encryption

The MEK never encrypts a message directly. Each message gets its own key:

```
salt   = 16 random bytes, generated per message        (stored in the file's enc.salt)
key    = HKDF-SHA256(ikm = MEK, salt = salt, info = "futureme-msg-v1", length = 32)
iv     = 12 random bytes                               (stored in enc.iv)
AAD    = "futureme-msg-v1|<messageId>|<userId>"
cipher = AES-256-GCM(key, iv, plaintext, AAD)          (includes the 16-byte tag)
```

The plaintext is UTF-8 JSON, exactly this object and nothing else:

```json
{ "title": "رسالة لنفسي بعد سنة", "body": "أول رسالة في FutureMe." }
```

Optional fields, all inside the same encrypted blob, never on the server: `recipientName` (a label the person writes for themselves; it is not an account and nothing is delivered to it), `isMemory` (boolean), `channel` (a display preference), `locale`. A reader ignores fields it does not know.

Worked example, same MEK as above:

```
messageId       = "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W"
userId          = "u_9f2c1a77b3e04d58"
salt (16 bytes) = 00112233445566778899aabbccddeeff       (base64: ABEiM0RVZneImaq7zN3u/w==)
iv   (12 bytes) = 0f1e2d3c4b5a69788796a5b4             (base64: Dx4tPEtaaXiHlqW0)
AAD             = "futureme-msg-v1|msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W|u_9f2c1a77b3e04d58"
key (32 bytes)  = f70c48d73e6c4befb1519d6165497e027afd3eefd4a1b9a4646cccb5ba42f0bc
plaintext (b64) = eyJ0aXRsZSI6ICLYsdiz2KfZhNipINmE2YbZgdiz2Yog2KjYudivINiz2YbYqSIsICJib2R5IjogItij2YjZhCDYsdiz2KfZhNipINmB2YogRnV0dXJlTWUuIn0=
ciphertext (b64)= imv3CHOegmlisP/QJ5Sdk5ZLkSesPwPB+xpPFlSBWkLyaU9NcXKkGheyIr70Ely6jkswVzEoZiXqNJ5ywE12pBYE/QAKLyLp1N7a3WfqNEqdkm1mqZtRiwwGgVEfvV8umqvrdhde1rZI732h
```

Decrypting those exact bytes with that key, IV and AAD must give back that exact JSON, whose `title` is `رسالة لنفسي بعد سنة`. That is the second test to write.

### 6.5 Voice encryption

A voice note is one AES-256-GCM message over the whole recorded file, in a fixed binary container. It is not streamed: a note is capped at 10 MB, which fits in memory on the phone, and a single authenticated message cannot be truncated or reordered.

```
offset 0   4 bytes   magic "FMV1"
offset 4   1 byte    format version, 1
offset 5   3 bytes   reserved, zero
offset 8   16 bytes  HKDF salt
offset 24  12 bytes  AES-GCM IV
offset 36  N bytes   ciphertext, including the 16-byte GCM tag
```

```
salt    = 16 random bytes per voice note
key     = HKDF-SHA256(ikm = MEK, salt = salt, info = "futureme-voice-v1", length = 32)
AAD     = "futureme-voice-v1|<messageId>|<userId>"
```

Worked example, same MEK:

```
messageId       = "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W"
userId          = "u_9f2c1a77b3e04d58"
salt (16 bytes) = ffeeddccbbaa99887766554433221100          (base64: /+7dzLuqmYh3ZlVEMyIRAA==)
iv   (12 bytes) = 112233445566778899aabbcc                (base64: ESIzRFVmd4iZqrvM)
key (32 bytes)  = f6fa77c5b97d5b23b4eacc04a5f0637b69157aff4793adc8422aba37e2c918ec
header (36 B)   = 464d563101000000ffeeddccbbaa99887766554433221100112233445566778899aabbcc
ciphertext (b64)= TwIsK2n/SXYIi6DKwPkI+BUx1YqAfhzXZCEQdzKMsN6tU4Dxky4HKJoSDMrVFyUM0NNZkxRFbA8n5jjoujEDZ87pHkI2XTcCTTGVRz31OQu2gsGtQ8th3fc7lJl72a+sDWF5GaDUXx29MWAlNCcf20T3DbzC9zUzSMdzz2KrMD6yblosQ4eZ5BwaH7jjY8bQ
```

(The example plaintext there is 128 zero-ish bytes, so the ciphertext is 144 bytes. A real recording is longer; the shape is identical.)

Rules for the app: the plaintext recording stays in the app's private files directory only until the upload succeeds, then it is deleted. The `.enc` file is what is uploaded. Nothing writes the plaintext anywhere shared, and nothing logs it.

### 6.6 Passwords, key changes, and a second device

- **First sign-in on a fresh account:** `/auth/login` returns `keys: null`. The app generates the MEK, derives the KEK from the password it was given, builds the envelope, and calls `PUT /auth/keys` with `current` = that password. If two devices do this at the same instant, the second `PUT` overwrites the first, and the first device's letters would become unreadable, so: before creating an envelope, `GET /auth/me` once more, and only create one if `keys` is still null. The window is small and the check makes it safe in practice.
- **Sign-in on a known account:** the envelope comes back with the login response. The app derives the KEK from the typed password, unwraps the MEK, and holds it in memory.
- **Password change:** the app unwraps the MEK with the old password's KEK, derives a new KEK from the new password (new salt), wraps the same MEK, and sends `POST /auth/password` with `current`, `new` and `keyEnvelope`. If the request is refused with `key_envelope_required`, nothing changed; the app must never retry without an envelope.
- **Envelope rotation** (`PUT /auth/keys` with a new salt) is allowed at any time with the current password. It changes only how the MEK is locked, never the MEK itself, so no message is re-encrypted.
- **A forgotten password means the letters are unreadable.** There is no reset path and no recovery phrase (open point A, section 12). The app must not offer one, and the README must say so plainly.
- **Signing out** clears the token, the cached MEK and the local database. It does not touch the envelope on the server.

### 6.7 What the device stores, and what the server can see

On the device:

- The session token, in `EncryptedSharedPreferences` (Android Keystore-backed).
- The wrapped MEK, in `EncryptedSharedPreferences`, optional: it exists so a biometric unlock can skip the password. It is wrapped by a Keystore key that requires the device to be unlocked.
- The MEK in memory while the app is unlocked. Never in `SharedPreferences` in clear, never in a file, never in a log.
- The last known messages and their ciphertext, in Room. Ciphertext only; plaintext is decrypted on demand and never written to disk.
- The password: **never stored**, not even hashed.

What the server can see about a letter: its owner, its type (text or voice), when it was created, when it is due, when it was delivered, whether it was deleted, its ciphertext size, and the voice duration. It cannot see a title, a body, a recipient name, or a single byte of audio. Say this in the README, because it is the honest version of the privacy claim.

---

### 6.7 Bot-sealed capsules

A capsule sent to the Telegram bot has to be readable only by the account's own device, and the worker holds no MEK. So the account publishes a key the worker can seal to and cannot open with. This is the only place in the system where the worker encrypts.

**The key.** X25519, generated once per account on the device. The 32-byte raw public key goes to `user_keys.seal_public_key`; the private half is stored inside the existing envelope next to the MEK, so the same password-wrapped key opens both and rotating the MEK re-wraps both. The worker can read the public key and nothing else.

**The seal.**
1. An ephemeral X25519 keypair per capsule.
2. `shared = X25519(ephemeral private, account public)`.
3. `key = HKDF-SHA256(ikm = shared, salt = 16 random bytes, info = "futureme-bot-seal-v1")`, 32 bytes.
4. `AES-256-GCM(key, iv = 12 random bytes, aad = "futureme-msg-v1|<id>|<userId>")` over the plaintext.
5. The capsule file carries `enc: { alg: "X25519-HKDF-SHA256-AES-256-GCM", salt, iv, ephemeral, ciphertext, aad }`, where `ephemeral` is the 32-byte raw ephemeral public key. Every field is base64, the same encoding the app already uses.

**Voice.** The same derivation, keyed to the same account key, wraps the raw audio into the existing FMV1 container: `FMV1`, version `1`, three zero bytes, 16-byte salt, 12-byte IV, then the AES-GCM ciphertext. Because a container carries no `enc` block, the message row says how it was sealed: `messages.seal` is `device` for everything the app writes and `bot` for everything the worker writes, and `/sync` returns it, so the app picks the right key before it touches the bytes.

**What the worker must never do.** It never stores plaintext, never logs it, and never returns it. The plaintext exists in memory only between the Telegram download and the seal. It refuses any capsule whose `alg` it did not write, and it refuses to seal at all when the account has no `seal_public_key`.

**A worked round trip** (this exact sequence, run on Node 22's WebCrypto, seals and opens `{"title":"لنفسي","body":"بعد سنة"}` with the AAD above; a one-character change to the AAD throws `OperationError`):

```js
const eph = await crypto.subtle.generateKey({ name: "X25519" }, true, ["deriveBits"]);
const recipient = await crypto.subtle.importKey("raw", accountPublicRaw, { name: "X25519" }, false, []);
const shared = await crypto.subtle.deriveBits({ name: "X25519", public: recipient }, eph.privateKey, 256);
const hk = await crypto.subtle.importKey("raw", shared, "HKDF", false, ["deriveBits"]);
const key = await crypto.subtle.deriveBits({ name: "HKDF", hash: "SHA-256", salt, info: enc.encode("futureme-bot-seal-v1") }, hk, 256);
const aes = await crypto.subtle.importKey("raw", key, "AES-GCM", false, ["encrypt"]);
const ciphertext = await crypto.subtle.encrypt({ name: "AES-GCM", iv, additionalData: enc.encode(aad) }, aes, plaintext);
```

**One fact still to prove before the app half ships:** that workerd supports X25519 in `crypto.subtle`. A self-test route on the private worker answers it in one request. If it does not, the identical protocol runs on ECDH P-256 — a 65-byte uncompressed public key and `alg: "P256-HKDF-SHA256-AES-256-GCM"` — and nothing else in this section changes.

---

## 7. The GitHub storage contract

### 7.1 The repository, the token, and the one module that touches it

- Repository: `abdullah4xx/futurity-private`, private, branch `main`, with one initial commit so the branch exists.
- Token: a fine-grained personal access token, scoped to that one repository, `Contents: Read and write`, nothing else. Stored as the Worker secret `GITHUB_TOKEN`. It never appears in the repo, in a log, or in a response.
- Every call carries:

```
Authorization: Bearer <GITHUB_TOKEN>
Accept: application/vnd.github+json
X-GitHub-Api-Version: 2022-11-28
User-Agent: futurity-worker
```

- All GitHub traffic goes through `worker-private/src/github.js`. No other module may call `api.github.com`, and no other module may know the token. That module exposes exactly four functions: `readBlob(env, sha)`, `fileSha(env, path)`, `commitChanges(env, files, message)`, and `isBlocked(env)`.
- `commitChanges` is the only write path, and it handles creates, updates and deletes in one shape:

```js
// files: [{ path, content?: Uint8Array|string, delete?: true }]
// returns { commitSha, results: [{ path, blobSha|null }] }
```

Using one function for every write is what keeps the failure handling in one place. Do not write a second write path with the contents API.

### 7.2 Writing a text message, call by call

Given `userId`, `createdAt`, `id`, and the message file bytes `content`:

**Step 1 — the head.**

```
GET /repos/abdullah4xx/futurity-private/git/ref/heads/main
→ 200 { "object": { "sha": "3f2a9c1…", "type": "commit" } }
```

**Step 2 — is it already there?** Compute the git blob sha of `content` locally:

```
blobSha = sha1("blob " + content.length + "\0" + content)      // lowercase hex
```

`crypto.subtle.digest("SHA-1", …)` is available in Workers. Then:

```
GET /repos/abdullah4xx/futurity-private/contents/users/u_9f2c1a77b3e04d58/messages/2026/12/msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W.json?ref=main
→ 200 { "sha": "<blob sha of the current file>" }   or   404
```

If the existing sha equals `blobSha`, the file is already exactly what we would write: skip steps 3 to 6, keep the stored `text_sha`, and answer the client with the existing row. This is the idempotency that makes a retried upload harmless and prevents empty commits.

**Step 3 — the blob.**

```
POST /repos/abdullah4xx/futurity-private/git/blobs
{ "content": "<base64 of content>", "encoding": "base64" }
→ 201 { "sha": "9c1f…" }
```

**Step 4 — the tree.**

```
POST /repos/abdullah4xx/futurity-private/git/trees
{
  "base_tree": "3f2a9c1…",
  "tree": [
    { "path": "users/u_9f2c1a77b3e04d58/messages/2026/12/msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W.json",
      "mode": "100644", "type": "blob", "sha": "9c1f…" }
  ]
}
→ 201 { "sha": "77bd…" }
```

**Step 5 — the commit.**

```
POST /repos/abdullah4xx/futurity-private/git/commits
{ "message": "msg 01JQ8Z3K4M5N6P7Q8R9S0T2V3W text", "tree": "77bd…", "parents": ["3f2a9c1…"] }
→ 201 { "sha": "5e04…" }
```

**Step 6 — move the branch.**

```
PATCH /repos/abdullah4xx/futurity-private/git/refs/heads/main
{ "sha": "5e04…", "force": false }
→ 200
```

The commit message is exactly `msg <id without the msg_ prefix> <type>`. No title, no username, no user id, nothing that says what the letter is about. The repository is private, but its commit log is still a place where content must never appear.

**Step 7 — the index.** Only after step 6 succeeds: upsert the `messages` row with `text_path`, `text_sha` (the blob sha), `rev`, and the status rules from 5.2. A database row must never point at a blob that was not written.

**Step 8 — the first message.** If `users/<id>/profile.json` does not exist yet, add it to the same commit as a second tree entry. One extra file, no extra commit.

### 7.3 Writing a voice message

Identical to 7.2 with two files in one commit, which is why `commitChanges` takes a list:

- `users/<id>/voice/<msgId>.enc` — the audio bytes.
- `users/<id>/messages/YYYY/MM/<msgId>.json` — the small message file:

```json
{
  "v": 1,
  "id": "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W",
  "userId": "u_9f2c1a77b3e04d58",
  "type": "voice",
  "createdAt": 1766422800000,
  "deliveryAt": 1798000000000,
  "voice": { "sizeBytes": 180, "durationMs": 42000 },
  "meta": { "clientVersion": "1.0.0" }
}
```

The salt and IV live in the `.enc` header (section 6.5), not in this file, so there is exactly one place that describes how to open the audio. The idempotency check in step 2 applies to both files: if both shas already match, skip the commit.

### 7.4 Deleting

`commitChanges` with `delete: true` entries. In the tree call, a delete is an entry with `"sha": null`:

```
{ "path": "users/u_9f2c1a77b3e04d58/voice/msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W.enc",
  "mode": "100644", "type": "blob", "sha": null }
```

One commit removes the message file and the voice file together, so a half-deleted letter cannot exist. A 404 from the contents lookup in step 2 means the file is already gone: treat it as deleted and skip it rather than failing.

### 7.5 What every GitHub answer means

| GitHub answer | Meaning | What the worker does |
|---|---|---|
| `200` / `201` | fine | continue |
| `401` | token invalid or expired | `500 storage_misconfigured`, log once, **never retry**. This is an owner problem, not a client problem. |
| `403` with `x-ratelimit-remaining: 0` | primary rate limit | set `storage_state.blocked_until = x-ratelimit-reset * 1000`, answer `503 storage_busy` with `Retry-After` = seconds until then |
| `403` with `retry-after` and "secondary rate limit" in the body | abuse/secondary limit | wait `retry-after` seconds (cap 60), retry the single call once, then `503 storage_busy` |
| `404` on `git/ref` | branch missing | `500 storage_misconfigured`, log |
| `404` on `contents/...` in step 2 | file does not exist yet | that is a create, continue |
| `404` on a blob read | the index points at nothing | `502 storage_unavailable`, log loudly: this is data loss and must be investigated |
| `409` on a contents delete | the sha is stale | re-read the file sha, retry the delete once, then `502 storage_rejected` |
| `422` on `PATCH git/refs` | not a fast-forward: another commit landed between step 1 and step 6 | refetch the head and redo the whole sequence. Up to 3 attempts with 100 ms, 300 ms and 900 ms plus jitter. Then `502 storage_unavailable`. |
| `422` on blobs, trees or commits | our payload is wrong (bad base64, invalid path, empty message) | `502 storage_rejected`, no retry, log the field |
| `5xx` or a network error | GitHub is having a day | retry 3 times with the same backoff as above, then `502 storage_unavailable` |

Every call first checks `isBlocked(env)`: if `storage_state.blocked_until` is in the future, answer `503 storage_busy` immediately without touching GitHub. That single check is what stops a retry loop from spending the rest of the hour's quota.

Quota reality: 5,000 requests per hour for an authenticated token. One text write is 4 to 6 calls, one voice write 5 to 7, a read is 1. At this system's size (a handful of accounts) the quota is never the limit; a bug is, which is why `storage_state` and `write_quota` exist.

### 7.6 Idempotency and two devices at once

- **Same message, same bytes:** step 2 compares shas and skips the commit. The client gets `200` with the existing row. This covers a lost response, a retried upload, and the app's queue replaying after a restart.
- **Same message, new bytes:** an edit. Allowed only while `status = 'upcoming'` (5.2); the commit replaces the file and `rev` increments. A reader that sees a higher `rev` than it holds refetches.
- **Two different messages at the same moment:** both try to move `main`; one gets `422` and retries against the new head. Nothing is lost and nothing needs a lock.
- **The same message from two devices at the same moment:** the last commit wins the file, and `rev` increments twice. The app shows the `rev` it last saw and refetches when it differs, so the loser sees the winner's version instead of a silent divergence.
- **No retry may be unbounded.** Every retry in this section has a count and a backoff, and after the last one the client gets a clear `5xx` code it can queue.

---

## 8. Delivery, notifications, and what deletion means

### 8.1 The state machine

```
             PUT (deliveryAt in the future)
   (new) ─────────────────────────────────► upcoming
                                              │  │
                    cron, delivery_at <= now  │  │  DELETE
                                              ▼  ▼
                                          delivered  deleted
                                              │
                                          DELETE
                                              ▼
                                           deleted
```

- `upcoming` → `delivered` happens only in the cron tick, only when `delivery_at <= now`, and only through a guarded update that rechecks the row.
- `upcoming` → `deleted` and `delivered` → `deleted` happen on `DELETE`, immediately, in one update.
- `deleted` is terminal. A deleted letter cannot be restored, because restoring would mean the person expects a delivery the system may already have cancelled.
- Editing (`PUT` on an existing id, or `PATCH` on the time) is allowed only in `upcoming`.

### 8.2 The cron tick

`worker-private/wrangler.toml` has `crons = ["* * * * *"]` and the worker exports a `scheduled` handler. One tick does four things, in this order, and stops early if it is running out of time:

**1. Deliver what is due.** Select at most 200 rows:

```sql
SELECT id, user_id, type FROM messages
 WHERE status = 'upcoming' AND delivery_at <= ? AND deleted_at IS NULL
 ORDER BY delivery_at LIMIT 200
```

Then, for each id, the guarded update that is the whole point of this design:

```sql
UPDATE messages
   SET status = 'delivered', delivered_at = ?, updated_at = ?, rev = rev + 1
 WHERE id = ? AND status = 'upcoming' AND deleted_at IS NULL
```

Only when `meta.changes === 1` does the message count as delivered, and only then is a `notifications` row inserted in the same batch. This is the "recheck the deletion immediately before sending" rule: a letter deleted one second before its time matches nothing here, so it is never delivered and nothing is ever announced for it.

**2. Send the notifications.** Select up to 100 unsent rows from `notifications`, newest first, and for each: if the account has a `telegram_links` row, send one Telegram message (section 8.3); otherwise mark it sent with `last_error = 'not_linked'` so it is not retried forever. Mark `sent_at` on success, increment `attempts` and store `last_error` on failure, and give up after 5 attempts.

**3. Finish pending deletes.** Select rows with `delete_pending = 1` (at most 50) and retry the repository delete from 7.4. Clear the flag and the paths on success; leave it for the next tick on failure.

**4. Housekeeping.** Delete expired `telegram_link_codes`, `notifications` older than 30 days, and `write_quota` rows older than 2 hours.

The tick must be idempotent: running it twice in a minute must not deliver or announce anything twice. The guarded update and the `sent_at` check are what guarantee that.

### 8.3 Telegram: a reminder channel, and nothing else

**What the bot sends.** Exactly one kind of message, and it contains no content:

> ⏳ وصل ميعاد رسالة من نفسك. افتح FutureMe.
> A letter from your past self is due. Open FutureMe.

No title, no preview, no recipient, no count of how many letters, no "you have 3 new messages". The owner may change the wording; the rule is that the wording carries no information about a letter beyond "one is due".

**How an account links a chat.** The app calls `POST /telegram/link`, shows the returned `deepLink` (and its code) to the person, and polls `GET /telegram/link`. The person taps the link, Telegram opens the bot with `/start <code>`, the webhook validates the code, writes `telegram_links`, and answers with a confirmation. The app sees `linked: true` on the next poll. The person can unlink from the app at any time.

**What the bot must never receive.** A normal Telegram bot receives message content in plaintext on the server before anything is encrypted or stored. A letter typed into the bot, or a voice note sent to it, would be read by the bot's code and by Telegram, which breaks the promise that only the person's own devices can read what they wrote. Encrypting the copy stored afterwards does not undo that, and deleting the Telegram copy afterwards does not undo it either. Therefore:

- The webhook answers a fixed command set and nothing else.
- A message is read only far enough to tell whether it is a command (a leading `/`) or the answer to the onboarding step the chat is on. The only things stored are the language, the Futurity username and the hash of a link code. Any other update, of any type, is answered with one line that lists the commands and discarded: the handler does not store the text, does not download the file, does not log it, does not forward it, and never echoes it back.
- There is no endpoint anywhere in this system that accepts letter content from Telegram, and none may be added without a new decision by the owner. A bot that accepts content is a bug, not a feature.

**Reliability.** Telegram's Bot API returns `429` with `retry_after` when a chat is rate-limited; respect it and leave the notification unsent. A `403` means the person blocked the bot: mark the notification sent with `last_error = 'blocked'` and do not retry. Never let a Telegram failure block a delivery.

### 8.4 What deletion means

- Deleting cancels the delivery and hides the letter: `status = 'deleted'` removes it from every list, from every sync, and from the cron's selection.
- The files are removed from the repository in a commit, and **Git keeps history**: an earlier revision of the file can remain in the repository's history, in clones and in backups. No screen, README, store listing or marketing line may claim the content was erased, shredded or made unrecoverable from storage. The honest sentence is: "deleting a letter stops it from ever being delivered and hides it from the app".
- A scheduled delivery rechecks the deletion immediately before it acts (8.2), not when it was scheduled.
- **A delete made offline promises nothing until it syncs.** Until `DELETE /messages/{id}` has reached the server, the delivery can still happen. The app must show the delete as pending, not as done (section 9.6).
- What the encryption buys is real and worth stating exactly: the bytes left in history are ciphertext, and without the key they are unreadable. Say that, and only that.

---

## 9. The Android app's data layer

### 9.1 The rule, once more

Everything in this section lives under `app/src/main/java/com/example/data/` and `.../core/`, plus the one line and the call sites in `FutureMeViewModel.kt`. No composable, no string, no color, no padding, no navigation change. If a screen cannot work with what the backend provides, you stop and report (section 0).

### 9.2 The seam you connect to

`FutureMeViewModel.kt` line 71 is the whole seam:

```kotlin
private val dataStore = LocalMockDataStore(SharedPrefsKeyValueStore(application))
```

You replace that with:

```kotlin
private val dataStore: FutureMeDataStore = RepositoryContainer(application)
```

where `RepositoryContainer` implements the same four interfaces the ViewModel already uses — `AuthRepository`, `FamilyRepository`, `MessageRepository`, `PreferencesRepository` — by delegating to the remote repositories. Every other line of the ViewModel keeps calling `dataStore.signIn(...)`, `dataStore.getMessagesForOwner(...)` and so on, unchanged.

Those interfaces currently return values synchronously. They become `suspend`, and the ViewModel's call sites already sit inside `viewModelScope.launch`, so each call gains nothing but an `await`-style call. That is the only edit the ViewModel needs: the call sites and the construction line.

`FamilyRepository` has no server side, because the system has one account per person and no families. Implement it locally: `getMembers()` returns the single active account, `addMember(...)` and `setMemberActive(...)` return a failure, `updateMember(...)` updates the local display name only. If the Family screen then looks wrong, report it; do not fix it.

### 9.3 The exact call order

**Cold start.**

1. `GET /config` → cache `privateBaseUrl` in memory. If it fails, use the last known value from DataStore; if there is none, the app is offline-first and waits.
2. Read the token from `EncryptedSharedPreferences`. No token → the existing Login screen. Nothing else changes.
3. Token present → `GET /auth/me`. `401` → wipe the token and show Login. `200` → continue.
4. If the response has `keys: null`, the account has no envelope: build one now (6.6) and `PUT /auth/keys`. This is the only write that happens without the person doing anything.
5. `GET /settings` → feed `AppPreferences`. Do not write back on read.
6. `GET /sync?since=<lastSync>` → apply to Room, store `nextSince`.
7. Show the existing Home screen from Room. No screen is blocked on the network.

**Sign in.**

1. `POST /auth/login` with `{username, password, platform: "app"}`.
2. On `200`: store the token, keep the password in memory only for as long as it takes to unwrap the envelope, derive the KEK, unwrap the MEK, then drop the password.
3. If `keys` is null: create the envelope and `PUT /auth/keys` (6.6).
4. `GET /settings`, then `GET /sync?since=0`.
5. On `401`: show the existing "invalid" error path the ViewModel already has. On `429`: the same error path plus a message the ViewModel already shows for empty fields; do not invent new UI text.

**Sending a text letter.**

1. Build the plaintext `{title, body, recipientName?, isMemory?}`, generate `msg_<ULID>`, set `createdAt = now`, `deliveryAt` from the composer.
2. Encrypt (6.4) → `enc` block.
3. Write a Room row: `status = upcoming`, `localState = queued`, with the ciphertext. The letter is visible immediately.
4. Enqueue `UploadWorker` for that id, unique work name `upload-<id>`, `ExistingWorkPolicy.KEEP`, network constraint, exponential backoff from 30 s.
5. The worker calls `PUT /messages/{id}` with the file. On `200`/`201`: `localState = synced`, store `rev`, `repoPath`. On `409 not_editable` or `404`: the row was changed elsewhere; refetch with `GET /messages/{id}` and reconcile. On `401`: stop and sign out.

**Sending a voice note.**

1. Record to a file in `context.filesDir` (the existing recorder already produces a file).
2. Read it, encrypt (6.5) into `<id>.enc`, write the `.enc` beside it.
3. Room row `status = upcoming`, `localState = queued`, `voiceEncPath`.
4. Enqueue `UploadWorker` → `PUT /messages/{id}/voice` with `X-FutureMe-Meta` and the bytes.
5. On success: delete the plaintext recording, keep the `.enc` until the server has confirmed and the row is `synced`, then delete it too.

**Opening a letter.**

1. `GET /messages/{id}` → the file, with the `enc` block.
2. Decrypt with the in-memory MEK (6.4). Voice: `GET /messages/{id}/voice` → bytes → decrypt with the header (6.5).
3. Nothing decrypted is written to disk or to a log. A memory cache in the repository is fine and is cleared on lock.

**Deleting.**

1. Mark the Room row `localState = delete_pending` and exclude it from every list query. The person sees it gone immediately.
2. Enqueue `DeleteWorker` → `DELETE /messages/{id}`.
3. `200` → mark `status = deleted` locally. `404` → same. `401` → sign out. Anything else → keep retrying; the delivery may still happen, and the row stays hidden but pending.

**Signing out.** `POST /auth/logout {all:true}`, then wipe the token, the MEK, the Room database and the cached settings. The envelope stays on the server; the letters stay in the repository.

### 9.4 The offline queue and its retries

`OutboxEntity` holds one row per pending operation:

```kotlin
@Entity(tableName = "outbox")
data class OutboxEntity(
    @PrimaryKey val opId: String,      // "<op>-<messageId>"
    val kind: String,                  // upload_text | upload_voice | delete | patch_time
    val messageId: String,
    val payloadJson: String?,          // the encrypted file or the patch body
    val attempts: Int,
    val lastError: String?,
    val createdAt: Long
)
```

Retry rules, and they are requirements:

| Result | What the worker does |
|---|---|
| network error, timeout | retry with exponential backoff, 30 s → 1 m → 2 m → 5 m → 15 m → 1 h → 6 h, capped at 8 h, forever |
| `401 unauthorized` | stop the queue, sign out, do not retry |
| `409 not_editable` / `message_not_found` | drop the operation, refetch the message, reconcile locally |
| `409 settings_conflict` | only for settings: refetch, merge by field, retry once |
| `413 payload_too_large` | drop and mark the row `failed`; a voice note over 10 MB is refused at record time, so this should never happen |
| `429 too_many_attempts` | wait `Retry-After`, retry |
| `502` / `503` | wait `Retry-After` if present, else backoff as above |
| `4xx` not listed | drop, log the code, mark the row `failed` |

- One unique work name per operation (`upload-<id>`, `delete-<id>`), `ExistingWorkPolicy.KEEP`, so a double tap cannot upload twice.
- The queue survives a restart: it is Room, not memory.
- Uploads are ordered per message but not globally; two letters may upload in parallel.
- Nothing is uploaded over a metered connection unless the person already allowed it elsewhere; use `NetworkType.CONNECTED` and leave it at that.

### 9.5 Local storage

Room, one database, two tables:

```kotlin
@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val id: String,
    val type: String,            // text | voice
    val status: String,          // upcoming | delivered | deleted | draft
    val localState: String,      // queued | synced | uploading | delete_pending | failed
    val deliveryAt: Long,
    val deliveredAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val rev: Int,
    val ciphertextB64: String?,  // text messages: the enc block, exactly as the server has it
    val voiceEncPath: String?,   // voice messages: the local .enc file, until synced
    val voiceBytes: Int?,
    val durationMs: Int?,
    val draftTitle: String?,     // drafts only: a draft has never been encrypted or sent
    val draftBody: String?
)
```

Rules:

- `ciphertextB64` holds the `enc` block as JSON, never plaintext.
- A draft (`status = draft`, `localState = queued`-free) is local only and never uploaded; it becomes a real message the moment the person sends it, at which point it is encrypted, and the draft fields are cleared.
- Plaintext is decrypted on read into a memory cache, never into Room, never into a file, never into a log.
- `MessageDao` needs: list by status ordered by `deliveryAt`, list changed since `updatedAt`, get by id, upsert, mark deleted, pending deletes, and the statistics the existing `computeStatistics` needs (counts by status and type, monthly counts). Keep `computeStatistics` behaviour identical to the mock, or the existing tests break.

### 9.6 Keys on the device

- Token: `EncryptedSharedPreferences` (androidx.security-crypto).
- MEK: in memory while unlocked. Optionally a copy wrapped by an Android Keystore AES key that requires device unlock, so biometric unlock can skip the password; the app already has biometric plumbing and it stays as it is.
- Password: never stored. Not in SharedPreferences, not in Room, not in the Keystore.
- The app locks on process death: the MEK is not persisted in clear, so a cold start needs the password or the biometric-wrapped copy.

### 9.7 What you do when something does not fit

If a screen shows a field the backend cannot fill, or needs a state the backend does not have, you do not invent the backend field and you do not change the screen. You write it in the report: the screen, the field, what it needs, and the smallest change that would fix it. The owner decides.

---

## 10. Security requirements

### 10.1 Usernames

- Pattern `^[a-z0-9][a-z0-9._-]{2,31}$` after lowercasing and trimming: 3 to 32 characters, starting with a letter or digit.
- Stored twice: `username` as typed, `username_lower` lowercased. All lookups use `username_lower`.
- Reserved and refused with `username_taken`: `admin`, `administrator`, `root`, `system`, `futureme`, `support`, `help`, `api`, `www`, `me`, `null`, `undefined`, `test`.
- Display name: trimmed, 1 to 64 characters, default the username as typed.

### 10.2 Passwords

- 8 to 128 characters, any characters, no composition rules. Refuse a password equal to the username, ignoring case.
- PBKDF2-HMAC-SHA256, 32-byte output, 16-byte random salt per user, 100,000 iterations by default, from `env.PBKDF2_ITER` when it is a number between 10,000 and 500,000.
- Optional pepper: when `env.PASS_PEPPER` is set, the password bytes go through HMAC-SHA256 keyed with the pepper before PBKDF2. A leaked database alone is then not enough to start cracking.
- `pass_algo` = `pbkdf2:<iterations>:<1|0>`, and verification reads the parameters from that string, not from the environment, so changing the environment never locks anyone out.
- Constant-time comparison. Never `===` on a hash.
- An unknown username still costs one hash, against a fixed dummy row, so login timing does not reveal which usernames exist.
- The password is never logged, never in `activity`, never echoed, never stored anywhere but as the three password columns.

### 10.3 Session tokens

- Format `fm_` + 32 random bytes base64url without padding (43 characters, 46 total). `crypto.getRandomValues`, never `Math.random`.
- Stored as `sessions.id = sha256_hex(token)`. The plaintext token exists only in the response that created it and in the client's storage.
- Lifetime 30 days, sliding: on every authenticated request, if less than 15 days remain, extend to 30 days and update `last_seen_at` without blocking the response (`ctx.waitUntil`).
- Revocation is immediate. Expired and revoked rows are cleaned opportunistically on login, in a try/catch that never breaks the login.
- A password change revokes every session except the one that made the request. `logout {all:true}` revokes all.
- Tokens are never logged, never in a URL, never in `activity`.

### 10.4 Invite codes

- Alphabet: Crockford base32 without ambiguous letters, `0123456789ABCDEFGHJKMNPQRSTVWXYZ`. 8 random characters from `crypto.getRandomValues`; `% 32` on a random byte is unbiased because 256 is a multiple of 32.
- Shown and typed as `FM-XXXX-XXXX`. Normalization: uppercase, strip spaces and hyphens, require exactly 8 characters from the alphabet, else `invalid_invite`.
- Stored as `sha256_hex(normalized)` in `code_hash` plus `code_hint` (`FM-7K3Q-****`). The plaintext appears once, in the admin create response.
- Validity: not revoked, not expired, `uses < max_uses`. Spending is the guarded update in 4.3, never a read-then-write.

### 10.5 Throttling

| Key | Limit | Window | On exceed |
|---|---|---|---|
| `login:<username_lower>\|<ip>` | 8 failures | 15 min | `429`, `Retry-After` |
| `signup:<ip>` | 5 attempts | 60 min | `429`, `Retry-After` |
| `admin:<ip>` | 20 requests | 60 min | `429`, `Retry-After` |
| private worker, per account | 60 writes | 60 min | `429`, `Retry-After` |

- A login "failure" is `invalid_credentials` or a wrong `current` password. A success deletes the row.
- A signup "attempt" is any request that reaches the invite check, which is what stops invite guessing.
- `blocked_until = window_start + window` when the limit is crossed; an older `window_start` resets the counter.
- A throttle write failure never fails the request (wrap it). A throttle read failure allows the request but logs, rather than locking everyone out on a database hiccup.

### 10.6 Headers, limits, and the rule about secrets

- HTTPS only. No HTTP fallback.
- Every response: `Cache-Control: no-store`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`.
- JSON body limit 16 KB, enforced while reading, not after. Voice limit 10 MB, checked from `Content-Length` before buffering.
- The admin token is compared in constant time, never accepted from a query string, and never falls back to a user session.
- Secrets (`PASS_PEPPER`, `ADMIN_TOKEN`, `GITHUB_TOKEN`, `TELEGRAM_BOT_TOKEN`, `TELEGRAM_WEBHOOK_SECRET`) come from `wrangler secret put`. None of them is ever written into the repository, a test, a fixture, a README example, a log line or a chat message. If one leaks, it is rotated, not hidden.
- If `PASS_PEPPER` is missing, hashing runs without a pepper and records `0` in `pass_algo`. If `ADMIN_TOKEN` is missing, the admin endpoints fail closed with `admin_unauthorized`. If `GITHUB_TOKEN` is missing, every message endpoint answers `500 storage_misconfigured`.

---

## 11. Deployment and operations

Everything here is run by the owner. Write these commands into `worker/README.md` exactly, in this order, in English and then Arabic.

### 11.1 Prerequisites the owner creates once

1. **The private repository**: `abdullah4xx/futurity-private`, private, with one initial commit on `main` so the branch exists.
2. **A fine-grained personal access token** for that repository only, `Contents: Read and write`, nothing else. It is the `GITHUB_TOKEN` secret of the private worker.
3. **A Telegram bot** from `@BotFather` (`/newbot`). Its token is `TELEGRAM_BOT_TOKEN`. The bot's username goes into `[vars]` as `TELEGRAM_BOT_USERNAME` so the deep link is right.
4. **A webhook secret** for Telegram: any 32-byte random hex string, used as `TELEGRAM_WEBHOOK_SECRET` and passed to Telegram when the webhook is registered.
5. **Two random secrets** for the public worker: `PASS_PEPPER` and `ADMIN_TOKEN`, each from `openssl rand -hex 32`.

None of these values is ever written into the repository, a document, a test, a log or a chat.

### 11.2 `worker/wrangler.toml`

```toml
name = "futurity"
main = "src/index.js"
compatibility_date = "2026-12-01"

[[d1_databases]]
binding = "DB"
database_name = "futureme-db"
database_id = "PUT-THE-ID-FROM-WRANGLER-HERE"
migrations_dir = "migrations"

[vars]
PBKDF2_ITER = "100000"
PRIVATE_BASE_URL = "https://futurity-private.<account-subdomain>.workers.dev"
MIN_APP_VERSION = "1.0.0"
```

### 11.3 `worker-private/wrangler.toml`

```toml
name = "futurity-private"
main = "src/index.js"
compatibility_date = "2026-12-01"

[[d1_databases]]
binding = "DB"
database_name = "futureme-msg-db"
database_id = "PUT-THE-ID-FROM-WRANGLER-HERE"
migrations_dir = "migrations"

[[services]]
binding = "IDENTITY"
service = "futurity"

[triggers]
crons = ["* * * * *"]

[vars]
GITHUB_OWNER = "abdullah4xx"
GITHUB_REPO = "futurity-private"
GITHUB_BRANCH = "main"
TELEGRAM_BOT_USERNAME = "futureme_bot"
```

No `[assets]` block in either worker: neither serves HTML. The web page, when it is built, is added to the public worker with `[assets]` **and** `run_worker_first` covering `/auth/*`, `/settings`, `/config`, `/admin/*`, because a static asset layer that answers first turns every API route into a 404. Do not add assets now.

### 11.4 The commands, in order

```bash
# ---------- public worker ----------
cd worker
npm install
npx wrangler login                                   # once per machine
npx wrangler d1 create futureme-db                   # paste the id into wrangler.toml
npx wrangler d1 migrations apply futureme-db --local
npx wrangler d1 migrations apply futureme-db --remote
npx wrangler secret put PASS_PEPPER                  # openssl rand -hex 32
npx wrangler secret put ADMIN_TOKEN                  # openssl rand -hex 32
npx wrangler deploy                                  # prints https://futurity.<subdomain>.workers.dev

# ---------- private worker ----------
cd ../worker-private
npm install
npx wrangler d1 create futureme-msg-db               # paste the id into wrangler.toml
npx wrangler d1 migrations apply futureme-msg-db --local
npx wrangler d1 migrations apply futureme-msg-db --remote
npx wrangler secret put GITHUB_TOKEN
npx wrangler secret put TELEGRAM_BOT_TOKEN
npx wrangler secret put TELEGRAM_WEBHOOK_SECRET
npx wrangler deploy                                  # prints https://futurity-private.<subdomain>.workers.dev

# ---------- the Telegram menu and webhook, once, after the private worker is live ----------
# Put the worker URL in [vars] as TELEGRAM_WEBHOOK_URL, then:
curl -s -X POST "https://futurity-private.<subdomain>.workers.dev/telegram/setup" \
  -H "X-Admin-Token: $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"webhook":true}'
curl -s "https://futurity-private.<subdomain>.workers.dev/telegram/setup" -H "X-Admin-Token: $ADMIN_TOKEN"
```

Deployment is manual, from each worker folder, every time. Do not connect Cloudflare's GitHub auto-deploy: on the owner's other project it replaced a working worker with the static page and broke the API.

Local development: `npx wrangler dev` in each folder, with a `.dev.vars` file holding the same secret names and local values. `.dev.vars` is in `.gitignore` and never committed. To test the cron locally: `npx wrangler dev --test-scheduled` and then `curl "http://localhost:8787/__scheduled?cron=*+*+*+*+*"`.

### 11.5 The smoke test that decides whether it works

`worker/test/smoke.mjs` runs against `PUBLIC_BASE` and `PRIVATE_BASE` with `ADMIN_TOKEN`, and exits non-zero on the first failure. It must cover all of this, in this order:

1. `GET /health` on both workers returns `ok: true`.
2. `POST /admin/invites` without the admin header → `401 admin_unauthorized`; with it → one code.
3. `POST /auth/signup` with a made-up code → `400 invalid_invite`; with the real code → `201`, a token starting `fm_`, `keys: null`.
4. The same code again → `400 invite_exhausted`. The same username with a second code → `409 username_taken`.
5. `GET /auth/me` with the token → the same user; without → `401`.
6. `PUT /auth/keys` with the envelope from section 6.2 → `version: 1`. `GET /auth/me` now returns it.
7. `POST /auth/login` with the right password → a new token and the same envelope; with the wrong password → `401 invalid_credentials`.
8. `GET /settings` → `version: 0`. `PUT /settings` with `ifVersion: 0` → `version: 1`. The same `ifVersion: 0` again → `409 settings_conflict`.
9. `PUT /messages/{id}` with the text message from 6.4 → `200`/`201` and a `repoPath`. The same body again → `200` and no new commit in the repository.
10. `GET /messages/{id}` → the same ciphertext, byte for byte.
11. `GET /sync?since=0` → contains the message with `status: upcoming`.
12. `PATCH /messages/{id}` with a later time → `rev` incremented.
13. `DELETE /messages/{id}` → `200`, `status: deleted`. `GET /sync` shows the tombstone, and the file is gone from the repository (or `delete_pending` is set and the next tick clears it).
14. A second account: `GET /messages/{id}` of the first account's message → `404 message_not_found`. `PUT` to that id → `404`. This is the isolation test and it must pass.
15. `PUT /messages/{id}/voice` with a valid `.enc` → `200` with `voicePath`. `GET /messages/{id}/voice` → the same bytes. `DELETE` → both files gone in one commit.
16. `POST /auth/password` without an envelope → `409 key_envelope_required`; with the rewrapped envelope → `200`; the other session's token → `401`; unwrapping the new envelope with the new password returns the same MEK, so the letters are still readable.
17. `POST /telegram/link` → a code. A webhook call with the wrong secret → `401`. With the right secret and `/start <code>` → linked. `GET /telegram/link` → `linked: true`. A plain text update to the webhook → `200` and nothing stored, nothing logged.
18. Delivery: insert a message with `deliveryAt = now + 60s`, run the scheduled handler, then `GET /sync` shows `delivered`, a `notifications` row exists, and a message deleted one second before its time never appears as delivered.
19. Eight wrong logins in a row → the ninth is `429 too_many_attempts`.
20. `OPTIONS` on any path → `204`. An unknown path → `404 not_found`. `GET /auth/signup` → `405 method_not_allowed`.

`worker/test/helpers.test.mjs` and `worker-private/test/paths.test.mjs` cover the pure functions with `node --test`: username validation, invite normalization, envelope validation (each bound and each rejection), token format, the `pass_algo` round trip, message id and path validation, and the message-file shape check.

### 11.6 Definition of done

The work is finished when all of these are true, and the final report lists each one with its evidence:

- `worker/` and `worker-private/` exist at the repo root with the trees in sections 2.2 and 2.3, and their migrations match sections 3.1 and 3.2.
- Every endpoint in sections 4 and 5 exists with the documented request, response and error codes.
- The encryption reproduces the vectors in section 6 exactly: the wrapped MEK unwraps to the stated MEK for both KDF variants, and the message and voice examples decrypt to the stated plaintext.
- `node --test` passes for both workers' unit tests, and both smoke scripts pass against local `wrangler dev`, with the output included in the report.
- The Android app builds (`./gradlew assembleDebug`) and its existing unit tests still pass. The app signs in against a local worker, sends a text letter, lists it, deletes it, and reads a delivered one — verified on a device or emulator, with the steps written in the report.
- **No file under `app/src/main/res/`, `app/src/main/java/com/example/ui/` (except the ViewModel's line 71 and call sites), or `MainActivity.kt` was modified.** The report lists every file that changed outside the two worker folders, so this is checkable in one look.
- `worker/README.md` is bilingual, English then Arabic, with the section 11.4 commands, the endpoint list, curl examples using `$BASE`, `$PRIVATE_BASE` and `$ADMIN_TOKEN` placeholders, the privacy statement from section 6.7, the deletion wording from section 8.4, and the Telegram rule from section 8.3.
- No secret, token, password, hash, salt, invite code or envelope private value appears anywhere in the repository, including tests and examples.
- The report states what was built, what was tested, the commit hashes, every deviation from this document and why, and every place where a screen looked like it needed a change but was left alone.

---

## 12. Decisions that are closed, and the two that are open

### 12.1 Closed — do not reopen, do not improve, do not work around

1. **The app's design does not change.** Section 0. This one is absolute.
2. **One account per person.** No shared password, no family or household grouping, no account switching inside one login. The app's mock model of an owner with related members is not modelled by the backend.
3. **An invite code is required to sign up.** The owner issues codes; there is no open registration and no self-serve path in.
4. **The shape comes from the owner's other project (GlassTodo), not its code**: worker folders inside the repository, D1, manual deployment from the worker folder, a token in the `Authorization` header. GlassTodo now has real per-user accounts with per-user isolation, and that isolation is the part worth copying. Copy none of its code, data, secrets, names or old shared-password behaviour.
5. **Two workers split by responsibility**: the public one owns identity, the private one owns letters and checks identity through the public one. The private worker never trusts a user id or username from a client.
6. **Letters live in the private GitHub repository as ciphertext; the D1 index points at them.** The index is not a content store.
7. **Encryption is done on the device, and the key never reaches the server.** The server holds a wrapped envelope it cannot open.
8. **A password change carries the rewrapped envelope in the same request or is refused.**
9. **No content is ever delivered through a channel.** Notifications are content-free; the bot receives nothing. Section 8.3.
10. **Deletion cancels delivery and hides the letter; it does not claim erasure.** Section 8.4.
11. **No Google Drive, no Google sign-in, no OAuth project.** The owner cut all three on 22 December 2026. Preferences live in D1 with the account (`user_settings`), which is simpler and needs no other service.
12. **Cloudflare's free plan only.** No paid service, no card, no R2, no external database, no email or SMS provider.
13. **English identifiers and comments; the README is bilingual, English then Arabic.** The owner reads Arabic and the product is Arabic-first for its users.
14. **No secret is ever written into the repository.** Secrets are set with `wrangler secret put` by the owner.

### 12.2 The two open points

The owner has not answered these. They are recorded here as decisions with a default so the build is not blocked and nothing is silently assumed. If an answer arrives before the work starts, follow the answer; otherwise build the default and say so in the report.

**Open point A — password recovery.**

- The question: the message key is born on the device and never reaches the server. If someone forgets their password, nobody, including the owner, can open their letters. Two options: (a) accept that, with no recovery at all; (b) at signup the device also produces a 12-word recovery phrase the person writes down, which wraps a second copy of the message key and is stored with the account.
- **Default: (a), no recovery.** No reset endpoint, no recovery phrase, no `recovery` field in the envelope, and one honest paragraph in the README saying a forgotten password means the letters cannot be read by anyone. Do not add a "reset password" endpoint to be helpful: a reset that cannot rewrap the envelope silently destroys the archive, which is worse than refusing.
- Why it costs nothing to leave open: the envelope is a single JSON document, so option (b) is an extra `recovery` object inside it, with no migration, no endpoint change and no change to the account tables.

**Open point B — an admin screen for invite codes.**

- The question: does the owner want a page to create, list and revoke invite codes, or is curl enough?
- **Default: no page.** The four admin endpoints exist and are protected by `X-Admin-Token`, and the README carries the curl commands. A page on top of these endpoints needs no API change, which is exactly why the endpoints are specified here.

---

## Appendix A — reference notes for the parts that are easy to get wrong

These are notes, not the finished code. Follow them where they are precise; each one hides a mistake that is expensive to find after the app is wired up.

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

### A.2 Hashing, tokens, constant-time compare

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
  const hash = await derive(env, password, row.pass_salt, Number(iters) || 100000, pepperFlag === "1");
  return timingSafeEqualStr(hash, row.pass_hash);
}
```

For an unknown username, run `checkPassword` against a fixed dummy row so the timing matches:

```js
const DUMMY = { pass_salt: "0".repeat(32), pass_hash: "0".repeat(64), pass_algo: "pbkdf2:100000:0" };
```

### A.3 Sessions and the auth guard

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

// { ok, userId, sessionId, platform, via } — never throws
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
    `SELECT s.id, s.user_id, s.expires_at, s.platform, u.disabled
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

The token regex is what turns a malformed header into a clean `401` instead of a database lookup.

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

function validateEnvelope(e) {
  if (!e || typeof e !== "object" || Array.isArray(e)) return false;
  if (JSON.stringify(e).length > 4096) return false;
  if (e.version !== 1) return false;
  const k = e.kdf, w = e.wrap;
  if (!k || !w || typeof k !== "object" || typeof w !== "object") return false;
  const salt = bytesOf(k.salt);
  if (salt < 16 || salt > 32) return false;
  if (k.algo === "argon2id") {
    if (!Number.isInteger(k.m) || k.m < 8192 || k.m > 262144 || k.m % 1024 !== 0) return false;
    if (!Number.isInteger(k.t) || k.t < 1 || k.t > 10) return false;
    if (!Number.isInteger(k.p) || k.p < 1 || k.p > 4) return false;
  } else if (k.algo === "pbkdf2-sha256") {
    if (!Number.isInteger(k.iterations) || k.iterations < 100000 || k.iterations > 2000000) return false;
  } else return false;
  if (w.algo !== "AES-256-GCM") return false;
  if (bytesOf(w.iv) !== 12) return false;
  const ct = bytesOf(w.ciphertext);
  if (ct < 48 || ct > 64) return false;
  if (e.createdAt !== undefined && !Number.isInteger(e.createdAt)) return false;
  return true;
}
```

Every rejection is `bad_envelope`. Never log the envelope, never put it in `activity`.

### A.6 `commitChanges`, the one write path

```js
export async function commitChanges(env, files, message, attempt = 1) {
  if (await isBlocked(env)) return { busy: true };
  const head = await gh(env, "GET", `/repos/${env.GITHUB_OWNER}/${env.GITHUB_REPO}/git/ref/heads/${env.GITHUB_BRANCH}`);
  if (!head.ok) return { status: head.status };

  const tree = [];
  for (const f of files) {
    if (f.delete) { tree.push({ path: f.path, mode: "100644", type: "blob", sha: null }); continue; }
    const blob = await gh(env, "POST", `/repos/${env.GITHUB_OWNER}/${env.GITHUB_REPO}/git/blobs`,
      { content: toBase64(f.content), encoding: "base64" });
    if (!blob.ok) return { status: blob.status, step: "blob" };
    tree.push({ path: f.path, mode: "100644", type: "blob", sha: blob.body.sha });
  }

  const newTree = await gh(env, "POST", `/repos/${env.GITHUB_OWNER}/${env.GITHUB_REPO}/git/trees`,
    { base_tree: head.body.object.sha, tree });
  if (!newTree.ok) return { status: newTree.status, step: "tree" };

  const commit = await gh(env, "POST", `/repos/${env.GITHUB_OWNER}/${env.GITHUB_REPO}/git/commits`,
    { message, tree: newTree.body.sha, parents: [head.body.object.sha] });
  if (!commit.ok) return { status: commit.status, step: "commit" };

  const moved = await gh(env, "PATCH", `/repos/${env.GITHUB_OWNER}/${env.GITHUB_REPO}/git/refs/heads/${env.GITHUB_BRANCH}`,
    { sha: commit.body.sha, force: false });

  if (moved.status === 422 && attempt < 3) {
    await sleep([100, 300, 900][attempt - 1] + Math.floor(Math.random() * 100));
    return commitChanges(env, files, message, attempt + 1);   // someone else moved the branch
  }
  if (!moved.ok) return { status: moved.status, step: "ref" };
  return { ok: true, commitSha: commit.body.sha, shas: tree.map((t) => ({ path: t.path, sha: t.sha })) };
}
```

`gh()` is one small wrapper that adds the headers from 7.1, records `storage_state.blocked_until` when it sees a primary rate limit, and returns `{ ok, status, body, headers }` without throwing.

### A.7 The router, with the cron handler

```js
export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    const p = url.pathname;
    const method = request.method;
    try {
      if (method === "OPTIONS") return new Response(null, { status: 204, headers: PREFLIGHT });
      if (p === "/health" && method === "GET") return json({ ok: true, time: Date.now() });
      if (p === "/messages" && method === "GET") return syncMessages(request, env);      // /sync is below
      if (p === "/sync" && method === "GET") return syncMessages(request, env);
      const m = /^\/messages\/(msg_[0-9A-HJKMNP-TV-Z]{26})(\/voice)?$/.exec(p);
      if (m) {
        if (m[2]) {
          if (method === "PUT") return putVoice(request, env, m[1]);
          if (method === "GET") return getVoice(request, env, m[1]);
        } else {
          if (method === "PUT") return putText(request, env, m[1]);
          if (method === "GET") return getMessage(request, env, m[1]);
          if (method === "PATCH") return patchMessage(request, env, m[1]);
          if (method === "DELETE") return deleteMessage(request, env, m[1]);
        }
        return err("method_not_allowed", 405);
      }
      // telegram routes, then:
      return err("not_found", 404);
    } catch (e) {
      console.error("unhandled", e && e.message ? e.message : "error");
      return err("internal_error", 500);
    }
  },

  async scheduled(event, env, ctx) {
    ctx.waitUntil(deliveryTick(env));
  },
};
```

Every branch returns a `Response`; nothing throws out of `fetch`; `console.error` gets a message and never a body, a token, a password or a ciphertext.

---

## Appendix B — curl walkthrough for the README

```bash
BASE=https://futurity.<subdomain>.workers.dev
PRIVATE_BASE=https://futurity-private.<subdomain>.workers.dev
ADMIN_TOKEN=<the value set with wrangler secret put ADMIN_TOKEN>

# 1. Alive?
curl -s "$BASE/health"; curl -s "$PRIVATE_BASE/health"

# 2. An invite (printed once, save it)
curl -s -X POST "$BASE/admin/invites" -H "X-Admin-Token: $ADMIN_TOKEN" \
  -H "content-type: application/json" -d '{"note":"first account"}'

# 3. Sign up (on the web page normally; here by hand)
curl -s -X POST "$BASE/auth/signup" -H "content-type: application/json" \
  -d '{"username":"abdullah","password":"<a long password>","inviteCode":"FM-XXXX-XXXX","displayName":"Abdullah"}'

# 4. Who am I
curl -s "$BASE/auth/me" -H "Authorization: Bearer fm_<token>"

# 5. Preferences
curl -s "$BASE/settings" -H "Authorization: Bearer fm_<token>"
curl -s -X PUT "$BASE/settings" -H "Authorization: Bearer fm_<token>" \
  -H "content-type: application/json" \
  -d '{"settings":{"language":"ar","theme":"black_gold"},"ifVersion":0}'

# 6. A letter (the body is the file from section 3.3, with real ciphertext)
curl -s -X PUT "$PRIVATE_BASE/messages/msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W" \
  -H "Authorization: Bearer fm_<token>" -H "content-type: application/json" \
  -d @message.json

# 7. What changed
curl -s "$PRIVATE_BASE/sync?since=0" -H "Authorization: Bearer fm_<token>"

# 8. One letter, with its ciphertext
curl -s "$PRIVATE_BASE/messages/msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W" -H "Authorization: Bearer fm_<token>"

# 9. A voice note
curl -s -X PUT "$PRIVATE_BASE/messages/msg_01JQ8Z4M2C7P9R1T3V5W7X9Y0Z/voice" \
  -H "Authorization: Bearer fm_<token>" \
  -H "content-type: application/octet-stream" \
  -H "X-FutureMe-Meta: <base64url of the meta JSON>" \
  --data-binary @voice.enc

# 10. Delete
curl -s -X DELETE "$PRIVATE_BASE/messages/msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W" -H "Authorization: Bearer fm_<token>"

# 11. Telegram link
curl -s -X POST "$PRIVATE_BASE/telegram/link" -H "Authorization: Bearer fm_<token>"
curl -s "$PRIVATE_BASE/telegram/link" -H "Authorization: Bearer fm_<token>"

# 12. Who has signed up, and who used which invite
curl -s "$BASE/admin/users" -H "X-Admin-Token: $ADMIN_TOKEN"
curl -s "$BASE/admin/invites" -H "X-Admin-Token: $ADMIN_TOKEN"
```

Expected failures worth showing in the README, because they are the behaviour the owner will meet: signup without a code (`invalid_invite`), a code used twice (`invite_exhausted`), a wrong password (`invalid_credentials`), a missing token (`unauthorized`), one account asking for another account's letter (`message_not_found`), a password change without an envelope (`key_envelope_required`), the ninth wrong login in a row (`too_many_attempts`).

---

## Appendix C — ملخص بالعربي (للمالك، وليس تعليمات للوكيل)

- المطلوب بناء واحد كامل: حسابات ودخول، الـWorker الخاص بالرسائل، تخزين النص والصوت مشفرين في ريبو GitHub خاص، التسليم في الميعاد، وبوت تيليجرام للتنبيهات بس.
- كل واحد ليه حساب مستقل بكلمة سر، والتسجيل بكود دعوة انت اللي بتصدره. مفيش كلمة سر واحدة للكل.
- المفتاح بيتولد على الجهاز وعمره ما يوصل للسيرفر. السيرفر بيشوف قفل مقفول (envelope) مش قادر يفتحه. لو كلمة السر اتغيرت لازم الـenvelope يتقفل من جديد في نفس الطلب، وإلا التغيير بيترفض.
- الرسائل نفسها في ريبو GitHub خاص، ملف لكل رسالة، وقاعدة البيانات فيها الفهرس بس: مين صاحبها، ميعادها، وحالتها، وفين الملف بتاعها.
- البوت مش بياخد نص ولا صوت من حد. لو حد كتبله، بيرد بسطر ثابت وبيرمي الرسالة. التنبيه اللي بيتبعت مفيهوش أي حاجة عن محتوى الرسالة.
- الحذف معناه إلغاء التسليم وإخفاء الرسالة. البايتات القديمة ممكن تفضل في تاريخ الريبو، ومحدش يقول إنها اتمسحت.
- الإعدادات محفوظة في قاعدة البيانات مع الحساب، مش على جوجل درايف. جوجل درايف وتسجيل الدخول بجوجل اتشالوا خلاص.
- **قاعدة صارمة:** ممنوع أي تغيير في تصميم التطبيق. الشاشات والثيم والخطوط والمسافات زي ما هي بالظبط. الشغل كله تحت الشاشات: الشبكة والتخزين والحالة والمفاتيح. ولو شاشة احتاجت تغيير، الوكيل يوقف ويقول مش يعدل.
- نقطتين لسه محتاجين قرارك، ومكتوبين في المستند بافتراض واضح: استرجاع كلمة السر بعد نسيانها، وهل عايز صفحة لإدارة أكواد الدعوة ولا curl كفاية.
