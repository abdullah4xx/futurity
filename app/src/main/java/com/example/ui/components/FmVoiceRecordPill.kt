package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmMotion
import com.example.ui.theme.LocalFmPalette
import java.util.Locale
import kotlin.math.roundToInt

enum class VoiceCapturePhase {
    IDLE,
    HOLDING,
    LOCKED,
    PAUSED
}

fun formatVoiceDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

/**
 * Floating WhatsApp-style Lock Capsule hovering above the trailing circular gold mic button
 * while the user holds to record. As the user slides upward, the lock tightens, brightens,
 * and visually snaps closed at [lockProgress] == 1f.
 */
@Composable
fun FmVoiceLockCapsule(
    visible: Boolean,
    lockProgress: Float,
    locked: Boolean = false,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val palette = LocalFmPalette.current
    val pulseShift: Float
    if (reducedMotion || !visible || locked) {
        pulseShift = 0f
    } else {
        val transition = rememberInfiniteTransition(label = "voice_lock_chevron")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "chevron_drift"
        )
        pulseShift = anim
    }

    val isClosed = locked || lockProgress >= 0.72f
    val lockIconScale by animateFloatAsState(
        targetValue = if (locked) 1.24f else if (isClosed) 1.12f else 1f,
        animationSpec = FmMotion.pressSpring(),
        label = "voice_lock_icon_scale"
    )
    val lockedLiftDp by animateFloatAsState(
        targetValue = if (locked) -4f else 0f,
        animationSpec = FmMotion.pressSpring(),
        label = "voice_lock_capsule_lift"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)) + slideInVertically(initialOffsetY = { it / 3 }) + scaleIn(initialScale = 0.86f),
        exit = fadeOut(tween(240)) + scaleOut(targetScale = 0.88f),
        modifier = modifier
    ) {
        val p = if (locked) 1f else lockProgress.coerceIn(0f, 1f)
        val borderBrush = Brush.verticalGradient(
            colors = listOf(
                palette.accentLight.copy(alpha = 0.78f + 0.22f * p),
                palette.accentPrimary.copy(alpha = 0.52f + 0.38f * p),
                palette.accentMuted.copy(alpha = 0.75f)
            )
        )
        val fillBrush = Brush.verticalGradient(
            colors = listOf(
                if (locked) palette.lockFillTopLocked else palette.lockFillTop,
                palette.lockFillBot
            )
        )

        Column(
            modifier = Modifier
                .graphicsLayer { translationY = lockedLiftDp.dp.toPx() }
                .width(44.dp)
                .height(78.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(fillBrush)
                .border(width = if (locked) 1.5.dp else 1.2.dp, brush = borderBrush, shape = RoundedCornerShape(24.dp))
                .padding(vertical = 10.dp)
                .testTag("voice_lock_capsule"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier.size(28.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isClosed) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_vault_lock),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.tint(palette.accentLight),
                        modifier = Modifier.size((19f * lockIconScale).dp)
                    )
                } else {
                    Icon(
                        imageVector = FmIcons.LockOpen,
                        contentDescription = null,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size((20f * lockIconScale).dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .alpha((1f - p * 0.95f).coerceIn(0f, 1f))
                    .offset {
                        IntOffset(x = 0, y = (-pulseShift * 5.dp.toPx()).roundToInt())
                    }
            ) {
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowUp,
                    contentDescription = null,
                    tint = palette.accentLight.copy(alpha = 0.92f),
                    modifier = Modifier.size(16.dp)
                )
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowUp,
                    contentDescription = null,
                    tint = palette.accentPrimary.copy(alpha = 0.50f),
                    modifier = Modifier
                        .size(14.dp)
                        .offset(y = (-7).dp)
                )
            }
        }
    }
}

/**
 * Inside-the-pill live recording content seamlessly replacing the text input during
 * HOLDING, LOCKED, and PAUSED phases while keeping the exact 52dp obsidian + gold silhouette.
 */
