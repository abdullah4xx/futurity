package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.util.DateUtils
import com.example.data.model.CapsuleMessage
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.data.model.UserAccount
import com.example.ui.components.FmBrandMark
import com.example.ui.components.FmCard
import com.example.ui.components.FmEmptyState
import com.example.ui.components.FmPrimaryButton
import com.example.ui.components.FmSecondaryButton
import com.example.ui.components.FmStatusPill
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmSpacing
import java.util.Calendar

@Composable
fun HomeScreen(
    account: UserAccount?,
    messages: List<CapsuleMessage>,
    onOpenSettings: () -> Unit,
    onOpenFamily: () -> Unit,
    onNewTextMessage: () -> Unit,
    onOpenVoiceRecorder: () -> Unit,
    onOpenMessage: (CapsuleMessage) -> Unit,
    onViewAllMessages: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val nowMillis = remember { System.currentTimeMillis() }
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = DateUtils.greetingForHour(hour, strings)

    val upcoming = remember(messages) {
        messages.filter { it.status == DeliveryStatus.UPCOMING }
            .sortedBy { it.deliveryAtMillis }
    }
    val featured = remember(messages, upcoming) {
        upcoming.firstOrNull()
            ?: messages.firstOrNull { it.status == DeliveryStatus.DELIVERED }
            ?: messages.firstOrNull()
    }
    val previewUpcoming = remember(upcoming, featured) {
        upcoming.filter { it.id != featured?.id }.take(3)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.BackgroundPrimary),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(
                start = FmSpacing.ScreenHorizontal,
                end = FmSpacing.ScreenHorizontal,
                top = FmSpacing.Md,
                bottom = FmSpacing.Xxl
            ),
            verticalArrangement = Arrangement.spacedBy(FmSpacing.Lg)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FmBrandMark(size = 20.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = DateUtils.formatDate(nowMillis, strings),
                                style = MaterialTheme.typography.labelMedium,
                                color = FmColors.TextSecondary
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (account != null) "$greeting, ${account.localizedName(language)}" else greeting,
                            style = MaterialTheme.typography.headlineLarge,
                            color = FmColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenFamily,
                            modifier = Modifier.testTag("home_family_button")
                        ) {
                            Icon(
                                imageVector = FmIcons.Family,
                                contentDescription = strings.familyTitle,
                                tint = FmColors.TextSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("home_settings_button")
                        ) {
                            Icon(
                                imageVector = FmIcons.Settings,
                                contentDescription = strings.settingsTitle,
                                tint = FmColors.TextSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Quiet poetic subtitle
            item {
                Text(
                    text = strings.tagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = FmColors.TextSecondary
                )
            }

            // Composition actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
                ) {
                    FmPrimaryButton(
                        text = strings.newMessage,
                        onClick = onNewTextMessage,
                        leadingIcon = FmIcons.Edit,
                        modifier = Modifier.weight(1f),
                        testTag = "home_new_message_button"
                    )
                    FmSecondaryButton(
                        text = strings.recordVoice,
                        onClick = onOpenVoiceRecorder,
                        goldOutline = true,
                        leadingIcon = FmIcons.Mic,
                        modifier = Modifier.weight(1f),
                        testTag = "home_record_voice_button"
                    )
                }
            }

            if (messages.isEmpty()) {
                item {
                    FmEmptyState(
                        icon = FmIcons.Messages,
                        title = strings.homeEmptyTitle,
                        body = strings.homeEmptyBody,
                        actionLabel = strings.homeEmptyAction,
                        onAction = onNewTextMessage
                    )
                }
            } else {
                // Featured capsule
                if (featured != null) {
                    item {
                        FeaturedCapsuleCard(
                            message = featured,
                            nowMillis = nowMillis,
                            onClick = { onOpenMessage(featured) }
                        )
                    }
                }

                // Upcoming capsules section
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.upcomingTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = FmColors.TextPrimary
                        )
                        TextButton(
                            onClick = onViewAllMessages,
                            modifier = Modifier.testTag("home_view_all_button")
                        ) {
                            Text(
                                text = strings.viewAll,
                                style = MaterialTheme.typography.labelLarge,
                                color = FmColors.GoldPrimary
                            )
                        }
                    }
                }

                if (previewUpcoming.isEmpty() && featured?.status != DeliveryStatus.UPCOMING) {
                    item {
                        FmCard {
                            Text(
                                text = strings.emptyUpcomingBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = FmColors.TextSecondary
                            )
                        }
                    }
                } else {
                    val displayList = if (previewUpcoming.isNotEmpty()) previewUpcoming else upcoming.take(2)
                    items(displayList, key = { it.id }) { msg ->
                        HomeUpcomingRow(
                            message = msg,
                            nowMillis = nowMillis,
                            onClick = { onOpenMessage(msg) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedCapsuleCard(
    message: CapsuleMessage,
    nowMillis: Long,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isLocked = message.status == DeliveryStatus.UPCOMING
    val days = DateUtils.daysUntil(message.deliveryAtMillis, nowMillis)

    FmCard(
        goldBorder = true,
        elevated = true,
        onClick = onClick,
        contentPadding = PaddingValues(FmSpacing.Lg),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_featured_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.featuredLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = FmColors.GoldPrimary
                )
                FmStatusPill(status = message.status)
            }
            Spacer(Modifier.height(FmSpacing.Md))
            Text(
                text = message.title.ifBlank { strings.personalNote },
                style = MaterialTheme.typography.headlineLarge,
                color = FmColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(FmSpacing.Xs))
            if (isLocked) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = FmIcons.Lock,
                        contentDescription = null,
                        tint = FmColors.GoldMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = strings.sealedUntil(DateUtils.formatDate(message.deliveryAtMillis, strings)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = FmColors.TextSecondary
                    )
                }
            } else {
                Text(
                    text = if (message.type == MessageType.VOICE) {
                        strings.voiceDuration(DateUtils.formatDuration(message.voiceMeta?.durationSeconds ?: 0))
                    } else message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = FmColors.TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(FmSpacing.Md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (message.type == MessageType.VOICE) FmIcons.Mic else FmIcons.Messages,
                        contentDescription = null,
                        tint = FmColors.GoldMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (message.recipientName != null) strings.toRecipient(message.recipientName) else strings.personalNote,
                        style = MaterialTheme.typography.labelMedium,
                        color = FmColors.TextMuted
                    )
                }
                if (isLocked) {
                    Text(
                        text = strings.daysRemaining(days),
                        style = MaterialTheme.typography.labelMedium,
                        color = FmColors.GoldLight
                    )
                } else {
                    Text(
                        text = DateUtils.formatShortDate(message.deliveryAtMillis, strings),
                        style = MaterialTheme.typography.labelMedium,
                        color = FmColors.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeUpcomingRow(
    message: CapsuleMessage,
    nowMillis: Long,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val days = DateUtils.daysUntil(message.deliveryAtMillis, nowMillis)

    FmCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(FmColors.GoldContainer)
                    .border(1.dp, FmColors.GoldBorder.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (message.type == MessageType.VOICE) FmIcons.Mic else FmIcons.Lock,
                    contentDescription = null,
                    tint = FmColors.GoldPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(FmSpacing.Sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = message.title.ifBlank { strings.personalNote },
                    style = MaterialTheme.typography.titleMedium,
                    color = FmColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = DateUtils.formatDate(message.deliveryAtMillis, strings),
                    style = MaterialTheme.typography.bodySmall,
                    color = FmColors.TextSecondary
                )
            }
            Spacer(Modifier.width(FmSpacing.Xs))
            Text(
                text = strings.daysRemaining(days),
                style = MaterialTheme.typography.labelSmall,
                color = FmColors.GoldMuted
            )
        }
    }
}
