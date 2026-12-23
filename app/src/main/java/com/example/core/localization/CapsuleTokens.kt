package com.example.core.localization

import com.example.core.util.DateUtils

/**
 * The two words a writer can drop into a capsule and have the app fill in the moment.
 *
 * He types «النهاردة في تاريخ» and the app writes the date right after the word:
 * «النهاردة في تاريخ 23 ديسمبر 2026». «وقت» does the same with the current time.
 * English gets the same pair, "date" and "time".
 *
 * The word itself is never replaced, only followed, and only when it stands alone:
 * «تاريخه» and «التاريخ» are ordinary words and are left exactly as typed.
 */
object CapsuleTokens {
    const val DATE_AR = "تاريخ"
    const val TIME_AR = "وقت"
    const val DATE_EN = "date"
    const val TIME_EN = "time"

    /**
     * @param includeTrailing whether a keyword that ends the text is filled too. While someone is
     *   still typing a word we must not touch it, so live typing passes false and only sealing
     *   passes true.
     */
    fun expand(
        text: String,
        nowMillis: Long,
        strings: AppStrings,
        language: AppLanguage,
        includeTrailing: Boolean
    ): String {
        if (text.isEmpty()) return text
        var dateValue: String? = null
        var timeValue: String? = null
        val out = StringBuilder(text.length + 32)
        var index = 0
        while (index < text.length) {
            val ch = text[index]
            if (!isWordChar(ch)) {
                out.append(ch)
                index++
                continue
            }
            val start = index
            while (index < text.length && isWordChar(text[index])) index++
            val word = text.substring(start, index)
            out.append(word)
            val endsText = index >= text.length
            if (endsText && !includeTrailing) continue
            val value = when {
                word.equals(DATE_AR, ignoreCase = true) || word.equals(DATE_EN, ignoreCase = true) -> {
                    dateValue ?: DateUtils.formatDateInSentence(nowMillis, strings, language)
                        .also { dateValue = it }
                }
                word.equals(TIME_AR, ignoreCase = true) || word.equals(TIME_EN, ignoreCase = true) -> {
                    timeValue ?: DateUtils.formatTime(nowMillis, language).also { timeValue = it }
                }
                else -> null
            } ?: continue
            // Already filled in on an earlier pass: leave the text untouched so nothing is written twice.
            if (text.substring(index).trimStart().startsWith(value)) continue
            out.append(' ').append(value)
        }
        return out.toString()
    }

    private fun isWordChar(ch: Char): Boolean = ch.isLetterOrDigit() || ch == '_'
}
