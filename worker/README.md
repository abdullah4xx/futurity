# Futurity backend

Two Cloudflare Workers over two D1 databases, plus one private GitHub repository
that holds the letters as ciphertext. Nothing here touches the Android app's
design: this is the layer underneath its screens.

- `worker/` — the public worker, `futurity`. It owns identity: accounts, invite
  codes, sessions, preferences, and the locked key envelope.
- `worker-private/` — the private worker, `futurity-private`. It owns letters:
  the message index, the repository writes, the delivery clock, the Telegram
  reminders. It asks the public worker whose token it holds and never trusts a
  user id from a request body.
- `abdullah4xx/futurity-private` — the content repository. One folder per
  account, one file per message. The Workers hold ciphertext they cannot open.

Both Workers run on Cloudflare's free plan. No paid service, no R2, no card.

---

## 1. What is where

```
worker/                      public worker
  wrangler.toml              name futurity, D1 binding DB -> futureme-db
  migrations/0001_accounts.sql
  src/index.js               router, preflight, top-level error handling
  src/http.js                json, err, readJson, validation helpers
  src/crypto.js              sha256, tokens, PBKDF2, invite codes
  src/db.js                  ids, userOut, activity log, throttle
  src/auth.js                signup, login, logout, me, password, the guard
  src/keys.js                envelope validation, GET/PUT keys
  src/settings.js            GET/PUT settings
  src/admin.js               invites and the user list behind the owner gate
  src/owner.js               the one rule for who the owner is, shared with the app
  test/helpers.test.mjs      pure functions
  test/crypto-vectors.test.mjs  the worked examples from the spec, byte for byte
  test/smoke.mjs             end to end against a running pair of workers

worker-private/              private worker
  wrangler.toml              name futurity-private, D1 DB -> futureme-msg-db,
                             service binding IDENTITY -> futurity, cron every minute
  migrations/0001_messages.sql
  src/index.js               router, cron handler
  src/http.js                shared helpers
  src/identity.js            verify a token through the IDENTITY service binding
  src/github.js              the only module that talks to GitHub
  src/ids.js                 id and path validation, message file shape
  src/crypto.js              sha256, link codes
  src/messages.js            PUT/GET/PATCH/DELETE message and voice
  src/sync.js                GET /sync
  src/delivery.js            the cron tick and the notification queue
  src/telegram.js            link endpoints, the webhook, the reminder send
  test/paths.test.mjs        ids, paths, the message file shape
  test/smoke.mjs             end to end against both workers
```

## 2. Set it up once

These five things are the owner's, and none of them is ever written into this
repository:

1. The private repository `abdullah4xx/futurity-private`, private, with one
   commit on `main` so the branch exists.
2. A fine-grained personal access token for that repository only, with
   `Contents: Read and write` and nothing else. It becomes the private worker's
   `GITHUB_TOKEN`.
3. A Telegram bot from `@BotFather`. Its token becomes `TELEGRAM_BOT_TOKEN` and
   its username goes into `[vars]` as `TELEGRAM_BOT_USERNAME`.
4. A webhook secret: `openssl rand -hex 32`. It becomes
   `TELEGRAM_WEBHOOK_SECRET`.
5. Three random secrets for the public worker: `PASS_PEPPER`, `ADMIN_TOKEN`
   and `SERVICE_TOKEN`, each from `openssl rand -hex 32`. `SERVICE_TOKEN` is the
   shared secret that lets the private worker ask whether a username exists
   before it links a Telegram chat to it; the same value goes on both workers.

## 3. The commands, in order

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
npx wrangler secret put SERVICE_TOKEN                # openssl rand -hex 32, the same value on both workers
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
npx wrangler secret put SERVICE_TOKEN                # the same value as the public worker's
npx wrangler secret put ADMIN_TOKEN                  # POST /telegram/setup uses this one
npx wrangler deploy                                  # prints https://futurity-private.<subdomain>.workers.dev

# ---------- the Telegram webhook, once, after the private worker is live ----------
curl -s "https://api.telegram.org/bot$TELEGRAM_BOT_TOKEN/setWebhook" \
  -d "url=https://futurity-private.<subdomain>.workers.dev/telegram/webhook" \
  -d "secret_token=$TELEGRAM_WEBHOOK_SECRET" \
  -d 'allowed_updates=["message"]'
```

Deployment is manual, from each worker folder, every time. Do not connect
Cloudflare's GitHub auto-deploy: on the owner's other project it replaced a
working worker with the static page and broke the API.

### The vault page is deployed from `web-app-parity`, not from main

The page the public worker serves, the vault UI in `worker/web/`, is built on
the branch `web-app-parity`: main plus one commit. Deploying `futurity` straight
from main puts the older page back on the live site. Every deploy of the public
worker therefore goes through one command:

```bash
worker/scripts/deploy-web.sh
```

It fetches, rebases `web-app-parity` onto `origin/main`, runs `worker`'s tests,
pushes the branch, and deploys from it. If the rebase conflicts it stops before
anything is pushed or deployed. `CLOUDFLARE_API_TOKEN` must be in the
environment, as with any `wrangler deploy`, and the checkout needs push access
to origin, as with any `git push`.

`worker-private` is not affected: deploy it from main as usual.

Local development: `npx wrangler dev` in each folder, with a `.dev.vars` file
holding the same secret names and local values. `.dev.vars` is in `.gitignore`
and is never committed. To test the cron locally:
`npx wrangler dev --test-scheduled` and then
`curl "http://localhost:8787/__scheduled?cron=*+*+*+*+*"`.

Tests:

```bash
cd worker         && npm test                     # node --test test/
cd ../worker-private && npm test

