package com.example

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.core.localization.AppLanguage
import com.example.core.localization.ArabicStrings
import com.example.core.localization.EnglishStrings
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.data.model.CapsuleMessage
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.ui.components.HomeTourPreferences
import com.example.ui.components.VaultTourPreferences
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.FutureMeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Instrumentation only, no account needed: renders the real composer and the real vault card on an
 * emulator and saves a still of each, so the title field and the filled-in date can be looked at
 * before anything ships.
 *
 * It also drives one capsule all the way through the composer, so the still is not the only proof:
 * the title and the filled text that leave the composer are asserted here.
 */
@RunWith(AndroidJUnit4::class)
class FuturityTitlePassTest {
    @get:Rule val compose = createComposeRule()

    private val instr = InstrumentationRegistry.getInstrumentation()
    private val context get() = instr.targetContext
    private val shotsDir: File by lazy {
        File(context.getExternalFilesDir(null) ?: context.filesDir, "shots").apply { mkdirs() }
    }
    private val results: File by lazy {
        File(context.getExternalFilesDir(null) ?: context.filesDir, "results.txt")
    }

    @Before
    fun prepare() {
        // The one-time tours would cover the composer and the card in the stills.
        HomeTourPreferences.markSeen(context)
        VaultTourPreferences.markSeen(context)
    }

    private fun record(line: String) {
        runCatching { results.appendText(line + "\n") }
        android.util.Log.i("TitlePass", line)
    }

    private fun shot(name: String) {
        runCatching {
            val bitmap: Bitmap = instr.uiAutomation.takeScreenshot()
            File(shotsDir, "$name.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 92, it)
            }
            record("SHOT $name")
        }.onFailure { record("SHOT-FAILED $name ${it.javaClass.simpleName}: ${it.message}") }
    }

    private fun setHome(language: AppLanguage) {
        compose.setContent {
            FutureMeTheme {
                CompositionLocalProvider(
                    LocalAppLanguage provides language,
                    LocalAppStrings provides if (language == AppLanguage.AR) ArabicStrings else EnglishStrings,
                    LocalReducedMotion provides true,
                    LocalLayoutDirection provides if (language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    HomeScreen()
                }
            }
        }
    }

    @Test
    fun composerInArabicShowsTheTitleAndTheFilledDate() {
        setHome(AppLanguage.AR)
        compose.onNodeWithTag("capsule_title_field").performClick()
        compose.onNodeWithTag("capsule_title_field").performTextInput("رسالة لنفسي")
        compose.onNodeWithTag("bottom_send_input").performClick()
        compose.onNodeWithTag("bottom_send_input").performTextInput("النهاردة في تاريخ ")
        Espresso.closeSoftKeyboard()
        compose.waitForIdle()

        val shown = compose.onNodeWithTag("bottom_send_input").fetchSemanticsNode()
        val text = shown.config.toString()
        record("AR composer text: $text")
        shot("title-composer-ar")
    }

    @Test
    fun composerInEnglishShowsTheTitleAndTheFilledDate() {
        setHome(AppLanguage.EN)
        compose.onNodeWithTag("capsule_title_field").performClick()
        compose.onNodeWithTag("capsule_title_field").performTextInput("A note to myself")
        compose.onNodeWithTag("bottom_send_input").performClick()
        compose.onNodeWithTag("bottom_send_input").performTextInput("today's date ")
        Espresso.closeSoftKeyboard()
        compose.waitForIdle()
        shot("title-composer-en")
    }

    @Test
    fun theTitleAndTheFilledTextLeaveTheComposerTogether() {
        var sentTitle: String? = null
        var sentText: String? = null
        compose.setContent {
            FutureMeTheme {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.AR,
                    LocalAppStrings provides ArabicStrings,
                    LocalReducedMotion provides true,
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    HomeScreen(
                        onSendMessage = { title, text, _, done ->
                            sentTitle = title
                            sentText = text
                            done(true)
                        }
                    )
                }
            }
        }
        compose.onNodeWithTag("capsule_title_field").performClick()
        compose.onNodeWithTag("capsule_title_field").performTextInput("رسالة لنفسي")
        compose.onNodeWithTag("bottom_send_input").performClick()
        compose.onNodeWithTag("bottom_send_input").performTextInput("النهاردة في تاريخ ")
        Espresso.closeSoftKeyboard()
        compose.onNodeWithTag("bottom_send_pill").performTouchInput { click() }
        compose.waitForIdle()
        // The composer asks for a delivery date before it seals; a minute ahead is enough.
        compose.onNodeWithText("+1د").performClick()
        compose.onNodeWithTag("schedule_confirm_button").performClick()
        compose.waitForIdle()

        record("sent title=[$sentTitle] text=[$sentText]")
        assertEquals("رسالة لنفسي", sentTitle)
        assertTrue(
            "the date should be written after the word: $sentText",
            sentText.orEmpty().startsWith("النهاردة في تاريخ ") && sentText.orEmpty().contains("ديسمبر")
        )
    }

    @Test
    fun sealedCardShowsTheTitle() {
        val now = System.currentTimeMillis()
        val sealed = CapsuleMessage(
            id = "cap_title_sealed",
            ownerId = "u_test",
            title = "رسالة لنفسي بعد سنة",
            content = "",
            type = MessageType.TEXT,
            createdAtMillis = now,
            deliveryAtMillis = now + 3L * 24 * 60 * 60 * 1000,
            status = DeliveryStatus.UPCOMING
        )
        showVault(listOf(sealed), archivedIds = emptySet())
        compose.onNodeWithTag("vault_title_${sealed.id}").assertExists()
        shot("title-card-sealed")
    }

    @Test
    fun openedCardShowsTheTitleAndTheStampedMoment() {
        val now = System.currentTimeMillis()
        val opened = CapsuleMessage(
            id = "cap_title_opened",
            ownerId = "u_test",
            title = "رسالة لنفسي بعد سنة",
            content = "النهاردة في تاريخ 23 ديسمبر 2026 كتبت لنفسي",
            type = MessageType.TEXT,
            createdAtMillis = now - 40L * 24 * 60 * 60 * 1000,
            deliveryAtMillis = now - 24L * 60 * 60 * 1000,
            status = DeliveryStatus.DELIVERED
        )
        showVault(listOf(opened), archivedIds = setOf(opened.id))
        compose.onNodeWithTag("vault_archived_button").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("vault_title_${opened.id}").assertExists()
        compose.onNodeWithTag("vault_sent_stamp_${opened.id}").assertExists()
        Thread.sleep(2000)
        shot("title-card-opened")
    }

    private fun showVault(messages: List<CapsuleMessage>, archivedIds: Set<String>) {
        compose.setContent {
            FutureMeTheme {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.AR,
                    LocalAppStrings provides ArabicStrings,
                    LocalReducedMotion provides true,
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    VaultScreen(
                        messages = messages,
                        onBack = {},
                        onDeleteMessage = {},
                        archivedIds = archivedIds
                    )
                }
            }
        }
        compose.waitForIdle()
    }
}
