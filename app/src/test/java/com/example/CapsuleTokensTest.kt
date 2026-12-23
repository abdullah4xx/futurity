package com.example

import com.example.core.localization.ArabicStrings
import com.example.core.localization.CapsuleTokens
import com.example.core.localization.EnglishStrings
import com.example.core.localization.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * The writer types the word and the app writes the moment after it. These tests pin the three
 * things that could go wrong: the word being replaced instead of followed, a word that merely
 * contains the keyword being touched, and the value being written twice.
 */
class CapsuleTokensTest {

    private val moment: Long = Calendar.getInstance().apply {
        set(Calendar.YEAR, 2026)
        set(Calendar.MONTH, Calendar.DECEMBER)
        set(Calendar.DAY_OF_MONTH, 23)
        set(Calendar.HOUR_OF_DAY, 16)
        set(Calendar.MINUTE, 45)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun expand(text: String, language: AppLanguage, includeTrailing: Boolean = true): String =
        CapsuleTokens.expand(
            text = text,
            nowMillis = moment,
            strings = if (language == AppLanguage.AR) ArabicStrings else EnglishStrings,
            language = language,
            includeTrailing = includeTrailing
        )

    @Test
    fun `arabic date word keeps the word and writes the date after it`() {
        val result = expand("النهاردة في تاريخ", AppLanguage.AR)
        assertEquals("النهاردة في تاريخ 23 ديسمبر 2026", result)
    }

    @Test
    fun `arabic time word writes the current time after it`() {
        val result = expand("اكتبها وقت", AppLanguage.AR)
        assertEquals("اكتبها وقت 4:45 م", result)
    }

    @Test
    fun `the word in the middle of a sentence is filled without touching the rest`() {
        val result = expand("النهاردة في تاريخ وانا مبسوط", AppLanguage.AR)
        assertEquals("النهاردة في تاريخ 23 ديسمبر 2026 وانا مبسوط", result)
    }

    @Test
    fun `a word that only contains the keyword is left alone`() {
        assertEquals("تاريخه قديم", expand("تاريخه قديم", AppLanguage.AR))
        assertEquals("التاريخ مهم", expand("التاريخ مهم", AppLanguage.AR))
        assertEquals("مواقيت الصلاة", expand("مواقيت الصلاة", AppLanguage.AR))
    }

    @Test
    fun `while a word is still being typed it is not filled`() {
        // Live typing passes includeTrailing = false: the word may still grow into another word.
        assertEquals("النهاردة في تاريخ", expand("النهاردة في تاريخ", AppLanguage.AR, includeTrailing = false))
        // The character that finishes the word fills it in.
        assertEquals(
            "النهاردة في تاريخ 23 ديسمبر 2026 ",
            expand("النهاردة في تاريخ ", AppLanguage.AR, includeTrailing = false)
        )
    }

    @Test
    fun `english reads the same way`() {
        assertEquals("Today's date December 23, 2026", expand("Today's date", AppLanguage.EN))
        assertEquals("at time 4:45 PM", expand("at time", AppLanguage.EN))
    }

    @Test
    fun `filling twice does not write the value twice`() {
        val once = expand("النهاردة في تاريخ", AppLanguage.AR)
        val twice = expand(once, AppLanguage.AR)
        assertEquals(once, twice)
        assertTrue(twice.count { it == '2' } >= 2)
        assertEquals(1, Regex("ديسمبر").findAll(twice).count())
    }

    @Test
    fun `plain text is returned exactly as written`() {
        val plain = "اشتريت جبنة وحلاوة من السوبر ماركت"
        assertEquals(plain, expand(plain, AppLanguage.AR))
    }
}
