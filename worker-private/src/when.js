// When should a capsule open? The bot asks in Arabic, and people answer the way
// they talk: بكرة، الجمعة الجاية، 5 يناير، بعد أسبوع، بكرة الساعة 5 العصر.
//
// This module turns that into one instant, or says it did not understand. It is
// pure: no database, no network, and the clock and the timezone are arguments,
// so every case below is testable without waiting for a day to pass.

const AR_DIGITS = { "٠": "0", "١": "1", "٢": "2", "٣": "3", "٤": "4", "٥": "5", "٦": "6", "٧": "7", "٨": "8", "٩": "9" };

const MONTHS = [
  ["يناير", 1], ["فبراير", 2], ["مارس", 3], ["ابريل", 4], ["مايو", 5], ["يونيو", 6],
  ["يوليو", 7], ["اغسطس", 8], ["سبتمبر", 9], ["اكتوبر", 10], ["نوفمبر", 11], ["ديسمبر", 12],
];

// Sunday first, the way the week reads here.
const WEEKDAYS = [
  ["الاحد", 0], ["الحد", 0], ["احد", 0],
  ["الاتنين", 1], ["الاثنين", 1], ["اتنين", 1], ["الاثن", 1],
  ["الثلاثاء", 2], ["التلات", 2], ["الثلاث", 2],
  ["الاربعاء", 3], ["الاربع", 3], ["الاربعاء", 3],
  ["الخميس", 4],
  ["الجمعة", 5], ["الجمعه", 5],
  ["السبت", 6],
];

// "صباح" words mean AM; "عصر/ليل" words mean PM. A bare hour 1..11 is read as
// the afternoon, which is how the same person's task app already reads it.
const AM_WORDS = ["الصبح", "صباحا", "صباح", "الفجر", "فجرا"];
const PM_WORDS = ["العصر", "بعد الضهر", "الضهر", "الظهر", "المغرب", "بالليل", "الليل", "بالمسا", "مساء", "العشا", "مسا"];

export function normalizeArabic(raw) {
  let s = String(raw == null ? "" : raw).toLowerCase();
  s = s.replace(/[٠-٩]/g, (d) => AR_DIGITS[d]);
  s = s.replace(/[\u064B-\u0652\u0640]/g, ""); // diacritics and tatweel
  s = s.replace(/[أإآ]/g, "ا").replace(/ى/g, "ي").replace(/ة/g, "ه");
  s = s.replace(/[،,.!؟?]/g, " ").replace(/\s+/g, " ").trim();
  return s;
}

const has = (s, words) => words.some((w) => s.includes(w));

// ---- timezone arithmetic, without a library -----------------------------

function partsIn(tz, ms) {
  const dtf = new Intl.DateTimeFormat("en-US", {
    timeZone: tz, hour12: false,
    year: "numeric", month: "2-digit", day: "2-digit",
    hour: "2-digit", minute: "2-digit", second: "2-digit",
  });
  const p = {};
  for (const part of dtf.formatToParts(new Date(ms))) p[part.type] = part.value;
  return {
    y: Number(p.year), m: Number(p.month), d: Number(p.day),
    h: Number(p.hour) % 24, min: Number(p.minute), s: Number(p.second),
  };
}

function offsetMs(tz, ms) {
  const p = partsIn(tz, ms);
  const asUtc = Date.UTC(p.y, p.m - 1, p.d, p.h, p.min, p.s);
  return asUtc - ms;
}

// The instant at which the wall clock in `tz` reads y-m-d h:min.
export function wallToUtc(tz, y, m, d, h, min) {
  const guess = Date.UTC(y, m - 1, d, h, min);
  let ms = guess - offsetMs(tz, guess);
  ms = guess - offsetMs(tz, ms);
  return ms;
}

// Midnight-to-midnight day arithmetic on the wall calendar, so a capsule due
// "بكرة" opens tomorrow whatever the offset does in between.
function addDays(wall, days) {
  const t = Date.UTC(wall.y, wall.m - 1, wall.d) + days * 86400000;
  const d = new Date(t);
  return { y: d.getUTCFullYear(), m: d.getUTCMonth() + 1, d: d.getUTCDate() };
}

function weekdayOf(wall) {
  return new Date(Date.UTC(wall.y, wall.m - 1, wall.d)).getUTCDay();
}

// ---- the parse ----------------------------------------------------------

const NUM = "(\\d{1,4})";

// An hour is only read as an hour when the person said so: "5:30", "الساعة 5",
// or a number sitting next to a morning/evening word. A bare number in
// "بعد 3 أيام" or "5 يناير" is a day, not a time.
function parseHour(s) {
  let hour = null;
  let minute = 0;

  const clock = /(\d{1,2})\s*[:.]\s*(\d{2})/.exec(s);
  if (clock) {
    hour = Number(clock[1]);
    minute = Number(clock[2]);
  }

  if (hour === null) {
    const marker = /(?:الساعه|الساعة)\s*(\d{1,2})(?:\s*(?:و|:)\s*(\d{1,2}))?/.exec(s);
    if (marker) {
      hour = Number(marker[1]);
      if (marker[2]) minute = Number(marker[2]);
    }
  }

  if (hour === null) {
    const near = /(?:^|\s)(\d{1,2})\s*(?=الصبح|صباحا|صباح|العصر|الضهر|الظهر|المغرب|بالليل|الليل|بالمسا|مساء|العشا|الفجر|فجرا)/.exec(s);
    if (near) hour = Number(near[1]);
  }

  if (hour === null) return null;
  if (minute > 59 || hour > 23) return null;

  const am = has(s, AM_WORDS);
  const pm = has(s, PM_WORDS);
  if (hour > 12) return { hour, minute };
  if (hour === 12) {
    if (pm) return { hour: 12, minute };
    if (am) return { hour: 0, minute };
    return { hour: 12, minute };
  }
  if (pm) return { hour: hour + 12, minute };
  if (am) return { hour, minute };
  // A bare hour in the afternoon is the normal reading here.
  if (hour >= 1 && hour <= 11) return { hour: hour + 12, minute };
  return { hour, minute };
}

