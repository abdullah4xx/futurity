-- The first-run flow: language, then the app username, then the code from the
-- app. The chat keeps its own row so a half-finished onboarding survives, and
-- every later message can be answered in the language that was chosen.
CREATE TABLE IF NOT EXISTS telegram_chats (
  chat_id           TEXT PRIMARY KEY,
  lang              TEXT,               -- 'ar' | 'en', NULL until chosen
  app_username      TEXT,               -- the Futurity username, lowercased, checked to exist
  pending_code_hash TEXT,               -- a code from a t.me deep link, kept for the end of onboarding
  created_at        INTEGER NOT NULL,
  updated_at        INTEGER NOT NULL
);

-- The code row carries the username of the account that asked for it, so the
-- chat's typed username can be checked against the account the code belongs to.
ALTER TABLE telegram_link_codes ADD COLUMN username TEXT;

-- And the link remembers which account name the chat is bound to.
ALTER TABLE telegram_links ADD COLUMN app_username TEXT;
