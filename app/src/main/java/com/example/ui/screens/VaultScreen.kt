package com.example.ui.screens

import android.app.Activity
import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.core.util.DateUtils
import com.example.core.util.DeleteAuthHelper
import com.example.data.model.CapsuleMessage
import com.example.data.model.MessageType
import com.example.ui.components.FmAtmosphericBackdrop
import com.example.ui.components.FmShinyGoldBackIcon
import com.example.ui.components.FmShinyGoldVaultIcon
import com.example.ui.theme.ArefRuqaaFamily
import com.example.ui.theme.CaveatFamily
import com.example.ui.theme.FmIcons
import com.example.ui.theme.IbmPlexArabicFamily
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalFmPalette
import com.example.ui.theme.LocalUseSystemFont
import com.example.ui.theme.appDisplayFontFamily
import com.example.ui.theme.appSupportingFontFamily
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.media.MediaDataSource
import com.example.data.model.DeliveryStatus
import java.util.Random
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Hidden Sealed Vault screen:
 * - Every message whose deliveryAtMillis is still in the future stays COMPLETELY hidden.
 * - Shows a refined metallic sealed envelope card with a live ticking countdown timer.
 * - Once deliveryAtMillis arrives, the card unlocks and can be tapped to reveal text or play voice.
 */