function parseDate(s, today) {
  // بعد بكرة
  if (/(^|\s)بعد بكره(\s|$)/.test(s) || /(^|\s)بعد بكرة(\s|$)/.test(s)) return { wall: addDays(today, 2), label: "dayAfterTomorrow" };
  if (/(^|\s)بكره(\s|$)/.test(s) || /(^|\s)غدا(\s|$)/.test(s) || /(^|\s)الغد(\s|$)/.test(s)) {
    return { wall: addDays(today, 1), label: "tomorrow" };
  }
  if (/(^|\s)النهارده(\s|$)/.test(s) || /(^|\s)اليوم(\s|$)/.test(s)) return { wall: { ...today }, label: "today" };

  // بعد أسبوع / بعد 3 أيام / بعد شهر / بعد ساعتين (the hour case is handled by
  // the caller as a same-day time, so it is not a date here).
  const rel = new RegExp(`بعد\\s*${NUM}?\\s*(يوم|ايام|اسبوع|اسابيع|شهر|شهور|سنه|سنين)`).exec(s);
  if (rel) {
    const n = rel[1] === undefined ? 1 : Number(rel[1]);
    const unit = rel[2];
    const days = unit.startsWith("يوم") || unit === "ايام" ? n
      : unit.startsWith("اسبوع") || unit === "اسابيع" ? n * 7
        : unit.startsWith("شهر") || unit === "شهور" ? n * 30
          : n * 365;
    return { wall: addDays(today, days), label: "relative" };
  }
  if (/بعد\s*اسبوعين/.test(s)) return { wall: addDays(today, 14), label: "relative" };

  // 5 يناير / 5 يناير 2027
  const withMonth = new RegExp(`${NUM}\\s*([\\u0600-\\u06FF]+)(?:\\s*${NUM})?`).exec(s);
  if (withMonth) {
    const month = MONTHS.find(([name]) => normalizeArabic(name) === withMonth[2]);
    if (month) {
      const day = Number(withMonth[1]);
      const year = withMonth[3] ? Number(withMonth[3]) : today.y;
      if (day >= 1 && day <= 31) {
        let wall = { y: year, m: month[1], d: day };
        if (!withMonth[3]) {
          const candidate = Date.UTC(wall.y, wall.m - 1, wall.d);
          if (candidate < Date.UTC(today.y, today.m - 1, today.d)) wall = { ...wall, y: wall.y + 1 };
        }
        return { wall, label: "explicit" };
      }
    }
  }

  // 5/1 or 5-1 or 2027-01-05
  const iso = /(\d{4})-(\d{1,2})-(\d{1,2})/.exec(s);
  if (iso) return { wall: { y: Number(iso[1]), m: Number(iso[2]), d: Number(iso[3]) }, label: "explicit" };
  const short = /(?:^|\s)(\d{1,2})\s*[/-]\s*(\d{1,2})(?:\s*[/-]\s*(\d{2,4}))?(?:\s|$)/.exec(s);
  if (short) {
    const day = Number(short[1]);
    const month = Number(short[2]);
    let year = short[3] ? Number(short[3]) : today.y;
    if (year < 100) year += 2000;
    if (day >= 1 && day <= 31 && month >= 1 && month <= 12) {
      let wall = { y: year, m: month, d: day };
      if (!short[3] && Date.UTC(wall.y, wall.m - 1, wall.d) < Date.UTC(today.y, today.m - 1, today.d)) {
        wall = { ...wall, y: wall.y + 1 };
      }
      return { wall, label: "explicit" };
    }
  }

  // A weekday: the next one strictly after today, so "الجمعة" on a Friday means
  // the Friday coming, not this morning.
  for (const [name, dow] of WEEKDAYS) {
    if (new RegExp(`(^|\\s)${name}(\\s|$)`).test(s)) {
      const todayDow = weekdayOf(today);
      let delta = (dow - todayDow + 7) % 7;
      if (delta === 0) delta = 7;
      return { wall: addDays(today, delta), label: "weekday" };
    }
  }

  return null;
}

// Returns { ok: true, at, hasTime } or { ok: false, error }.
//   error "no_date"  the answer had no date in it at all
//   error "past"     a date or time that has already gone
export function parseWhen(raw, now, tz) {
  const s = normalizeArabic(raw);
  if (!s) return { ok: false, error: "no_date" };

  const today = partsIn(tz, now);
  const date = parseDate(s, { y: today.y, m: today.m, d: today.d });
  const time = parseHour(s);

  if (!date && !time) return { ok: false, error: "no_date" };

  if (!date) {
    // A time alone: today if it is still ahead, otherwise tomorrow.
    const at = wallToUtc(tz, today.y, today.m, today.d, time.hour, time.minute);
    if (at > now) return { ok: true, at, hasTime: true };
    const tomorrow = addDays({ y: today.y, m: today.m, d: today.d }, 1);
    return { ok: true, at: wallToUtc(tz, tomorrow.y, tomorrow.m, tomorrow.d, time.hour, time.minute), hasTime: true };
  }

  const hour = time ? time.hour : 9;
  const minute = time ? time.minute : 0;
  const at = wallToUtc(tz, date.wall.y, date.wall.m, date.wall.d, hour, minute);
  if (at <= now) return { ok: false, error: "past", at };
  return { ok: true, at, hasTime: Boolean(time) };
}
