package com.example.core.util

import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** API 24-safe date/time formatting helpers tailored for EN and AR display. */
object DateUtils {
    private const val MIN_MS = 60L * 1000L
    private const val HOUR_MS = 60L * MIN_MS
    private const val DAY_MS = 24L * HOUR_MS

    fun formatDate(millis: Long, strings: AppStrings): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val month = strings.months[cal.get(Calendar.MONTH).coerceIn(0, 11)]
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val year = cal.get(Calendar.YEAR)
        return "$month $day, $year"
    }

    fun formatShortDate(millis: Long, strings: AppStrings): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val month = strings.months[cal.get(Calendar.MONTH).coerceIn(0, 11)].take(3)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val year = cal.get(Calendar.YEAR)
        return "$month $day, $year"
    }

    fun formatTime(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return "%d:%02d %s".format(hour12, minute, amPm)
    }

    /**
     * The same 12-hour clock, written the way the reader's language writes it:
     * "4:45 PM" in English, "4:45 م" in Arabic.
     */
    fun formatTime(millis: Long, language: AppLanguage): String {
        val plain = formatTime(millis)
        if (language != AppLanguage.AR) return plain
        return plain.replace("AM", "ص").replace("PM", "م")
    }

    /**
     * The date as a person writes it in a sentence: "23 ديسمبر 2026" in Arabic,
     * "December 23, 2026" in English.
     */
    fun formatDateInSentence(millis: Long, strings: AppStrings, language: AppLanguage): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val month = strings.months[cal.get(Calendar.MONTH).coerceIn(0, 11)]
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val year = cal.get(Calendar.YEAR)
        return if (language == AppLanguage.AR) "$day $month $year" else "$month $day, $year"
    }

    fun formatDuration(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return "%02d:%02d".format(mins, secs)
    }

    fun daysUntil(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): Long {
        val diff = targetMillis - nowMillis
        if (diff <= 0L) return 0L
        return TimeUnit.MILLISECONDS.toDays(diff) + if (diff % DAY_MS > 0L) 1L else 0L
    }

    /**
     * Compact human-friendly time span matching the picker presets
     * (e.g. "45min", "5h", "1d", "2d", "3d", "7d", "1m", "1m 5d", "3m", "1y", "1y 2m").
     */
    fun formatCompactSpan(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val rawDiff = targetMillis - nowMillis
        if (rawDiff <= 0L) return "0min"
        // Account for zeroed seconds/millis in combineDateAndTime so presets like 1d/7d/1y read cleanly.
        val diff = rawDiff + 59_000L

        if (diff < HOUR_MS) {
            val mins = (diff / MIN_MS).coerceAtLeast(1L)
            return "${mins}min"
        }
        if (diff < DAY_MS) {
            val hours = diff / HOUR_MS
            val remMins = (diff % HOUR_MS) / MIN_MS
            return if (remMins >= 10L) "${hours}h ${remMins}min" else "${hours}h"
        }

        val adjustedTarget = nowMillis + diff
        val cursor = Calendar.getInstance().apply { timeInMillis = nowMillis }
        var years = 0
        while (true) {
            val next = (cursor.clone() as Calendar).apply { add(Calendar.YEAR, 1) }
            if (next.timeInMillis <= adjustedTarget) {
                cursor.timeInMillis = next.timeInMillis
                years++
            } else {
                break
            }
        }
        var months = 0
        while (true) {
            val next = (cursor.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
            if (next.timeInMillis <= adjustedTarget) {
                cursor.timeInMillis = next.timeInMillis
                months++
            } else {
                break
            }
        }
        val days = TimeUnit.MILLISECONDS.toDays((adjustedTarget - cursor.timeInMillis).coerceAtLeast(0L))

        return when {
            years > 0 && months > 0 -> "${years}y ${months}m"
            years > 0 && days > 0 -> "${years}y ${days}d"
            years > 0 -> "${years}y"
            months > 0 && days > 0 -> "${months}m ${days}d"
            months > 0 -> "${months}m"
            else -> "${days.coerceAtLeast(1L)}d"
        }
    }

    fun addDays(days: Int, baseMillis: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = baseMillis
            add(Calendar.DAY_OF_YEAR, days)
        }.timeInMillis
    }

    fun startOfDay(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun isSameDay(a: Long, b: Long): Boolean {
        val ca = Calendar.getInstance().apply { timeInMillis = a }
        val cb = Calendar.getInstance().apply { timeInMillis = b }
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
            ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
    }

    fun greetingForHour(hourOfDay: Int, strings: AppStrings): String = when (hourOfDay) {
        in 5..11 -> strings.greetingMorning
        in 12..17 -> strings.greetingAfternoon
        else -> strings.greetingEvening
    }

    fun combineDateAndTime(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
