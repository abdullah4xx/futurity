package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.core.util.DateUtils
import com.example.data.model.CapsuleMessage
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.ui.components.FmCard
import com.example.ui.components.FmEmptyState
import com.example.ui.components.FmStatusPill
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmSpacing

@Composable
fun TimelineScreen(
    messages: List<CapsuleMessage>,
    onOpenMessage: (CapsuleMessage) -> Unit,
    onCreateMessage: () -> Unit
) {
    val strings = LocalAppStrings.current
    val nowMillis = remember { System.currentTimeMillis() }

    val past = remember(messages) {
        messages.filter { it.status == DeliveryStatus.DELIVERED }
            .sortedByDescending { it.deliveryAtMillis }
    }
    val present = remember(messages) {
        messages.filter {
            it.status == DeliveryStatus.DRAFT || DateUtils.isSameDay(it.deliveryAtMillis, nowMillis)
        }.sortedByDescending { it.createdAtMillis }
    }
    val future = remember(messages) {
        messages.filter {
            it.status == DeliveryStatus.UPCOMING && !DateUtils.isSameDay(it.deliveryAtMillis, nowMillis)
        }.sortedBy { it.deliveryAtMillis }
    }

    val expanded = remember {
        mutableStateMapOf(
            "PAST" to true,
            "PRESENT" to true,
            "FUTURE" to true
        )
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
            verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
        ) {
            item {
                Text(
                    text = strings.timelineTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = FmColors.TextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = strings.timelineSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = FmColors.TextSecondary
                )
                Spacer(Modifier.height(FmSpacing.Md))
            }

            if (messages.isEmpty()) {
                item {
                    FmEmptyState(
                        icon = FmIcons.Timeline,
                        title = strings.timelineEmptyTitle,
                        body = strings.timelineEmptyBody,
                        actionLabel = strings.newMessage,
                        onAction = onCreateMessage
                    )
                }
            } else {
                item {
                    TimelineSectionGroup(
                        title = strings.sectionFuture,
                        count = future.size,
                        accentGold = true,
                        expanded = expanded["FUTURE"] == true,
                        onToggle = { expanded["FUTURE"] = !(expanded["FUTURE"] == true) },
                        items = future,
                        onOpenMessage = onOpenMessage
                    )
                }
                item {
                    TimelineSectionGroup(
                        title = strings.sectionPresent,
                        count = present.size,
                        accentGold = false,
                        expanded = expanded["PRESENT"] == true,
                        onToggle = { expanded["PRESENT"] = !(expanded["PRESENT"] == true) },
                        items = present,
                        onOpenMessage = onOpenMessage
                    )
                }
                item {
                    TimelineSectionGroup(
                        title = strings.sectionPast,
                        count = past.size,
                        accentGold = false,
                        expanded = expanded["PAST"] == true,
                        onToggle = { expanded["PAST"] = !(expanded["PAST"] == true) },
                        items = past,
                        onOpenMessage = onOpenMessage
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineSectionGroup(
    title: String,
    count: Int,
    accentGold: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    items: List<CapsuleMessage>,
    onOpenMessage: (CapsuleMessage) -> Unit
) {
    val strings = LocalAppStrings.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onToggle)
                .padding(vertical = FmSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (accentGold) FmColors.GoldPrimary else FmColors.GoldMuted)
            )
            Spacer(Modifier.width(FmSpacing.Sm))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = if (accentGold) FmColors.GoldLight else FmColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelMedium,
                color = FmColors.TextMuted
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = if (expanded) FmIcons.ExpandLess else FmIcons.ExpandMore,
                contentDescription = null,
                tint = FmColors.TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(visible = expanded && items.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, bottom = FmSpacing.Md),
                verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
            ) {
                items.forEach { msg ->
                    val isLocked = msg.status == DeliveryStatus.UPCOMING
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(18.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(18.dp)
                                    .background(FmColors.Divider)
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(FmColors.BackgroundPrimary)
                                    .border(
                                        1.5.dp,
                                        if (isLocked) FmColors.GoldPrimary else FmColors.GoldMuted,
                                        CircleShape
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(52.dp)
                                    .background(FmColors.Divider)
                            )
                        }
                        Spacer(Modifier.width(FmSpacing.Sm))
                        FmCard(
                            onClick = { onOpenMessage(msg) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = DateUtils.formatShortDate(msg.deliveryAtMillis, strings),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isLocked) FmColors.GoldPrimary else FmColors.TextMuted
                                    )
                                    FmStatusPill(status = msg.status)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = msg.title.ifBlank { strings.personalNote },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = FmColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = when {
                                        isLocked -> strings.sealedUntil(DateUtils.formatDate(msg.deliveryAtMillis, strings))
                                        msg.type == MessageType.VOICE -> strings.voiceDuration(
                                            DateUtils.formatDuration(msg.voiceMeta?.durationSeconds ?: 0)
                                        )
                                        else -> msg.content.ifBlank { "…" }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FmColors.TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
