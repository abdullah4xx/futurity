package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalAppLanguage
import com.example.core.util.DateUtils
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing
import java.util.Calendar

/**
 * Custom matte-black & antique gold calendar + delivery time picker dialog.
 * Disables past dates so future capsules always point forward in time.
 */
@Composable
fun FmDateTimePickerDialog(
    initialMillis: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val strings = LocalAppStrings.current
    val todayStart = remember { DateUtils.startOfDay(System.currentTimeMillis()) }
    val initCal = remember(initialMillis) {
        Calendar.getInstance().apply {
            timeInMillis = maxOf(initialMillis, System.currentTimeMillis())
        }
    }

    var displayYear by remember { mutableIntStateOf(initCal.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(initCal.get(Calendar.MONTH)) }
    var selectedYear by remember { mutableIntStateOf(initCal.get(Calendar.YEAR)) }
    var selectedMonth by remember { mutableIntStateOf(initCal.get(Calendar.MONTH)) }
    var selectedDay by remember { mutableIntStateOf(initCal.get(Calendar.DAY_OF_MONTH)) }
    var selectedHour by remember { mutableIntStateOf(initCal.get(Calendar.HOUR_OF_DAY)) }
    var selectedMinute by remember { mutableIntStateOf(initCal.get(Calendar.MINUTE).let { (it / 15) * 15 }) }

    val monthCal = remember(displayYear, displayMonth) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    val firstDayOffset = monthCal.get(Calendar.DAY_OF_WEEK) - 1 // 0..6 (Sun..Sat)
    val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)

    val combinedPreviewMillis = DateUtils.combineDateAndTime(
        selectedYear, selectedMonth, selectedDay, selectedHour, selectedMinute
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FmSpacing.Md),
            shape = RoundedCornerShape(FmRadius.Dialog),
            color = FmColors.SurfaceElevated,
            border = androidx.compose.foundation.BorderStroke(1.dp, FmColors.Divider)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(FmSpacing.Lg)
            ) {
                Text(
                    text = strings.deliveryDateLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = FmColors.GoldPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${DateUtils.formatDateInSentence(combinedPreviewMillis, strings, LocalAppLanguage.current)} · ${DateUtils.formatTime(combinedPreviewMillis, LocalAppLanguage.current)}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = FmColors.TextPrimary
                )
                Spacer(Modifier.height(FmSpacing.Md))

                // Month switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            if (displayMonth == 0) {
                                displayMonth = 11
                                displayYear -= 1
                            } else {
                                displayMonth -= 1
                            }
                        },
                        modifier = Modifier.testTag("calendar_prev_month")
                    ) {
                        Icon(FmIcons.ChevronLeft, contentDescription = strings.previous, tint = FmColors.TextPrimary)
                    }
                    Text(
                        text = "${strings.months[displayMonth]} $displayYear",
                        style = MaterialTheme.typography.titleMedium,
                        color = FmColors.TextPrimary
                    )
                    IconButton(
                        onClick = {
                            if (displayMonth == 11) {
                                displayMonth = 0
                                displayYear += 1
                            } else {
                                displayMonth += 1
                            }
                        },
                        modifier = Modifier.testTag("calendar_next_month")
                    ) {
                        Icon(FmIcons.ChevronRight, contentDescription = strings.next, tint = FmColors.TextPrimary)
                    }
                }

                Spacer(Modifier.height(FmSpacing.Xs))

                // Weekday headers
                Row(modifier = Modifier.fillMaxWidth()) {
                    strings.weekdaysShort.forEach { dayName ->
                        Text(
                            text = dayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = FmColors.TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(FmSpacing.Xs))

                // Calendar grid (up to 6 weeks)
                val totalCells = firstDayOffset + daysInMonth
                val rows = (totalCells + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (row in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (col in 0 until 7) {
                                val cellIndex = row * 7 + col
                                val dayNum = cellIndex - firstDayOffset + 1
                                if (dayNum in 1..daysInMonth) {
                                    val cellMillis = DateUtils.combineDateAndTime(
                                        displayYear, displayMonth, dayNum, 12, 0
                                    )
                                    val isDisabled = DateUtils.startOfDay(cellMillis) < todayStart
                                    val isSelected = selectedYear == displayYear &&
                                        selectedMonth == displayMonth &&
                                        selectedDay == dayNum
                                    val circleColor by animateColorAsState(
                                        targetValue = if (isSelected) FmColors.GoldPrimary else FmColors.SurfaceElevated,
                                        animationSpec = FmMotion.smoothTween(FmMotion.FastMs),
                                        label = "day_bg"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(CircleShape)
                                            .semantics { contentDescription = "${strings.months[displayMonth]} $dayNum, $displayYear" }
                                            .clickable(enabled = !isDisabled) {
                                                selectedYear = displayYear
                                                selectedMonth = displayMonth
                                                selectedDay = dayNum
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(circleColor)
                                                .then(
                                                    if (isSelected) Modifier
                                                    else Modifier
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$dayNum",
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                color = when {
                                                    isSelected -> FmColors.OnGold
                                                    isDisabled -> FmColors.TextMuted.copy(alpha = 0.45f)
                                                    else -> FmColors.TextPrimary
                                                }
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f).height(48.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(FmSpacing.Md))
                FmSectionDivider()
                Spacer(Modifier.height(FmSpacing.Md))

                // Quick delivery time presets + fine steppers
                Text(
                    text = strings.deliveryTimeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = FmColors.TextSecondary
                )
                Spacer(Modifier.height(FmSpacing.Xs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FmSpacing.Xs)
                ) {
                    val presets = listOf(8 to 0, 12 to 0, 18 to 0, 21 to 0)
                    presets.forEach { (h, m) ->
                        val active = selectedHour == h && selectedMinute == m
                        val label = when (h) {
                            8 -> "8 AM"
                            12 -> "12 PM"
                            18 -> "6 PM"
                            else -> "9 PM"
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(FmRadius.Input))
                                .background(if (active) FmColors.GoldContainer else FmColors.SurfacePrimary)
                                .border(
                                    1.dp,
                                    if (active) FmColors.GoldBorder else FmColors.Divider,
                                    RoundedCornerShape(FmRadius.Input)
                                )
                                .clickable {
                                    selectedHour = h
                                    selectedMinute = m
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) FmColors.GoldLight else FmColors.TextSecondary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(FmSpacing.Lg))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    FmSecondaryButton(
                        text = strings.cancel,
                        onClick = onDismiss
                    )
                    Spacer(Modifier.width(FmSpacing.Xs))
                    FmPrimaryButton(
                        text = strings.confirm,
                        onClick = { onConfirm(combinedPreviewMillis) },
                        testTag = "calendar_confirm"
                    )
                }
            }
        }
    }
}
