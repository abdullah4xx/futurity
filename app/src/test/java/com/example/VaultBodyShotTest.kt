package com.example

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Writes a frame of an opened capsule into the unit-test report folder, so the drawn result can be
 * looked at instead of inferred. The clock is driven by hand because the vault keeps a one-second
 * ticker that never lets the composition go idle on its own.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VaultBodyShotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `write a frame of an opened capsule`() {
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

        composeTestRule.mainClock.autoAdvance = false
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
        composeTestRule.mainClock.advanceTimeBy(500L)
        composeTestRule.onNodeWithTag("vault_card_msg_shot_1").performClick()
        composeTestRule.mainClock.advanceTimeBy(2_000L)

        val image = composeTestRule.onNodeWithTag("vault_card_msg_shot_1").captureToImage().asAndroidBitmap()
        val dir = File("build/reports/tests/testDebugUnitTest")
        dir.mkdirs()
        val out = File(dir, "vault-body-shot.png")
        out.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SHOT_WRITTEN ${out.absolutePath} ${image.width}x${image.height}")
    }
}
