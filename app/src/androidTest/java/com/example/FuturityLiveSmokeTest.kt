package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.model.DeliveryStatus
import com.example.ui.state.FutureMeViewModel
import org.json.JSONObject
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Debug/instrumentation only. A disposable test account is supplied out of band, never in an APK. */
@RunWith(AndroidJUnit4::class)
class FuturityLiveSmokeTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun serverDeliveryUnlocksTheVault() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "futurity-emulator-test-login.json")
        assumeTrue("An explicit live test account is required", file.isFile)
        val credential = try { JSONObject(file.readText()) } finally { file.delete() }
        lateinit var vm: FutureMeViewModel
        compose.activityRule.scenario.onActivity { activity ->
            vm = ViewModelProvider(activity)[FutureMeViewModel::class.java]
            vm.signIn(credential.getString("username"), credential.getString("password"))
        }
        credential.remove("password")
        compose.waitUntil(60000) { vm.uiState.value.activeAccount != null }
        var id: String? = null
        val body = "Futurity test letter ${System.currentTimeMillis()}"
        try {
            compose.activityRule.scenario.onActivity {
                vm.setReducedMotion(true)
                vm.setGoldenRainEnabled(false)
                id = vm.saveTextMessage(null, "", body, System.currentTimeMillis() + 45000L, null, null, false)?.id
            }
            assertNotNull(id)
            val messageId = checkNotNull(id)
            compose.waitUntil(30000) { vm.uiState.value.messages.any { it.id == messageId && it.status == DeliveryStatus.UPCOMING } }
            compose.onNodeWithTag("home_vault_button").performClick()
            compose.onNodeWithTag("vault_card_$messageId").assertIsDisplayed()
            compose.onNodeWithTag("vault_blurred_text_$messageId", useUnmergedTree = true).assertIsDisplayed()
            compose.onNodeWithText(body).assertDoesNotExist()
            compose.waitUntil(180000) { vm.uiState.value.messages.any { it.id == messageId && it.status == DeliveryStatus.DELIVERED } }
            compose.onNodeWithTag("vault_card_$messageId").performClick()
            compose.onNodeWithText(body).assertIsDisplayed()
            compose.activityRule.scenario.onActivity { vm.deleteMessage(messageId, "") }
            compose.waitUntil(30000) { vm.uiState.value.messages.none { it.id == messageId } }
        } finally {
            // Test process cleanup; the dedicated account and remote rows are cleaned by the test operator.
            credential.remove("username")
        }
    }
}
