package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.localization.AppLanguage
import com.example.core.localization.ArabicStrings
import com.example.core.localization.EnglishStrings
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.ui.components.FmPillInputBar
import com.example.ui.components.VoiceCapturePhase
import com.example.ui.components.formatVoiceDuration
import com.example.ui.theme.FutureMeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FmPillInputBarVoiceTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `formatVoiceDuration formats seconds and minutes accurately`() {
        assertEquals("0:00", formatVoiceDuration(0L))
        assertEquals("0:05", formatVoiceDuration(5_200L))
        assertEquals("1:05", formatVoiceDuration(65_000L))
        assertEquals("0:00", formatVoiceDuration(-400L))
    }

    @Test
    fun `tapping empty send cap switches to mic without focusing input or opening keyboard`() {
        var toggledToMic: Boolean? = null

        composeTestRule.setContent {
            FutureMeTheme {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.EN,
                    LocalAppStrings provides EnglishStrings,
                    LocalReducedMotion provides true
                ) {
                    var text by remember { mutableStateOf("") }
                    Box(Modifier.fillMaxWidth().padding(16.dp)) {
                        FmPillInputBar(
                            value = text,
                            onValueChange = { text = it },
                            placeholder = EnglishStrings.newMessage,
                            onSendClick = {},
                            onEmptyCapToggle = { toggledToMic = it },
                            inputTestTag = "bottom_send_input",
                            sendTestTag = "bottom_send_pill"
                        )
                    }
                }
            }
        }

        // Starts with paper plane and input unfocused
        composeTestRule.onNodeWithTag("gold_cap_plane_icon", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_send_input").assertIsNotFocused()

        // Tap cap to switch to microphone -> input MUST remain unfocused
        composeTestRule.onNodeWithTag("bottom_send_pill").performTouchInput {
            down(center)
            advanceEventTime(40L)
            up()
        }
        composeTestRule.waitForIdle()

        assertEquals(true, toggledToMic)
        composeTestRule.onNodeWithTag("gold_cap_mic_icon", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_send_input").assertIsNotFocused()
    }

    @Test
    fun `tapping empty send cap clears existing focus when entering mic mode`() {
        composeTestRule.setContent {
            FutureMeTheme {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.EN,
                    LocalAppStrings provides EnglishStrings,
                    LocalReducedMotion provides true
                ) {
                    var text by remember { mutableStateOf("") }
                    Box(Modifier.fillMaxWidth().padding(16.dp)) {
                        FmPillInputBar(
                            value = text,
                            onValueChange = { text = it },
                            placeholder = EnglishStrings.newMessage,
                            onSendClick = {},
                            inputTestTag = "bottom_send_input",
                            sendTestTag = "bottom_send_pill"
                        )
                    }
                }
            }
        }

        // Focus text input explicitly
        composeTestRule.onNodeWithTag("bottom_send_input").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bottom_send_input").assertIsFocused()

        // Tap cap to switch to mic -> focus MUST clear so keyboard hides
        composeTestRule.onNodeWithTag("bottom_send_pill").performTouchInput {
            down(center)
            advanceEventTime(40L)
            up()
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("gold_cap_mic_icon", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_send_input").assertIsNotFocused()
    }

    @Test
    fun `holding mic and sliding up shows lock capsule then locks recording`() {
        var holdStarted = false
        var locked = false
        var releasedEarly = false
        var deleteClicked = false

        composeTestRule.setContent {
            FutureMeTheme {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.EN,
                    LocalAppStrings provides EnglishStrings,
                    LocalReducedMotion provides true
                ) {
                    var text by remember { mutableStateOf("") }
                    var phase by remember { mutableStateOf(VoiceCapturePhase.IDLE) }
                    Box(Modifier.fillMaxWidth().padding(top = 180.dp, start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                        FmPillInputBar(
                            value = text,
                            onValueChange = { text = it },
                            placeholder = EnglishStrings.newMessage,
                            onSendClick = {},
                            voicePhase = phase,
                            voiceElapsedMs = 2_000L,
                            onVoiceHoldStart = {
                                holdStarted = true
                                phase = VoiceCapturePhase.HOLDING
                                true
                            },
                            onVoiceLock = {
                                locked = true
                                phase = VoiceCapturePhase.LOCKED
                            },
                            onVoiceReleaseFinish = {
                                releasedEarly = true
                                phase = VoiceCapturePhase.IDLE
                            },
                            onVoiceDeleteClick = {
                                deleteClicked = true
                                phase = VoiceCapturePhase.IDLE
                            },
                            inputTestTag = "bottom_send_input",
                            sendTestTag = "bottom_send_pill"
                        )
                    }
                }
            }
        }

        // First switch empty send cap to mic mode
        composeTestRule.onNodeWithTag("bottom_send_pill").performTouchInput {
            down(center)
            advanceEventTime(40L)
            up()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gold_cap_mic_icon", useUnmergedTree = true).assertIsDisplayed()

        val density = composeTestRule.density
        val restingCapTop = composeTestRule.onNodeWithTag("gold_cap_visual").fetchSemanticsNode().boundsInRoot.top

        // Press and hold mic -> drag halfway up (-45dp) -> lock capsule MUST be visible, mic MUST rise upward, NOT locked yet
        val halfDragPx = with(density) { 45.dp.toPx() }
        composeTestRule.onNodeWithTag("bottom_send_pill").performTouchInput {
            down(center)
            advanceEventTime(60L)
            moveBy(Offset(0f, -halfDragPx))
        }
        composeTestRule.waitForIdle()

        assertTrue("Expected hold-to-record to start on upward drag", holdStarted)
        assertFalse("Expected partial upward drag not to lock yet", locked)
        composeTestRule.onNodeWithTag("voice_lock_capsule").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gold_cap_mic_icon", useUnmergedTree = true).assertIsDisplayed()
        val liftedCapTop = composeTestRule.onNodeWithTag("gold_cap_visual").fetchSemanticsNode().boundsInRoot.top
        val liftedDp = with(density) { (restingCapTop - liftedCapTop).toDp().value }
        assertTrue("Expected gold_cap_visual to visibly rise upward by ~45dp, got ${liftedDp}dp", liftedDp >= 35f)

        // Continue sliding up beyond lock threshold and release finger
        composeTestRule.onNodeWithTag("bottom_send_pill").performTouchInput {
            moveBy(Offset(0f, -with(density) { 70.dp.toPx() }))
            advanceEventTime(50L)
            up()
        }
        composeTestRule.waitForIdle()

        assertTrue("Expected sliding upward to lock recording", locked)
        assertFalse("Expected locked recording not to trigger early release", releasedEarly)
        composeTestRule.onNodeWithTag("voice_locked_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("voice_delete_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("voice_pause_resume_button").assertIsDisplayed()

        // Tapping delete clears back to idle
        composeTestRule.onNodeWithTag("voice_delete_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(deleteClicked)
    }

    @Test
    fun `stationary long press on mic without moving displays lock capsule`() {
        var holdStarted = false

        composeTestRule.setContent {
            FutureMeTheme {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.EN,
                    LocalAppStrings provides EnglishStrings,
                    LocalReducedMotion provides true
                ) {
                    var text by remember { mutableStateOf("") }
                    var phase by remember { mutableStateOf(VoiceCapturePhase.IDLE) }
                    Box(Modifier.fillMaxWidth().padding(top = 180.dp, start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                        FmPillInputBar(
                            value = text,
                            onValueChange = { text = it },
                            placeholder = EnglishStrings.newMessage,
                            onSendClick = {},
                            voicePhase = phase,
                            onVoiceHoldStart = {
                                holdStarted = true
                                phase = VoiceCapturePhase.HOLDING
                                true
                            },
                            onVoiceReleaseFinish = { phase = VoiceCapturePhase.IDLE },
                            inputTestTag = "bottom_send_input",
                            sendTestTag = "bottom_send_pill"
                        )
                    }
                }
            }
        }

        // Switch to mic mode
        composeTestRule.onNodeWithTag("bottom_send_pill").performTouchInput {
            down(center)
            advanceEventTime(40L)
            up()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gold_cap_mic_icon", useUnmergedTree = true).assertIsDisplayed()

        // Press and hold COMPLETELY STILL past the 120ms threshold
        composeTestRule.onNodeWithTag("bottom_send_pill").performTouchInput {
            down(center)
            advanceEventTime(220L)
        }
        // Let real coroutine delay(120L) dispatch on Main
        Thread.sleep(220L)
        composeTestRule.waitForIdle()

        assertTrue("Expected stationary long press to trigger hold-to-record", holdStarted)
        composeTestRule.onNodeWithTag("voice_lock_capsule").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gold_cap_mic_icon", useUnmergedTree = true).assertIsDisplayed()

        // Strict geometry verification: bar MUST stay 52dp tall and Lock Capsule MUST float cleanly above it
        val density = composeTestRule.density
        val barBounds = composeTestRule.onNodeWithTag("pill_bar_surface").fetchSemanticsNode().boundsInRoot
        val lockBounds = composeTestRule.onNodeWithTag("voice_lock_capsule").fetchSemanticsNode().boundsInRoot
        val capBounds = composeTestRule.onNodeWithTag("bottom_send_pill").fetchSemanticsNode().boundsInRoot
        val barHeightDp = with(density) { barBounds.height.toDp().value }
        val clearanceDp = with(density) { (barBounds.top - lockBounds.bottom).toDp().value }
        val centerOffsetDp = with(density) { kotlin.math.abs(lockBounds.center.x - capBounds.center.x).toDp().value }

        assertTrue("Expected pill bar to stay ~52dp tall during HOLDING, got ${barHeightDp}dp", barHeightDp in 51f..54f)
        assertTrue("Expected Lock Capsule floating >= 18dp above bar top, got ${clearanceDp}dp", clearanceDp >= 18f)
        assertTrue("Expected Lock Capsule horizontally centered above mic cap (offset=${centerOffsetDp}dp)", centerOffsetDp <= 1f)

        // Clean release
        composeTestRule.onNodeWithTag("bottom_send_pill").performTouchInput { up() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gold_cap_mic_icon", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `holding mic when start fails keeps mic icon instead of switching back to send plane`() {
        var holdAttempted = false

        composeTestRule.setContent {
            FutureMeTheme {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.AR,
                    LocalAppStrings provides ArabicStrings,
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalReducedMotion provides true
                ) {
                    var text by remember { mutableStateOf("") }
                    Box(Modifier.fillMaxWidth().padding(top = 180.dp, start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                        FmPillInputBar(
                            value = text,
                            onValueChange = { text = it },
                            placeholder = ArabicStrings.newMessage,
                            onSendClick = {},
                            onVoiceHoldStart = {
                                holdAttempted = true
                                false // Simulate permission prompt or unavailable mic
                            },
                            inputTestTag = "bottom_send_input",
                            sendTestTag = "bottom_send_pill"
                        )
                    }
                }
            }
        }

        // Switch to mic mode
        composeTestRule.onNodeWithTag("bottom_send_pill").performTouchInput {
            down(center)
            advanceEventTime(40L)
            up()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gold_cap_mic_icon", useUnmergedTree = true).assertIsDisplayed()

        // Hold + slight upward swipe when hold start returns false
        composeTestRule.onNodeWithTag("bottom_send_pill").performTouchInput {
            down(center)
            advanceEventTime(60L)
            moveBy(Offset(0f, -40f))
            advanceEventTime(80L)
            up()
        }
        composeTestRule.waitForIdle()

        assertTrue("Expected hold attempt to run", holdAttempted)
        // Mic icon MUST remain visible (must NOT flip back to Send plane!)
        composeTestRule.onNodeWithTag("gold_cap_mic_icon", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `sliding sideways in RTL cancels active recording cleanly`() {
        var cancelled = false

        composeTestRule.setContent {
            FutureMeTheme {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.AR,
                    LocalAppStrings provides ArabicStrings,
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalReducedMotion provides true
                ) {
                    var text by remember { mutableStateOf("") }
                    var phase by remember { mutableStateOf(VoiceCapturePhase.IDLE) }
                    Box(Modifier.fillMaxWidth().padding(top = 180.dp, start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                        FmPillInputBar(
                            value = text,
                            onValueChange = { text = it },
                            placeholder = ArabicStrings.newMessage,
                            onSendClick = {},
                            voicePhase = phase,
                            onVoiceHoldStart = {
                                phase = VoiceCapturePhase.HOLDING
                                true
                            },
                            onVoiceCancel = {
                                cancelled = true
                                phase = VoiceCapturePhase.IDLE
                            },
                            inputTestTag = "bottom_send_input",
                            sendTestTag = "bottom_send_pill"
                        )
                    }
                }
            }
        }

        // Switch to mic mode
        composeTestRule.onNodeWithTag("bottom_send_pill").performTouchInput {
            down(center)
            advanceEventTime(40L)
            up()
        }
        composeTestRule.waitForIdle()

        // Swipe up slightly to start holding, then slide RIGHT in RTL to cancel
        composeTestRule.onNodeWithTag("bottom_send_pill").performTouchInput {
            down(center)
            moveBy(Offset(0f, -25f))
            advanceEventTime(40L)
            moveBy(Offset(420f, 0f))
            advanceEventTime(40L)
            up()
        }
        composeTestRule.waitForIdle()

        assertTrue("Expected RTL rightward slide to cancel voice recording", cancelled)
    }

    @Test
    fun `typing text restores paper plane and sends message`() {
        var sentMessage: String? = null

        composeTestRule.setContent {
            FutureMeTheme {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.EN,
                    LocalAppStrings provides EnglishStrings,
                    LocalReducedMotion provides true
                ) {
                    var text by remember { mutableStateOf("") }
                    Box(Modifier.fillMaxWidth().padding(16.dp)) {
                        FmPillInputBar(
                            value = text,
                            onValueChange = { text = it },
                            placeholder = EnglishStrings.newMessage,
                            onSendClick = {
                                sentMessage = text
                                text = ""
                            },
                            inputTestTag = "bottom_send_input",
                            sendTestTag = "bottom_send_pill"
                        )
                    }
                }
            }
        }

        // Enter mic mode first
        composeTestRule.onNodeWithTag("bottom_send_pill").performTouchInput {
            down(center)
            advanceEventTime(40L)
            up()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gold_cap_mic_icon", useUnmergedTree = true).assertIsDisplayed()

        // Type text -> automatically switches back to send paper plane
        composeTestRule.onNodeWithTag("bottom_send_input").performTextInput("Hello future me")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gold_cap_plane_icon", useUnmergedTree = true).assertIsDisplayed()

        // Tap send -> sends message and clears input
        composeTestRule.onNodeWithTag("bottom_send_pill").performTouchInput {
            down(center)
            advanceEventTime(40L)
            up()
        }
        composeTestRule.waitForIdle()
        assertEquals("Hello future me", sentMessage)
    }
}
