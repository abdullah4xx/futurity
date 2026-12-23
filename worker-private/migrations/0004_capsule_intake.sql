-- A note sent to the bot is held just long enough to ask when it should open.
-- The row is deleted the moment the capsule is saved or cancelled, and by the
-- housekeeping tick after an hour at the latest. Nothing here outlives the
-- capsule it becomes.
CREATE TABLE IF NOT EXISTS telegram_drafts (
  chat_id            TEXT PRIMARY KEY,
  kind               TEXT NOT NULL,     -- text | voice
  user_id            TEXT,              -- the account the capsule will belong to
  body               TEXT,              -- the text, only until it is saved
  file_id            TEXT,              -- the voice note, fetched at save time
  source_message_id  INTEGER,           -- his message, removed after the save
  prompt_message_id  INTEGER,           -- the bot's "when?" question
  confirm_message_id INTEGER,           -- the bot's read-back
  open_at            INTEGER,
  state              TEXT NOT NULL,     -- when | confirm
  created_at         INTEGER NOT NULL
);
