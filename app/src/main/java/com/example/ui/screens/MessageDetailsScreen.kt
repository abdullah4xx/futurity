package com.example.ui.screens

import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.core.util.DateUtils
import com.example.data.model.CapsuleMessage
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.data.model.RainIntensity
import com.example.ui.components.FmCard
import com.example.ui.components.FmConfirmDialog
import com.example.ui.components.FmNoticeBanner
import com.example.ui.components.FmSectionDivider
import com.example.ui.components.FmStatusPill
import com.example.ui.components.FmTopBar
import com.example.ui.components.GoldenRainMode
import com.example.ui.components.GoldenRainOverlay
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FmSpacing
import kotlinx.coroutines.delay

@Composable
fun MessageDetailsScreen(
    message: CapsuleMessage,
    goldenRainEnabled: Boolean,
    intensity: RainIntensity,
    onBack: () -> Unit,
    onEditDraft: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    val reducedMotion = LocalReducedMotion.current
    val isLocked = message.status == DeliveryStatus.UPCOMING
    val isDelivered = message.status == DeliveryStatus.DELIVERED

    var revealed by remember(message.id) { mutableStateOf(reducedMotion || !isDelivered) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(message.id) {
        if (isDelivered) revealed = true
    }

    val contentAlpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = FmMotion.smoothTween(FmMotion.RevealMs),
        label = "reveal_alpha"
    )

    BackHandler(enabled = true) { onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.BackgroundPrimary)
    ) {
        if (isDelivered) {
            GoldenRainOverlay(
                modifier = Modifier.fillMaxSize(),
                mode = GoldenRainMode.REVEAL,
                enabled = goldenRainEnabled,
                intensity = intensity,
                burstKey = message.id.hashCode()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FmTopBar(
                title = strings.detailsTitle,
                onBack = onBack,
                trailing = {
                    Row {
                        if (message.status == DeliveryStatus.DRAFT && message.type == MessageType.TEXT) {
                            IconButton(
                                onClick = onEditDraft,
                                modifier = Modifier.testTag("details_edit_button")
                            ) {
                                Icon(
                                    imageVector = FmIcons.Edit,
                                    contentDescription = strings.edit,
                                    tint = FmColors.GoldPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("details_delete_button")
                        ) {
                            Icon(
                                imageVector = FmIcons.Delete,
                                contentDescription = strings.delete,
                                tint = FmColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            )
            FmSectionDivider()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = FmSpacing.ScreenHorizontal, vertical = FmSpacing.Lg)
                    .alpha(contentAlpha)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FmStatusPill(status = message.status)
                    Text(
                        text = strings.writtenOn(DateUtils.formatShortDate(message.createdAtMillis, strings)),
                        style = MaterialTheme.typography.labelSmall,
                        color = FmColors.TextMuted
                    )
                }

                Spacer(Modifier.height(FmSpacing.Lg))

                Text(
                    text = message.title.ifBlank { strings.personalNote },
                    style = MaterialTheme.typography.displayMedium,
                    color = FmColors.TextPrimary
                )

                Spacer(Modifier.height(FmSpacing.Xs))

                Text(
                    text = if (message.recipientName != null) {
                        "${strings.recipientPrefix}: ${message.recipientName}"
                    } else strings.personalNote,
                    style = MaterialTheme.typography.labelMedium,
                    color = FmColors.GoldPrimary
                )

                Spacer(Modifier.height(FmSpacing.Xl))

                if (isLocked) {
                    // Future locking sanctuary: do not expose body content
                    val days = DateUtils.daysUntil(message.deliveryAtMillis)
                    FmCard(
                        goldBorder = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = FmSpacing.Xl, horizontal = FmSpacing.Md),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(FmColors.GoldContainer)
                                    .border(1.dp, FmColors.GoldBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = FmIcons.Lock,
                                    contentDescription = null,
                                    tint = FmColors.GoldPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(Modifier.height(FmSpacing.Lg))
                            Text(
                                text = strings.lockedTitle,
                                style = MaterialTheme.typography.headlineLarge,
                                color = FmColors.TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(FmSpacing.Xs))
                            Text(
                                text = strings.lockedBody(DateUtils.formatDate(message.deliveryAtMillis, strings)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = FmColors.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(FmSpacing.Lg))
                            Text(
                                text = strings.daysRemaining(days),
                                style = MaterialTheme.typography.headlineMedium,
                                color = FmColors.GoldLight
                            )
                        }
                    }
                } else if (message.type == MessageType.VOICE) {
                    VoicePlaybackCard(message = message)
                    if (message.content.isNotBlank()) {
                        Spacer(Modifier.height(FmSpacing.Lg))
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyLarge,
                            color = FmColors.TextSecondary
                        )
                    }
                } else {
                    FmSectionDivider()
                    Spacer(Modifier.height(FmSpacing.Lg))
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.12f
                        ),
                        color = FmColors.TextPrimary
                    )
                    Spacer(Modifier.height(FmSpacing.Xxl))
                    Text(
                        text = DateUtils.formatDate(message.deliveryAtMillis, strings),
                        style = MaterialTheme.typography.labelMedium,
                        color = FmColors.TextMuted
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        FmConfirmDialog(
            title = strings.deleteMessageTitle,
            body = strings.deleteMessageBody,
            confirmText = strings.delete,
            dismissText = strings.cancel,
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDelete()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun VoicePlaybackCard(message: CapsuleMessage) {
    val strings = LocalAppStrings.current
    val meta = message.voiceMeta
    val durationSec = (meta?.durationSeconds ?: 30).coerceAtLeast(1)
    val peaks = meta?.waveformPeaks?.takeIf { it.isNotEmpty() }
        ?: List(28) { i -> 0.25f + ((i * 37) % 100) / 140f }

    var isPlaying by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    val realPlayer = remember(meta?.localFilePath) {
        val path = meta?.localFilePath
        if (!path.isNullOrBlank() && meta.isSimulated == false) {
            runCatching {
                MediaPlayer().apply {
                    setDataSource(path)
                    prepare()
                }
            }.getOrNull()
        } else null
    }

    DisposableEffect(realPlayer) {
        onDispose {
            runCatching { realPlayer?.release() }
        }
    }

    LaunchedEffect(isPlaying, realPlayer) {
        if (isPlaying) {
            if (realPlayer != null) {
                runCatching {
                    realPlayer.start()
                    while (isPlaying && realPlayer.isPlaying) {
                        progress = (realPlayer.currentPosition.toFloat() / realPlayer.duration.coerceAtLeast(1)).coerceIn(0f, 1f)
                        delay(80)
                    }
                    if (!realPlayer.isPlaying) {
                        isPlaying = false
                        progress = 0f
                    }
                }
            } else {
                // Honest simulated playback timer
                val step = 0.1f / durationSec
                while (isPlaying && progress < 1f) {
                    delay(100)
                    progress = (progress + step).coerceAtMost(1f)
                }
                if (progress >= 1f) {
                    isPlaying = false
                    progress = 0f
                }
            }
        } else {
            runCatching { if (realPlayer?.isPlaying == true) realPlayer.pause() }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)) {
        FmCard(goldBorder = true, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = strings.audioPlaybackTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = FmColors.GoldPrimary
                )
                Spacer(Modifier.height(FmSpacing.Md))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(FmColors.GoldPrimary)
                            .clickable { isPlaying = !isPlaying }
                            .testTag("details_voice_play_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) FmIcons.Pause else FmIcons.Play,
                            contentDescription = if (isPlaying) strings.voicePause else strings.voicePlay,
                            tint = FmColors.OnGold,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(FmSpacing.Md))
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        val count = peaks.size
                        val gap = 4.dp.toPx()
                        val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2.dp.toPx())
                        peaks.forEachIndexed { idx, amp ->
                            val ratio = idx.toFloat() / count
                            val active = ratio <= progress
                            val barH = (amp.coerceIn(0.15f, 1f)) * size.height
                            drawRoundRect(
                                color = if (active) FmColors.GoldPrimary else FmColors.Divider,
                                topLeft = Offset(idx * (barW + gap), (size.height - barH) / 2f),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(FmSpacing.Xs))
                Slider(
                    value = progress,
                    onValueChange = { next ->
                        progress = next
                        realPlayer?.let { p ->
                            runCatching { p.seekTo((next * p.duration).toInt()) }
                        }
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = FmColors.GoldPrimary,
                        activeTrackColor = FmColors.GoldPrimary,
                        inactiveTrackColor = FmColors.Divider
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = DateUtils.formatDuration((progress * durationSec).toInt()),
                        style = MaterialTheme.typography.labelSmall,
                        color = FmColors.TextSecondary
                    )
                    Text(
                        text = DateUtils.formatDuration(durationSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = FmColors.TextMuted
                    )
                }
            }
        }
        if (meta?.isSimulated != false) {
            FmNoticeBanner(
                text = strings.simulatedPlaybackNote,
                icon = FmIcons.Waveform
            )
        }
    }
}
