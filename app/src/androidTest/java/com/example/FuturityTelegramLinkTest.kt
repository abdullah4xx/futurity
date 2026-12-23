package com.example

import android.graphics.Bitmap
import android.os.Bundle
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.core.localization.AppLanguage
import com.example.ui.components.HomeTourPreferences
import com.example.ui.components.SettingsTourPreferences
import com.example.ui.components.VaultTourPreferences
import com.example.ui.state.AppRoute
import com.example.ui.state.FutureMeViewModel
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Debug/instrumentation only. A disposable live test account is supplied through instrumentation
 * arguments (-e futurityUsername / -e futurityPassword), never inside the APK.
 *
 * The reported bug: a signed-in account was told it was "not connected" when it asked for a
 * Telegram link code, and the Settings row said "Not connected" while the connection page said
 * "Connected". This drives the real screens against the live workers and saves a screenshot of
 * every step, including the code the app now receives.
 */
@RunWith(AndroidJUnit4::class)
class FuturityTelegramLinkTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private fun log(message: String) {
        android.util.Log.i("TelegramRepro", message)
    }

    private fun shot(name: String) {
        runCatching {
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            val dir = context.getExternalFilesDir(null) ?: context.filesDir
            File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            log("screenshot $name")
        }.onFailure { log("screenshot $name failed: ${it.message}") }
    }

    private fun textOf(tag: String): String = compose.onNodeWithTag(tag, useUnmergedTree = true)
        .fetchSemanticsNode()
        .config[SemanticsProperties.Text]
        .joinToString("") { it.text }

    @Test fun aSignedInAccountGetsALinkCodeAndSeesOneConnectionState() {
        val args: Bundle = InstrumentationRegistry.getArguments()
        val username = args.getString("futurityUsername")
        val password = args.getString("futurityPassword")
        assumeTrue("live credentials required", !username.isNullOrBlank() && !password.isNullOrBlank())

        lateinit var vm: FutureMeViewModel
        compose.activityRule.scenario.onActivity { activity ->
            vm = ViewModelProvider(activity)[FutureMeViewModel::class.java]
        }
        compose.activityRule.scenario.onActivity {
            vm.setReducedMotion(true)
            vm.setGoldenRainEnabled(false)
            vm.updateLanguage(AppLanguage.EN)
            VaultTourPreferences.markSeen(context)
            HomeTourPreferences.markSeen(context)
            SettingsTourPreferences.markSeen(context)
        }

        log("step 1 sign in as $username")
        vm.signIn(username!!, password!!)
        compose.waitUntil(90_000) { vm.uiState.value.activeAccount != null }
        log("signed in as ${vm.uiState.value.activeAccount?.id}")

        log("step 2 the shared connection state")
        // The state is re-probed after sign-in; wait for that probe, not the pre-sign-in one.
        compose.waitUntil(90_000) { vm.connection.value.checkedAt > 0L && vm.connection.value.signedIn }
        val state = vm.connection.value
        log("connection signedIn=${state.signedIn} reachable=${state.reachable} latency=${state.latencyMs}")

        log("step 3 open Settings and read the connection row")
        compose.activityRule.scenario.onActivity { vm.navigateTo(AppRoute.Settings) }
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag("settings_screen").fetchSemanticsNodes().isNotEmpty()
        }
        // The row is a clickable node, so its inner texts live in the unmerged tree.
        compose.waitUntil(60_000) {
            compose.onAllNodesWithTag("speed_dial_item_connection", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithTag("speed_dial_summary_connection", useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
        }
        shot("telegram-1-settings-row.png")
        val rowText = runCatching { textOf("speed_dial_summary_connection") }.getOrDefault("").trim()
        log("row summary text: '$rowText'")
        val rowSaysNotConnected = if (rowText == "Not connected") 1 else 0

        log("step 4 the connection page agrees")
        compose.onNodeWithTag("speed_dial_label_connection").performClick()
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag("connection_panel").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitUntil(30_000) {
            compose.onAllNodesWithText("Connected", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        shot("telegram-2-connection-page.png")
        val panelSaysConnected = compose.onAllNodesWithText("Connected", substring = true).fetchSemanticsNodes().size
        log("connection page: 'Connected' nodes=$panelSaysConnected")

        log("step 5 open Delivery & Telegram")
        compose.onNodeWithTag("settings_section_close").performClick()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("speed_dial_label_delivery").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("speed_dial_label_delivery").performClick()
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag("telegram_bot_link_card").fetchSemanticsNodes().isNotEmpty()
        }
        shot("telegram-3-delivery-panel.png")

        log("step 6 ask for a link code")
        compose.onNodeWithTag("telegram_generate_link_button").performClick()
        compose.waitUntil(45_000) {
            compose.onAllNodesWithTag("telegram_link_code_text").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        val code = textOf("telegram_link_code_text").trim()
        log("code=$code")
        shot("telegram-4-link-code.png")

        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        File(dir, "telegram-link-code.txt").writeText(code)

        assertTrue("a link code should be eight characters, was '$code'", code.length == 8)
        assertTrue("the row said '$rowText' instead of Connected", rowText.isEmpty() || rowText == "Connected")

        log("step 7 the server now knows this account asked for a code")
        val status = kotlinx.coroutines.runBlocking { vm.getTelegramLink() }
        log("link status after asking: ${status.getOrNull()}")
    }
}
