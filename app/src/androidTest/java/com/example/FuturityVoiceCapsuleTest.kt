package com.example

import android.graphics.Bitmap
import android.media.MediaDataSource
import android.media.MediaPlayer
import android.os.Bundle
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.core.localization.AppLanguage
import com.example.data.model.AppRoute
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.ui.components.HomeTourPreferences
import com.example.ui.components.SettingsTourPreferences
import com.example.ui.components.VaultTourPreferences
import com.example.ui.state.FutureMeViewModel
import kotlinx.coroutines.runBlocking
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
 * It creates a real voice capsule against the live backend, waits for the opening time to arrive,
 * opens the vault, scratches the foil and plays it, saving screenshots of every step.
 */
@RunWith(AndroidJUnit4::class)
class FuturityVoiceCapsuleTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private fun shot(name: String) {
        runCatching {
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            val dir = context.getExternalFilesDir(null) ?: context.filesDir
            File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            log("screenshot $name")
        }.onFailure { log("screenshot $name failed: ${it.message}") }
    }

    private fun log(message: String) {
        android.util.Log.i("VoiceRepro", message)
    }

    private class BytesSource(private val data: ByteArray) : MediaDataSource() {
        override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
            if (position < 0 || position >= data.size) return -1
            val count = minOf(size, data.size - position.toInt())
            System.arraycopy(data, position.toInt(), buffer, offset, count)
            return count
        }
        override fun getSize(): Long = data.size.toLong()
        override fun close() = Unit
    }

    @Test fun voiceCapsuleOpensAndPlaysWhenDue() {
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
        compose.waitUntil(30_000) { vm.uiState.value.pendingBiometricEnrollment != null || vm.uiState.value.currentRoute == AppRoute.Home }
        vm.completeBiometricEnrollment(false)
        compose.waitUntil(30_000) { vm.uiState.value.currentRoute == AppRoute.Home }
        log("signed in as ${vm.uiState.value.activeAccount?.id}, route=${vm.uiState.value.currentRoute}")

        log("step 2 copy the recording into the app cache")
        val recording = File(context.cacheDir, "futureme_voice_${System.currentTimeMillis()}.m4a")
        instrumentation.context.assets.open("voice_test.m4a").use { input ->
            recording.outputStream().use { input.copyTo(it) }
        }
        log("recording ${recording.absolutePath} ${recording.length()} bytes")

        log("step 3 save the voice capsule, due in 60s")
        val dueAt = System.currentTimeMillis() + 60_000L
        lateinit var messageId: String
        compose.activityRule.scenario.onActivity {
            val message = vm.saveVoiceMessage(
                title = "Voice repro",
                durationSeconds = 3,
                localFilePath = recording.absolutePath,
                isSimulated = false,
                waveformPeaks = emptyList(),
                deliveryAtMillis = dueAt
            )
            messageId = checkNotNull(message).id
        }
        log("capsule $messageId due at $dueAt")

        compose.waitUntil(120_000) {
            vm.uiState.value.messages.any { it.id == messageId && it.type == MessageType.VOICE }
        }
        // Force the queued upload to run, then pull the server's copy back.
        runBlocking { vm.syncVaultNow() }
        compose.waitUntil(120_000) { vm.uiState.value.pendingSyncCount == 0 }
        val uploaded = vm.uiState.value.messages.first { it.id == messageId }
        log("after sync: status=${uploaded.status} type=${uploaded.type} pendingSyncCount=${vm.uiState.value.pendingSyncCount}")

        log("step 4 open the vault while still sealed")
        compose.onNodeWithTag("home_vault_button").performClick()
        compose.waitUntil(30_000) { runCatching { compose.onNodeWithTag("vault_card_$messageId").assertIsDisplayed() }.isSuccess }
        shot("voice-1-sealed.png")
        log("status while sealed: ${vm.uiState.value.messages.first { it.id == messageId }.status}")

        log("step 5 wait for the opening time")
        compose.waitUntil(240_000) {
            vm.uiState.value.messages.any { it.id == messageId && it.status == DeliveryStatus.DELIVERED }
        }
        log("delivered locally")
        compose.waitForIdle()
        shot("voice-2-delivered.png")

        log("step 6 the voice player is on the card but still covered by the foil")
        compose.onNodeWithTag("vault_voice_play_$messageId").assertIsDisplayed()
        compose.onNodeWithTag("vault_voice_play_$messageId").assertIsNotEnabled()

        log("step 7 scratch the foil")
        repeat(12) { round ->
            val y = 8f + round * 6f
            runCatching {
                compose.onNodeWithTag("vault_gold_foil_$messageId").performTouchInput {
                    swipe(start = Offset(4f, y), end = Offset(width - 4f, y + 3f), durationMillis = 120)
                }
            }
        }
        compose.waitUntil(20_000) {
            runCatching { compose.onNodeWithTag("vault_voice_play_$messageId").assertIsEnabled() }.isSuccess
        }
        shot("voice-3-revealed.png")

        log("step 8 fetch the audio through the app's own openVoice")
        val bytes = runCatching { runBlocking { vm.openVoice(messageId) } }
        log("openVoice result: ${bytes.exceptionOrNull()?.let { it::class.java.simpleName + ": " + it.message } ?: "ok"}")
        val audio = bytes.getOrNull()
        if (audio != null) {
            log("openVoice bytes=${audio.size} head=${audio.take(12).joinToString(" ") { (it.toInt() and 0xFF).toString(16) }}")
            val mp = MediaPlayer()
            val played = runCatching {
                mp.setDataSource(BytesSource(audio))
                mp.setOnErrorListener { _, what, extra -> log("MediaPlayer onError what=$what extra=$extra"); true }
                mp.setOnPreparedListener { log("MediaPlayer prepared, duration=${it.duration}") }
                mp.prepare()
                mp.start()
                Thread.sleep(1_200)
                val pos = mp.currentPosition
                log("MediaPlayer position after 1.2s = $pos, playing=${mp.isPlaying}")
                pos > 0
            }
            log("direct MediaPlayer playback ok=$played err=${played.exceptionOrNull()?.message}")
            runCatching { mp.release() }
        } else {
            log("openVoice returned nothing")
        }

        log("step 9 play it from the card")
        compose.onNodeWithTag("vault_voice_play_$messageId").performClick()
        val playing = runCatching {
            compose.waitUntil(45_000) {
                runCatching { compose.onNodeWithContentDescription("Pause").assertIsDisplayed() }.isSuccess
            }
            true
        }.getOrElse { false }
        log("card playback started=$playing")
        shot("voice-4-playing.png")
        val notice = runCatching {
            compose.onAllNodesWithTag("vault_status_notice").fetchSemanticsNodes().size
        }.getOrDefault(0)
        log("status notice nodes=$notice")
        Thread.sleep(2_500)
        shot("voice-5-after-2s.png")

        log("step 10 clean up the capsule")
        compose.activityRule.scenario.onActivity { vm.deleteMessage(messageId, "") }
        assertTrue("the capsule should reach the player", playing)
    }
}
