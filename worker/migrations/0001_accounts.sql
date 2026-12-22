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
