-- البصمة (WebAuthn). كلمة السر زي ما هي: هي اللي بتلف مفتاح الخزنة في المتصفح،
-- والبصمة بتستبدل خطوة الدخول بس. المتخزن هنا مفاتيح عامة، مش أسرار.
CREATE TABLE IF NOT EXISTS passkeys (
  id           TEXT PRIMARY KEY,
  user_id      TEXT NOT NULL,
  public_key   TEXT NOT NULL,
  alg          INTEGER NOT NULL DEFAULT -7,
  label        TEXT NOT NULL DEFAULT '',
  created_at   INTEGER NOT NULL DEFAULT 0,
  last_used_at INTEGER
);
CREATE INDEX IF NOT EXISTS idx_passkeys_user ON passkeys (user_id);

CREATE TABLE IF NOT EXISTS webauthn_challenges (
  id         TEXT PRIMARY KEY,
  user_id    TEXT NOT NULL DEFAULT '',
  kind       TEXT NOT NULL,
  challenge  TEXT NOT NULL,
  created_at INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_webauthn_challenges_created ON webauthn_challenges (created_at);