PUBLIC_BASE=https://futurity.<sub>.workers.dev \
PRIVATE_BASE=https://futurity-private.<sub>.workers.dev \
ADMIN_TOKEN=... node worker/test/smoke.mjs
```

The smoke run exits non-zero on the first failure. It prints `skip` for the
steps that need the private repository when `GITHUB_TOKEN` is not configured, so
the identity half can be checked before the content repository exists.

## 4. The public worker's endpoints

Every response is JSON, `Cache-Control: no-store`, and never carries an internal
message. Failure bodies are exactly `{"error":"<code>"}`.

| Method | Path | Auth | What it does |
|---|---|---|---|
| GET | `/` | — | Service name, version and time |
| GET | `/health` | — | `{"ok":true}`, no database call |
| GET | `/config` | — | `privateBaseUrl` and `minAppVersion` from `[vars]` |
| POST | `/auth/signup` | invite code | Create an account, sign it in, store the envelope if sent |
| POST | `/auth/login` | — | Verify a password, issue a session, return the envelope |
| GET | `/auth/me` | session | The user, the envelope, the session. This is also what the private worker calls |
| POST | `/auth/logout` | session | `{"all":false}` revokes this session, `true` revokes all |
| POST | `/auth/password` | session | Change the password; a rewrapped envelope is mandatory when keys exist |
| GET | `/auth/keys` | session | The envelope and its version |
| PUT | `/auth/keys` | session + password | Replace the envelope, `key_version` increments |
| GET | `/settings` | session | `{"settings":{},"version":0,"updatedAt":null}` for a new account |
| PUT | `/settings` | session | Opaque JSON object, at most 8192 bytes, `ifVersion` makes it conditional |
| POST | `/admin/invites` | owner session or `X-Admin-Token` | Create 1 to 20 codes, printed once |
| GET | `/admin/invites` | owner session or `X-Admin-Token` | List codes, `state=unused\|used\|all` |
| POST | `/admin/invites/{id}/revoke` | owner session or `X-Admin-Token` | Kill a code without erasing its history |
| GET | `/admin/users` | owner session or `X-Admin-Token` | The user list with `hasKeys` and live `sessions` |

## 5. The private worker's endpoints

| Method | Path | What it does |
|---|---|---|
| GET | `/health` | `{"ok":true}` |
| GET | `/sync?since=&limit=` | What changed since, tombstones included |
| PUT | `/messages/{id}` | Create or replace a text letter, idempotent by id |
| GET | `/messages/{id}` | One letter with its ciphertext |
| PATCH | `/messages/{id}` | Move the delivery time, `upcoming` only |
| DELETE | `/messages/{id}` | Cancel and hide, idempotent |
| PUT | `/messages/{id}/voice` | Create or replace a voice note, body is the `.enc` file |
| GET | `/messages/{id}/voice` | The encrypted audio, `ETag` is the blob sha |
| POST | `/telegram/link` | A one-time link code and its deep link |
| GET | `/telegram/link` | `{"linked":true,...}` or `{"linked":false}` |
| DELETE | `/telegram/link` | Unlink |
| POST | `/telegram/webhook` | Telegram only, authenticated by `X-Telegram-Bot-Api-Secret-Token` |

Errors, both workers: `bad_request`, `bad_payload`, `id_invalid`,
`delivery_in_past`, `weak_password`, `invalid_invite`, `invite_expired`,
`invite_exhausted`, `bad_envelope`, `telegram_code_invalid`, `unauthorized`,
`invalid_credentials`, `admin_unauthorized`, `account_disabled`, `csrf`,
`not_found`, `message_not_found`, `method_not_allowed`, `username_taken`,
`key_envelope_required`, `settings_conflict`, `not_editable`,
`telegram_not_linked`, `too_large`, `payload_too_large`, `too_many_attempts`,
`internal_error`, `storage_misconfigured`, `storage_unavailable`,
`storage_rejected`, `storage_busy`. `429` and `503` carry `Retry-After`.

## 6. curl walkthrough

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

# 6. A letter (the body is the message file, with real ciphertext)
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
  -H "X-Futurity-Meta: <base64url of the meta JSON>" \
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

Failures worth knowing, because they are the behaviour you will meet: signup
without a code is `invalid_invite`, a code used twice is `invite_exhausted`, a
wrong password is `invalid_credentials`, a missing token is `unauthorized`, one
account asking for another account's letter is `message_not_found`, a password
change without an envelope is `key_envelope_required`, and the ninth wrong login
in a row is `too_many_attempts`.

### The real transcript

Captured on 22 December 2026, before the product was renamed from FutureMe to
Futurity, so the hosts, ids and codes in it are the old ones; the code and the
behaviour are the same. The public half ran against the deployed worker
(`futureme.abdullah684u.workers.dev`); the letters half ran against a local copy
of the private worker whose `IDENTITY` binding reached that same deployment,
with the content repository on a throwaway branch so `main` stayed empty. Ids,
codes and ciphertext are from that run and are already spent.

<details>
<summary>The walkthrough, command by command</summary>

```
$ curl -s "$BASE/health"
HTTP 200
{
  "ok": true,
  "time": 1797951675535
}
$ curl -s "$PRIVATE_BASE/health"
HTTP 200
{
  "ok": true,
  "time": 1797951675509
}
$ curl -s -X POST "$BASE/admin/invites" -H "X-Admin-Token: $ADMIN_TOKEN" -H "content-type: application/json" -d '{"note":"first account"}'
HTTP 201
{
  "invites": [
    {
      "id": "inv_b3e4c37a618e",
      "code": "FM-4S1F-MEVS",
      "note": "first account",
      "expiresAt": 1800543675747
    }
  ]
}
$ curl -s -X POST "$BASE/auth/signup" -H "content-type: application/json" -d '{"username":"abdullahf1f5bb","password":"<a long password>","inviteCode":"FM-4S1F-MEVS","displayName":"Abdullah"}'
HTTP 201
{
  "user": {
    "id": "u_6b51ddc4ee2b22a9",
    "username": "abdullahf1f5bb",
    "displayName": "Abdullah",
    "createdAt": 1797951676128
  },
  "token": "fm_i46msJ8bM…",
  "keys": null,
  "session": {
    "createdAt": 1797951676327,
    "expiresAt": 1800543676327,
    "platform": "app"
  }
}
$ curl -s "$BASE/auth/me" -H "Authorization: Bearer fm_<token>"
HTTP 200
{
  "user": {
    "id": "u_6b51ddc4ee2b22a9",
    "username": "abdullahf1f5bb",
    "displayName": "Abdullah",
    "createdAt": 1797951676128
  },
  "keys": null,
  "session": {
    "createdAt": 1797951676327,
    "expiresAt": 1800543676327,
    "platform": "app"
  }
}
$ curl -s "$BASE/settings" -H "Authorization: Bearer fm_<token>"
HTTP 200
{
  "settings": {},
  "version": 0,
  "updatedAt": null
}
$ curl -s -X PUT "$BASE/settings" -H "Authorization: Bearer fm_<token>" -H "content-type: application/json" -d '{"settings":{"language":"ar","theme":"black_gold"},"ifVersion":0}'
HTTP 200
{
  "ok": true,
  "version": 1,
  "updatedAt": 1797951677065
}
$ curl -s -X PUT "$PRIVATE_BASE/messages/msg_58A8573KP6BK30ENWGY7CH4ZD4" -H "Authorization: Bearer fm_<token>" -H "content-type: application/json" -d @message.json
HTTP 201
{
  "id": "msg_58A8573KP6BK30ENWGY7CH4ZD4",
  "type": "text",
  "status": "upcoming",
  "deliveryAt": 1801407677114,
  "createdAt": 1797951677114,
  "updatedAt": 1797951677656,
  "rev": 1,
  "repoPath": "users/u_6b51ddc4ee2b22a9/messages/2026/12/msg_58A8573KP6BK30ENWGY7CH4ZD4.json"
}
$ curl -s "$PRIVATE_BASE/sync?since=0" -H "Authorization: Bearer fm_<token>"
HTTP 200
{
  "serverTime": 1797951680912,
  "messages": [
    {
      "id": "msg_58A8573KP6BK30ENWGY7CH4ZD4",
      "type": "text",
      "status": "upcoming",
      "deliveryAt": 1801407677114,
      "deliveredAt": null,
      "createdAt": 1797951677114,
      "updatedAt": 1797951677656,
      "rev": 1,
      "deleted": false,
      "voiceBytes": null,
      "durationMs": null
    }
  ],
  "nextSince": 1797951677656,
  "hasMore": false
}
$ curl -s "$PRIVATE_BASE/messages/msg_58A8573KP6BK30ENWGY7CH4ZD4" -H "Authorization: Bearer fm_<token>"
HTTP 200
{
  "id": "msg_58A8573KP6BK30ENWGY7CH4ZD4",
  "type": "text",
  "status": "upcoming",
  "deliveryAt": 1801407677114,
  "deliveredAt": null,
  "createdAt": 1797951677114,
  "updatedAt": 1797951677656,
  "rev": 1,
  "text": {
    "v": 1,
    "id": "msg_58A8573KP6BK30ENWGY7CH4ZD4",
    "userId": "u_6b51ddc4ee2b22a9",
    "type": "text",
    "createdAt": 1797951677114,
    "deliveryAt": 1801407677114,
    "enc": {
      "alg": "AES-256-GCM",
      "salt": "KGDZGD7Hgg+TswME2OmN/Q==",
      "iv": "S+IKzDsHgppKtmfe",
      "ciphertext": "5oB1AUw2uYjZc/h85ZQAtKj6…",
      "aad": "futureme-msg-v1|msg_58A8573KP6BK30ENWGY7CH4ZD4|u_6b51ddc4ee2b22a9"
    },
    "meta": {
      "clientVersion": "1.0.0",
      "sizeBytes": 108
    }
  },
  "voice": null
}
$ curl -s -X PUT "$PRIVATE_BASE/messages/msg_P5VYJKM4VD3FKJ8DZ6TMED29SF/voice" -H "Authorization: Bearer fm_<token>" -H "content-type: application/octet-stream" -H "X-FutureMe-Meta: <base64url>" --data-binary @voice.enc
{"id":"msg_P5VYJKM4VD3FKJ8DZ6TMED29SF","type":"voice","status":"upcoming","deliveryAt":1801407677114,"createdAt":1797951681354,"updatedAt":1797951681511,"rev":1,"repoPath":"users/u_6b51ddc4ee2b22a9/messages/2026/12/msg_P5VYJKM4VD3FKJ8DZ6TMED29SF.json","voicePath":"users/u_6b51ddc4ee2b22a9/voice/msg_P5VYJKM4VD3FKJ8DZ6TMED29SF.enc","voiceBytes":196,"durationMs":42000}
HTTP 201
$ curl -s -D - -o voice.enc "$PRIVATE_BASE/messages/msg_P5VYJKM4VD3FKJ8DZ6TMED29SF/voice" -H "Authorization: Bearer fm_<token>"
HTTP/1.1 200 OK
Content-Length: 196
Content-Type: application/octet-stream
Cache-Control: no-store
ETag: "1689b5e69f44bfba8fdda63dcd0341db5ebeffde"
bytes identical to the upload: True
$ curl -s -X DELETE "$PRIVATE_BASE/messages/msg_58A8573KP6BK30ENWGY7CH4ZD4" -H "Authorization: Bearer fm_<token>"
HTTP 200
{
  "ok": true,
  "id": "msg_58A8573KP6BK30ENWGY7CH4ZD4",
  "status": "deleted"
}
$ curl -s -X DELETE "$PRIVATE_BASE/messages/msg_P5VYJKM4VD3FKJ8DZ6TMED29SF" -H "Authorization: Bearer fm_<token>"
HTTP 200
{
  "ok": true,
  "id": "msg_P5VYJKM4VD3FKJ8DZ6TMED29SF",
  "status": "deleted"
}
$ curl -s -X POST "$PRIVATE_BASE/telegram/link" -H "Authorization: Bearer fm_<token>"
HTTP 201
{
  "code": "4WT71AQA",
  "deepLink": "https://t.me/futureme_bot?start=4WT71AQA",
  "expiresAt": 1797952290883
}
$ curl -s "$BASE/admin/users" -H "X-Admin-Token: $ADMIN_TOKEN"
HTTP 200
{
  "users": [
    {
      "id": "u_6b51ddc4…",
      "username": "abdullahf1f5bb",
      "displayName": "Abdullah",
      "createdAt": 1797951676128,
      "lastLoginAt": 1797951676128,
      "hasKeys": false,
      "sessions": 1
    },
    {
      "id": "u_aa896051…",
      "username": "abdullah6c8b96",
      "displayName": "Abdullah",
      "createdAt": 1797951644381,
      "lastLoginAt": 1797951644381,
      "hasKeys": false,
      "sessions": 1
    },
    {
      "id": "u_9b340afe…",
      "username": "pbytu7h3",
      "displayName": "pbytu7h3",
      "createdAt": 1797951406167,
      "lastLoginAt": 1797951406167,
      "hasKeys": false,
      "sessions": 1
    },
    {
      "id": "u_3b16c090…",
      "username": "paytu7h3",
      "displayName": "paytu7h3",
      "createdAt": 1797951396061,
      "lastLoginAt": 1797951396061,
      "hasKeys": false,
      "sessions": 1
    },
    {
      "id": "u_4a680c02…",
      "username": "payttzf4",
      "displayName": "payttzf4",
      "createdAt": 1797951385852,
      "lastLoginAt": 1797951385852,
      "hasKeys": false,
      "sessions": 1
    },
    {
      "id": "u_53b02956…",
      "username": "throttleytrdpk",
      "displayName": "throttleytrdpk",
      "createdAt": 1797951269200,
      "lastLoginAt": 1797951269200,
      "hasKeys": false,
      "sessions": 1
    },
    {
      "id": "u_69987ac8…",
      "username": "smokeytrdpk",
      "displayName": "Smoke Test",
      "createdAt": 1797951265462,
      "lastLoginAt": 1797951267378,
      "hasKeys": true,
      "sessions": 2
    }
  ],
  "count": 7
}
$ curl -s "$BASE/admin/invites" -H "X-Admin-Token: $ADMIN_TOKEN"
HTTP 200
{
  "invites": [
    {
      "id": "inv_b3e4c…",
      "hint": "FM-4S1F-****",
      "note": "first account",
      "maxUses": 1,
      "uses": 1,
      "usedBy": "u_6b51ddc4…",
      "usedAt": 1797951676128,
      "createdAt": 1797951675747,
      "expiresAt": 1800543675747,
      "revokedAt": null
    },
    {
      "id": "inv_ceced…",
      "hint": "FM-AH0W-****",
      "note": "first account",
      "maxUses": 1,
      "uses": 1,
      "usedBy": "u_aa896051…",
      "usedAt": 1797951644381,
      "createdAt": 1797951643875,
      "expiresAt": 1800543643875,
      "revokedAt": null
    },
    {
      "id": "inv_30fb4…",
      "hint": "FM-12A7-****",
      "note": "probe",
      "maxUses": 1,
      "uses": 0,
      "usedBy": "",
      "usedAt": null,
      "createdAt": 1797951625834,
      "expiresAt": 1800543625834,
      "revokedAt": null
    },
    {
      "id": "inv_0dcb3…",
      "hint": "FM-49S5-****",
      "note": "private smoke pb",
      "maxUses": 1,
      "uses": 1,
      "usedBy": "u_9b340afe…",
      "usedAt": 1797951406167,
      "createdAt": 1797951405789,
      "expiresAt": 1800543405789,
      "revokedAt": null
    },
    {
      "id": "inv_41eed…",
      "hint": "FM-GDTB-****",
      "note": "private smoke pa",
      "maxUses": 1,
      "uses": 1,
      "usedBy": "u_3b16c090…",
      "usedAt": 1797951396061,
      "createdAt": 1797951395649,
      "expiresAt": 1800543395649,
      "revokedAt": null
    },
    {
      "id": "inv_2fb6a…",
      "hint": "FM-CNNT-****",
      "note": "private smoke pa",
      "maxUses": 1,
      "uses": 1,
      "usedBy": "u_4a680c02…",
      "usedAt": 1797951385852,
      "createdAt": 1797951385320,
      "expiresAt": 1800543385320,
      "revokedAt": null
    },
    {
      "id": "inv_77fde…",
      "hint": "FM-7P9M-****",
      "note": "",
      "maxUses": 1,
      "uses": 1,
      "usedBy": "u_53b02956…",
      "usedAt": 1797951269200,
      "createdAt": 1797951264559,
      "expiresAt": null,
      "revokedAt": null
    },
    {
      "id": "inv_8ed82…",
      "hint": "FM-DD0E-****",
      "note": "",
      "maxUses": 1,
      "uses": 0,
      "usedBy": "",
      "usedAt": null,
      "createdAt": 1797951264559,
      "expiresAt": null,
      "revokedAt": null
    },
    {
      "id": "inv_2071c…",
      "hint": "FM-SH4V-****",
      "note": "smoke ytrdpk",
      "maxUses": 1,
      "uses": 1,
      "usedBy": "u_69987ac8…",
      "usedAt": 1797951265462,
      "createdAt": 1797951264187,
      "expiresAt": 1800543264187,
      "revokedAt": null
    }
  ],
  "count": 9
}
```

</details>

## 6b. The D1 schema, and what an operator does with it

Two databases, one per worker, never joined across the network.

**`futureme-db`** (public worker, `worker/migrations/0001_accounts.sql`)

| Table | What it holds | Why it exists |
|---|---|---|
| `users` | id, username as typed, `username_lower` (the UNIQUE lookup key), display name, password verifier (hash, salt, `pbkdf2:<iters>:<pepper>`), the invite spent, timestamps, `disabled` | The only identity record. `disabled` is a kill switch with no endpoint: set it by SQL |
| `invite_codes` | `code_hash`, `code_hint`, note, expiry, `max_uses`, `uses`, `used_by`, `revoked_at` | The only door in. The plaintext code is never stored |
| `sessions` | `id` = SHA-256 of the token, user, expiry (sliding), platform, `revoked_at` | One row per device or browser. A database leak yields no usable session |
| `user_keys` | the envelope JSON and `key_version` | The message key, wrapped with a key derived from the password. The server validates the shape and never opens it |
| `user_settings` | one opaque JSON object and a `version` | Preferences come back on a new phone. Nothing private belongs here |
| `auth_throttle` | per-key failure counts and `blocked_until` | Brute-force protection |
| `activity` | append-only events | What the owner may need to explain later. `detail` never holds a secret |

**`futureme-msg-db`** (private worker, `worker-private/migrations/0001_messages.sql`)

| Table | What it holds | Why it exists |
|---|---|---|
| `messages` | owner, type, status, `delivery_at`, `delivered_at`, `created_at`, `rev`, repo paths and blob shas, `delete_pending` | The index. It answers "what does this person have", "what is due now" and "what changed since" without touching GitHub |
| `telegram_links` | one chat per account, unique `chat_id` | Two accounts cannot claim the same chat |
| `telegram_link_codes` | SHA-256 of a short single-use code | Linking without storing the code |
| `notifications` | the outbox of content-free nudges, `sent_at`, `attempts`, `last_error` | A failed send is retried without ever re-delivering a letter |
| `write_quota` | writes per account per hour | 60 writes an hour per account, so a looping client cannot burn the GitHub quota |
| `storage_state` | one row, `github`: `blocked_until`, `last_error` | Every GitHub call checks it first, which is what stops a retry storm |

Things an operator actually does:

```bash
# look at a table
npx wrangler d1 execute futureme-db --remote --command "SELECT id, username, created_at FROM users"
npx wrangler d1 execute futureme-msg-db --remote --command "SELECT status, count(*) FROM messages GROUP BY status"

