package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.core.localization.AppLanguage
import com.example.core.localization.EnglishStrings
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.data.model.CapsuleMessage
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.FutureMeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Where a tapped notification actually lands. These render the two screens the notification
 * targets, seeded the way the ViewModel seeds them, and check the screen the person sees.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class NotificationLandingTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun capsule(id: String, status: DeliveryStatus) = CapsuleMessage(
        id = id,
        ownerId = "owner",
        title = "Letter $id",
        content = "Content of $id",
        type = MessageType.TEXT,
        createdAtMillis = 1L,
        deliveryAtMillis = 2L,
        status = status
    )

    @Test
    fun `an update notification opens Settings on the Updates panel`() {
        composeTestRule.setContent {
            FutureMeTheme(language = AppLanguage.EN, reducedMotion = true) {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.EN,
                    LocalAppStrings provides EnglishStrings,
                    LocalReducedMotion provides true
                ) {
                    SettingsScreen(onBack = {}, initialSectionKey = "updates")
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("updates_panel").assertIsDisplayed()
    }

    @Test
    fun `a capsule notification opens the vault on that capsule`() {
        val messages = (1..12).map { capsule("msg-$it", DeliveryStatus.DELIVERED) }
        composeTestRule.setContent {
            FutureMeTheme(language = AppLanguage.EN, reducedMotion = true) {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.EN,
                    LocalAppStrings provides EnglishStrings,
                    LocalReducedMotion provides true
                ) {
                    VaultScreen(
                        messages = messages,
                        onBack = {},
                        onDeleteMessage = {},
                        initialFocusId = "msg-12"
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // The vault scrolls to the capsule instead of leaving it below the fold.
        composeTestRule.onNodeWithTag("vault_card_msg-12").assertIsDisplayed()
    }

    @Test
    fun `a notification for a capsule that is gone still opens the vault`() {
        val messages = listOf(capsule("msg-1", DeliveryStatus.DELIVERED))
        composeTestRule.setContent {
            FutureMeTheme(language = AppLanguage.EN, reducedMotion = true) {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.EN,
                    LocalAppStrings provides EnglishStrings,
                    LocalReducedMotion provides true
                ) {
                    VaultScreen(
                        messages = messages,
                        onBack = {},
                        onDeleteMessage = {},
                        initialFocusId = "msg-deleted"
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("vault_card_msg-1").assertIsDisplayed()
    }
}
