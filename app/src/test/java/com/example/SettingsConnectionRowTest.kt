package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.example.core.localization.AppLanguage
import com.example.core.localization.EnglishStrings
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.data.model.ConnectionState
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.FutureMeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The reported bug, as the user saw it: the Settings row said "Not connected" while the account was
 * signed in and the connection page said "Connected". The row now reads the same state as the page.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class SettingsConnectionRowTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun show(connection: ConnectionState) {
        composeTestRule.setContent {
            FutureMeTheme(language = AppLanguage.EN, reducedMotion = true) {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.EN,
                    LocalAppStrings provides EnglishStrings,
                    LocalReducedMotion provides true
                ) {
                    SettingsScreen(onBack = {}, connection = connection)
                }
            }
        }
        // The dial is one long arc and the connection row sits near its end, below the fold on a
        // phone until it is scrolled to, which is exactly what the person does. Without this the
        // assertion measures the viewport instead of the row.
        composeTestRule.onNodeWithTag("speed_dial_summary_connection").performScrollTo()
        composeTestRule.waitForIdle()
    }

    @Test
    fun `a signed-in app on a reachable server is not called disconnected`() {
        show(ConnectionState(signedIn = true, reachable = true, latencyMs = 180, checkedAt = 1L))

        composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Connected").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Not connected").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Not signed in").assertCountEquals(0)
    }

    @Test
    fun `no session is reported as signed out rather than as a dead server`() {
        show(ConnectionState(signedIn = false, reachable = true, checkedAt = 1L))

        composeTestRule.onNodeWithText("Not signed in").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Not connected").assertCountEquals(0)
    }

    @Test
    fun `a server that did not answer is offline`() {
        show(ConnectionState(signedIn = true, reachable = false, checkedAt = 1L, errorCode = "unreachable"))

        composeTestRule.onNodeWithText("Not connected").assertIsDisplayed()
    }
}
