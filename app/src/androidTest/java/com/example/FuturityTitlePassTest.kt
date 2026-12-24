package com.example

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.core.localization.AppLanguage
import com.example.core.localization.ArabicStrings
import com.example.core.localization.CapsuleTokens
import com.example.core.localization.EnglishStrings
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.core.util.DateUtils
import com.example.data.model.CapsuleMessage
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.ui.components.HomeTourPreferences
import com.example.ui.components.VaultTourPreferences
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.FutureMeTheme
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Instrumentation only, no account needed: renders the real composer and the real vault cards on an
 * emulator and saves a still of each, so the filled-in date can be looked at before it ships.
 *
 * The composer stills are backed by an assertion: the text that leaves the composer is read back
 * from the field and checked against the date the app writes for today.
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
        // The one-time tours would cover the composer and the cards in the stills.
        HomeTourPreferences.markSeen(context)
        VaultTourPreferences.markSeen(context)
    }

    private fun record(line: String) {
        runCatching { results.appendText(line + "\n") }
        android.util.Log.i("CapsuleDate", line)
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

    /** The backdrop and the card foil draw over a few hundred milliseconds; let them land first. */
    private fun settle(millis: Long = 2500) {
        compose.waitForIdle()
        Thread.sleep(millis)
        compose.waitForIdle()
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

    private fun composerText(): String {
        val node = compose.onNodeWithTag("bottom_send_input").fetchSemanticsNode()
        return node.config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()
    }

    @Test
    fun composerInArabicFillsTheDate() {
        setHome(AppLanguage.AR)
        compose.onNodeWithTag("bottom_send_input").performClick()
        compose.onNodeWithTag("bottom_send_input").performTextInput("النهاردة في تاريخ ")
        Espresso.closeSoftKeyboard()
        settle(1200)

        val expected = DateUtils.formatDateInSentence(System.currentTimeMillis(), ArabicStrings, AppLanguage.AR)
        val shown = composerText()
        record("AR composer text: [$shown] expected date: [$expected]")
        assertTrue("the word should stay and the date follow it: $shown", shown.startsWith("النهاردة في تاريخ "))
        assertTrue("the date should be filled in: $shown", shown.contains(expected))
        shot("date-composer-ar")
    }

    @Test
    fun composerInEnglishFillsTheDate() {
        setHome(AppLanguage.EN)
        compose.onNodeWithTag("bottom_send_input").performClick()
        compose.onNodeWithTag("bottom_send_input").performTextInput("today's date ")
        Espresso.closeSoftKeyboard()
        settle(1200)

        val expected = DateUtils.formatDateInSentence(System.currentTimeMillis(), EnglishStrings, AppLanguage.EN)
        val shown = composerText()
        record("EN composer text: [$shown] expected date: [$expected]")
        assertTrue("the word should stay and the date follow it: $shown", shown.startsWith("today's date "))
        assertTrue("the date should be filled in: $shown", shown.contains(expected))
        shot("date-composer-en")
    }

    @Test
    fun theFilledTextLeavesTheComposerWhenTheCapsuleIsSealed() {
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
                        onSendMessage = { text, _, done ->
                            sentText = text
                            done(true)
                        }
                    )
                }
            }
        }
        compose.onNodeWithTag("bottom_send_input").performClick()
        compose.onNodeWithTag("bottom_send_input").performTextInput("النهاردة في تاريخ ")
        Espresso.closeSoftKeyboard()
        compose.onNodeWithTag("bottom_send_pill", useUnmergedTree = true).performTouchInput { click() }
        compose.waitForIdle()
        // The composer asks for a delivery date before it seals; a minute ahead is enough.
        compose.onNodeWithText("+1د").performClick()
        compose.onNodeWithTag("schedule_confirm_button").performClick()
        compose.waitForIdle()

        val expected = DateUtils.formatDateInSentence(System.currentTimeMillis(), ArabicStrings, AppLanguage.AR)
        record("sealed text=[$sentText] expected date: [$expected]")
        assertTrue(
            "the sealed capsule should carry the filled date: $sentText",
            sentText.orEmpty().startsWith("النهاردة في تاريخ ") && sentText.orEmpty().contains(expected)
        )
    }

    @Test
    fun sealedAndOpenedCapsulesCarryTheFilledDate() {
        val now = System.currentTimeMillis()
        // The same substitution the composer runs, so the cards show what a writer would really get.
        val filled = CapsuleTokens.expand(
            text = "النهاردة في تاريخ",
            nowMillis = now,
            strings = ArabicStrings,
            language = AppLanguage.AR,
            includeTrailing = true
        )
        val sealed = CapsuleMessage(
            id = "cap_date_sealed",
            ownerId = "u_test",
            title = "",
            content = filled,
            type = MessageType.TEXT,
            createdAtMillis = now,
            deliveryAtMillis = now + 3L * 24 * 60 * 60 * 1000,
            status = DeliveryStatus.UPCOMING
        )
        val opened = CapsuleMessage(
            id = "cap_date_opened",
            ownerId = "u_test",
            title = "",
            content = "كتبت لنفسي: $filled، وأنا في البيت",
            type = MessageType.TEXT,
            createdAtMillis = now - 40L * 24 * 60 * 60 * 1000,
            deliveryAtMillis = now - 24L * 60 * 60 * 1000,
            status = DeliveryStatus.DELIVERED
        )
        showVault(listOf(sealed, opened), archivedIds = setOf(opened.id))
        settle(3500)
        compose.onNodeWithTag("vault_card_${sealed.id}", useUnmergedTree = true).assertExists()
        shot("date-card-sealed")

        compose.onNodeWithTag("vault_archived_button").performClick()
        settle(3500)
        compose.onNodeWithTag("vault_revealed_text_${opened.id}", useUnmergedTree = true).assertExists()
        shot("date-card-opened")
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
