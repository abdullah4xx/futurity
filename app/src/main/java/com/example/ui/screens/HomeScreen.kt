package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.core.audio.FmVoiceRecorder
import com.example.core.localization.AppLanguage
import com.example.core.localization.CapsuleTokens
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.util.DateUtils
import com.example.data.model.RainIntensity
import com.example.ui.components.FmAtmosphericBackdrop
import com.example.ui.components.FmPillInputBar
import com.example.ui.components.FmRecordedWaveformPreview
import com.example.ui.components.FmShinyGoldStarburstIcon
import com.example.ui.components.FmShinyGoldVaultIcon
import com.example.ui.components.GoldenRainCascadeOverlay
import com.example.ui.components.HomeFeatureTourOverlay
import com.example.ui.components.HomeTourPreferences
import com.example.ui.components.HomeTourTargets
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
    deliveredReadyCount: Int = 0,
    onSendMessage: (String, Long, (Boolean) -> Unit) -> Unit = { _, _, done -> done(false) },
    onVoiceRecorded: (File, Long, Long) -> Unit = { _, _, _ -> },
    goldenRainEnabled: Boolean = true,
    rainIntensity: RainIntensity = RainIntensity.BALANCED,
    tablet: Boolean = false
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val focusManager = LocalFocusManager.current
    val palette = LocalFmPalette.current
    val language = LocalAppLanguage.current
    val isAr = language == AppLanguage.AR

    var draftText by rememberSaveable { mutableStateOf("") }
    var showSchedulePicker by rememberSaveable { mutableStateOf(false) }
    var pendingVoiceFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingVoiceDurationMs by rememberSaveable { mutableLongStateOf(0L) }
    var pendingVoiceWaveform by remember { mutableStateOf<List<Float>>(emptyList()) }
    var voicePhase by remember { mutableStateOf(VoiceCapturePhase.IDLE) }
    var voiceElapsedMs by remember { mutableLongStateOf(0L) }
    val voiceAmplitudes = remember { mutableStateListOf<Float>() }
    val voiceFullHistory = remember { mutableListOf<Float>() }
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

    var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            statusNotice = if (isAr) {
                "فعّل الإشعارات من الإعدادات ليصلك تنبيه فور حلول موعد الرسالة"
            } else {
                "Enable notifications in Settings to get alerted when a capsule arrives"
            }
        }
    }

    fun maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !askedNotificationPermission) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                askedNotificationPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    DisposableEffect(voiceRecorder) {
        onDispose {
            voiceRecorder.cancelAndDelete()
        }
    }

    // Live timer + high-resolution microphone amplitude polling during active recording (IO-backed)
    LaunchedEffect(voicePhase) {
        if (voicePhase == VoiceCapturePhase.HOLDING || voicePhase == VoiceCapturePhase.LOCKED) {
            var lastTick = System.currentTimeMillis()
            while (voicePhase == VoiceCapturePhase.HOLDING || voicePhase == VoiceCapturePhase.LOCKED) {
                delay(45L)
                val now = System.currentTimeMillis()
                voiceElapsedMs += (now - lastTick).coerceAtLeast(0L)
                lastTick = now

                val amp = withContext(Dispatchers.IO) { voiceRecorder.readAmplitude() }
                voiceAmplitudes.add(amp)
                if (voiceAmplitudes.size > 52) {
                    voiceAmplitudes.removeAt(0)
                }
                if (voiceFullHistory.size < 400) {
                    voiceFullHistory.add(amp)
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
        voiceFullHistory.clear()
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
        voiceFullHistory.clear()
        scope.launch(Dispatchers.IO) {
            voiceRecorder.cancelAndDelete()
        }
    }

    fun discardPendingVoice() {
        val path = pendingVoiceFilePath
        pendingVoiceFilePath = null
        pendingVoiceDurationMs = 0L
        pendingVoiceWaveform = emptyList()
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
        val capturedWave = voiceFullHistory.toList()
        voiceSessionToken++
        voicePhase = VoiceCapturePhase.IDLE
        voiceElapsedMs = 0L
        voiceAmplitudes.clear()
        voiceFullHistory.clear()
        scope.launch {
            val file = withContext(Dispatchers.IO) { voiceRecorder.stopAndKeep() }
            if (file != null) {
                discardPendingVoice()
                pendingVoiceFilePath = file.absolutePath
                pendingVoiceDurationMs = duration
                pendingVoiceWaveform = capturedWave
                showSchedulePicker = true
                focusManager.clearFocus()
            }
        }
    }

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var tourTargets by remember { mutableStateOf(HomeTourTargets()) }
    var showHomeTour by remember { mutableStateOf(false) }
    var homeTourStep by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        if (!tablet && !HomeTourPreferences.hasSeen(context)) {
            delay(520L)
            if (!HomeTourPreferences.hasSeen(context)) {
                homeTourStep = 0
                showHomeTour = true
            }
        }
    }

    FmAtmosphericBackdrop(
        strongLightBeam = true
    ) {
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
                .onGloballyPositioned { coords -> rootCoords = coords }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { focusManager.clearFocus() }
                )
        ) {
            // Top-start sealed envelope Vault button with live counter badge
            if (!tablet) {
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
                        .onGloballyPositioned { coords ->
                            val parent = rootCoords
                            if (parent != null && parent.isAttached && coords.isAttached) {
                                val r = parent.localBoundingBoxOf(coords, clipBounds = false)
                                if (r != tourTargets.vault) {
                                    tourTargets = tourTargets.copy(vault = r)
                                }
                            }
                        }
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

            }

            // Top-end golden starburst settings button
            if (!tablet) {
            val settingsInteraction = remember { MutableInteractionSource() }
            val settingsPressed by settingsInteraction.collectIsPressedAsState()
            IconButton(
                onClick = onSettingsClick,
                interactionSource = settingsInteraction,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .onGloballyPositioned { coords ->
                        val parent = rootCoords
                        if (parent != null && parent.isAttached && coords.isAttached) {
                            val r = parent.localBoundingBoxOf(coords, clipBounds = false)
                            if (r != tourTargets.settings) {
                                tourTargets = tourTargets.copy(settings = r)
                            }
                        }
                    }
                    .testTag("home_settings_button")
            ) {
                FmShinyGoldStarburstIcon(
                    iconSize = 25.dp,
                    pressed = settingsPressed,
                    contentDescription = strings.settingsTitle
                )
            }
            }

            // A hairline splits the editorial canvas from the composer, but only where there is
            // room for it: on a portrait tablet it would cut through the headline.
            if (tablet && androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 1000) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 480.dp)
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    palette.accentPrimary.copy(alpha = 0.28f),
                                    Color.Transparent
                                )
                            )
                        )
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
                    .align(if (tablet) BiasAlignment(0f, -0.12f) else BiasAlignment(0f, -0.34f))
                    .fillMaxWidth(if (tablet) 0.56f else 1f)
                    .padding(start = if (tablet) 44.dp else 28.dp, end = 36.dp)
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
                            fontSize = when {
                                tablet && isAr -> 64.sp
                                tablet -> 68.sp
                                isAr -> 54.sp
                                else -> 58.sp
                            },
                            lineHeight = when {
                                tablet && isAr -> 80.sp
                                tablet -> 72.sp
                                isAr -> 68.sp
                                else -> 60.sp
                            },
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

            // Bottom area: subtle transient voice status pill + editable/recordable gold pill bar
            Column(
                modifier = Modifier
                    .align(if (tablet) Alignment.BottomEnd else Alignment.BottomCenter)
                    .then(if (tablet) Modifier.width(440.dp) else Modifier.fillMaxWidth())
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                    .padding(
                        start = if (tablet) 20.dp else 16.dp,
                        end = if (tablet) 28.dp else 16.dp,
                        top = 8.dp,
                        bottom = if (tablet) 28.dp else 10.dp
                    ),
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

                AnimatedVisibility(
                    visible = deliveredReadyCount > 0 &&
                        statusNotice == null &&
                        draftText.isBlank() &&
                        !showSchedulePicker &&
                        voicePhase == VoiceCapturePhase.IDLE,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 })
                ) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 10.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(20.dp))
                            .background(palette.accentContainer.copy(alpha = 0.92f))
                            .border(
                                width = 1.dp,
                                color = palette.accentPrimary.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable(onClick = onVaultClick)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("home_ready_capsules_pill")
                    ) {
                        Text(
                            text = if (isAr) {
                                if (deliveredReadyCount == 1) "رسالة واحدة جاهزة للفتح في الخزنة"
                                else "$deliveredReadyCount رسائل جاهزة للفتح في الخزنة"
                            } else {
                                if (deliveredReadyCount == 1) "1 capsule ready to open in Vault"
                                else "$deliveredReadyCount capsules ready to open in Vault"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = palette.accentLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val initialNowCal = remember { Calendar.getInstance() }
                var targetYear by rememberSaveable { mutableIntStateOf(initialNowCal.get(Calendar.YEAR)) }
                var targetMonth by rememberSaveable { mutableIntStateOf(initialNowCal.get(Calendar.MONTH) + 1) }
                var targetDay by rememberSaveable { mutableIntStateOf(initialNowCal.get(Calendar.DAY_OF_MONTH)) }
                var targetHour by rememberSaveable { mutableIntStateOf(initialNowCal.get(Calendar.HOUR_OF_DAY)) }
                var targetMinute by rememberSaveable { mutableIntStateOf(initialNowCal.get(Calendar.MINUTE)) }

                val deliveryAtMillis = remember(targetYear, targetMonth, targetDay, targetHour, targetMinute) {
                    DateUtils.combineDateAndTime(targetYear, targetMonth - 1, targetDay, targetHour, targetMinute)
                }
                var scheduleNowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
                LaunchedEffect(showSchedulePicker) {
                    while (showSchedulePicker) {
                        scheduleNowMillis = System.currentTimeMillis()
                        delay(5_000L)
                    }
                }
                val isScheduleInFuture = deliveryAtMillis > scheduleNowMillis
                val compactSpanLabel = remember(deliveryAtMillis, scheduleNowMillis, isAr) {
                    if (deliveryAtMillis <= scheduleNowMillis) {
                        if (isAr) "الآن" else "Now"
                    } else {
                        DateUtils.formatCompactSpan(deliveryAtMillis, scheduleNowMillis)
                    }
                }
                val selectedDateTimeLabel = remember(deliveryAtMillis, scheduleNowMillis, strings, language) {
                    val todayPrefix = if (DateUtils.isSameDay(deliveryAtMillis, scheduleNowMillis)) {
                        if (isAr) "اليوم · " else "Today · "
                    } else {
                        ""
                    }
                    "$todayPrefix${DateUtils.formatDateInSentence(deliveryAtMillis, strings, language)} • ${DateUtils.formatTime(deliveryAtMillis, language)}"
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

                fun applyCalendar(cal: Calendar) {
                    targetYear = cal.get(Calendar.YEAR)
                    targetMonth = cal.get(Calendar.MONTH) + 1
                    targetDay = cal.get(Calendar.DAY_OF_MONTH)
                    targetHour = cal.get(Calendar.HOUR_OF_DAY)
                    targetMinute = cal.get(Calendar.MINUTE)
                    syncManualFieldsFromTarget()
                }

                fun resetTargetToNow() {
                    val now = Calendar.getInstance()
                    scheduleNowMillis = now.timeInMillis
                    applyCalendar(now)
                }

                fun adjustTarget(field: Int, delta: Int) {
                    val minYear = Calendar.getInstance().get(Calendar.YEAR)
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.YEAR, targetYear)
                        set(Calendar.MONTH, (targetMonth - 1).coerceIn(0, 11))
                        set(Calendar.DAY_OF_MONTH, targetDay)
                        set(Calendar.HOUR_OF_DAY, targetHour)
                        set(Calendar.MINUTE, targetMinute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                        add(field, delta)
                        if (get(Calendar.YEAR) < minYear) {
                            timeInMillis = System.currentTimeMillis()
                        }
                    }
                    applyCalendar(cal)
                }

                LaunchedEffect(showSchedulePicker) {
                    if (showSchedulePicker) {
                        resetTargetToNow()
                    }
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
                    val nowMs = System.currentTimeMillis()
                    if (deliveryAtMillis <= nowMs) {
                        statusNotice = if (isAr) {
                            "أضف دقيقة واحدة على الأقل لاختيار وقت في المستقبل"
                        } else {
                            "Add at least 1 minute to choose a future delivery time"
                        }
                        return
                    }
                    // A keyword that ends the text is filled here, when the letter is sealed.
                    val sealedText = CapsuleTokens.expand(
                        text = draftText.trim(),
                        nowMillis = System.currentTimeMillis(),
                        strings = strings,
                        language = language,
                        includeTrailing = true
                    )
                    val voicePath = pendingVoiceFilePath
                    if (!voicePath.isNullOrBlank()) {
                        val file = File(voicePath)
                        val dur = pendingVoiceDurationMs
                        pendingVoiceFilePath = null
                        pendingVoiceDurationMs = 0L
                        pendingVoiceWaveform = emptyList()
                        if (file.exists()) {
                            onVoiceRecorded(file, dur, deliveryAtMillis)
                            statusNotice = "${strings.voiceSavedStatus} • ${formatVoiceDuration(dur)}"
                            maybeRequestNotificationPermission()
                        }
                    } else {
                        if (sealedText.isNotEmpty()) {
                            // The letter leaves the composer only once it is actually saved, so a failed
                            // save keeps the words instead of claiming they are sealed.
                            onSendMessage(sealedText, deliveryAtMillis) { saved ->
                                if (saved) {
                                    draftText = ""
                                    statusNotice = strings.vaultSealedToast
                                    maybeRequestNotificationPermission()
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
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(palette.surfaceMuted)
                                            .border(
                                                width = 1.dp,
                                                color = palette.divider,
                                                shape = RoundedCornerShape(999.dp)
                                            )
                                            .clickable { resetTargetToNow() }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                            .testTag("schedule_reset_now_button")
                                    ) {
                                        Text(
                                            text = if (isAr) "الآن" else "Now",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary
                                        )
                                    }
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
                            }

                            // Prominent live selected Date & Time preview
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.accentContainer.copy(alpha = 0.55f))
                                    .border(
                                        width = 1.dp,
                                        color = palette.accentPrimary.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("schedule_live_datetime_display"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = selectedDateTimeLabel,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = palette.accentLight,
                                    textAlign = TextAlign.Center
                                )
                                if (!isScheduleInFuture) {
                                    Text(
                                        text = if (isAr) {
                                            "يبدأ من الوقت الحالي — زِد الدقائق أو الساعات أو الأيام في الأسفل"
                                        } else {
                                            "Starts at current time — add minutes, hours, or days below"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            if (pendingVoiceFilePath != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.accentContainer.copy(alpha = 0.72f))
                                        .border(
                                            width = 1.dp,
                                            color = palette.accentPrimary.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(palette.accentPrimary.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = FmIcons.MicFilled,
                                            contentDescription = null,
                                            tint = palette.accentLight,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    FmRecordedWaveformPreview(
                                        amplitudes = pendingVoiceWaveform,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(24.dp)
                                    )
                                    Text(
                                        text = formatVoiceDuration(pendingVoiceDurationMs),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = palette.accentLight,
                                        maxLines = 1
                                    )
                                }
                            }

                            // Cumulative add-time chips starting from current date & time
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val quickIncrements = listOf(
                                    Triple(Calendar.MINUTE, 1, if (isAr) "+1د" else "+1m"),
                                    Triple(Calendar.MINUTE, 5, if (isAr) "+5د" else "+5m"),
                                    Triple(Calendar.HOUR_OF_DAY, 1, if (isAr) "+1س" else "+1h"),
                                    Triple(Calendar.DAY_OF_YEAR, 1, if (isAr) "+1ي" else "+1d"),
                                    Triple(Calendar.MONTH, 1, if (isAr) "+1ش" else "+1mo")
                                )
                                quickIncrements.forEach { (field, delta, label) ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(palette.surfaceMuted)
                                            .border(
                                                width = 1.dp,
                                                color = palette.divider,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable { adjustTarget(field, delta) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            color = palette.accentLight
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
                                                        digits.toIntOrNull()?.let { y ->
                                                            if (y in minYear..2100) {
                                                                targetYear = y
                                                                targetDay = clampDayFor(y, targetMonth, targetDay)
                                                            }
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
                                    // Compact Date & Time adjustment steppers (Year, Month, Day, Hour, Minute)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(palette.surfaceMuted.copy(alpha = 0.6f))
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CompactDateTimeStepper(
                                                label = if (isAr) "سنة" else "Year",
                                                valueText = "$targetYear",
                                                onDecrement = { adjustTarget(Calendar.YEAR, -1) },
                                                onIncrement = { adjustTarget(Calendar.YEAR, 1) }
                                            )
                                            val mName = strings.months.getOrNull(targetMonth - 1)?.take(3) ?: "$targetMonth"
                                            CompactDateTimeStepper(
                                                label = if (isAr) "شهر" else "Month",
                                                valueText = mName,
                                                onDecrement = { adjustTarget(Calendar.MONTH, -1) },
                                                onIncrement = { adjustTarget(Calendar.MONTH, 1) }
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CompactDateTimeStepper(
                                                label = if (isAr) "يوم" else "Day",
                                                valueText = "%02d".format(targetDay),
                                                onDecrement = { adjustTarget(Calendar.DAY_OF_MONTH, -1) },
                                                onIncrement = { adjustTarget(Calendar.DAY_OF_MONTH, 1) }
                                            )
                                            CompactDateTimeStepper(
                                                label = if (isAr) "ساعة" else "Hour",
                                                valueText = "%02d".format(targetHour),
                                                onDecrement = { adjustTarget(Calendar.HOUR_OF_DAY, -1) },
                                                onIncrement = { adjustTarget(Calendar.HOUR_OF_DAY, 1) }
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CompactDateTimeStepper(
                                                label = if (isAr) "دقيقة" else "Minute",
                                                valueText = "%02d".format(targetMinute),
                                                onDecrement = { adjustTarget(Calendar.MINUTE, -1) },
                                                onIncrement = { adjustTarget(Calendar.MINUTE, 1) }
                                            )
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
                    onValueChange = { typed ->
                        // «تاريخ» and «وقت» are filled in as the sentence is typed, once the word
                        // is finished by the next character.
                        draftText = CapsuleTokens.expand(
                            text = typed,
                            nowMillis = System.currentTimeMillis(),
                            strings = strings,
                            language = language,
                            includeTrailing = false
                        )
                    },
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
                        .widthIn(max = 520.dp)
                        .onGloballyPositioned { coords ->
                            val parent = rootCoords
                            if (parent != null && parent.isAttached && coords.isAttached) {
                                val bar = parent.localBoundingBoxOf(coords, clipBounds = false)
                                val capSizePx = with(density) { 52.dp.toPx() }
                                val capRect = if (isRtl) {
                                    Rect(bar.left, bar.top, bar.left + capSizePx, bar.bottom)
                                } else {
                                    Rect(bar.right - capSizePx, bar.top, bar.right, bar.bottom)
                                }
                                if (bar != tourTargets.messageBar || capRect != tourTargets.actionCap) {
                                    tourTargets = tourTargets.copy(messageBar = bar, actionCap = capRect)
                                }
                            }
                        },
                    inputTestTag = "bottom_send_input",
                    sendTestTag = "bottom_send_pill"
                )
            }
        }

        // Delightful one-time interactive spotlight tour showing every Home control on first sign-in
        HomeFeatureTourOverlay(
            visible = showHomeTour && draftText.isBlank() && !showSchedulePicker && voicePhase == VoiceCapturePhase.IDLE,
            currentStep = homeTourStep,
            targets = tourTargets,
            onStepChange = { homeTourStep = it },
            onOpenSettingsTour = {
                HomeTourPreferences.markSeen(context)
                showHomeTour = false
                onSettingsClick()
            },
            onFinish = {
                HomeTourPreferences.markSeen(context)
                showHomeTour = false
            }
        )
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

@Composable
private fun CompactDateTimeStepper(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    val palette = LocalFmPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(30.dp)
                .clip(CircleShape)
                .clickable(onClick = onDecrement),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "−",
                color = palette.accentPrimary,
                style = MaterialTheme.typography.titleMedium
            )
        }
        Text(
            text = valueText,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary
        )
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(30.dp)
                .clip(CircleShape)
                .clickable(onClick = onIncrement),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+",
                color = palette.accentPrimary,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}


