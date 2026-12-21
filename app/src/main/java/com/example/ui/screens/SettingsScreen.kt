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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.data.model.AppPreferences
import com.example.data.model.RainIntensity
import com.example.data.model.UserAccount
import com.example.ui.components.FmCard
import com.example.ui.components.FmConfirmDialog
import com.example.ui.components.FmSecondaryButton
import com.example.ui.components.FmSectionDivider
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing

@Composable
fun SettingsScreen(
    activeAccount: UserAccount?,
    preferences: AppPreferences,
    onLanguageChange: (AppLanguage) -> Unit,
    onGoldenRainToggle: (Boolean) -> Unit,
    onIntensityChange: (RainIntensity) -> Unit,
    onReducedMotionToggle: (Boolean) -> Unit,
    onNotificationsToggle: (Boolean) -> Unit,
    onUpcomingAlertsToggle: (Boolean) -> Unit,
    onOpenFamily: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    var showSignOutConfirm by remember { mutableStateOf(false) }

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
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = FmColors.TextPrimary
                )
            }

            // Account section
            item {
                SettingsSectionHeader(strings.sectionAccount)
                FmCard(goldBorder = true, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(FmColors.GoldContainer)
                                    .border(1.dp, FmColors.GoldBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = activeAccount?.localizedName(preferences.language)?.take(1)?.uppercase() ?: "?",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = FmColors.GoldLight
                                )
                            }
                            Spacer(Modifier.width(FmSpacing.Sm))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeAccount?.localizedName(preferences.language) ?: "—",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = FmColors.TextPrimary
                                )
                                Text(
                                    text = "@${activeAccount?.username ?: ""} · ${activeAccount?.localizedRelation(preferences.language) ?: ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FmColors.TextSecondary
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(FmSpacing.Xs)
                        ) {
                            FmSecondaryButton(
                                text = strings.manageFamily,
                                onClick = onOpenFamily,
                                leadingIcon = FmIcons.Family,
                                goldOutline = true,
                                modifier = Modifier.weight(1f),
                                testTag = "settings_family_button"
                            )
                            FmSecondaryButton(
                                text = strings.signOut,
                                onClick = { showSignOutConfirm = true },
                                leadingIcon = FmIcons.Logout,
                                modifier = Modifier.weight(1f),
                                testTag = "settings_sign_out_button"
                            )
                        }
                    }
                }
            }

            // Language section
            item {
                SettingsSectionHeader(strings.sectionLanguage)
                FmCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = preferences.language == lang
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(FmRadius.Input))
                                    .background(if (selected) FmColors.GoldContainer else FmColors.SurfaceMuted)
                                    .border(
                                        1.dp,
                                        if (selected) FmColors.GoldBorder else FmColors.Divider,
                                        RoundedCornerShape(FmRadius.Input)
                                    )
                                    .clickable { onLanguageChange(lang) }
                                    .testTag("settings_lang_${lang.code}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lang.nativeName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) FmColors.GoldLight else FmColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Golden Rain & Motion section
            item {
                SettingsSectionHeader(strings.sectionAnimation)
                FmCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)) {
                        SettingsSwitchRow(
                            icon = FmIcons.GoldenRain,
                            title = strings.goldenRainLabel,
                            subtitle = strings.goldenRainDesc,
                            checked = preferences.goldenRainEnabled,
                            onCheckedChange = onGoldenRainToggle,
                            testTag = "settings_golden_rain_toggle"
                        )
                        FmSectionDivider()
                        Text(
                            text = strings.animationIntensityLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = FmColors.TextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(FmSpacing.Xs)
                        ) {
                            listOf(
                                RainIntensity.SUBTLE to strings.intensitySubtle,
                                RainIntensity.BALANCED to strings.intensityBalanced,
                                RainIntensity.EXPRESSIVE to strings.intensityExpressive
                            ).forEach { (level, label) ->
                                val selected = preferences.rainIntensity == level
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(FmRadius.Input))
                                        .background(if (selected) FmColors.GoldContainer else FmColors.SurfaceMuted)
                                        .border(
                                            1.dp,
                                            if (selected) FmColors.GoldBorder else FmColors.Divider,
                                            RoundedCornerShape(FmRadius.Input)
                                        )
                                        .clickable(enabled = preferences.goldenRainEnabled) { onIntensityChange(level) }
                                        .testTag("intensity_${level.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected && preferences.goldenRainEnabled) FmColors.GoldLight else FmColors.TextSecondary
                                    )
                                }
                            }
                        }
                        FmSectionDivider()
                        SettingsSwitchRow(
                            icon = FmIcons.Tune,
                            title = strings.reducedMotionLabel,
                            subtitle = strings.reducedMotionDesc,
                            checked = preferences.reducedMotion,
                            onCheckedChange = onReducedMotionToggle,
                            testTag = "settings_reduced_motion_toggle"
                        )
                    }
                }
            }

            // Appearance (matte black + gold readout)
            item {
                SettingsSectionHeader(strings.sectionAppearance)
                FmCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)) {
                        SettingsInfoRow(FmIcons.Theme, strings.darkAppearanceLabel, strings.darkAppearanceDesc)
                        FmSectionDivider()
                        SettingsInfoRow(FmIcons.GoldenRain, strings.goldAccentLabel, strings.goldAccentDesc)
                    }
                }
            }

            // Notifications section
            item {
                SettingsSectionHeader(strings.sectionNotifications)
                FmCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)) {
                        SettingsSwitchRow(
                            icon = FmIcons.Notifications,
                            title = strings.notificationsLabel,
                            subtitle = strings.notificationsDesc,
                            checked = preferences.notificationsEnabled,
                            onCheckedChange = onNotificationsToggle,
                            testTag = "settings_notifications_toggle"
                        )
                        FmSectionDivider()
                        SettingsSwitchRow(
                            icon = FmIcons.Schedule,
                            title = strings.upcomingAlertsLabel,
                            subtitle = strings.upcomingAlertsDesc,
                            checked = preferences.upcomingRemindersEnabled,
                            onCheckedChange = onUpcomingAlertsToggle,
                            testTag = "settings_upcoming_alerts_toggle"
                        )
                    }
                }
            }

            // Connection status placeholders (honest — never fakes syncing)
            item {
                SettingsSectionHeader(strings.sectionConnection)
                FmCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)) {
                        SettingsStatusRow(strings.connectionLabel, strings.connectionOfflineValue)
                        FmSectionDivider()
                        SettingsStatusRow(strings.syncStatusLabel, strings.syncPendingValue)
                    }
                }
            }
        }
    }

    if (showSignOutConfirm) {
        FmConfirmDialog(
            title = strings.signOutTitle,
            body = strings.signOutBody,
            confirmText = strings.signOut,
            dismissText = strings.cancel,
            destructive = true,
            onConfirm = {
                showSignOutConfirm = false
                onSignOut()
            },
            onDismiss = { showSignOutConfirm = false }
        )
    }
}

@Composable
private fun SettingsSectionHeader(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = FmColors.GoldMuted,
        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = FmColors.GoldMuted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(FmSpacing.Sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = FmColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = FmColors.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = FmColors.OnGold,
                checkedTrackColor = FmColors.GoldPrimary,
                uncheckedThumbColor = FmColors.TextSecondary,
                uncheckedTrackColor = FmColors.SurfaceMuted,
                uncheckedBorderColor = FmColors.Divider
            ),
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}

@Composable
private fun SettingsInfoRow(icon: ImageVector, title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = FmColors.GoldMuted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(FmSpacing.Sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = FmColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = FmColors.TextSecondary)
        }
    }
}

@Composable
private fun SettingsStatusRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = FmColors.TextPrimary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = FmColors.TextMuted)
    }
}
