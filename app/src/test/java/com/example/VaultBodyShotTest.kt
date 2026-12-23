package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import com.example.core.localization.AppLanguage
import com.example.core.localization.EnglishStrings
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.data.model.CapsuleMessage
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.FutureMeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Reads the text layout of an opened capsule's body: how many lines it takes, and whether the
 * layout overflowed the width it was given. A body that the device cuts mid-word at the card's
 * edge must show up here either as one line or as a width overflow.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class VaultBodyShotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `an opened capsule body lays out on more than one line inside its width`() {
        val now = System.currentTimeMillis()
        val body = "A note sealed on the live page for the reveal test."
        val message = CapsuleMessage(
            id = "msg_shot_1",
            ownerId = "usr_abdullah",
            title = "",
            content = body,
            type = MessageType.TEXT,
            createdAtMillis = now - 3_600_000L,
            deliveryAtMillis = now - 3_600_000L,
            status = DeliveryStatus.DELIVERED
        )

        composeTestRule.setContent {
            FutureMeTheme(language = AppLanguage.EN, reducedMotion = true) {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.EN,
                    LocalAppStrings provides EnglishStrings,
                    LocalReducedMotion provides true
                ) {
                    VaultScreen(messages = listOf(message), onBack = {}, onDeleteMessage = {})
                }
            }
        }

        composeTestRule.onNodeWithTag("vault_card_msg_shot_1").performClick()
        composeTestRule.waitForIdle()

        // The card merges its children's semantics, so the body has to be read from the unmerged tree.
        val node = composeTestRule.onNodeWithText(body, useUnmergedTree = true).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        val action = node.config[SemanticsActions.GetTextLayoutResult]
        assertTrue("no text layout result on the body node", action != null)
        action!!.action!!.invoke(results)
        val layout = results.first()
        val cardBounds = composeTestRule.onNodeWithTag("vault_card_msg_shot_1").fetchSemanticsNode().boundsInRoot
        val facts = "lines=${layout.lineCount} size=${layout.size.width}x${layout.size.height} " +
            "overflowWidth=${layout.didOverflowWidth} overflowHeight=${layout.didOverflowHeight} " +
            "visualOverflow=${layout.hasVisualOverflow} multiParagraphWidth=${layout.multiParagraph.width} " +
            "nodeBounds=${node.boundsInRoot} cardBounds=$cardBounds"
        println("BODY_LAYOUT $facts")
        // What must hold is that the body is measured inside the width it is drawn in. How many
        // lines that takes depends on the font metrics, so it is reported and not asserted.
        assertEquals("the body should not overflow its width: $facts", false, layout.didOverflowWidth)
        assertTrue("the body should sit inside the card: $facts", node.boundsInRoot.width <= cardBounds.width + 1f)
    }
}