@Composable
fun VaultScreen(
    messages: List<CapsuleMessage>,
    onBack: () -> Unit,
    onDeleteMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    openVoice: suspend (String) -> ByteArray? = { null },
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val palette = LocalFmPalette.current
    val isArabic = language == AppLanguage.AR
    val useSystemFont = LocalUseSystemFont.current
    val supportingFamily = appSupportingFontFamily(language, useSystemFont)

    val context = LocalContext.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pendingFallbackDeleteId by remember { mutableStateOf<String?>(null) }
    var pendingLegacyAuthId by remember { mutableStateOf<String?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var dissolvingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var activePlayingId by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var voiceSource by remember { mutableStateOf<MemoryVoiceSource?>(null) }
    val voiceScope = rememberCoroutineScope()
    var voiceJob by remember { mutableStateOf<Job?>(null) }

    fun releaseVoice() {
        mediaPlayer?.release()
        mediaPlayer = null
        voiceSource?.close()
        voiceSource = null
        activePlayingId = null
    }

    fun performDelete(idToDelete: String) {
        voiceJob?.cancel()
        if (activePlayingId == idToDelete) releaseVoice()
        // Trigger Telegram-style stardust dissolve before permanently removing the record
        dissolvingIds = dissolvingIds + idToDelete
    }

    fun finishDissolveDelete(idToDelete: String) {
        dissolvingIds = dissolvingIds - idToDelete
        onDeleteMessage(idToDelete)
    }

    val legacyCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val idToDelete = pendingLegacyAuthId
        pendingLegacyAuthId = null
        if (result.resultCode == Activity.RESULT_OK && idToDelete != null) {
            performDelete(idToDelete)
        } else {
            statusNotice = strings.vaultDeleteAuthFailed
        }
    }

    fun requestVerifiedDelete(idToDelete: String) {
        DeleteAuthHelper.authenticateForDelete(
            context = context,
            title = strings.vaultDeleteAuthTitle,
            subtitle = strings.vaultDeleteAuthSubtitle,
            onSuccess = {
                performDelete(idToDelete)
            },
            onCancelled = {
                statusNotice = strings.vaultDeleteAuthFailed
            },
            onRequestLegacyCredentialIntent = { intent ->
                pendingLegacyAuthId = idToDelete
                legacyCredentialLauncher.launch(intent)
            },
            onUnavailable = {
                pendingFallbackDeleteId = idToDelete
            }
        )
    }

    LaunchedEffect(statusNotice) {
        if (statusNotice != null) {
            delay(2_400L)
            statusNotice = null
        }
    }

    // Update every second so the progress bar tracks exact elapsed duration and unlocks right on time
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceJob?.cancel()
            releaseVoice()
        }
    }

    fun togglePlayVoice(msg: CapsuleMessage) {
        // Playback reads the phone's own encrypted copy, so it works whether or not the service
        // has confirmed the capsule; only a locked card hides the control.

        voiceJob?.cancel()
        val stop = activePlayingId == msg.id
        releaseVoice()
        if (stop) return
        voiceJob = voiceScope.launch {
            val bytes = openVoice(msg.id)
            if (bytes == null) {
                statusNotice = strings.vaultVoicePlayError
                return@launch
            }
            val source = MemoryVoiceSource(bytes)
            var player: MediaPlayer? = null
            try {
                val newPlayer = MediaPlayer().also { player = it }
                voiceSource = source
                mediaPlayer = newPlayer
                activePlayingId = msg.id
                newPlayer.setDataSource(source)
                newPlayer.setOnCompletionListener { if (mediaPlayer === it) releaseVoice() }
                newPlayer.setOnErrorListener { broken, _, _ ->
                    if (mediaPlayer === broken) releaseVoice()
                    statusNotice = strings.vaultVoicePlayError
                    true
                }
                newPlayer.setOnPreparedListener { if (mediaPlayer === it) it.start() }
                newPlayer.prepareAsync()
            } catch (_: Exception) {
                if (mediaPlayer === player) releaseVoice() else source.close()
                statusNotice = strings.vaultVoicePlayError
            }
        }
    }

    BackHandler { onBack() }

    val sortedMessages = remember(messages) {
        messages.sortedBy { it.deliveryAtMillis }
    }
    // The subtitle counts what the cards below it are: letters still waiting for their date.
    val lockedCount = sortedMessages.count { isLetterLocked(it, nowMillis) }

    FmAtmosphericBackdrop(strongLightBeam = false) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("vault_screen")
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                // Header row aligned with SettingsScreen style
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val backInteraction = remember { MutableInteractionSource() }
                    val backPressed by backInteraction.collectIsPressedAsState()
                    IconButton(
                        onClick = onBack,
                        interactionSource = backInteraction,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("vault_back_button")
                    ) {
                        FmShinyGoldBackIcon(
                            iconSize = 21.dp,
                            pressed = backPressed,
                            contentDescription = strings.back
                        )
                    }

                    Spacer(Modifier.width(6.dp))

                    Text(
                        text = strings.vaultTitle,
                        color = Color.White,
                        style = TextStyle(
                            fontFamily = appDisplayFontFamily(language, useSystemFont),
                            fontWeight = FontWeight.Normal,
                            fontSize = if (isArabic) 29.sp else 34.sp,
                            lineHeight = if (isArabic) 34.sp else 36.sp,
                            letterSpacing = if (isArabic) 0.sp else 0.2.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                            lineHeightStyle = LineHeightStyle(
                                alignment = LineHeightStyle.Alignment.Center,
                                trim = LineHeightStyle.Trim.Both
                            )
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .offset(y = if (isArabic) (-4).dp else (-3).dp)
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = palette.titleGradient,
                                        start = Offset(0f, 0f),
                                        end = Offset(size.width, size.height)
                                    ),
                                    blendMode = BlendMode.SrcIn
                                )
                            }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                // Subtle count subtitle
                Text(
                    text = strings.vaultSubtitleCount(lockedCount),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = supportingFamily,
                        fontSize = 13.sp,
                        letterSpacing = if (isArabic) 0.sp else 0.3.sp
                    ),
                    color = palette.textSecondary.copy(alpha = 0.78f),
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp)
                )

                if (sortedMessages.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FmShinyGoldVaultIcon(
                                iconSize = 46.dp,
                                contentDescription = null
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = strings.vaultEmptyTitle,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = supportingFamily,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(sortedMessages, key = { it.id }) { msg ->
                            // A letter opens when the service has delivered it, when its own date has
                            // passed, or when the service refused it outright — the words are the
                            // person's either way, and a card that can never open is silent data loss.
                            val isLocked = isLetterLocked(msg, System.currentTimeMillis())
                            val isDissolving = msg.id in dissolvingIds
                            TelegramDissolveContainer(
                                seed = msg.id.hashCode(),
                                isDissolving = isDissolving,
                                onDissolveFinished = { finishDissolveDelete(msg.id) }
                            ) {
                                SealedEnvelopeCard(
                                    message = msg,
                                    isLocked = isLocked,
                                    nowMillis = nowMillis,
                                    isArabic = isArabic,
                                    strings = strings,
                                    isPlaying = activePlayingId == msg.id,
                                    onTogglePlayVoice = { if (!isDissolving) togglePlayVoice(msg) },
                                    onQuickDeleteTap = { if (!isDissolving) requestVerifiedDelete(msg.id) },
                                    onRequestVerifiedDelete = { if (!isDissolving) requestVerifiedDelete(msg.id) }
                                )
                            }
                        }
                    }
                }
            }

            // Subtle floating hint for quick tap or cancelled verification
            AnimatedVisibility(
                visible = statusNotice != null,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(260)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 26.dp, start = 24.dp, end = 24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.surfaceElevated.copy(alpha = 0.96f))
                        .border(
                            width = 1.dp,
                            color = palette.error.copy(alpha = 0.42f),
                            shape = RoundedCornerShape(999.dp)
                        )
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                        .testTag("vault_status_notice")
                ) {
                    Text(
                        text = statusNotice.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = supportingFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    // Fallback confirmation only when device has no fingerprint or screen lock configured
    pendingFallbackDeleteId?.let { idToDelete ->
        AlertDialog(
            onDismissRequest = { pendingFallbackDeleteId = null },
            containerColor = palette.surfaceElevated,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = {
                Text(
                    text = strings.vaultDeleteTitle,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = strings.vaultDeleteAuthUnavailableBody,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = supportingFamily
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        performDelete(idToDelete)
                        pendingFallbackDeleteId = null
                    }
                ) {
                    Text(strings.vaultConfirmDeleteAction, color = palette.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingFallbackDeleteId = null }) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }
}

private data class DissolveParticle(
    val normX: Float,
    val normY: Float,
    val driftX: Float,
    val driftY: Float,
    val radiusDp: Float,
    val colorMix: Float,
    val phase: Float
)

/**
 * Telegram-style stardust disintegration wrapper:
 * - Sweeps a smooth wipe across the card starting from the trash side.
 * - Releases 160 shimmering golden & crimson dust sparkles drifting gently upward.
 * - Smoothly collapses the row height so lower cards glide upward into place.
 */
@Composable
private fun TelegramDissolveContainer(
    seed: Int,
    isDissolving: Boolean,
    onDissolveFinished: () -> Unit,
    content: @Composable () -> Unit
) {
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val dissolveAnim = remember(seed) { Animatable(0f) }
    var lastCardHeightPx by remember { mutableStateOf(0f) }

    val particles = remember(seed, isRtl) {
        val rng = Random(seed.toLong())
        val dirSign = if (isRtl) -1f else 1f
        List(420) {
            val isMicro = rng.nextFloat() < 0.58f
            DissolveParticle(
                normX = rng.nextFloat(),
                normY = rng.nextFloat(),
                driftX = dirSign * (10f + rng.nextFloat() * 58f),
                driftY = -(12f + rng.nextFloat() * 56f),
                radiusDp = if (isMicro) 0.65f + rng.nextFloat() * 0.85f else 1.25f + rng.nextFloat() * 1.15f,
                colorMix = rng.nextFloat(),
                phase = rng.nextFloat() * (2f * PI).toFloat()
            )
        }
    }

    LaunchedEffect(isDissolving) {
        if (isDissolving) {
            dissolveAnim.snapTo(0f)
            dissolveAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 180 else 1550,
                    easing = LinearEasing
                )
            )
            onDissolveFinished()
        }
    }

    val t = dissolveAnim.value
    val wipeT = (t * 1.16f).coerceIn(0f, 1.16f)
    val collapseRaw = ((t - 0.68f) / 0.32f).coerceIn(0f, 1f)
    val collapse = FastOutSlowInEasing.transform(collapseRaw)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                if (!isDissolving) {
                    lastCardHeightPx = placeable.height.toFloat()
                }
                val h = if (isDissolving) {
                    (placeable.height * (1f - collapse)).roundToInt().coerceAtLeast(0)
                } else {
                    placeable.height
                }
                layout(placeable.width, h) {
                    placeable.placeRelative(0, 0)
                }
            }
            .graphicsLayer { clip = false }
    ) {
        // Card body wiped progressively away from the trash side
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    if (isDissolving) {
                        val s = 1f - 0.04f * t
                        scaleX = s
                        scaleY = s
                        alpha = if (reducedMotion) (1f - t).coerceIn(0f, 1f) else (1f - t * 0.32f).coerceIn(0f, 1f)
                    }
                }
                .drawWithContent {
                    if (!isDissolving || reducedMotion) {
                        drawContent()
                    } else {
                        val cutFrac = wipeT.coerceIn(0f, 1f)
                        if (isRtl) {
                            clipRect(left = size.width * cutFrac, right = size.width) {
                                this@drawWithContent.drawContent()
                            }
                        } else {
                            clipRect(left = 0f, right = size.width * (1f - cutFrac)) {
                                this@drawWithContent.drawContent()
                            }
                        }
                    }
                }
        ) {
            content()
        }

        // Dense drifting golden & crimson stardust plume peeling straight off the wipe edge
        if (isDissolving && !reducedMotion && t > 0.01f) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { clip = false }
            ) {
                val w = size.width
                val h = if (lastCardHeightPx > 0f) lastCardHeightPx else size.height
                if (w <= 0f || h <= 0f) return@Canvas

                particles.forEach { p ->
                    val distFromTrash = if (isRtl) p.normX else (1f - p.normX)
                    val localLife = (wipeT - distFromTrash) / 0.78f
                    if (localLife <= 0f || localLife >= 1f) return@forEach

                    val eased = 1f - (1f - localLife) * (1f - localLife)
                    val sway = sin(localLife * 5.2f + p.phase) * 6.dp.toPx()
                    val px = p.normX * w + p.driftX.dp.toPx() * eased + sway
                    val py = p.normY * h + p.driftY.dp.toPx() * eased

                    val twinkle = 0.68f + 0.32f * sin(localLife * 10f + p.phase)
                    val pAlpha = ((1f - localLife) * twinkle).coerceIn(0f, 1f)
                    val r = (p.radiusDp.dp.toPx() * (1f - localLife * 0.48f)).coerceAtLeast(0.5.dp.toPx())

                    val color = when {
                        p.colorMix < 0.44f -> palette.accentLight
                        p.colorMix < 0.78f -> palette.accentPrimary
                        else -> palette.error
                    }

                    if (p.radiusDp > 1.35f) {
                        drawCircle(
                            color = color.copy(alpha = pAlpha * 0.24f),
                            radius = r * 2.0f,
                            center = Offset(px, py)
                        )
                    }
                    drawCircle(
                        color = color.copy(alpha = pAlpha),
                        radius = r,
                        center = Offset(px, py)
                    )
                }
            }
        }
    }
}