@Composable
fun FmVoiceRecordTrackContent(
    phase: VoiceCapturePhase,
    elapsedMsProvider: () -> Long,
    amplitudesProvider: () -> List<Float>,
    cancelProgress: Float,
    isRtl: Boolean,
    onDeleteClick: () -> Unit,
    onTogglePauseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val reducedMotion = LocalReducedMotion.current
    val palette = LocalFmPalette.current
    val isActive = phase == VoiceCapturePhase.HOLDING || phase == VoiceCapturePhase.LOCKED
    val dotAlpha: Float
    if (reducedMotion || !isActive) {
        dotAlpha = if (phase == VoiceCapturePhase.PAUSED) 0.42f else 1f
    } else {
        val transition = rememberInfiniteTransition(label = "rec_dot_pulse")
        val anim by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 760, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "rec_dot_alpha"
        )
        dotAlpha = anim
    }

    val slideHintOffsetPx = if (phase == VoiceCapturePhase.HOLDING) {
        val dir = if (isRtl) 1f else -1f
        dir * cancelProgress.coerceIn(0f, 1f) * 26f
    } else {
        0f
    }

    AnimatedContent(
        targetState = phase == VoiceCapturePhase.HOLDING,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
                fadeIn(tween(180, easing = FmMotion.EaseOutElegant)) togetherWith
                    fadeOut(tween(130, easing = FmMotion.EaseOutElegant))
            }
        },
        modifier = modifier.fillMaxWidth(),
        label = "voice_track_mode_morph"
    ) { isHoldingMode ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(
                    start = if (isHoldingMode) 18.dp else 4.dp,
                    end = if (isHoldingMode) 76.dp else 60.dp
                )
                .testTag("voice_record_track"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isHoldingMode) {
                // Delete button visible once locked or paused
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClick = onDeleteClick
                        )
                        .testTag("voice_delete_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_vault_trash),
                        contentDescription = strings.delete,
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.tint(palette.textSecondary.copy(alpha = 0.88f)),
                        modifier = Modifier.size(19.dp)
                    )
                }
            } else {
                // Pulsing accent indicator dot during hold-to-record
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(dotAlpha)
                        .clip(CircleShape)
                        .background(palette.accentPrimary)
                )
                Spacer(Modifier.width(9.dp))
            }

            // Live elapsed timer (+ closed lock badge when hands-free locked)
            if (!isHoldingMode) {
                Image(
                    painter = painterResource(id = R.drawable.ic_vault_lock),
                    contentDescription = strings.voiceLockedLabel,
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(
                        palette.accentPrimary.copy(alpha = if (phase == VoiceCapturePhase.LOCKED) 0.95f else 0.55f)
                    ),
                    modifier = Modifier
                        .size(13.dp)
                        .testTag("voice_locked_badge")
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = formatVoiceDuration(elapsedMsProvider()),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.4.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = if (phase == VoiceCapturePhase.PAUSED) {
                    palette.textSecondary
                } else {
                    palette.accentLight
                },
                maxLines = 1
            )

            Spacer(Modifier.width(10.dp))

            if (isHoldingMode) {
                // High-density live flowing gold waveform + compact slide-to-cancel hint
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .offset { IntOffset(slideHintOffsetPx.roundToInt(), 0) }
                        .alpha((1f - cancelProgress * 0.72f).coerceIn(0.28f, 1f)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    FmMiniGoldWaveform(
                        amplitudesProvider = amplitudesProvider,
                        active = true,
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isRtl) "${strings.voiceSlideToCancel} ›" else "‹ ${strings.voiceSlideToCancel}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = 0.1.sp
                        ),
                        color = palette.textSecondary.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                // Locked/Paused full live waveform + pause/resume control
                FmMiniGoldWaveform(
                    amplitudesProvider = amplitudesProvider,
                    active = phase == VoiceCapturePhase.LOCKED,
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                )
                Spacer(Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClick = onTogglePauseClick
                        )
                        .testTag("voice_pause_resume_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (phase == VoiceCapturePhase.PAUSED) FmIcons.MicFilled else FmIcons.Pause,
                        contentDescription = if (phase == VoiceCapturePhase.PAUSED) strings.voiceResume else strings.voicePause,
                        tint = palette.accentLight,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FmMiniGoldWaveform(
    amplitudesProvider: () -> List<Float>,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    Canvas(modifier = modifier) {
        val amplitudes = amplitudesProvider()
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val barWidth = 2.4.dp.toPx()
        val gap = 2.0.dp.toPx()
        val pitch = barWidth + gap
        val barCount = ((w + gap) / pitch).toInt().coerceIn(14, 52)
        val totalUsed = barCount * barWidth + (barCount - 1) * gap
        val startX = (w - totalUsed).coerceAtLeast(0f)
        val cy = h / 2f

        // Subtle golden center axis filament
        drawLine(
            color = palette.accentMuted.copy(alpha = if (active) 0.22f else 0.14f),
            start = Offset(0f, cy),
            end = Offset(w, cy),
            strokeWidth = 0.8.dp.toPx()
        )

        val baseColor = if (active) palette.accentPrimary else palette.accentMuted.copy(alpha = 0.55f)
        val peakColor = if (active) palette.accentLight else palette.accentMuted.copy(alpha = 0.70f)

        for (i in 0 until barCount) {
            val sampleIdx = amplitudes.size - barCount + i
            val hasSample = sampleIdx in amplitudes.indices
            val raw = if (hasSample) amplitudes[sampleIdx] else 0.04f
            val level = if (hasSample) (0.14f + raw * 0.86f).coerceIn(0.14f, 1f) else 0.11f
            val barH = (h * level).coerceAtLeast(2.6.dp.toPx())
            val x = startX + i * pitch
            val isLeadingTip = active && i == barCount - 1 && amplitudes.isNotEmpty()

            val barColor = when {
                isLeadingTip -> Color.White.copy(alpha = 0.90f)
                !hasSample -> palette.accentMuted.copy(alpha = 0.24f)
                raw > 0.38f -> peakColor.copy(alpha = (0.72f + raw * 0.28f).coerceIn(0f, 1f))
                else -> baseColor.copy(alpha = (0.45f + 0.50f * level).coerceIn(0f, 1f))
            }

            if (isLeadingTip) {
                drawRoundRect(
                    color = peakColor.copy(alpha = 0.32f),
                    topLeft = Offset(x - 1.dp.toPx(), cy - (barH * 1.12f) / 2f),
                    size = Size(barWidth + 2.dp.toPx(), (barH * 1.12f).coerceAtMost(h)),
                    cornerRadius = CornerRadius(barWidth, barWidth)
                )
            }

            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, cy - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/**
 * Compact static/seeded golden waveform strip for previewing a recorded voice note
 * before sealing it with a delivery date.
 */
@Composable
fun FmRecordedWaveformPreview(
    amplitudes: List<Float>,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val barWidth = 2.4.dp.toPx()
        val gap = 2.2.dp.toPx()
        val pitch = barWidth + gap
        val barCount = ((w + gap) / pitch).toInt().coerceIn(14, 48)
        val totalUsed = barCount * barWidth + (barCount - 1) * gap
        val startX = ((w - totalUsed) / 2f).coerceAtLeast(0f)
        val cy = h / 2f

        for (i in 0 until barCount) {
            val norm = i.toFloat() / (barCount - 1).coerceAtLeast(1).toFloat()
            val raw = if (amplitudes.isNotEmpty()) {
                val srcIdx = (norm * (amplitudes.size - 1)).roundToInt().coerceIn(0, amplitudes.lastIndex)
                amplitudes[srcIdx]
            } else {
                0.28f + 0.35f * kotlin.math.abs(kotlin.math.sin(i * 0.72f))
            }
            val level = (0.18f + raw * 0.82f).coerceIn(0.18f, 1f)
            val barH = (h * level).coerceAtLeast(3.dp.toPx())
            val x = startX + i * pitch
            drawRoundRect(
                color = if (raw > 0.40f) palette.accentLight else palette.accentPrimary.copy(alpha = 0.55f + 0.40f * level),
                topLeft = Offset(x, cy - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

