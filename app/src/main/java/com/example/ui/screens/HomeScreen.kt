package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.core.audio.FmVoiceRecorder
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.util.DateUtils
import com.example.data.model.RainIntensity
import com.example.ui.components.FmAtmosphericBackdrop
import com.example.ui.components.FmPillInputBar
import com.example.ui.components.FmShinyGoldStarburstIcon
import com.example.ui.components.FmShinyGoldVaultIcon
import com.example.ui.components.GoldenRainCascadeOverlay
import com.example.ui.components.VoiceCapturePhase
import com.example.ui.components.formatVoiceDuration
import androidx.compose.ui.text.font.FontFamily
import com.example.ui.theme.ArefRuqaaFamily
import com.example.ui.theme.CaveatFamily
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmMotion
import com.example.ui.theme.IbmPlexArabicFamily
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalFmPalette
import com.example.ui.theme.LocalUseSystemFont
import com.example.ui.theme.appDisplayFontFamily
import com.example.ui.theme.appSupportingFontFamily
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
    onVaultClick: () -> Unit = {},
    sealedCount: Int = 0,
    nextLetterTitle: String? = null,
    nextLetterAtMillis: Long? = null,
    onSendMessage: (String, Long, (Boolean) -> Unit) -> Unit = { _, _, done -> done(false) },
    onVoiceRecorded: (File, Long, Long, (Boolean) -> Unit) -> Unit = { _, _, _, done -> done(false) },
    goldenRainEnabled: Boolean = true,
    rainIntensity: RainIntensity = RainIntensity.BALANCED
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val focusManager = LocalFocusManager.current
    val palette = LocalFmPalette.current
    val isAr = LocalAppLanguage.current == AppLanguage.AR

    var draftText by rememberSaveable { mutableStateOf("") }
    var showSchedulePicker by rememberSaveable { mutableStateOf(false) }
    var pendingVoiceFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingVoiceDurationMs by rememberSaveable { mutableLongStateOf(0L) }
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

    fun discardPendingVoice() {
        val path = pendingVoiceFilePath
        pendingVoiceFilePath = null
        pendingVoiceDurationMs = 0L
        if (!path.isNullOrBlank()) {
            scope.launch(Dispatchers.IO) {
                runCatching { File(path).delete() }
            }
        }
    }

    fun stageRecordingForScheduling(minDurationMs: Long = 800L) {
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
                discardPendingVoice()
                pendingVoiceFilePath = file.absolutePath
                pendingVoiceDurationMs = duration
                showSchedulePicker = true
                focusManager.clearFocus()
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
            // Top-start sealed envelope Vault button with live counter badge
            val vaultInteraction = remember { MutableInteractionSource() }
            val vaultPressed by vaultInteraction.collectIsPressedAsState()
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                IconButton(
                    onClick = onVaultClick,
                    interactionSource = vaultInteraction,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("home_vault_button")
                ) {
                    FmShinyGoldVaultIcon(
                        iconSize = 25.dp,
                        pressed = vaultPressed,
                        contentDescription = strings.vaultTitle
                    )
                }

                if (sealedCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 4.dp)
                            .background(palette.accentPrimary, CircleShape)
                            .border(1.dp, palette.backgroundPrimary, CircleShape)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                            .testTag("home_vault_badge"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (sealedCount > 99) "99+" else sealedCount.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = if (LocalUseSystemFont.current) FontFamily.Default else InterFamily,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.onAccent,
                            maxLines = 1
                        )
                    }
                }
            }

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

            // Elevated, asymmetric editorial statement with font-pairing contrast & soft metallic glow
            val heroAlpha by animateFloatAsState(
                targetValue = if (draftText.isNotBlank() || showSchedulePicker || voicePhase != VoiceCapturePhase.IDLE) 0.05f else 1f,
                animationSpec = tween(durationMillis = 320, easing = FmMotion.EaseOutElegant),
                label = "home_hero_prompt_alpha"
            )
            val highlightBrush = remember(palette.titleGradient) {
                Brush.linearGradient(colors = palette.titleGradient)
            }
            val dividerBrush = remember(palette.accentPrimary) {
                Brush.horizontalGradient(
                    colors = if (isAr) {
                        listOf(Color.Transparent, palette.accentPrimary.copy(alpha = 0.72f))
                    } else {
                        listOf(palette.accentPrimary.copy(alpha = 0.72f), Color.Transparent)
                    }
                )
            }
            val heroGlow = remember(palette.isLight, palette.accentPrimary) {
                if (palette.isLight) null else Shadow(
                    color = palette.accentPrimary.copy(alpha = 0.22f),
                    offset = Offset(0f, 4f),
                    blurRadius = 24f
                )
            }
            val useSystemFont = LocalUseSystemFont.current
            val activeLang = if (isAr) AppLanguage.AR else AppLanguage.EN
            val supportingFamily = appSupportingFontFamily(activeLang, useSystemFont)
            val displayFamily = appDisplayFontFamily(activeLang, useSystemFont)

            Box(
                modifier = Modifier
                    .align(BiasAlignment(0f, -0.34f))
                    .fillMaxWidth()
                    .padding(start = 28.dp, end = 36.dp)
                    .graphicsLayer { alpha = heroAlpha }
                    .testTag("home_hero_prompt"),
                contentAlignment = Alignment.CenterStart
            ) {
                Column(
                    horizontalAlignment = Alignment.Start
                ) {
                    // Subtle eyebrow with delicate horizontal hairline dash
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(1.dp)
                                .background(palette.accentPrimary.copy(alpha = 0.85f))
                        )
                        Text(
                            text = if (isAr) strings.homeHeroPromptLead else strings.homeHeroPromptLead.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = supportingFamily,
                                fontSize = if (isAr) 14.sp else 11.sp,
                                lineHeight = if (isAr) 20.sp else 16.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = if (isAr) 0.sp else 2.2.sp,
                                textAlign = TextAlign.Start
                            ),
                            color = palette.textSecondary.copy(alpha = 0.86f),
                            textAlign = TextAlign.Start
                        )
                    }

                    Spacer(Modifier.height(if (isAr) 6.dp else 4.dp))

                    // Monumental calligraphic centerpiece with metallic sweep & soft ambient glow
                    Text(
                        text = strings.homeHeroPromptHighlight,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = displayFamily,
                            fontSize = if (isAr) 54.sp else 58.sp,
                            lineHeight = if (isAr) 68.sp else 60.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = if (isAr) 0.sp else 0.3.sp,
                            brush = highlightBrush,
                            shadow = heroGlow,
                            textAlign = TextAlign.Start
                        ),
                        textAlign = TextAlign.Start
                    )

                    Spacer(Modifier.height(10.dp))

                    // Delicate fading hairline
                    Box(
                        modifier = Modifier
                            .width(88.dp)
                            .height(1.dp)
                            .background(dividerBrush)
                    )

                    Spacer(Modifier.height(10.dp))

                    // Quiet minimal poetic caption
                    Text(
                        text = strings.homeHeroPromptSub,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = supportingFamily,
                            fontSize = if (isAr) 13.sp else 13.sp,
                            lineHeight = if (isAr) 20.sp else 19.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = if (isAr) 0.sp else 0.4.sp,
                            textAlign = TextAlign.Start
                        ),
                        color = palette.textSecondary.copy(alpha = 0.62f),
                        textAlign = TextAlign.Start,
                        maxLines = 1
                    )
                }
            }

            // The middle of the screen holds the next letter, so the space answers "when does
            // something happen" instead of standing empty.
            if (nextLetterTitle != null && nextLetterAtMillis != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(palette.surfaceElevated.copy(alpha = 0.55f))
                        .border(
                            width = 1.dp,
                            color = palette.accentPrimary.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .padding(horizontal = 22.dp, vertical = 20.dp)
                        .testTag("home_next_letter_card"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = nextLetterTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = DateUtils.formatCompactSpan(nextLetterAtMillis),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 13.sp,
                            letterSpacing = 0.3.sp
                        ),
                        color = palette.accentLight,
                        textAlign = TextAlign.Center
                    )
                }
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
                val compactSpanLabel = remember(deliveryAtMillis) {
                    DateUtils.formatCompactSpan(deliveryAtMillis)
                }

                var showManualDateInput by rememberSaveable { mutableStateOf(false) }
                var manualDayText by rememberSaveable { mutableStateOf("%02d".format(targetDay)) }
                var manualMonthText by rememberSaveable { mutableStateOf("%02d".format(targetMonth)) }
                var manualYearText by rememberSaveable { mutableStateOf(targetYear.toString()) }
                var manualHourText by rememberSaveable { mutableStateOf("%02d".format(targetHour)) }
                var manualMinuteText by rememberSaveable { mutableStateOf("%02d".format(targetMinute)) }

                fun syncManualFieldsFromTarget() {
                    manualDayText = "%02d".format(targetDay)
                    manualMonthText = "%02d".format(targetMonth)
                    manualYearText = targetYear.toString()
                    manualHourText = "%02d".format(targetHour)
                    manualMinuteText = "%02d".format(targetMinute)
                }

                fun clampDayFor(year: Int, monthOneBased: Int, day: Int): Int {
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.YEAR, year)
                        set(Calendar.MONTH, (monthOneBased - 1).coerceIn(0, 11))
                        set(Calendar.DAY_OF_MONTH, 1)
                    }
                    return day.coerceIn(1, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                }

                fun confirmAndSeal() {
                    // A date that has already passed can never be sealed: the server rejects it and the
                    // person would be left with a letter that can never be opened.
                    if (deliveryAtMillis <= System.currentTimeMillis()) {
                        statusNotice = strings.deliveryMustBeFuture
                        showManualDateInput = false
                        showSchedulePicker = false
                        return
                    }
                    val voicePath = pendingVoiceFilePath
                    if (!voicePath.isNullOrBlank()) {
                        val file = File(voicePath)
                        val dur = pendingVoiceDurationMs
                        pendingVoiceFilePath = null
                        pendingVoiceDurationMs = 0L
                        if (file.exists()) {
                            // Same rule as a written letter: the recording is only announced once it
                            // is actually saved, so a failed save cannot pass for a sealed capsule.
                            onVoiceRecorded(file, dur, deliveryAtMillis) { saved ->
                                statusNotice = if (saved) {
                                    "${strings.voiceSavedStatus} • ${formatVoiceDuration(dur)}"
                                } else {
                                    strings.voiceSaveFailedStatus
                                }
                            }
                        }
                    } else {
                        val trimmed = draftText.trim()
                        if (trimmed.isNotEmpty()) {
                            // The letter leaves the composer only once it is actually saved, so a failed
                            // save keeps the words instead of claiming they are sealed.
                            onSendMessage(trimmed, deliveryAtMillis) { saved ->
                                if (saved) {
                                    draftText = ""
                                    statusNotice = strings.vaultSealedToast
                                } else {
                                    statusNotice = strings.saveFailedStatus
                                }
                            }
                        }
                    }
                    showManualDateInput = false
                    showSchedulePicker = false
                    focusManager.clearFocus()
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.deliveryDateLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(palette.accentContainer)
                                        .border(
                                            width = 1.dp,
                                            color = palette.accentPrimary.copy(alpha = 0.65f),
                                            shape = RoundedCornerShape(999.dp)
                                        )
                                        .padding(horizontal = 11.dp, vertical = 4.dp)
                                        .testTag("schedule_duration_badge")
                                ) {
                                    Text(
                                        text = compactSpanLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.3.sp,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = palette.accentLight,
                                        maxLines = 1
                                    )
                                }
                            }

                            if (pendingVoiceFilePath != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.accentContainer.copy(alpha = 0.65f))
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${strings.vaultSealedVoiceLabel} • ${formatVoiceDuration(pendingVoiceDurationMs)}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Medium,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = palette.accentLight,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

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
                                                syncManualFieldsFromTarget()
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

                            // Toggle button to open manual keyboard date/time entry
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (showManualDateInput) palette.accentContainer.copy(alpha = 0.85f)
                                        else palette.surfaceMuted.copy(alpha = 0.55f)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (showManualDateInput) palette.accentPrimary.copy(alpha = 0.72f) else palette.divider,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        showManualDateInput = !showManualDateInput
                                        if (showManualDateInput) {
                                            syncManualFieldsFromTarget()
                                        } else {
                                            focusManager.clearFocus()
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                                    .testTag("schedule_manual_toggle"),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    tint = if (showManualDateInput) palette.accentLight else palette.textSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isAr) {
                                        if (showManualDateInput) "إخفاء الإدخال اليدوي" else "كتابة التاريخ والوقت يدوياً"
                                    } else {
                                        if (showManualDateInput) "Hide manual input" else "Enter date & time manually"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = if (showManualDateInput) palette.accentLight else palette.textSecondary
                                )
                            }

                            AnimatedContent(
                                targetState = showManualDateInput,
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                label = "schedule_manual_switch"
                            ) { isManual ->
                                if (isManual) {
                                    // Direct manual numeric entry for Day, Month, Year, Hour, Minute
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(palette.surfaceMuted.copy(alpha = 0.6f))
                                            .padding(10.dp)
                                            .testTag("schedule_manual_form"),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            ManualDateField(
                                                value = manualDayText,
                                                label = if (isAr) "اليوم" else "Day",
                                                maxLength = 2,
                                                onValueChange = { raw ->
                                                    val digits = raw.filter(Char::isDigit).take(2)
                                                    manualDayText = digits
                                                    digits.toIntOrNull()?.let { d ->
                                                        if (d in 1..31) {
                                                            targetDay = clampDayFor(targetYear, targetMonth, d)
                                                        }
                                                    }
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("manual_day_input")
                                            )
                                            ManualDateField(
                                                value = manualMonthText,
                                                label = if (isAr) "الشهر" else "Month",
                                                maxLength = 2,
                                                onValueChange = { raw ->
                                                    val digits = raw.filter(Char::isDigit).take(2)
                                                    manualMonthText = digits
                                                    digits.toIntOrNull()?.let { m ->
                                                        if (m in 1..12) {
                                                            targetMonth = m
                                                            targetDay = clampDayFor(targetYear, m, targetDay)
                                                        }
                                                    }
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("manual_month_input")
                                            )
                                            ManualDateField(
                                                value = manualYearText,
                                                label = if (isAr) "السنة" else "Year",
                                                maxLength = 4,
                                                onValueChange = { raw ->
                                                    val digits = raw.filter(Char::isDigit).take(4)
                                                    manualYearText = digits
                                                    val minYear = Calendar.getInstance().get(Calendar.YEAR)
                                                    if (digits.length == 4) {
                                                        val typed = digits.toIntOrNull()
                                                        if (typed != null && typed in minYear..2100) {
                                                            targetYear = typed
                                                            targetDay = clampDayFor(typed, targetMonth, targetDay)
                                                            // Show exactly the year that will be used, so the
                                                            // field cannot disagree with the sealed date.
                                                            manualYearText = typed.toString()
                                                        } else if (typed != null && typed < minYear) {
                                                            targetYear = minYear
                                                            manualYearText = minYear.toString()
                                                            targetDay = clampDayFor(minYear, targetMonth, targetDay)
                                                        }
                                                    }
                                                },
                                                modifier = Modifier
                                                    .weight(1.35f)
                                                    .testTag("manual_year_input")
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            ManualDateField(
                                                value = manualHourText,
                                                label = if (isAr) "الساعة (0–23)" else "Hour (0–23)",
                                                maxLength = 2,
                                                onValueChange = { raw ->
                                                    val digits = raw.filter(Char::isDigit).take(2)
                                                    manualHourText = digits
                                                    digits.toIntOrNull()?.let { h ->
                                                        if (h in 0..23) targetHour = h
                                                    }
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("manual_hour_input")
                                            )
                                            ManualDateField(
                                                value = manualMinuteText,
                                                label = if (isAr) "الدقيقة (0–59)" else "Min (0–59)",
                                                maxLength = 2,
                                                onValueChange = { raw ->
                                                    val digits = raw.filter(Char::isDigit).take(2)
                                                    manualMinuteText = digits
                                                    digits.toIntOrNull()?.let { min ->
                                                        if (min in 0..59) targetMinute = min
                                                    }
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("manual_minute_input")
                                            )
                                        }
                                    }
                                } else {
                                    // Compact Date & Time adjustment steppers (Year, Month, Day, Time)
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
                                                Text(text = if (isAr) "سنة" else "Year", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                                IconButton(onClick = {
                                                    targetYear = (targetYear - 1).coerceAtLeast(Calendar.getInstance().get(Calendar.YEAR))
                                                    targetDay = clampDayFor(targetYear, targetMonth, targetDay)
                                                }, modifier = Modifier.size(30.dp)) {
                                                    Text("-", color = palette.accentPrimary, style = MaterialTheme.typography.titleSmall)
                                                }
                                                Text(text = "$targetYear", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                                                IconButton(onClick = {
                                                    targetYear = (targetYear + 1).coerceAtMost(2100)
                                                    targetDay = clampDayFor(targetYear, targetMonth, targetDay)
                                                }, modifier = Modifier.size(30.dp)) {
                                                    Text("+", color = palette.accentPrimary, style = MaterialTheme.typography.titleSmall)
                                                }
                                            }
                                            // Month
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(text = if (isAr) "شهر" else "Month", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                                IconButton(onClick = {
                                                    targetMonth = if (targetMonth > 1) targetMonth - 1 else 12
                                                    targetDay = clampDayFor(targetYear, targetMonth, targetDay)
                                                }, modifier = Modifier.size(30.dp)) {
                                                    Text("-", color = palette.accentPrimary, style = MaterialTheme.typography.titleSmall)
                                                }
                                                val mName = strings.months.getOrNull(targetMonth - 1)?.take(3) ?: "$targetMonth"
                                                Text(text = mName, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                                                IconButton(onClick = {
                                                    targetMonth = if (targetMonth < 12) targetMonth + 1 else 1
                                                    targetDay = clampDayFor(targetYear, targetMonth, targetDay)
                                                }, modifier = Modifier.size(30.dp)) {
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
                                                Text(text = if (isAr) "يوم" else "Day", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                                IconButton(onClick = { targetDay = (targetDay - 1).coerceAtLeast(1) }, modifier = Modifier.size(30.dp)) {
                                                    Text("-", color = palette.accentPrimary, style = MaterialTheme.typography.titleSmall)
                                                }
                                                Text(text = "%02d".format(targetDay), style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                                                IconButton(onClick = {
                                                    targetDay = clampDayFor(targetYear, targetMonth, targetDay + 1)
                                                }, modifier = Modifier.size(30.dp)) {
                                                    Text("+", color = palette.accentPrimary, style = MaterialTheme.typography.titleSmall)
                                                }
                                            }
                                            // Time (Hour:Minute)
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(text = if (isAr) "وقت" else "Time", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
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
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        if (pendingVoiceFilePath != null) {
                                            discardPendingVoice()
                                        }
                                        showManualDateInput = false
                                        showSchedulePicker = false
                                        focusManager.clearFocus()
                                    },
                                    modifier = Modifier.testTag("schedule_cancel_button")
                                ) {
                                    Text(
                                        text = strings.cancel,
                                        color = palette.textSecondary,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }

                                TextButton(
                                    onClick = { confirmAndSeal() },
                                    modifier = Modifier.testTag("schedule_confirm_button")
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
                }

                FmPillInputBar(
                    value = draftText,
                    onValueChange = { draftText = it },
                    placeholder = strings.newMessage,
                    onSendClick = {
                        if (showSchedulePicker && (pendingVoiceFilePath != null || draftText.trim().isNotEmpty())) {
                            confirmAndSeal()
                        } else {
                            val trimmed = draftText.trim()
                            if (trimmed.isNotEmpty()) {
                                showSchedulePicker = true
                                focusManager.clearFocus()
                            }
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
                    onVoiceReleaseFinish = { stageRecordingForScheduling(minDurationMs = 800L) },
                    onVoiceSendClick = { stageRecordingForScheduling(minDurationMs = 300L) },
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

@Composable
private fun ManualDateField(
    value: String,
    label: String,
    maxLength: Int,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= maxLength) onValueChange(it) },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = palette.textPrimary,
            textAlign = TextAlign.Center,
            fontFeatureSettings = "tnum"
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.accentPrimary,
            unfocusedBorderColor = palette.divider,
            focusedLabelColor = palette.accentLight,
            unfocusedLabelColor = palette.textSecondary,
            cursorColor = palette.accentPrimary,
            focusedContainerColor = palette.surfacePrimary.copy(alpha = 0.65f),
            unfocusedContainerColor = palette.surfacePrimary.copy(alpha = 0.40f)
        ),
        modifier = modifier
    )
}

