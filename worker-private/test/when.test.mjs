// The date answers people actually type, against a fixed clock.
import test from "node:test";
import assert from "node:assert/strict";

import { parseWhen, normalizeArabic, wallToUtc } from "../src/when.js";

// Wednesday 23 December 2026, 16:00 in Cairo.
const NOW = Date.UTC(2026, 11, 23, 14, 0, 0);
const TZ = "Africa/Cairo";

const at = (y, m, d, h, min = 0) => wallToUtc(TZ, y, m, d, h, min);
const ok = (raw, y, m, d, h, min) => {
  const got = parseWhen(raw, NOW, TZ);
  assert.equal(got.ok, true, `${raw} should parse, got ${JSON.stringify(got)}`);
  assert.equal(got.at, at(y, m, d, h, min), `${raw} → ${new Date(got.at).toISOString()}`);
};

test("Arabic digits and letters are normalised", () => {
  assert.equal(normalizeArabic("بكرة الساعة ٥"), "بكره الساعه 5");
  assert.equal(normalizeArabic("الجمعة  الجاية"), "الجمعه الجايه");
});

test("the day words", () => {
  ok("بكرة", 2026, 12, 24, 9);
  ok("بكره", 2026, 12, 24, 9);
  ok("غدا", 2026, 12, 24, 9);
  ok("بعد بكرة", 2026, 12, 25, 9);
});

test("a time of day, with the afternoon as the default reading", () => {
  ok("بكرة الساعة 5", 2026, 12, 24, 17);
  ok("بكرة الساعة ٥", 2026, 12, 24, 17);
  ok("بكره الساعه 5 الصبح", 2026, 12, 24, 5);
  ok("النهاردة الساعة 8 بالليل", 2026, 12, 23, 20);
  ok("بكرة 5:30 العصر", 2026, 12, 24, 17, 30);
  ok("بكرة الساعة 17:00", 2026, 12, 24, 17);
  // A time alone: today if it is still ahead, otherwise tomorrow.
  ok("الساعة 6 العصر", 2026, 12, 23, 18);
  ok("الساعة 9 الصبح", 2026, 12, 24, 9);
});

test("weekdays mean the next one, never today", () => {
  ok("الجمعة الجاية", 2026, 12, 25, 9);
  ok("الجمعة", 2026, 12, 25, 9);
  ok("السبت", 2026, 12, 26, 9);
  ok("الاربع", 2026, 12, 30, 9, 0); // today is Wednesday, so next Wednesday
  ok("الاتنين الساعة 10 الصبح", 2026, 12, 28, 10);
});

test("relative answers", () => {
  ok("بعد أسبوع", 2026, 12, 30, 9);
  ok("بعد اسبوع", 2026, 12, 30, 9);
  ok("بعد 3 أيام", 2026, 12, 26, 9);
  ok("بعد ١٠ ايام", 2027, 1, 2, 9);
  ok("بعد شهر", 2027, 1, 22, 9);
});

test("explicit dates", () => {
  ok("5 يناير", 2027, 1, 5, 9);
  ok("5 يناير 2027", 2027, 1, 5, 9);
  ok("٥ يناير", 2027, 1, 5, 9);
  ok("5/1", 2027, 1, 5, 9);
  ok("2027-03-01", 2027, 3, 1, 9);
  ok("5 يناير الساعة 6 العصر", 2027, 1, 5, 18);
});

test("today with the default morning hour has already gone, and says so", () => {
  const got = parseWhen("النهاردة", NOW, TZ);
  assert.equal(got.ok, false);
  assert.equal(got.error, "past");
});

test("a date that has already gone is refused, not silently moved", () => {
  const got = parseWhen("5 يناير 2026", NOW, TZ);
  assert.equal(got.ok, false);
  assert.equal(got.error, "past");
  assert.equal(parseWhen("2020-01-01", NOW, TZ).error, "past");
});

test("something that is not a date says so", () => {
  for (const raw of ["", "   ", "مرحبا", "hello there", "؟؟؟"]) {
    assert.equal(parseWhen(raw, NOW, TZ).ok, false, JSON.stringify(raw));
    assert.equal(parseWhen(raw, NOW, TZ).error, "no_date");
  }
});
