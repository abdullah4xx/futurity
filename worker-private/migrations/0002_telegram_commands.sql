-- The bot answers commands now, and a chat can turn its reminders off without
-- unlinking. paused_at is NULL while reminders are on; delivery skips a paused
-- chat and leaves its notifications pending, so /resume loses nothing.
ALTER TABLE telegram_links ADD COLUMN paused_at INTEGER;
