// A note sent to the bot becomes a capsule.
//
// He sends a text or a voice note, the bot asks when it should open, reads the
// answer back, saves, then removes his message and its own working messages so
// the chat stays clean.
//
// Two rules hold here. The body is never stored beyond the draft below, which
// lives only until the capsule is saved or fifteen minutes pass; and when the
// save cannot happen, nothing is deleted and nothing pretends it worked.
//
// The save itself is one function, sealAndSaveCapsule, because the capsule has
// to be sealed with something the worker cannot read. That decision is open, so
// the function below refuses for now and the flow around it is finished.

import { parseWhen } from "./when.js";
import { say, api, formatWhen } from "./telegram.js";

const DRAFT_TTL = 15 * 60 * 1000;

export const intakeOn = (env) => env.BOT_CAPSULE_INTAKE === "on";

// ---- the one seam ------------------------------------------------------

// capsule: { userId, kind: "text"|"voice", text, fileId, openAt, chatId }
// Returns { ok: true } once the capsule exists in the account, or
// { ok: false, error }. Nothing else in this file knows how it is sealed.
export async function sealAndSaveCapsule(env, capsule) {
  void env; void capsule;
  return { ok: false, error: "sealing_not_configured" };
}

// ---- the draft ---------------------------------------------------------

// One shape in, one shape out: the row is snake_case, the flow speaks camelCase,
// and mixing them silently dropped his message id at the confirmation step.
function toDraft(row) {
  if (!row) return null;
  return {
    kind: row.kind,
    userId: row.user_id,
    body: row.body,
    fileId: row.file_id,
    source: row.source_message_id,
    prompt: row.prompt_message_id,
    confirm: row.confirm_message_id,
    openAt: row.open_at,
    state: row.state,
    createdAt: row.created_at,
  };
}

async function readDraft(env, chatId) {
  const row = await env.DB.prepare("SELECT * FROM telegram_drafts WHERE chat_id = ?").bind(String(chatId)).first();
  const draft = toDraft(row);
  if (!draft) return null;
  if (Date.now() - draft.createdAt > DRAFT_TTL) {
    await dropDraft(env, chatId);
    return null;
  }
  return draft;
}

async function saveDraft(env, chatId, d) {
  await env.DB.prepare(
    `INSERT INTO telegram_drafts (chat_id, kind, user_id, body, file_id, source_message_id, prompt_message_id,
                                  confirm_message_id, open_at, state, created_at)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
     ON CONFLICT(chat_id) DO UPDATE SET kind = excluded.kind, user_id = excluded.user_id,
       body = excluded.body, file_id = excluded.file_id, source_message_id = excluded.source_message_id,
       prompt_message_id = excluded.prompt_message_id, confirm_message_id = excluded.confirm_message_id,
       open_at = excluded.open_at, state = excluded.state, created_at = excluded.created_at`
  ).bind(
    String(chatId), d.kind, d.userId || null, d.body || null, d.fileId || null,
    d.source || null, d.prompt || null, d.confirm || null,
    d.openAt || null, d.state, d.createdAt || Date.now(),
  ).run();
}

export async function dropDraft(env, chatId) {
  await env.DB.prepare("DELETE FROM telegram_drafts WHERE chat_id = ?").bind(String(chatId)).run();
}

// ---- telegram helpers --------------------------------------------------

async function sendTracked(env, chatId, text, markup) {
  const payload = { chat_id: chatId, text, disable_web_page_preview: true };
  if (markup) payload.reply_markup = markup;
  const res = await api(env, "sendMessage", payload);
  return res.ok && res.result ? res.result.message_id : null;
}

// A delete that reports what Telegram said, so "it cannot be removed" is a
// sentence and not a silent lie.
async function remove(env, chatId, messageId) {
  if (!messageId) return { ok: true };
  const res = await api(env, "deleteMessage", { chat_id: chatId, message_id: messageId });
  return res.ok ? { ok: true } : { ok: false, detail: res.detail || "" };
}

const CONFIRM_KEYBOARD = {
  inline_keyboard: [[
    { text: "تمام", callback_data: "cap:yes" },
    { text: "إلغاء", callback_data: "cap:no" },
  ]],
};

// ---- the flow ----------------------------------------------------------

// A note arrived. Hold it, ask when it should open.
export async function handleNote(env, chatId, message, lang, userId) {
  const kind = message.voice ? "voice" : "text";
  const draft = {
    kind,
    userId,
    body: kind === "text" ? message.text : null,
    fileId: kind === "voice" ? (message.voice && message.voice.file_id) : null,
    source: message.message_id,
    state: "when",
    createdAt: Date.now(),
  };
  await saveDraft(env, chatId, draft);
  const prompt = await sendTracked(env, chatId, say("intakeAskWhen", lang, { kind: say(kind === "voice" ? "kindVoice" : "kindText", lang) }));
  await saveDraft(env, chatId, { ...draft, prompt });
}

// The answer to "when". Parse, read it back, wait for the yes.
export async function handleWhenAnswer(env, chatId, text, lang, tz, draft) {
  const parsed = parseWhen(text, Date.now(), tz);
  if (!parsed.ok) {
    await sendTracked(env, chatId, say(parsed.error === "past" ? "intakePast" : "intakeNoDate", lang));
    return;
  }
  const w = formatWhen(parsed.at, Date.now(), tz);
  const confirm = await sendTracked(
    env, chatId,
    say("intakeConfirm", lang, {
      kind: say(draft.kind === "voice" ? "kindVoice" : "kindText", lang),
      when: lang === "ar" ? w.atAr : w.atEn,
    }),
    CONFIRM_KEYBOARD,
  );
  await saveDraft(env, chatId, { ...draft, openAt: parsed.at, state: "confirm", confirm });
}

// The yes. Save, then clean the chat up.
export async function handleConfirm(env, chatId, yes, lang, saver = sealAndSaveCapsule) {
  const draft = await readDraft(env, chatId);
  if (!draft || draft.state !== "confirm") {
    await sendTracked(env, chatId, say("intakeNothing", lang));
    return;
  }

  if (!yes) {
    await dropDraft(env, chatId);
    await remove(env, chatId, draft.prompt);
    await remove(env, chatId, draft.confirm);
    await sendTracked(env, chatId, say("intakeCancelled", lang));
    return;
  }

  const saved = await saver(env, {
    userId: draft.userId,
    kind: draft.kind,
    text: draft.body,
    fileId: draft.fileId,
    openAt: draft.openAt,
    chatId,
  });

  if (!saved.ok) {
    // Nothing was written, so nothing is deleted: his note stays where it is.
    await dropDraft(env, chatId);
    await sendTracked(env, chatId, say("intakeCannotSave", lang));
    return;
  }

  await dropDraft(env, chatId);
  const original = await remove(env, chatId, draft.source);
  await remove(env, chatId, draft.prompt);
  await remove(env, chatId, draft.confirm);
  const w = formatWhen(draft.openAt, Date.now(), env.DISPLAY_TZ || "Africa/Cairo");
  await sendTracked(env, chatId, say(original.ok ? "intakeSaved" : "intakeSavedKeptMessage", lang, {
    when: lang === "ar" ? w.atAr : w.atEn,
  }));
}

export async function draftFor(env, chatId) {
  return readDraft(env, chatId);
}
