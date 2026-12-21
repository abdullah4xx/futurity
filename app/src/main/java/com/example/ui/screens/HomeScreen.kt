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
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.data.model.RainIntensity
import com.example.ui.components.FmAtmosphericBackdrop
import com.example.ui.components.FmPillInputBar
import com.example.ui.components.FmShinyGoldStarburstIcon
import com.example.ui.components.GoldenRainCascadeOverlay
import com.example.ui.components.VoiceCapturePhase
import com.example.ui.components.formatVoiceDuration
import com.example.ui.theme.LocalFmPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    onVoiceRecorded: (File, Long) -> Unit = { _, _ -> },
    goldenRainEnabled: Boolean = true,
    rainIntensity: RainIntensity = RainIntensity.BALANCED
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val focusManager = LocalFocusManager.current
    val palette = LocalFmPalette.current

    var draftText by rememberSaveable { mutableStateOf("") }
    var voicePhase by remember { mutableStateOf(VoiceCapturePhase.IDLE) }
    var voiceElapsedMs by remember { mutableLongStateOf(0L) }
    val voiceAmplitudes = remember { mutableStateListOf<Float>() }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    var voiceSessionToken by remember { mutableLongStateOf(0L) }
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

    // Live timer + real microphone amplitude polling during active recording (IO-backed)
    LaunchedEffect(voicePhase) {
        if (voicePhase == VoiceCapturePhase.HOLDING || voicePhase == VoiceCapturePhase.LOCKED) {
            var lastTick = System.currentTimeMillis()
            while (voicePhase == VoiceCapturePhase.HOLDING || voicePhase == VoiceCapturePhase.LOCKED) {
                delay(75L)
                val now = System.currentTimeMillis()
                voiceElapsedMs += (now - lastTick).coerceAtLeast(0L)
                lastTick = now

                val amp = withContext(Dispatchers.IO) { voiceRecorder.readAmplitude() }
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
        val token = ++voiceSessionToken
        voiceElapsedMs = 0L
        voiceAmplitudes.clear()
        voicePhase = VoiceCapturePhase.HOLDING
        statusNotice = null

        scope.launch {
            val started = withContext(Dispatchers.IO) { voiceRecorder.start() }
            if (token != voiceSessionToken || voicePhase == VoiceCapturePhase.IDLE) {
                if (started) {
                    withContext(Dispatchers.IO) { voiceRecorder.cancelAndDelete() }
                }
            } else if (!started) {
                voicePhase = VoiceCapturePhase.IDLE
                statusNotice = strings.voiceMicUnavailable
            }
        }
        return true
    }

    fun cancelRecording() {
        voiceSessionToken++
        voicePhase = VoiceCapturePhase.IDLE
        voiceElapsedMs = 0L
        voiceAmplitudes.clear()
        scope.launch(Dispatchers.IO) {
            voiceRecorder.cancelAndDelete()
        }
    }

    fun finishAndSaveRecording(minDurationMs: Long = 800L) {
        val duration = voiceElapsedMs
        if (duration < minDurationMs) {
            cancelRecording()
            return
        }
        voiceSessionToken++
        voicePhase = VoiceCapturePhase.IDLE
        voiceElapsedMs = 0L
        voiceAmplitudes.clear()
        scope.launch {
            val file = withContext(Dispatchers.IO) { voiceRecorder.stopAndKeep() }
            if (file != null) {
                onVoiceRecorded(file, duration)
                statusNotice = "${strings.voiceSavedStatus} • ${formatVoiceDuration(duration)}"
            }
        }
    }

    FmAtmosphericBackdrop(strongLightBeam = true) {
        // Silky crystalline Golden Rain constrained strictly to the upper half (halves GPU raster area)
        GoldenRainCascadeOverlay(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.52f),
            enabled = goldenRainEnabled,
            maxHeightFraction = 0.96f,
            intensity = rainIntensity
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
            // Top-end golden starburst settings button
            val settingsInteraction = remember { MutableInteractionSource() }
            val settingsPressed by settingsInteraction.collectIsPressedAsState()
            IconButton(
                onClick = onSettingsClick,
                interactionSource = settingsInteraction,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("home_settings_button")
            ) {
                FmShinyGoldStarburstIcon(
                    iconSize = 25.dp,
                    pressed = settingsPressed,
                    contentDescription = strings.settingsTitle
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
                                .background(palette.surfaceElevated.copy(alpha = 0.94f))
                                .border(
                                    width = 1.dp,
                                    color = palette.accentPrimary.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("voice_status_notice")
                        ) {
                            Text(
                                text = notice,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = 0.2.sp
                                ),
                                color = palette.accentLight,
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
                    voiceElapsedMsProvider = { voiceElapsedMs },
                    voiceAmplitudesProvider = { voiceAmplitudes },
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
