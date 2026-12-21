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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.core.util.DateUtils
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
import java.util.Calendar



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
    onSendMessage: (String, Long) -> Unit = { _, _ -> },
    onVoiceRecorded: (File, Long, Long) -> Unit = { _, _, _ -> },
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

    fun finishAndSaveRecording(minDurationMs: Long = 800L, deliveryAtMillis: Long) {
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
                onVoiceRecorded(file, duration, deliveryAtMillis)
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

                var showSchedulePicker by rememberSaveable { mutableStateOf(false) }
                val defaultFutureCal = remember { Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 30) } }
                var targetYear by rememberSaveable { mutableIntStateOf(defaultFutureCal.get(Calendar.YEAR)) }
                var targetMonth by rememberSaveable { mutableIntStateOf(defaultFutureCal.get(Calendar.MONTH) + 1) }
                var targetDay by rememberSaveable { mutableIntStateOf(defaultFutureCal.get(Calendar.DAY_OF_MONTH)) }
                var targetHour by rememberSaveable { mutableIntStateOf(defaultFutureCal.get(Calendar.HOUR_OF_DAY)) }
                var targetMinute by rememberSaveable { mutableIntStateOf(defaultFutureCal.get(Calendar.MINUTE)) }

                val deliveryAtMillis = remember(targetYear, targetMonth, targetDay, targetHour, targetMinute) {
                    DateUtils.combineDateAndTime(targetYear, targetMonth - 1, targetDay, targetHour, targetMinute)
                }
                val daysRemainingCount = DateUtils.daysUntil(deliveryAtMillis)

                AnimatedVisibility(
                    visible = (draftText.isNotBlank() || voicePhase != VoiceCapturePhase.IDLE) && !showSchedulePicker,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 })
                ) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(palette.surfaceElevated.copy(alpha = 0.95f))
                            .border(
                                width = 1.dp,
                                color = palette.accentBorder.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable { showSchedulePicker = true }
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                            .testTag("schedule_preview_pill")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = com.example.ui.theme.FmIcons.Calendar,
                                contentDescription = null,
                                tint = palette.accentPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = strings.deliveryDateLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                                Text(
                                    text = "${DateUtils.formatDate(deliveryAtMillis, strings)} • ${DateUtils.formatTime(deliveryAtMillis)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                    color = palette.accentLight
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showSchedulePicker,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 })
                ) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 12.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(palette.surfaceElevated.copy(alpha = 0.97f))
                            .border(
                                width = 1.2.dp,
                                color = palette.accentPrimary,
                                shape = RoundedCornerShape(22.dp)
                            )
                            .padding(16.dp)
                            .testTag("schedule_picker_panel")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = strings.deliveryDateLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )

                            // Quick preset pills
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(7L to "7d", 30L to "30d", 90L to "3m", 365L to "1y").forEach { (days, label) ->
                                    val isSelected = daysRemainingCount == days
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isSelected) palette.accentContainer else palette.surfaceMuted)
                                            .border(
                                                width = 1.dp,
                                                color = if (isSelected) palette.accentPrimary else palette.divider,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, days.toInt()) }
                                                targetYear = c.get(Calendar.YEAR)
                                                targetMonth = c.get(Calendar.MONTH) + 1
                                                targetDay = c.get(Calendar.DAY_OF_MONTH)
                                                targetHour = c.get(Calendar.HOUR_OF_DAY)
                                                targetMinute = c.get(Calendar.MINUTE)
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isSelected) palette.accentLight else palette.textSecondary
                                        )
                                    }
                                }
                            }

                            // Manual Date & Time adjustment steppers (Year, Month, Day, Time)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.surfaceMuted.copy(alpha = 0.6f))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Year
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(text = "Year", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                        IconButton(onClick = { targetYear = (targetYear - 1).coerceAtLeast(Calendar.getInstance().get(Calendar.YEAR)) }, modifier = Modifier.size(30.dp)) {
                                            Text("-", color = palette.accentPrimary, style = MaterialTheme.typography.titleSmall)
                                        }
                                        Text(text = "$targetYear", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                                        IconButton(onClick = { targetYear += 1 }, modifier = Modifier.size(30.dp)) {
                                            Text("+", color = palette.accentPrimary, style = MaterialTheme.typography.titleSmall)
                                        }
                                    }
                                    // Month
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(text = "Month", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                        IconButton(onClick = { targetMonth = if (targetMonth > 1) targetMonth - 1 else 12 }, modifier = Modifier.size(30.dp)) {
                                            Text("-", color = palette.accentPrimary, style = MaterialTheme.typography.titleSmall)
                                        }
                                        val mName = strings.months.getOrNull(targetMonth - 1)?.take(3) ?: "$targetMonth"
                                        Text(text = mName, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                                        IconButton(onClick = { targetMonth = if (targetMonth < 12) targetMonth + 1 else 1 }, modifier = Modifier.size(30.dp)) {
                                            Text("+", color = palette.accentPrimary, style = MaterialTheme.typography.titleSmall)
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Day
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(text = "Day", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                        IconButton(onClick = { targetDay = (targetDay - 1).coerceAtLeast(1) }, modifier = Modifier.size(30.dp)) {
                                            Text("-", color = palette.accentPrimary, style = MaterialTheme.typography.titleSmall)
                                        }
                                        Text(text = "%02d".format(targetDay), style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                                        IconButton(onClick = { targetDay = (targetDay + 1).coerceAtMost(31) }, modifier = Modifier.size(30.dp)) {
                                            Text("+", color = palette.accentPrimary, style = MaterialTheme.typography.titleSmall)
                                        }
                                    }
                                    // Time (Hour:Minute)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(text = "Time", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                        IconButton(onClick = {
                                            if (targetMinute >= 15) targetMinute -= 15
                                            else { targetMinute = 45; targetHour = if (targetHour > 0) targetHour - 1 else 23 }
                                        }, modifier = Modifier.size(30.dp)) {
                                            Text("-", color = palette.accentPrimary, style = MaterialTheme.typography.titleSmall)
                                        }
                                        Text(text = "%02d:%02d".format(targetHour, targetMinute), style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                                        IconButton(onClick = {
                                            if (targetMinute <= 45) targetMinute += 15
                                            else { targetMinute = 0; targetHour = if (targetHour < 23) targetHour + 1 else 0 }
                                        }, modifier = Modifier.size(30.dp)) {
                                            Text("+", color = palette.accentPrimary, style = MaterialTheme.typography.titleSmall)
                                        }
                                    }
                                }
                            }

                            TextButton(
                                onClick = { showSchedulePicker = false }
                            ) {
                                Text(
                                    text = strings.confirm,
                                    color = palette.accentPrimary,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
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
                            onSendMessage(trimmed, deliveryAtMillis)
                            draftText = ""
                            showSchedulePicker = false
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
                    onVoiceReleaseFinish = { finishAndSaveRecording(minDurationMs = 800L, deliveryAtMillis = deliveryAtMillis) },
                    onVoiceSendClick = { finishAndSaveRecording(minDurationMs = 300L, deliveryAtMillis = deliveryAtMillis) },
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
