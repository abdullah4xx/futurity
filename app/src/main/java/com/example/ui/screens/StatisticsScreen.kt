package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.data.model.CapsuleStatistics
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.data.model.StatsRange
import com.example.ui.components.FmCard
import com.example.ui.components.FmFilterChip
import com.example.ui.components.FmNoticeBanner
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing

@Composable
fun StatisticsScreen(
    stats: CapsuleStatistics,
    selectedRange: StatsRange,
    onRangeChange: (StatsRange) -> Unit,
    onOpenFiltered: (DeliveryStatus?, MessageType?) -> Unit
) {
    val strings = LocalAppStrings.current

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
            verticalArrangement = Arrangement.spacedBy(FmSpacing.Md)
        ) {
            item {
                Text(
                    text = strings.statsTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = FmColors.TextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = strings.statsSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = FmColors.TextSecondary
                )
            }

            // Date range selector
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(FmSpacing.Xs)) {
                    FmFilterChip(
                        label = strings.rangeAllTime,
                        selected = selectedRange == StatsRange.ALL_TIME,
                        onClick = { onRangeChange(StatsRange.ALL_TIME) },
                        testTag = "stats_range_all"
                    )
                    FmFilterChip(
                        label = strings.rangeYear,
                        selected = selectedRange == StatsRange.YEAR,
                        onClick = { onRangeChange(StatsRange.YEAR) },
                        testTag = "stats_range_year"
                    )
                    FmFilterChip(
                        label = strings.rangeQuarter,
                        selected = selectedRange == StatsRange.QUARTER,
                        onClick = { onRangeChange(StatsRange.QUARTER) },
                        testTag = "stats_range_quarter"
                    )
                }
            }

            // Metric grid (2x3)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)) {
                        StatCard(
                            label = strings.statTotalMessages,
                            value = stats.totalMessages,
                            icon = FmIcons.Messages,
                            goldAccent = true,
                            onClick = { onOpenFiltered(null, null) },
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            label = strings.statVoiceRecordings,
                            value = stats.voiceRecordings,
                            icon = FmIcons.Mic,
                            onClick = { onOpenFiltered(null, MessageType.VOICE) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)) {
                        StatCard(
                            label = strings.statUpcoming,
                            value = stats.upcomingCount,
                            icon = FmIcons.Schedule,
                            onClick = { onOpenFiltered(DeliveryStatus.UPCOMING, null) },
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            label = strings.statDelivered,
                            value = stats.deliveredCount,
                            icon = FmIcons.Delivered,
                            onClick = { onOpenFiltered(DeliveryStatus.DELIVERED, null) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)) {
                        StatCard(
                            label = strings.statMemories,
                            value = stats.memories,
                            icon = FmIcons.GoldenRain,
                            onClick = { onOpenFiltered(null, null) },
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            label = strings.statDrafts,
                            value = stats.draftCount,
                            icon = FmIcons.Draft,
                            onClick = { onOpenFiltered(DeliveryStatus.DRAFT, null) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Archive composition segmented bar
            item {
                FmCard(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(
                            text = strings.statsBreakdownTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = FmColors.TextPrimary
                        )
                        Spacer(Modifier.height(FmSpacing.Md))
                        val total = stats.totalMessages.coerceAtLeast(1).toFloat()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(FmRadius.Pill))
                                .background(FmColors.SurfaceMuted)
                        ) {
                            if (stats.upcomingCount > 0) {
                                Box(
                                    Modifier
                                        .weight(stats.upcomingCount / total)
                                        .height(10.dp)
                                        .background(FmColors.GoldPrimary)
                                )
                            }
                            if (stats.deliveredCount > 0) {
                                Box(
                                    Modifier
                                        .weight(stats.deliveredCount / total)
                                        .height(10.dp)
                                        .background(FmColors.Success)
                                )
                            }
                            if (stats.draftCount > 0) {
                                Box(
                                    Modifier
                                        .weight(stats.draftCount / total)
                                        .height(10.dp)
                                        .background(FmColors.TextMuted)
                                )
                            }
                        }
                        Spacer(Modifier.height(FmSpacing.Sm))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            LegendDot(strings.statUpcoming, FmColors.GoldPrimary)
                            LegendDot(strings.statDelivered, FmColors.Success)
                            LegendDot(strings.statDrafts, FmColors.TextMuted)
                        }
                    }
                }
            }

            // Monthly activity bar chart (Canvas)
            if (stats.monthlyActivity.isNotEmpty()) {
                item {
                    FmCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text(
                                text = strings.statsCadenceTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = FmColors.TextPrimary
                            )
                            Spacer(Modifier.height(FmSpacing.Md))
                            val maxVal = stats.monthlyActivity.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                            ) {
                                val count = stats.monthlyActivity.size
                                val gap = 14.dp.toPx()
                                val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(8.dp.toPx())
                                stats.monthlyActivity.forEachIndexed { idx, pt ->
                                    val ratio = pt.count.toFloat() / maxVal
                                    val h = (ratio * size.height).coerceAtLeast(if (pt.count > 0) 10.dp.toPx() else 3.dp.toPx())
                                    val x = idx * (barW + gap)
                                    drawRoundRect(
                                        color = if (pt.count > 0) FmColors.GoldPrimary else FmColors.Divider,
                                        topLeft = Offset(x, size.height - h),
                                        size = Size(barW, h),
                                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                    )
                                }
                            }
                            Spacer(Modifier.height(FmSpacing.Xs))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                stats.monthlyActivity.forEach { pt ->
                                    Text(
                                        text = strings.months[pt.monthIndex.coerceIn(0, 11)].take(3),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FmColors.TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                FmNoticeBanner(text = strings.statsLocalNote, icon = FmIcons.Statistics)
            }
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: Int,
    icon: ImageVector,
    goldAccent: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FmCard(
        goldBorder = goldAccent,
        onClick = onClick,
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (goldAccent) FmColors.GoldPrimary else FmColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.height(FmSpacing.Sm))
            Text(
                text = "$value",
                style = MaterialTheme.typography.displayMedium,
                color = if (goldAccent) FmColors.GoldLight else FmColors.TextPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = FmColors.TextSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LegendDot(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = FmColors.TextSecondary)
    }
}