# disable an account (there is no endpoint for this on purpose)
npx wrangler d1 execute futureme-db --remote --command "UPDATE users SET disabled = 1 WHERE username_lower = 'someone'"

# is GitHub rate-limiting us, and until when?
npx wrangler d1 execute futureme-msg-db --remote --command "SELECT * FROM storage_state"

# a full backup, before anything risky
npx wrangler d1 export futureme-db --remote --output accounts-backup.sql
npx wrangler d1 export futureme-msg-db --remote --output messages-backup.sql

# what the workers are doing right now
npx wrangler tail futurity
npx wrangler tail futurity-private

# run the delivery tick on demand, locally
npx wrangler dev --test-scheduled
curl "http://localhost:8787/__scheduled?cron=*+*+*+*+*"
```

The cron runs every minute and does four things in order: deliver what is due
(a guarded update that rechecks `status = 'upcoming'` and `deleted_at IS NULL`,
then a `notifications` row only when that update changed a row), send the
unsent nudges, finish repository deletes left pending, then housekeeping
(expired link codes, notifications older than 30 days, quota rows older than two
hours). Running it twice in a minute delivers and announces nothing twice.

Rotating a secret is `wrangler secret put <NAME>` and a deploy; no code change.
`GITHUB_TOKEN` is scoped to the one repository, so rotating it costs nothing.

## 6c. What is verified, and what is not

Verified live, today: both workers deployed and answering, both databases
created and migrated, the 31-check public smoke run, the 37-check private suite
against real GitHub on a throwaway branch, and the walkthrough transcript above.

Not yet verified, because the two secrets are still missing: the production
`GITHUB_TOKEN` (so every message endpoint on the deployed private worker answers
`500 storage_misconfigured` for now) and `TELEGRAM_BOT_TOKEN` (so the webhook is
not registered and no nudge has ever been sent). Both are one `wrangler secret
put` each, and the smoke script covers them the moment they exist.

Two names deliberately did not change, so nobody is surprised by them later:

- The databases are still `futureme-db` and `futureme-msg-db`. They are internal
  names that no user ever sees, and renaming a D1 database means creating a new
  one and moving the data. The workers and the repositories are Futurity; the
  databases keep their original names.
- The encryption domain strings are still `futureme-key-v1`, `futureme-msg-v1`
  and `futureme-voice-v1`. They are wire constants that bind the envelope and
  every ciphertext to its account and message, and the plan's worked examples
  depend on them byte for byte. Changing them would make every existing
  ciphertext unopenable and break the app's implementation.

## 7. What the server can see, and what it cannot

On the device: the session token in `EncryptedSharedPreferences`, the message
key (MEK) in memory while unlocked and optionally wrapped by the Android
Keystore, ciphertext in Room, and the password never stored at all.

What the server can see about a letter: its owner, its type (text or voice),
when it was created, when it is due, when it was delivered, whether it was
deleted, its ciphertext size, and the voice duration. It cannot see a title, a
body, a recipient name, or a single byte of audio.

The server stores the envelope — the message key wrapped with a key derived from
the password — and can never open it. **A forgotten password means the letters
cannot be read by anyone.** There is no reset path and no recovery phrase, and
the app must not offer one.

## 8. Deleting a letter

Deleting cancels the delivery and hides the letter. The files are removed from
the repository in a commit, and Git keeps history: an earlier revision of the
file can remain in the repository's history, in clones and in backups. Nothing
here claims the content was erased, shredded or made unrecoverable.

The honest sentence, and the only one to use: **deleting a letter stops it from
ever being delivered and hides it from the app.** The bytes that remain in
history are ciphertext, and without the key they are unreadable.

A delete made offline promises nothing until it syncs: until `DELETE
/messages/{id}` reaches the server, the delivery can still happen.

## 9. The Telegram rule

The bot is a reminder channel and nothing else. It sends exactly one kind of
message, with no content:

> ⏳ وصل ميعاد رسالة من نفسك. افتح Futurity.
> A letter from your past self is due. Open Futurity.

The webhook handles `/start <code>` and nothing else. Any other update, of any
type, is answered with one fixed line ("this bot only sends reminders; write in
the app") and discarded: the handler does not read the text, does not download
the file, does not store it, does not log it and does not forward it. There is
no endpoint anywhere in this system that accepts letter content from Telegram,
and none may be added without a new decision by the owner. A bot that accepts
content is a bug, not a feature.

## 10. Two points left open, and the defaults this build took

1. **Password recovery.** Built as: no recovery at all. No reset endpoint, no
   recovery phrase, no `recovery` field in the envelope. The envelope is one
   JSON document, so adding a recovery wrapper later needs no migration.
2. **An admin page for invite codes.** Built as: a panel inside the app's
   Settings screen, owner only, no web page. The owner opens Settings, taps
   Invite Codes (the last row), and gets one button, the code it just made, and
   the list of codes with their status. It calls the same four endpoints the
   curl above uses, with the owner's session token instead of the header.

### 10.1 Who counts as the owner

One rule, `isOwnerUsername()` in `src/owner.js`: the lowercased username starts
with `abdullah`. The owner's own account is `abdullahf1f5bb`, so a list of exact
names would answer 401 to him and the panel would sit on screen doing nothing.
The app carries the same rule in `OwnerRule.kt` with the same constant and the
same case table in its tests, so the panel and this gate cannot drift apart.
Renaming the account to something that does not start with `abdullah` stops both
at once; the fix is the constant in each of those two files.

The throttle counts failed authorisations only, twenty an hour per address: a
successful owner call must not spend the budget, or a few refreshes would lock
the panel.

## 11. Deviations from the build spec, and why

- `GET /auth/keys` exists as well as `PUT /auth/keys`, because section 2.2 names
  `keys.js` as "GET/PUT keys". It returns the same object `/auth/me` does.
- The private worker reads JSON bodies up to 128 KB, not 16 KB, because a text
  message may carry up to 64 KB of ciphertext plus its envelope. The 64 KB
  ciphertext limit is enforced on the decoded bytes and answers
  `payload_too_large`.
- Invite normalization drops the `FM` prefix as well as spaces and hyphens, so
  the code as displayed (`FM-7K3Q-9WXD`) and the bare 8 characters both work.
  Without that, the displayed form normalizes to 10 characters and is refused.
- The stored message file is rebuilt from the validated fields rather than
  storing the client's JSON verbatim, so a file can never carry an extra field
  into the repository. What is stored is exactly the documented shape.

---

# المستقبل — الباك اند

اتنين Workers على Cloudflare فوق قاعدتي D1، وريبو GitHub خاص فيه الرسايل مشفرة.
مفيش أي حاجة هنا بتلمس تصميم التطبيق: ده اللي تحت الشاشات.

- `worker/` — الـWorker العام `futurity`: الحسابات، أكواد الدعوة، الجلسات،
  الإعدادات، وقفل المفتاح.
- `worker-private/` — الـWorker الخاص `futurity-private`: فهرس الرسايل، الكتابة في
  الريبو، ساعة التسليم، وتنبيهات تيليجرام. بيسأل الـWorker العام صاحب التوكن،
  وعمره ما يثق في `userId` جاي من الطلب.
- `abdullah4xx/futurity-private` — ريبو المحتوى: فولدر لكل حساب، وملف لكل رسالة،
  مشفر على الجهاز.

الاتنين شغالين على الخطة المجانية. مفيش أي خدمة مدفوعة.

## الإعداد مرة واحدة

1. ريبو خاص `abdullah4xx/futurity-private` فيه كوميت واحد على `main`.
2. توكن GitHub دقيق (fine-grained) على الريبو ده بس، صلاحية `Contents: Read and
   write` ومش أكتر. بيتحفظ كـ`GITHUB_TOKEN` في الـWorker الخاص.
3. بوت تيليجرام من `@BotFather`. التوكن في `TELEGRAM_BOT_TOKEN`، والاسم في
   `TELEGRAM_BOT_USERNAME` جوه `[vars]`.
4. سر للويب هوك: `openssl rand -hex 32` → `TELEGRAM_WEBHOOK_SECRET`.
5. سرين للـWorker العام: `PASS_PEPPER` و`ADMIN_TOKEN`، كل واحد من
   `openssl rand -hex 32`.

مفيش أي سر من دول بيتكتب في الريبو ولا في مستند ولا في لوج.

## الأوامر بالترتيب

نفس الأوامر اللي فوق بالحرف: `npm install`، `wrangler login` مرة واحدة،
`wrangler d1 create` ثم تحط الـid في `wrangler.toml`،
`wrangler d1 migrations apply --local` ثم `--remote`،
`wrangler secret put` لكل سر، وبعدين `wrangler deploy` من فولدر كل Worker.

### صفحة الخزنة بتتنزّل من `web-app-parity` مش من main

الواجهة اللي بيخدمها الـ worker العام، في `worker/web/`، بتتبني على البرانش
`web-app-parity`: الـ main زائد كوميت واحد. لو نزّلت `futurity` من main
مباشرة، الصفحة الحيّة ترجع للنسخة القديمة. عشان كده كل تنزيل للـ worker العام
بيمشي من أمر واحد:

```bash
worker/scripts/deploy-web.sh
```

بيجيب آخر main، ويعمل rebase للبرانش عليه، ويشغّل اختبارات `worker`، ويدفع
البرانش، وبعدين ينزّل منه. لو الـ rebase فيه تعارض بيقف قبل أي دفع أو تنزيل.
لازم `CLOUDFLARE_API_TOKEN` يكون في البيئة، زي أي `wrangler deploy`، والمجلد
لازم يكون معاه صلاحية دفع على origin، زي أي `git push`.

`worker-private` مش متأثر: نزّله من main عادي.
النشر يدوي كل مرة، وممنوع تربط النشر التلقائي من GitHub.

تيليجرام: بعد ما الـWorker الخاص يبقى شغال، تنادي `setWebhook` مرة واحدة بالتوكن
والسر، و`allowed_updates=["message"]`.

## الاختبارات

```bash
cd worker && npm test
cd ../worker-private && npm test
PUBLIC_BASE=... PRIVATE_BASE=... ADMIN_TOKEN=... node worker/test/smoke.mjs
```

`npm test` بيشغّل `node --test`، وفيه كمان اختبار بيعيد إنتاج أمثلة التشفير من
المستند بايت ببايت: المفتاح المشتق، الـenvelope المقفول، مفتاح الرسالة، والنص
المشفر. لو الأمثلة دي طلعت صح، التشفير في التطبيق هيطلع صح.

## اللي السيرفر بيشوفه واللي مش بيشوفه

السيرفر بيشوف: صاحب الرسالة، نوعها (نص أو صوت)، وقت إنشائها، ميعادها، وقت
تسليمها، هل اتحذفت، وحجم النص المشفر، ومدة الصوت. ومش بيشوف عنوان ولا نص ولا اسم
مستلم ولا أي بايت من الصوت.

السيرفر بيحفظ القفل (envelope) — مفتاح الرسايل مقفول بمفتاح مشتق من كلمة السر —
وعمره ما يقدر يفتحه. **لو كلمة السر اتنسيت، محدش يقدر يقرأ الرسايل.** مفيش
استرجاع ومفيش عبارة استعادة، والتطبيق ما يعرضش حاجة زي كده.

## معنى الحذف

الحذف بيلغي التسليم ويخفي الرسالة. الملفات بتتشال من الريبو في كوميت، وGit
بيحتفظ بالتاريخ: نسخة قديمة من الملف ممكن تفضل في تاريخ الريبو وفي النسخ
والنسخ الاحتياطية. مفيش حاجة هنا بتقول إن المحتوى اتمسح أو اتشرد.

الجملة الصحيحة الوحيدة: **حذف الرسالة بيمنع تسليمها خالص وبيخفيها من التطبيق.**
البايتات اللي فاضلة في التاريخ مشفرة، ومن غير المفتاح مش مقروءة.

والحذف اللي بيحصل والتطبيق أوفلاين ما بيوعدش بحاجة لحد ما يتزامن: لحد ما
`DELETE /messages/{id}` يوصل السيرفر، التسليم ممكن يحصل.

## قاعدة تيليجرام

البوت قناة تنبيه وبس. بيبعت رسالة واحدة مفيهاش أي محتوى، ومكتوبة فوق. الويب هوك
بيتعامل مع `/start <code>` وبس؛ أي تحديث تاني، أي نوع، بيترد عليه بسطر ثابت
وبيترمي: الكود ما بيقراش النص، ما بينزّلش الملف، ما بيخزنه، ما بيسجله، وما
بيبعتهوش لأي مكان. ومفيش أي endpoint في النظام بياخد محتوى من تيليجرام، وممنوع
يتضاف واحد من غير قرار جديد من صاحب المشروع.

## نقطتين مفتوحتين، والافتراض اللي اتبنى

1. **استرجاع كلمة السر:** اتبنى بدون استرجاع خالص. مفيش endpoint ولا عبارة
   استعادة. القفل مستند JSON واحد، فإضافة استعادة بعدين مش محتاجة migration.
2. **صفحة لإدارة أكواد الدعوة:** اتبنت بدون صفحة. الأربع endpoints موجودة
   وأوامر curl فوق كفاية.

## الجداول والنسخ الاحتياطي

- `futureme-db`: `users` و`invite_codes` و`sessions` و`user_keys` و`user_settings`
  و`auth_throttle` و`activity`.
- `futureme-msg-db`: `messages` و`telegram_links` و`telegram_link_codes`
  و`notifications` و`write_quota` و`storage_state`.
- كل جدول ووظيفته بالتفصيل في القسم الإنجليزي `6b` فوق، ومعاه أوامر
  `wrangler d1 execute` و`wrangler d1 export` و`wrangler tail`.
- قفل حساب: `UPDATE users SET disabled = 1` — مفيش endpoint للنقطة دي عن قصد.
- نسخة احتياطية قبل أي خطوة خطرة: `wrangler d1 export` للقاعدتين.
- اللي اتأكد منه واللي لسه: القسم `6c` فوق.
