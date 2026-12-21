package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.core.audio.FmVoiceRecorder
import com.example.core.localization.LocalAppStrings
import com.example.ui.components.FmAtmosphericBackdrop
import com.example.ui.components.FmPillInputBar
import com.example.ui.components.GoldenRainCascadeOverlay
import com.example.ui.components.VoiceCapturePhase
import com.example.ui.components.formatVoiceDuration
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmIcons
import kotlinx.coroutines.delay
import java.io.File

/**
 * Clean single starting screen:
 * - Pure matte obsidian backdrop (tapping empty area dismisses keyboard)
 * - Calm slow-motion crystalline Golden Rain falling to mid-screen
 * - Quiet Settings gear button at the top-end corner
 * - Editable gold-trimmed bottom send pill rectangle with:
 *   - Animated shiny liquid gold paper plane (toggles to shiny gold mic when empty)
 *   - WhatsApp-style hold-to-record + slide-up-to-lock + slide-to-cancel using real MediaRecorder
 */
@Composable
fun HomeScreen(
    onSettingsClick: () -> Unit = {},
    onSendMessage: (String) -> Unit = {},
    onVoiceRecorded: (File, Long) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val focusManager = LocalFocusManager.current

    var draftText by rememberSaveable { mutableStateOf("") }
    var voicePhase by remember { mutableStateOf(VoiceCapturePhase.IDLE) }
    var voiceElapsedMs by remember { mutableLongStateOf(0L) }
    val voiceAmplitudes = remember { mutableStateListOf<Float>() }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val voiceRecorder = remember(context) { FmVoiceRecorder(context.applicationContext) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            statusNotice = strings.voicePermissionShort
        }
    }

    DisposableEffect(voiceRecorder) {
        onDispose {
            voiceRecorder.cancelAndDelete()
        }
    }

    // Live timer + real microphone amplitude polling during active recording
    LaunchedEffect(voicePhase) {
        if (voicePhase == VoiceCapturePhase.HOLDING || voicePhase == VoiceCapturePhase.LOCKED) {
            var lastTick = System.currentTimeMillis()
            while (voicePhase == VoiceCapturePhase.HOLDING || voicePhase == VoiceCapturePhase.LOCKED) {
                delay(75L)
                val now = System.currentTimeMillis()
                voiceElapsedMs += (now - lastTick).coerceAtLeast(0L)
                lastTick = now

                val amp = voiceRecorder.readAmplitude()
                voiceAmplitudes.add(amp)
                if (voiceAmplitudes.size > 22) {
                    voiceAmplitudes.removeAt(0)
                }
            }
        }
    }

    // Auto-dismiss transient status notice cleanly
    LaunchedEffect(statusNotice) {
        if (statusNotice != null) {
            delay(2600L)
            statusNotice = null
        }
    }

    fun startRealRecording(): Boolean {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return false
        }

        focusManager.clearFocus()
        val started = voiceRecorder.start()
        if (started) {
            voiceElapsedMs = 0L
            voiceAmplitudes.clear()
            voicePhase = VoiceCapturePhase.HOLDING
            statusNotice = null
            return true
        }
        statusNotice = strings.voiceMicUnavailable
        return false
    }

    fun cancelRecording() {
        voiceRecorder.cancelAndDelete()
        voicePhase = VoiceCapturePhase.IDLE
        voiceElapsedMs = 0L
        voiceAmplitudes.clear()
    }

    fun finishAndSaveRecording(minDurationMs: Long = 800L) {
        val duration = voiceElapsedMs
        if (duration < minDurationMs) {
            cancelRecording()
            return
        }
        val file = voiceRecorder.stopAndKeep()
        voicePhase = VoiceCapturePhase.IDLE
        voiceElapsedMs = 0L
        voiceAmplitudes.clear()
        if (file != null) {
            onVoiceRecorded(file, duration)
            statusNotice = "${strings.voiceSavedStatus} • ${formatVoiceDuration(duration)}"
        }
    }

    FmAtmosphericBackdrop(strongLightBeam = true) {
        // Silky crystalline Golden Rain constrained strictly to the upper half (halves GPU raster area)
        GoldenRainCascadeOverlay(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.52f),
            enabled = true,
            maxHeightFraction = 0.96f
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { focusManager.clearFocus() }
                )
        ) {
            // Top-end settings gear button
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("home_settings_button")
            ) {
                Icon(
                    imageVector = FmIcons.Settings,
                    contentDescription = strings.settingsTitle,
                    tint = FmColors.TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Bottom area: subtle transient voice status pill + editable/recordable gold pill bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedVisibility(
                    visible = statusNotice != null && voicePhase == VoiceCapturePhase.IDLE,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 })
                ) {
                    statusNotice?.let { notice ->
                        Box(
                            modifier = Modifier
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0xFF17140F).copy(alpha = 0.94f))
                                .border(
                                    width = 1.dp,
                                    color = FmColors.GoldPrimary.copy(alpha = 0.42f),
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("voice_status_notice")
                        ) {
                            Text(
                                text = notice,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = 0.2.sp
                                ),
                                color = FmColors.GoldLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                FmPillInputBar(
                    value = draftText,
                    onValueChange = { draftText = it },
                    placeholder = strings.newMessage,
                    onSendClick = {
                        val trimmed = draftText.trim()
                        if (trimmed.isNotEmpty()) {
                            onSendMessage(trimmed)
                            draftText = ""
                            focusManager.clearFocus()
                        }
                    },
                    voicePhase = voicePhase,
                    voiceElapsedMs = voiceElapsedMs,
                    voiceAmplitudes = voiceAmplitudes,
                    onVoiceHoldStart = { startRealRecording() },
                    onVoiceLock = {
                        if (voicePhase == VoiceCapturePhase.HOLDING) {
                            voicePhase = VoiceCapturePhase.LOCKED
                        }
                    },
                    onVoiceCancel = { cancelRecording() },
                    onVoiceReleaseFinish = { finishAndSaveRecording(minDurationMs = 800L) },
                    onVoiceSendClick = { finishAndSaveRecording(minDurationMs = 300L) },
                    onVoiceDeleteClick = { cancelRecording() },
                    onVoiceTogglePauseClick = {
                        if (voicePhase == VoiceCapturePhase.LOCKED) {
                            if (voiceRecorder.pause()) {
                                voicePhase = VoiceCapturePhase.PAUSED
                            }
                        } else if (voicePhase == VoiceCapturePhase.PAUSED) {
                            if (voiceRecorder.resume()) {
                                voicePhase = VoiceCapturePhase.LOCKED
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp),
                    inputTestTag = "bottom_send_input",
                    sendTestTag = "bottom_send_pill"
                )
            }
        }
    }
}
