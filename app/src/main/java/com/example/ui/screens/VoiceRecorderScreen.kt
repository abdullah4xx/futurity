package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.core.util.DateUtils
import com.example.data.model.RainIntensity
import com.example.ui.components.FmCard
import com.example.ui.components.FmConfirmDialog
import com.example.ui.components.FmDateTimePickerDialog
import com.example.ui.components.FmNoticeBanner
import com.example.ui.components.FmPrimaryButton
import com.example.ui.components.FmSecondaryButton
import com.example.ui.components.FmSectionDivider
import com.example.ui.components.FmTextField
import com.example.ui.components.FmTopBar
import com.example.ui.components.GoldenRainMode
import com.example.ui.components.GoldenRainOverlay
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmSpacing
import kotlinx.coroutines.delay
import java.io.File
import kotlin.random.Random

private enum class RecorderPhase {
    IDLE, RECORDING, PAUSED, PREVIEW, SAVED
}

@Composable
fun VoiceRecorderScreen(
    defaultDateMillis: Long,
    goldenRainEnabled: Boolean,
    intensity: RainIntensity,
    onSave: (title: String, durationSeconds: Int, localFilePath: String?, isSimulated: Boolean, peaks: List<Float>, deliveryAtMillis: Long) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val reducedMotion = LocalReducedMotion.current

    var phase by remember { mutableStateOf(RecorderPhase.IDLE) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var isSimulated by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }
    var recordingFilePath by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var deliveryAtMillis by remember { mutableLongStateOf(defaultDateMillis) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var previewProgress by remember { mutableFloatStateOf(0f) }

    val peaks = remember { mutableStateListOf<Float>() }
    var recorderRef by remember { mutableStateOf<MediaRecorder?>(null) }
    var playerRef by remember { mutableStateOf<MediaPlayer?>(null) }

    fun releaseRecorder() {
        runCatching {
            recorderRef?.stop()
        }
        runCatching {
            recorderRef?.release()
        }
        recorderRef = null
    }

    fun releasePlayer() {
        runCatching { playerRef?.stop() }
        runCatching { playerRef?.release() }
        playerRef = null
        isPreviewPlaying = false
    }

    DisposableEffect(Unit) {
        onDispose {
            releaseRecorder()
            releasePlayer()
        }
    }

    fun startRecordingInternal(simulated: Boolean) {
        releasePlayer()
        isPreviewPlaying = false
        previewProgress = 0f
        peaks.clear()
        elapsedSeconds = 0
        isSimulated = simulated

        if (!simulated) {
            val outFile = File(context.cacheDir, "futureme_voice_${System.currentTimeMillis()}.m4a")
            val started = runCatching {
                val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    MediaRecorder(context)
                } else {
                    @Suppress("DEPRECATION")
                    MediaRecorder()
                }
                rec.setAudioSource(MediaRecorder.AudioSource.MIC)
                rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                rec.setOutputFile(outFile.absolutePath)
                rec.prepare()
                rec.start()
                recorderRef = rec
                recordingFilePath = outFile.absolutePath
            }.isSuccess

            if (!started) {
                isSimulated = true
                recordingFilePath = null
            }
        } else {
            recordingFilePath = null
        }
        phase = RecorderPhase.RECORDING
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDenied = false
            startRecordingInternal(simulated = false)
        } else {
            permissionDenied = true
        }
    }

    // Recording timer & waveform sampler
    LaunchedEffect(phase, isSimulated) {
        while (phase == RecorderPhase.RECORDING) {
            delay(250)
            val amp = if (!isSimulated && recorderRef != null) {
                runCatching {
                    ((recorderRef?.maxAmplitude ?: 0) / 32767f).coerceIn(0.14f, 1f)
                }.getOrDefault(0.25f)
            } else {
                0.18f + Random.nextFloat() * 0.72f
            }
            peaks.add(amp)
            if (peaks.size > 40) peaks.removeAt(0)
        }
    }
    LaunchedEffect(phase) {
        while (phase == RecorderPhase.RECORDING) {
            delay(1000)
            elapsedSeconds += 1
        }
    }

    // Preview playback loop
    LaunchedEffect(isPreviewPlaying, recordingFilePath, isSimulated) {
        if (isPreviewPlaying) {
            if (!isSimulated && !recordingFilePath.isNullOrBlank()) {
                val ok = runCatching {
                    val p = playerRef ?: MediaPlayer().apply {
                        setDataSource(recordingFilePath)
                        prepare()
                        playerRef = this
                    }
                    p.start()
                    while (isPreviewPlaying && p.isPlaying) {
                        previewProgress = (p.currentPosition.toFloat() / p.duration.coerceAtLeast(1)).coerceIn(0f, 1f)
                        delay(80)
                    }
                    if (!p.isPlaying) {
                        isPreviewPlaying = false
                        previewProgress = 0f
                    }
                }.isSuccess
                if (!ok) isPreviewPlaying = false
            } else {
                val dur = elapsedSeconds.coerceAtLeast(1)
                val step = 0.1f / dur
                while (isPreviewPlaying && previewProgress < 1f) {
                    delay(100)
                    previewProgress = (previewProgress + step).coerceAtMost(1f)
                }
                if (previewProgress >= 1f) {
                    isPreviewPlaying = false
                    previewProgress = 0f
                }
            }
        } else {
            runCatching { if (playerRef?.isPlaying == true) playerRef?.pause() }
        }
    }

    val handleBack: () -> Unit = {
        when (phase) {
            RecorderPhase.IDLE, RecorderPhase.SAVED -> onBack()
            else -> showDiscardConfirm = true
        }
    }

    BackHandler(enabled = true) { handleBack() }

    val pulseTransition = rememberInfiniteTransition(label = "mic_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (phase == RecorderPhase.RECORDING && !reducedMotion) 1.12f else 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse_scale"
    )

    if (phase == RecorderPhase.SAVED) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(FmColors.BackgroundPrimary),
            contentAlignment = Alignment.Center
        ) {
            GoldenRainOverlay(
                modifier = Modifier.fillMaxSize(),
                mode = GoldenRainMode.SAVE,
                enabled = goldenRainEnabled,
                intensity = intensity,
                burstKey = 2
            )
            Column(
                modifier = Modifier
                    .padding(horizontal = FmSpacing.Xl)
                    .widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(FmColors.GoldContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(FmIcons.Check, contentDescription = null, tint = FmColors.GoldPrimary, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.height(FmSpacing.Lg))
                Text(strings.voiceSavedStatus, style = MaterialTheme.typography.displayMedium, color = FmColors.TextPrimary, textAlign = TextAlign.Center)
                Spacer(Modifier.height(FmSpacing.Xs))
                Text(
                    strings.savedSuccessBody(DateUtils.formatDate(deliveryAtMillis, strings)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = FmColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(FmSpacing.Xl))
                FmPrimaryButton(
                    text = strings.returnHome,
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "voice_return_home"
                )
            }
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.BackgroundPrimary)
    ) {
        // Subtle recording-mode Golden Rain around microphone while recording
        GoldenRainOverlay(
            modifier = Modifier.fillMaxSize(),
            mode = GoldenRainMode.RECORDING,
            enabled = goldenRainEnabled,
            active = phase == RecorderPhase.RECORDING,
            intensity = intensity
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FmTopBar(title = strings.voiceTitle, onBack = handleBack)
            FmSectionDivider()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = FmSpacing.ScreenHorizontal, vertical = FmSpacing.Lg),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Honest status banner
                when {
                    permissionDenied -> {
                        FmNoticeBanner(
                            text = strings.voicePermissionDenied,
                            icon = FmIcons.Mic,
                            accentColor = FmColors.Error
                        )
                        Spacer(Modifier.height(FmSpacing.Sm))
                        Row(horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)) {
                            FmSecondaryButton(
                                text = strings.voiceGrantPermission,
                                onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                goldOutline = true,
                                modifier = Modifier.weight(1f)
                            )
                            FmPrimaryButton(
                                text = strings.voiceUseSimulated,
                                onClick = {
                                    permissionDenied = false
                                    startRecordingInternal(simulated = true)
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "voice_use_simulated_button"
                            )
                        }
                    }
                    isSimulated && phase != RecorderPhase.IDLE -> {
                        FmNoticeBanner(text = strings.voiceSimulatedBanner, icon = FmIcons.Waveform)
                    }
                    !isSimulated && phase != RecorderPhase.IDLE -> {
                        FmNoticeBanner(text = strings.voiceRealBanner, icon = FmIcons.Mic, accentColor = FmColors.Success)
                    }
                }

                Spacer(Modifier.height(FmSpacing.Xl))

                // Status text
                Text(
                    text = when (phase) {
                        RecorderPhase.IDLE -> strings.voiceIdleStatus
                        RecorderPhase.RECORDING -> strings.voiceRecordingStatus
                        RecorderPhase.PAUSED -> strings.voicePausedStatus
                        RecorderPhase.PREVIEW -> strings.voicePreviewStatus
                        RecorderPhase.SAVED -> strings.voiceSavedStatus
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (phase == RecorderPhase.RECORDING) FmColors.GoldPrimary else FmColors.TextSecondary
                )

                Spacer(Modifier.height(FmSpacing.Sm))

                // Timer
                Text(
                    text = DateUtils.formatDuration(elapsedSeconds),
                    style = MaterialTheme.typography.displayLarge,
                    color = FmColors.TextPrimary
                )

                Spacer(Modifier.height(FmSpacing.Xl))

                // Central microphone orb
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(164.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(144.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(
                                if (phase == RecorderPhase.RECORDING) FmColors.GoldContainer
                                else FmColors.BackgroundSecondary
                            )
                            .border(
                                1.dp,
                                if (phase == RecorderPhase.RECORDING) FmColors.GoldBorder else FmColors.Divider,
                                CircleShape
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(
                                if (phase == RecorderPhase.RECORDING) FmColors.GoldPrimary else FmColors.SurfaceElevated
                            )
                            .border(
                                1.dp,
                                if (phase == RecorderPhase.RECORDING) FmColors.GoldLight else FmColors.GoldBorder,
                                CircleShape
                            )
                            .clickable(enabled = phase == RecorderPhase.IDLE || phase == RecorderPhase.PREVIEW) {
                                if (phase == RecorderPhase.IDLE) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) startRecordingInternal(simulated = false)
                                    else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    isPreviewPlaying = !isPreviewPlaying
                                }
                            }
                            .testTag("voice_main_orb"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                phase == RecorderPhase.PREVIEW && isPreviewPlaying -> FmIcons.Pause
                                phase == RecorderPhase.PREVIEW -> FmIcons.Play
                                phase == RecorderPhase.RECORDING -> FmIcons.MicFilled
                                else -> FmIcons.Mic
                            },
                            contentDescription = strings.voiceStart,
                            tint = if (phase == RecorderPhase.RECORDING) FmColors.OnGold else FmColors.GoldPrimary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                Spacer(Modifier.height(FmSpacing.Lg))

                // Audio waveform visualizer
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    val bars = if (peaks.isNotEmpty()) peaks.toList() else List(32) { 0.14f }
                    val count = bars.size.coerceAtLeast(1)
                    val gap = 4.dp.toPx()
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2.dp.toPx())
                    bars.forEachIndexed { idx, amp ->
                        val ratio = idx.toFloat() / count
                        val h = amp.coerceIn(0.1f, 1f) * size.height
                        val color = when {
                            phase == RecorderPhase.RECORDING -> FmColors.GoldPrimary
                            phase == RecorderPhase.PREVIEW && ratio <= previewProgress -> FmColors.GoldLight
                            else -> FmColors.Divider
                        }
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(idx * (barW + gap), (size.height - h) / 2f),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }
                }

                Spacer(Modifier.height(FmSpacing.Xl))

                // State-specific controls
                when (phase) {
                    RecorderPhase.IDLE -> {
                        FmPrimaryButton(
                            text = strings.voiceStart,
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) startRecordingInternal(simulated = false)
                                else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            leadingIcon = FmIcons.Mic,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "voice_start_button"
                        )
                        Spacer(Modifier.height(FmSpacing.Sm))
                        FmSecondaryButton(
                            text = strings.voiceUseSimulated,
                            onClick = { startRecordingInternal(simulated = true) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "voice_demo_button"
                        )
                    }
                    RecorderPhase.RECORDING -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
                        ) {
                            FmSecondaryButton(
                                text = strings.voicePause,
                                onClick = {
                                    runCatching { recorderRef?.pause() }
                                    phase = RecorderPhase.PAUSED
                                },
                                leadingIcon = FmIcons.Pause,
                                modifier = Modifier.weight(1f),
                                testTag = "voice_pause_button"
                            )
                            FmPrimaryButton(
                                text = strings.voiceStop,
                                onClick = {
                                    releaseRecorder()
                                    phase = RecorderPhase.PREVIEW
                                },
                                leadingIcon = FmIcons.Stop,
                                modifier = Modifier.weight(1f),
                                testTag = "voice_stop_button"
                            )
                        }
                    }
                    RecorderPhase.PAUSED -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
                        ) {
                            FmSecondaryButton(
                                text = strings.voiceResume,
                                onClick = {
                                    runCatching { recorderRef?.resume() }
                                    phase = RecorderPhase.RECORDING
                                },
                                leadingIcon = FmIcons.Mic,
                                goldOutline = true,
                                modifier = Modifier.weight(1f),
                                testTag = "voice_resume_button"
                            )
                            FmPrimaryButton(
                                text = strings.voiceStop,
                                onClick = {
                                    releaseRecorder()
                                    phase = RecorderPhase.PREVIEW
                                },
                                leadingIcon = FmIcons.Stop,
                                modifier = Modifier.weight(1f),
                                testTag = "voice_stop_button"
                            )
                        }
                    }
                    RecorderPhase.PREVIEW -> {
                        FmTextField(
                            value = title,
                            onValueChange = { if (it.length <= 80) title = it },
                            label = strings.messageTitleLabel,
                            placeholder = strings.voiceTitlePlaceholder,
                            testTag = "voice_title_input"
                        )
                        Spacer(Modifier.height(FmSpacing.Md))
                        FmCard(
                            onClick = { showDatePicker = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(FmIcons.Calendar, contentDescription = null, tint = FmColors.GoldPrimary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(FmSpacing.Sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(strings.deliveryDateLabel, style = MaterialTheme.typography.labelSmall, color = FmColors.TextMuted)
                                    Text(
                                        DateUtils.formatDate(deliveryAtMillis, strings),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = FmColors.TextPrimary
                                    )
                                }
                                Icon(FmIcons.ChevronRight, contentDescription = null, tint = FmColors.TextMuted)
                            }
                        }
                        Spacer(Modifier.height(FmSpacing.Lg))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
                        ) {
                            FmSecondaryButton(
                                text = strings.delete,
                                onClick = { showDiscardConfirm = true },
                                leadingIcon = FmIcons.Delete,
                                modifier = Modifier.weight(1f),
                                testTag = "voice_delete_button"
                            )
                            FmPrimaryButton(
                                text = strings.voiceSave,
                                onClick = {
                                    releasePlayer()
                                    val savedPeaks = if (peaks.isEmpty()) List(24) { 0.35f } else peaks.toList()
                                    onSave(title, elapsedSeconds.coerceAtLeast(1), recordingFilePath, isSimulated, savedPeaks, deliveryAtMillis)
                                    phase = RecorderPhase.SAVED
                                },
                                leadingIcon = FmIcons.Check,
                                modifier = Modifier.weight(1.3f),
                                testTag = "voice_save_button"
                            )
                        }
                    }
                    RecorderPhase.SAVED -> Unit
                }
            }
        }
    }

    if (showDatePicker) {
        FmDateTimePickerDialog(
            initialMillis = deliveryAtMillis,
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                deliveryAtMillis = picked
                showDatePicker = false
            }
        )
    }

    if (showDiscardConfirm) {
        FmConfirmDialog(
            title = strings.voiceDeleteConfirmTitle,
            body = strings.voiceDeleteConfirmBody,
            confirmText = strings.discard,
            dismissText = strings.cancel,
            destructive = true,
            onConfirm = {
                showDiscardConfirm = false
                releaseRecorder()
                releasePlayer()
                recordingFilePath?.let { runCatching { File(it).delete() } }
                onBack()
            },
            onDismiss = { showDiscardConfirm = false }
        )
    }
}