/**
 * A letter is only held shut while it is genuinely waiting for its own date. Once the date has
 * passed, or the service refused to seal it, the words must be readable: a card that can never
 * open is silent data loss.
 */
internal fun isLetterLocked(message: CapsuleMessage, nowMillis: Long): Boolean =
    message.status != DeliveryStatus.DELIVERED &&
        !message.notSealed &&
        message.deliveryAtMillis > nowMillis

@Composable
private fun SealedEnvelopeCard(
    message: CapsuleMessage,
    isLocked: Boolean,
    nowMillis: Long,
    isArabic: Boolean,
    strings: AppStrings,
    isPlaying: Boolean,
    onTogglePlayVoice: () -> Unit,
    onQuickDeleteTap: () -> Unit,
    onRequestVerifiedDelete: () -> Unit
) {
    val palette = LocalFmPalette.current
    val language = LocalAppLanguage.current
    val useSystemFont = LocalUseSystemFont.current
    val supportingFamily = appSupportingFontFamily(language, useSystemFont)
    val reducedMotion = LocalReducedMotion.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var revealed by remember(message.id, isLocked) { mutableStateOf(false) }

    val holdDeleteProgress = remember(message.id) { Animatable(0f) }
    val danger = holdDeleteProgress.value

    // Shared calm continuous wave phase so gold resting wave and red delete curve stay seamlessly synced
    val wavePhaseState = if (!reducedMotion) {
        rememberInfiniteTransition(label = "card_wave_phase_${message.id}").animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shared_wave_phase"
        )
    } else {
        null
    }
    val wavePhase = wavePhaseState?.value ?: 0f

    // Exact measured coordinates relative to the card's outer Box for pixel-perfect curving into the trash icon
    var cardRootPos by remember { mutableStateOf(Offset.Zero) }
    var cardSize by remember { mutableStateOf(Size.Zero) }
    var trashCenterInCard by remember { mutableStateOf(Offset.Zero) }
    var barLeftInCard by remember { mutableStateOf(0f) }
    var barRightInCard by remember { mutableStateOf(0f) }
    var barMidYInCard by remember { mutableStateOf(0f) }
    var headerBottomInCard by remember { mutableStateOf(0f) }

    val progress = remember(nowMillis, message.createdAtMillis, message.deliveryAtMillis) {
        if (nowMillis >= message.deliveryAtMillis || message.deliveryAtMillis <= message.createdAtMillis) {
            1f
        } else {
            val totalSpan = (message.deliveryAtMillis - message.createdAtMillis).toDouble()
            val elapsed = (nowMillis - message.createdAtMillis).coerceAtLeast(0L).toDouble()
            (elapsed / totalSpan).coerceIn(0.0, 1.0).toFloat()
        }
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 900, easing = LinearEasing),
        label = "card_real_progress"
    )

    val baseBorderColor = if (isLocked) {
        palette.accentBorder.copy(alpha = 0.42f)
    } else {
        palette.accentPrimary.copy(alpha = 0.85f)
    }
    val borderColor = lerp(baseBorderColor, palette.error.copy(alpha = 0.92f), danger)

    val typeLabel = if (message.type == MessageType.VOICE) {
        strings.vaultSealedVoiceLabel
    } else {
        strings.vaultSealedNoteLabel
    }

    val dropT = ((danger - 0.84f) / 0.16f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                cardRootPos = coords.positionInRoot()
                cardSize = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
            }
            .clip(RoundedCornerShape(18.dp))
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        palette.surfaceElevated.copy(alpha = if (isLocked) 0.86f else 0.96f),
                        palette.surfacePrimary.copy(alpha = 0.94f)
                    )
                )
            )
            .background(palette.error.copy(alpha = 0.08f * danger))
            .border(
                width = if (isLocked) 1.dp + (0.3f * danger).dp else 1.3.dp,
                color = borderColor,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(enabled = !isLocked) {
                revealed = !revealed
            }
            .testTag("vault_card_${message.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        val localTop = coords.positionInRoot().y - cardRootPos.y
                        headerBottomInCard = localTop + coords.size.height.toFloat()
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp)
                ) {
                    if (isLocked) {
                        if (message.type == MessageType.VOICE) {
                            SealedGoldenWaveformPlaceholder(
                                seed = message.id.hashCode(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                                    .testTag("vault_voice_wave_${message.id}")
                            )
                        } else {
                            CrispGoldenRedactedLines(
                                seed = message.id.hashCode(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vault_blurred_text_${message.id}")
                            )
                        }
                    } else {
                        Text(
                            text = typeLabel,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = supportingFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (revealed) strings.vaultTapToHide else strings.vaultReadyToOpen,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = supportingFamily,
                                fontSize = 12.sp
                            ),
                            color = palette.accentLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot() - cardRootPos
                            trashCenterInCard = Offset(
                                x = pos.x + coords.size.width / 2f,
                                y = pos.y + coords.size.height / 2f
                            )
                        }
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.error.copy(alpha = 0.16f * danger))
                        .pointerInput(message.id) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                var completed = false
                                val fillJob: Job = scope.launch {
                                    holdDeleteProgress.animateTo(
                                        targetValue = 1f,
                                        animationSpec = tween(
                                            durationMillis = 1800,
                                            easing = LinearEasing
                                        )
                                    )
                                    completed = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onRequestVerifiedDelete()
                                    delay(260L)
                                    holdDeleteProgress.animateTo(
                                        targetValue = 0f,
                                        animationSpec = tween(durationMillis = 300)
                                    )
                                }

                                val released = waitForUpOrCancellation()
                                if (!completed) {
                                    fillJob.cancel()
                                    // Any real release before the hold completes asks for the same
                                    // verified delete. Previously a release between roughly 0.4s and
                                    // 1.8s fell into a dead zone: no delete, no message, nothing.
                                    if (released != null) {
                                        onQuickDeleteTap()
                                    }
                                    scope.launch {
                                        holdDeleteProgress.animateTo(
                                            targetValue = 0f,
                                            animationSpec = tween(durationMillis = 260)
                                        )
                                    }
                                }
                            }
                        }
                        .testTag("vault_delete_button_${message.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    val trashTint = lerp(palette.textMuted.copy(alpha = 0.85f), palette.error, danger)
                    val trashCatchPulse = sin(dropT * PI).toFloat()
                    val trashScale = 1f + 0.16f * danger + 0.18f * trashCatchPulse
                    Image(
                        painter = painterResource(id = R.drawable.ic_vault_trash),
                        contentDescription = strings.delete,
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.tint(trashTint),
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer {
                                scaleX = trashScale
                                scaleY = trashScale
                            }
                    )
                }
            }

            // A card says plainly when the service does not hold this letter, so a sealed-looking
            // card never quietly means two different things.
            val sealNotice = when {
                message.unreadable -> strings.vaultUnreadableNotice
                message.notSealed -> strings.vaultNotSealedNotice
                message.unsynced -> strings.vaultUnsyncedNotice
                message.pendingSeal -> strings.vaultPendingSealNotice
                else -> null
            }
            if (sealNotice != null) {
                Text(
                    text = sealNotice,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = supportingFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    ),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .testTag("vault_not_sealed_notice")
                )
            }

            if (isLocked) {
                Spacer(Modifier.height(6.dp))

                // Google M3 Expressive wavy progress track — stays wavy in both normal and delete states
                WavyEnvelopeProgressBar(
                    progress = animatedProgress,
                    wavePhase = wavePhase,
                    hideLeadingIcon = danger > 0.005f,
                    dangerProgress = danger,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot() - cardRootPos
                            barLeftInCard = pos.x
                            barRightInCard = pos.x + coords.size.width.toFloat()
                            barMidYInCard = pos.y + coords.size.height / 2f
                        }
                        .testTag("vault_wavy_progress_${message.id}")
                )

                Spacer(Modifier.height(5.dp))

                // Clean dates only — sent date & opening date
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.vaultSentOnLabel(DateUtils.formatDate(message.createdAtMillis, strings)),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = supportingFamily,
                            fontSize = 11.sp
                        ),
                        color = palette.textSecondary.copy(alpha = 0.72f)
                    )
                    Text(
                        text = strings.vaultOpensOnLabel(
                            "${DateUtils.formatDate(message.deliveryAtMillis, strings)} • ${DateUtils.formatTime(message.deliveryAtMillis)}"
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = supportingFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = palette.accentLight
                    )
                }
            } else {
                AnimatedVisibility(
                    visible = revealed,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(modifier = Modifier.padding(top = 14.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(palette.accentPrimary.copy(alpha = 0.30f))
                        )
                        Spacer(Modifier.height(12.dp))

                        if (message.type == MessageType.VOICE) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.accentContainer)
                                        .clickable { onTogglePlayVoice() }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) FmIcons.Pause else FmIcons.Play,
                                        contentDescription = if (isPlaying) strings.voicePause else strings.voicePlay,
                                        tint = palette.accentLight,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        text = if (isPlaying) strings.voicePause else strings.voicePlay,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = supportingFamily
                                        ),
                                        color = palette.accentLight
                                    )
                                }
                        } else {
                            // The body wraps inside the card and the card grows with it. A letter long
                            // enough to fill the screen scrolls inside itself rather than running off
                            // the card, so no part of what the person wrote is ever cut away.
                            val bodyScroll = rememberScrollState()
                            Text(
                                text = message.content,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 420.dp)
                                    .verticalScroll(bodyScroll)
                                    .onGloballyPositioned { coords ->
                                        android.util.Log.i(
                                            "FuturityBodyNode",
                                            "id=${message.id} pos=${coords.positionInRoot()}" +
                                                " size=${coords.size.width}x${coords.size.height}" +
                                                " cardW=${cardSize.width}"
                                        )
                                    },
                                softWrap = true,
                                // Reports the drawn paragraph and the card it sits in, in one line,
                                // so a device frame can be explained instead of argued about.
                                onTextLayout = { layout ->
                                    android.util.Log.i(
                                        "FuturityBody",
                                        "id=${message.id} size=${layout.size.width}x${layout.size.height}" +
                                            " lines=${layout.lineCount} ovW=${layout.didOverflowWidth}" +
                                            " ovH=${layout.didOverflowHeight} cardW=${cardSize.width}" +
                                            " contentW=${cardSize.width - 2 * with(density) { 15.dp.toPx() }}" +
                                            " lineEnd0=${layout.getLineEnd(0)} lineWidth0=${layout.multiParagraph.getLineWidth(0)}" +
                                            " lineRight0=${layout.getLineRight(0)} lineLeft0=${layout.getLineLeft(0)}"
                                    )
                                },
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = appDisplayFontFamily(language, useSystemFont),
                                    fontSize = if (isArabic) 20.sp else 22.sp,
                                    lineHeight = if (isArabic) 32.sp else 28.sp
                                ),
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }
        }

        // Full-card overlay rendering the wavy red track bending smoothly up into the trash icon
        // and carrying the dart icon right inside the trash bin.
        if (danger > 0.005f && cardSize.width > 0f && trashCenterInCard != Offset.Zero) {
            val hPadPx = with(density) { 15.dp.toPx() }
            val effectiveLeft = if (isLocked && barRightInCard > barLeftInCard) barLeftInCard else hPadPx
            val effectiveRight = if (isLocked && barRightInCard > barLeftInCard) barRightInCard else (cardSize.width - hPadPx)
            val effectiveMidY = if (isLocked && barMidYInCard > 0f) {
                barMidYInCard
            } else {
                (headerBottomInCard + with(density) { 4.dp.toPx() }).coerceAtMost(cardSize.height - with(density) { 6.dp.toPx() })
            }

            DeleteCurveIntoTrashOverlay(
                dangerProgress = danger,
                realProgress = if (isLocked) animatedProgress else 0f,
                wavePhase = wavePhase,
                isRtl = isRtl,
                barLeft = effectiveLeft,
                barRight = effectiveRight,
                barMidY = effectiveMidY,
                trashCenter = trashCenterInCard,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

/**
 * Overlay rendered while the user holds down the delete button:
 * 1. Keeps the exact sinusoidal wavy bar shape and sweeps vivid crimson red across it.
 * 2. Smoothly curves the wavy red path upward via a quadratic bezier right into the trash icon center.
 * 3. Carries the dart icon (`ic_settings_back`) along the curve tangent and shrinks it into the bin.
 */
@Composable
private fun DeleteCurveIntoTrashOverlay(
    dangerProgress: Float,
    realProgress: Float,
    wavePhase: Float,
    isRtl: Boolean,
    barLeft: Float,
    barRight: Float,
    barMidY: Float,
    trashCenter: Offset,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    val density = LocalDensity.current
    val danger = dangerProgress.coerceIn(0f, 1f)

    val strokePx = with(density) { 2.8.dp.toPx() }
    val glowPx = with(density) { 6.8.dp.toPx() }
    val ampPx = with(density) { 2.4.dp.toPx() }
    val wavelengthPx = with(density) { 26.dp.toPx() }
    val badgeSize = 20.dp
    val badgeSizePx = with(density) { badgeSize.toPx() }
    val bendRadiusPx = with(density) { 34.dp.toPx() }

    val startX = if (isRtl) barRight - strokePx else barLeft + strokePx
    val bendStartX = if (isRtl) {
        (trashCenter.x + bendRadiusPx).coerceAtMost(startX - with(density) { 12.dp.toPx() })
    } else {
        (trashCenter.x - bendRadiusPx).coerceAtLeast(startX + with(density) { 12.dp.toPx() })
    }

    val p0 = Offset(bendStartX, barMidY)
    val p1 = Offset(trashCenter.x, barMidY)
    val p2 = Offset(trashCenter.x, trashCenter.y)

    val trackT = (danger / 0.56f).coerceIn(0f, 1f)
    val arcT = ((danger - 0.56f) / 0.30f).coerceIn(0f, 1f)
    val dropT = ((danger - 0.84f) / 0.16f).coerceIn(0f, 1f)

    val waveHeadX = startX + (bendStartX - startX) * trackT
    val usableSpanPx = ((barRight - barLeft) - badgeSizePx).coerceAtLeast(1f)
    val realIconCenterX = if (isRtl) {
        barRight - badgeSizePx / 2f - usableSpanPx * realProgress
    } else {
        barLeft + badgeSizePx / 2f + usableSpanPx * realProgress
    }

    val hasPassedRealIcon = if (isRtl) waveHeadX <= realIconCenterX else waveHeadX >= realIconCenterX

    // Compute exact flying dart position & tangent angle in degrees
    val dartPos: Offset
    val dartAngleDeg: Float
    if (arcT > 0f) {
        val u = arcT
        val inv = 1f - u
        val bx = inv * inv * p0.x + 2f * inv * u * p1.x + u * u * p2.x
        val by = inv * inv * p0.y + 2f * inv * u * p1.y + u * u * p2.y
        val dx = 2f * inv * (p1.x - p0.x) + 2f * u * (p2.x - p1.x)
        val dy = 2f * inv * (p1.y - p0.y) + 2f * u * (p2.y - p1.y)
        dartPos = Offset(bx, by)
        dartAngleDeg = (atan2(dy.toDouble(), dx.toDouble()) * (180.0 / PI)).toFloat()
    } else {
        val activeX = if (hasPassedRealIcon) waveHeadX else realIconCenterX
        val dist = kotlin.math.abs(activeX - startX)
        val waveY = if (hasPassedRealIcon) {
            barMidY + ampPx * sin((dist / wavelengthPx) * (2f * PI).toFloat() - wavePhase)
        } else {
            barMidY
        }
        dartPos = Offset(activeX, waveY)
        dartAngleDeg = if (isRtl) 180f else 0f
    }

    val dartScale = (1f - 0.82f * dropT).coerceIn(0.18f, 1f)
    val dartAlpha = (1f - dropT).coerceIn(0f, 1f)

    Box(modifier = modifier, contentAlignment = AbsoluteAlignment.TopLeft) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val path = Path()
            val stepPx = 2.dp.toPx()
            val horizSpan = kotlin.math.abs(waveHeadX - startX)
            val horizSteps = (horizSpan / stepPx).toInt().coerceAtLeast(1)

            // 1. Wavy horizontal red segment preserving the exact Google M3 sinusoidal silhouette
            for (i in 0..horizSteps) {
                val t = i.toFloat() / horizSteps.toFloat()
                val x = startX + (waveHeadX - startX) * t
                val dist = kotlin.math.abs(x - startX)
                val y = barMidY + ampPx * sin((dist / wavelengthPx) * (2f * PI).toFloat() - wavePhase)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }

            // 2. Smooth curved wavy arc bending upward straight into the trash bin center
            if (arcT > 0f) {
                val baseDist = kotlin.math.abs(bendStartX - startX)
                val arcSteps = (26f * arcT).toInt().coerceAtLeast(4)
                var accumDist = baseDist
                var prevPt = p0
                for (i in 1..arcSteps) {
                    val u = (i.toFloat() / arcSteps.toFloat()) * arcT
                    val inv = 1f - u
                    val bx = inv * inv * p0.x + 2f * inv * u * p1.x + u * u * p2.x
                    val by = inv * inv * p0.y + 2f * inv * u * p1.y + u * u * p2.y
                    val pt = Offset(bx, by)
                    val segDx = pt.x - prevPt.x
                    val segDy = pt.y - prevPt.y
                    accumDist += sqrt(segDx * segDx + segDy * segDy)
                    prevPt = pt

                    // Tangent & perpendicular normal so the wave continues smoothly around the bend
                    val tx = 2f * inv * (p1.x - p0.x) + 2f * u * (p2.x - p1.x)
                    val ty = 2f * inv * (p1.y - p0.y) + 2f * u * (p2.y - p1.y)
                    val tLen = sqrt(tx * tx + ty * ty).coerceAtLeast(0.001f)
                    val nx = -ty / tLen
                    val ny = tx / tLen
                    val envFade = (1f - u * 0.80f).coerceIn(0.18f, 1f)
                    val offsetMag = ampPx * envFade * sin((accumDist / wavelengthPx) * (2f * PI).toFloat() - wavePhase)

                    path.lineTo(bx + nx * offsetMag, by + ny * offsetMag)
                }
            }

            drawPath(
                path = path,
                color = palette.error.copy(alpha = 0.24f),
                style = Stroke(width = glowPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = palette.error,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Flying dart icon riding the wave tip, rotating upward along the curve, and dropping inside the bin
        Box(
            modifier = Modifier
                .absoluteOffset {
                    IntOffset(
                        x = (dartPos.x - badgeSizePx / 2f).roundToInt(),
                        y = (dartPos.y - badgeSizePx / 2f).roundToInt()
                    )
                }
                .size(badgeSize)
                .graphicsLayer {
                    rotationZ = dartAngleDeg
                    scaleX = dartScale
                    scaleY = dartScale
                    alpha = dartAlpha
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_settings_back),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(lerp(palette.accentLight, palette.error, (danger * 1.4f).coerceIn(0f, 1f))),
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

/**
 * Google Material 3 Expressive wavy linear progress bar with the user's dart icon
 * riding at the real elapsed edge of the wave (supports both LTR and RTL seamlessly).
 * Keeps the delicate wavy silhouette visible along the entire bar even at 0%.
 */
@Composable
private fun WavyEnvelopeProgressBar(
    progress: Float,
    wavePhase: Float,
    hideLeadingIcon: Boolean = false,
    dangerProgress: Float = 0f,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val realProgress = progress.coerceIn(0f, 1f)
    val danger = dangerProgress.coerceIn(0f, 1f)
    val badgeSize = 20.dp

    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val badgeSizePx = with(density) { badgeSize.toPx() }
        val usableSpanPx = (totalWidthPx - badgeSizePx).coerceAtLeast(1f)
        val iconStartPx = usableSpanPx * realProgress

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val midY = size.height / 2f
            val strokePx = 2.6.dp.toPx()
            val ampPx = 2.4.dp.toPx()
            val wavelengthPx = 26.dp.toPx()
            val gapPx = 6.dp.toPx()
            val step = 2.dp.toPx()

            val tipX = if (isRtl) {
                w - badgeSizePx / 2f - iconStartPx
            } else {
                badgeSizePx / 2f + iconStartPx
            }
            val waveOriginX = if (isRtl) w - strokePx else strokePx

            // Fade out the resting bar cleanly before the red delete wave bends upward so no thread lingers underneath
            val remFade = (1f - (danger / 0.36f)).coerceIn(0f, 1f)
            val activeFade = (1f - (danger / 0.50f)).coerceIn(0f, 1f)

            // 1. Subtle wavy remaining track ahead of the dart icon so the wave is always unmistakable
            if (remFade > 0.01f) {
                val remStartX = if (isRtl) strokePx else (tipX + badgeSizePx / 2f + gapPx).coerceAtMost(w - strokePx)
                val remEndX = if (isRtl) (tipX - badgeSizePx / 2f - gapPx).coerceAtLeast(strokePx) else (w - strokePx)
                val remSpan = remEndX - remStartX
                if (remSpan > 4.dp.toPx()) {
                    val remPath = Path()
                    val remSteps = (remSpan / step).toInt().coerceAtLeast(4)
                    for (i in 0..remSteps) {
                        val t = i.toFloat() / remSteps.toFloat()
                        val x = remStartX + remSpan * t
                        val dist = kotlin.math.abs(x - waveOriginX)
                        val y = midY + (ampPx * 0.72f) * sin((dist / wavelengthPx) * (2f * PI).toFloat() - wavePhase)
                        if (i == 0) remPath.moveTo(x, y) else remPath.lineTo(x, y)
                    }
                    drawPath(
                        path = remPath,
                        color = palette.accentPrimary.copy(alpha = 0.24f * remFade),
                        style = Stroke(
                            width = 2.1.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }

            // 2. Active bright gold wavy path behind the dart icon for real elapsed duration only
            if (activeFade > 0.01f) {
                val waveEndX = if (isRtl) {
                    (tipX + badgeSizePx / 2f + 2.dp.toPx()).coerceAtMost(w)
                } else {
                    (tipX - badgeSizePx / 2f - 2.dp.toPx()).coerceAtLeast(0f)
                }
                val activeSpan = if (isRtl) (waveOriginX - waveEndX) else (waveEndX - waveOriginX)

                if (activeSpan > 2.dp.toPx()) {
                    val path = Path()
                    val steps = (activeSpan / step).toInt().coerceAtLeast(4)
                    for (i in 0..steps) {
                        val t = i.toFloat() / steps.toFloat()
                        val x = waveOriginX + (waveEndX - waveOriginX) * t
                        val dist = kotlin.math.abs(x - waveOriginX)
                        val y = midY + ampPx * sin((dist / wavelengthPx) * (2f * PI).toFloat() - wavePhase)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }

                    val waveBrush = Brush.horizontalGradient(
                        colors = listOf(
                            palette.accentMuted.copy(alpha = activeFade),
                            palette.accentPrimary.copy(alpha = activeFade),
                            palette.accentLight.copy(alpha = activeFade)
                        ),
                        startX = waveOriginX,
                        endX = waveEndX
                    )

                    drawPath(
                        path = path,
                        brush = waveBrush,
                        style = Stroke(
                            width = strokePx,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }

        // Bare horizontal dart send icon (ic_settings_back) riding at the real elapsed edge
        if (!hideLeadingIcon) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(x = iconStartPx.roundToInt(), y = 0) }
                    .size(badgeSize),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_settings_back),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(palette.accentLight),
                    modifier = Modifier
                        .size(17.dp)
                        .graphicsLayer {
                            if (isRtl) {
                                scaleX = -1f
                            }
                        }
                )
            }
        }
    }
}

/**
 * Crisp, sharp metallic gold redacted word-bars representing a hidden letter
 * without muddy blur or leaking any real content.
 */
@Composable
private fun CrispGoldenRedactedLines(
    seed: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current

    val shimmerState = if (!reducedMotion) {
        rememberInfiniteTransition(label = "vault_text_foil_shimmer").animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "foil_x"
        )
    } else {
        null
    }

    val row1 = remember(seed) {
        if (seed and 1 == 0) listOf(0.28f, 0.36f, 0.18f) else listOf(0.22f, 0.42f, 0.20f)
    }
    val row2 = remember(seed) {
        if (seed and 2 == 0) listOf(0.32f, 0.24f) else listOf(0.20f, 0.38f)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        listOf(row1, row2).forEachIndexed { rowIdx, fractions ->
            val rowAlpha = if (rowIdx == 0) 0.90f else 0.62f
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                fractions.forEachIndexed { segIdx, frac ->
                    val sweep = shimmerState?.value ?: 0.5f
                    val center = (rowIdx * 0.22f + segIdx * 0.30f + 0.18f)
                    val shine = (1f - kotlin.math.abs(sweep - center) * 2.2f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .weight(frac)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        palette.accentMuted.copy(alpha = (0.34f + 0.24f * shine) * rowAlpha),
                                        palette.accentLight.copy(alpha = (0.58f + 0.36f * shine) * rowAlpha),
                                        palette.accentPrimary.copy(alpha = (0.38f + 0.24f * shine) * rowAlpha)
                                    )
                                )
                            )
                    )
                }
                Spacer(Modifier.weight((1f - fractions.sum()).coerceAtLeast(0.05f)))
            }
        }
    }
}

/**
 * Animated golden audio waveform matching the live recording pill style
 * (`FmMiniGoldWaveform`) so locked voice cards look alive without exposing playback.
 */
@Composable
private fun SealedGoldenWaveformPlaceholder(
    seed: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current

    val phaseState = if (!reducedMotion) {
        rememberInfiniteTransition(label = "vault_voice_live_wave").animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "voice_live_phase"
        )
    } else {
        null
    }

    val phaseOffset = remember(seed) { ((seed and 0xFF) / 255f) * (2f * PI).toFloat() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val barWidth = 2.8.dp.toPx()
        val gap = 3.2.dp.toPx()
        val pitch = barWidth + gap
        val barCount = ((w + gap) / pitch).toInt().coerceAtLeast(12)
        val totalUsedWidth = barCount * barWidth + (barCount - 1) * gap
        val startX = (w - totalUsedWidth) / 2f
        val cy = h / 2f
        val phase = phaseState?.value ?: 0f

        val baseColor = palette.accentPrimary
        val peakColor = palette.accentLight

        for (i in 0 until barCount) {
            val normX = i.toFloat() / (barCount - 1).coerceAtLeast(1).toFloat()
            val envelope = sin(normX * PI).toFloat().coerceIn(0.26f, 1f)

            // Smooth, calm breathing motion using C1-continuous sine waves (no sharp bounces)
            val w1 = (sin(i * 0.50f - phase + phaseOffset) * 0.5f + 0.5f)
            val w2 = (sin(i * 0.28f + phase - phaseOffset * 0.5f) * 0.5f + 0.5f)
            val w3 = (sin(i * 0.92f - phase * 2f + phaseOffset * 0.25f) * 0.5f + 0.5f)
            val raw = ((w1 * 0.56f + w2 * 0.30f + w3 * 0.14f) * envelope).coerceIn(0.08f, 1f)

            val level = (0.20f + raw * 0.74f).coerceIn(0.20f, 0.94f)
            val barH = (h * level).coerceAtLeast(3.dp.toPx())
            val x = startX + i * pitch
            val barColor = androidx.compose.ui.graphics.lerp(
                baseColor.copy(alpha = 0.45f + 0.45f * level),
                peakColor,
                ((raw - 0.30f) / 0.48f).coerceIn(0f, 1f)
            )

            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, cy - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

private class MemoryVoiceSource(private var bytes: ByteArray?) : MediaDataSource() {
    @Synchronized override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        val data = bytes ?: return -1
        if (position < 0 || position >= data.size) return -1
        val count = minOf(size, data.size - position.toInt())
        data.copyInto(buffer, offset, position.toInt(), position.toInt() + count)
        return count
    }
    @Synchronized override fun getSize(): Long = bytes?.size?.toLong() ?: 0L
    @Synchronized override fun close() { bytes?.fill(0); bytes = null }
}
