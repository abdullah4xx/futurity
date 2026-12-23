package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The body of an opened capsule must wrap inside its card. The device frame that started this
 * showed a 51 character sentence cut mid-word at the card's right edge with no ellipsis, so this
 * measures the laid-out text against the card and prints both, to say whether the text is wider
 * than the card it sits in.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VaultBodyLayoutTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val body = "A note sealed on the live page for the reveal test."
    private val hour = 3_600_000L

    @Test
    fun `an opened capsule body wraps inside its card`() {
        val now = System.currentTimeMillis()
        val message = CapsuleMessage(
            id = "msg_layout_1",
            ownerId = "usr_abdullah",
            title = "",
            content = body,
            type = MessageType.TEXT,
            createdAtMillis = now - hour,
            deliveryAtMillis = now - hour,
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

        composeTestRule.onNodeWithTag("vault_card_msg_layout_1").performClick()
        composeTestRule.waitForIdle()

        val textBounds = composeTestRule.onNodeWithText(body).fetchSemanticsNode().boundsInRoot
        val cardBounds = composeTestRule.onNodeWithTag("vault_card_msg_layout_1").fetchSemanticsNode().boundsInRoot
        println("VAULT_BODY_PROBE text=$textBounds card=$cardBounds")
        assertTrue(
            "body laid out wider than its card: text=$textBounds card=$cardBounds",
            textBounds.width <= cardBounds.width + 1f
        )
    }
}
