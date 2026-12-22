package com.example

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.core.localization.AppLanguage
import com.example.core.localization.ArabicStrings
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.ui.screens.SettingsScreen
import com.example.ui.state.FutureMeViewModel
import com.example.ui.theme.FutureMeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `settings screen shows only back button and golden starburst icon`() {
        var backPressed = false

        composeTestRule.setContent {
            FutureMeTheme(
                language = AppLanguage.AR,
                reducedMotion = true
            ) {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.AR,
                    LocalAppStrings provides ArabicStrings,
                    LocalReducedMotion provides true
                ) {
                    SettingsScreen(onBack = { backPressed = true })
                }
            }
        }

        composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_settings_starburst_icon", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_back_gold_icon", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_title_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("top_bar_back").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(backPressed)
    }

    @Test
    fun `app opens on his sign in screen when there is no session`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = FutureMeViewModel(app).apply {
            setReducedMotion(true)
        }

        composeTestRule.setContent {
            FutureMeApp(viewModel = vm)
        }
        // The route settles after the repository starts, so wait for it rather than sampling one frame.
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithTag("auth_username_input").fetchSemanticsNodes().isNotEmpty()
        }

        // The app used to open straight onto Home with a seeded mock account. It now waits for a real
        // sign-in, so the entry point is his screen and Home is not reachable before a session exists.
        composeTestRule.onNodeWithTag("auth_username_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_password_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_submit_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_settings_button").assertDoesNotExist()
    }

    @Test
    fun `speed dial sections are open on entry and tapping one opens its card`() {
        composeTestRule.setContent {
            FutureMeTheme(
                language = AppLanguage.AR,
                reducedMotion = true
            ) {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.AR,
                    LocalAppStrings provides ArabicStrings,
                    LocalReducedMotion provides true
                ) {
                    SettingsScreen(onBack = {})
                }
            }
        }

        // The dial now starts expanded, so the starburst collapses it rather than opening it. The
        // sections are therefore asserted straight away instead of after a tap.
        composeTestRule.onNodeWithTag("settings_speed_dial_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("speed_dial_item_account").assertIsDisplayed()
        composeTestRule.onNodeWithTag("speed_dial_item_language").assertIsDisplayed()
        composeTestRule.onNodeWithTag("speed_dial_label_language").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_section_card_language").assertIsDisplayed()
    }

    @Test
    fun `selecting appearance shows four themes and updates active theme`() {
        var selected: com.example.data.model.AppThemeStyle? = null

        composeTestRule.setContent {
            FutureMeTheme(
                language = AppLanguage.AR,
                reducedMotion = true
            ) {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.AR,
                    LocalAppStrings provides ArabicStrings,
                    LocalReducedMotion provides true
                ) {
                    SettingsScreen(
                        onBack = {},
                        onThemeStyleChange = { selected = it }
                    )
                }
            }
        }

        // The speed dial starts expanded, so the appearance section is one tap away without the starburst.
        composeTestRule.onNodeWithTag("speed_dial_label_appearance").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("theme_option_black_gold").assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_option_white_gold").assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_option_silver_black").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_option_white_silver").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(com.example.data.model.AppThemeStyle.WHITE_SILVER, selected)
    }
}
