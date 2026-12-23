package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.core.update.AppUpdateManager
import com.example.core.update.AppUpdateStatus
import com.example.core.update.UpdateErrorReason
import com.example.core.util.DateUtils
import com.example.data.model.AppPreferences
import com.example.ui.components.FmRecessedSwitch
import com.example.ui.components.FmSculptedButton
import com.example.ui.components.FmWavyProgressBar
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing
import com.example.ui.theme.LocalFmPalette

/**
 * Clean open-canvas App Updates panel featuring:
 * - Current app version (versionName & versionCode) and last check timestamp
 * - Real update availability notice with release version, size, and release notes
 * - Real HTTP download progress bar with transferred MB, total size, percentage, and speed
 * - Update action button (Check -> Update now -> Cancel -> Install / Open)
 * - Real Android notification channel + POST_NOTIFICATIONS runtime permission toggle
 */
@Composable
fun UpdatesSectionPanel(
    preferences: AppPreferences,
    currentVersionName: String,
    currentVersionCode: Int,
    updateStatus: AppUpdateStatus,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenDownloadedUpdate: () -> Unit,
    onUpdateNotificationsToggle: (Boolean) -> Unit,
    onOpenConnectionSettings: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current
    val context = LocalContext.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular

    var pendingActionAfterPermission by remember { mutableStateOf<(() -> Unit)?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        pendingActionAfterPermission?.invoke()
        pendingActionAfterPermission = null
    }

    fun runWithNotificationPermissionIfNeeded(action: () -> Unit) {
        if (preferences.updateNotificationsEnabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingActionAfterPermission = action
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    val lastCheckedText = remember(preferences.lastUpdateCheckAtMillis, strings) {
        if (preferences.lastUpdateCheckAtMillis <= 0L) {
            strings.updateNotCheckedYet
        } else {
            val formatted = "${DateUtils.formatShortDate(preferences.lastUpdateCheckAtMillis, strings)} • ${
                DateUtils.formatTime(preferences.lastUpdateCheckAtMillis)
            }"
            strings.updateLastCheckedLabel(formatted)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("updates_panel"),
        verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
    ) {
        // 1. Current Installed App Version + Live Status Badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
            ) {
                Icon(
                    imageVector = FmIcons.SystemUpdate,
                    contentDescription = null,
                    tint = brightCore,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.updateCurrentVersionLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Text(
                        text = strings.updateVersionFormat(currentVersionName, currentVersionCode),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("updates_current_version")
                    )
                    Text(
                        text = lastCheckedText,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            when (updateStatus) {
                is AppUpdateStatus.UpdateAvailable -> {
                    StatusBadgePill(
                        text = strings.updateAvailableBadge,
                        highlighted = true,
                        testTag = "updates_available_badge"
                    )
                }

                is AppUpdateStatus.UpToDate -> {
                    StatusBadgePill(
                        text = strings.updateUpToDateLabel,
                        highlighted = false,
                        testTag = "updates_uptodate_badge"
                    )
                }

                is AppUpdateStatus.Downloaded -> {
                    StatusBadgePill(
                        text = strings.updateReadyTitle,
                        highlighted = true,
                        testTag = "updates_ready_badge"
                    )
                }

                else -> Unit
            }
        }

        // 2. Update Availability Notice (in-app alert when a newer release exists)
        val activeRelease = when (updateStatus) {
            is AppUpdateStatus.UpdateAvailable -> updateStatus.release
            is AppUpdateStatus.Downloading -> updateStatus.release
            is AppUpdateStatus.Downloaded -> updateStatus.release
            else -> null
        }

        AnimatedVisibility(
            visible = activeRelease != null,
            enter = expandVertically(tween(220, easing = FmMotion.EaseOutElegant)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180, easing = FmMotion.EaseOutElegant)) + fadeOut(tween(140))
        ) {
            if (activeRelease != null) {
                val notes = activeRelease.localizedNotes(language)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FmRadius.Input))
                        .background(palette.accentPrimary.copy(alpha = 0.10f))
                        .border(
                            width = 1.dp,
                            color = palette.accentPrimary.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(FmRadius.Input)
                        )
                        .padding(FmSpacing.Sm)
                        .testTag("updates_available_notice"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(brightCore)
                            )
                            Text(
                                text = strings.updateAvailableTitle(activeRelease.versionName),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = brightCore,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (activeRelease.fileSizeBytes > 0L) {
                            Text(
                                text = AppUpdateManager.formatBytes(activeRelease.fileSizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }

                    if (notes.isNotBlank()) {
                        Text(
                            text = notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary.copy(alpha = 0.90f),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (updateStatus is AppUpdateStatus.Downloaded) {
                        Text(
                            text = if (updateStatus.signatureVerified == true) {
                                "${strings.updateReadyBody} • ${strings.updateVerifiedBadge}"
                            } else {
                                strings.updateReadyBody
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = brightCore
                        )
                    }
                }
            }
        }

        // 3. Real Streaming Download Progress Bar + Live Byte & Speed Telemetry
        AnimatedVisibility(
            visible = updateStatus is AppUpdateStatus.Downloading,
            enter = expandVertically(tween(if (reducedMotion) 0 else 220)) + fadeIn(tween(if (reducedMotion) 0 else 180)),
            exit = shrinkVertically(tween(if (reducedMotion) 0 else 180)) + fadeOut(tween(if (reducedMotion) 0 else 140))
        ) {
            if (updateStatus is AppUpdateStatus.Downloading) {
                RealDownloadProgressSection(
                    status = updateStatus,
                    reducedMotion = reducedMotion,
                    label = strings.updateDownloadingLabel
                )
            }
        }

        // 4. Error / Unconfigured Server Notice
        AnimatedVisibility(
            visible = updateStatus is AppUpdateStatus.Error,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            if (updateStatus is AppUpdateStatus.Error) {
                val errorText = when (updateStatus.reason) {
                    UpdateErrorReason.NO_SERVER_URL -> strings.updateNoServerNotice
                    UpdateErrorReason.INVALID_URL -> strings.updateInvalidUrlError
                    UpdateErrorReason.NETWORK_ERROR -> strings.updateNetworkError
                    UpdateErrorReason.INVALID_RESPONSE -> strings.updateInvalidManifestError
                    UpdateErrorReason.DOWNLOAD_FAILED -> strings.updateDownloadFailedError
                    UpdateErrorReason.CHECKSUM_MISMATCH -> strings.updateChecksumError
                    UpdateErrorReason.SIGNATURE_MISMATCH -> strings.updateSignatureMismatchError
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("updates_error_notice"),
                    verticalArrangement = Arrangement.spacedBy(FmSpacing.Xs)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FmSpacing.Xs)
                    ) {
                        Icon(
                            imageVector = FmIcons.Warning,
                            contentDescription = null,
                            tint = if (updateStatus.reason == UpdateErrorReason.NO_SERVER_URL) {
                                palette.accentLight
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (updateStatus.reason == UpdateErrorReason.NO_SERVER_URL) {
                                palette.textSecondary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }

                    if (updateStatus.reason == UpdateErrorReason.NO_SERVER_URL) {
                        FmSculptedButton(
                            text = strings.updateGoToConnectionButton,
                            icon = FmIcons.Wifi,
                            prominent = false,
                            onClick = onOpenConnectionSettings,
                            testTag = "updates_open_connection_button"
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(2.dp))

        // 5. Primary Update Button (Check -> Update now -> Cancel -> Install / Open)
        val buttonText = when (updateStatus) {
            is AppUpdateStatus.Checking -> strings.updateCheckingLabel
            is AppUpdateStatus.UpdateAvailable -> strings.updateNowButton
            is AppUpdateStatus.Downloading -> strings.updateCancelDownloadButton
            is AppUpdateStatus.Downloaded -> strings.updateOpenButton
            else -> strings.updateCheckButton
        }
        val buttonIcon = when (updateStatus) {
            is AppUpdateStatus.UpdateAvailable -> FmIcons.Download
            is AppUpdateStatus.Downloading -> FmIcons.Close
            is AppUpdateStatus.Downloaded -> FmIcons.SystemUpdate
            else -> FmIcons.Refresh
        }
        val isChecking = updateStatus is AppUpdateStatus.Checking

        FmSculptedButton(
            text = buttonText,
            icon = buttonIcon,
            enabled = !isChecking,
            prominent = updateStatus !is AppUpdateStatus.Downloading,
            onClick = {
                when (updateStatus) {
                    is AppUpdateStatus.UpdateAvailable -> {
                        runWithNotificationPermissionIfNeeded(onDownloadUpdate)
                    }

                    is AppUpdateStatus.Downloading -> onCancelDownload()
                    is AppUpdateStatus.Downloaded -> onOpenDownloadedUpdate()
                    else -> {
                        runWithNotificationPermissionIfNeeded(onCheckForUpdates)
                    }
                }
            },
            testTag = "updates_action_button"
        )

        // Secondary subtle re-check button when already downloaded
        if (updateStatus is AppUpdateStatus.Downloaded) {
            FmSculptedButton(
                text = strings.updateCheckButton,
                icon = FmIcons.Refresh,
                prominent = false,
                onClick = { runWithNotificationPermissionIfNeeded(onCheckForUpdates) },
                testTag = "updates_recheck_button"
            )
        }

        // Hairline metallic divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.divider.copy(alpha = 0.50f))
        )

        // 6. Update Availability Notifications Toggle (with Android 13+ permission prompt)
        val toggleInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(
                    interactionSource = toggleInteraction,
                    indication = ripple(
                        bounded = true,
                        color = palette.accentPrimary.copy(alpha = 0.20f)
                    ),
                    onClick = {
                        val next = !preferences.updateNotificationsEnabled
                        if (next && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            pendingActionAfterPermission = { onUpdateNotificationsToggle(true) }
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onUpdateNotificationsToggle(next)
                        }
                    }
                )
                .padding(vertical = 2.dp)
                .testTag("toggle_update_notifications"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = FmSpacing.Md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
            ) {
                Icon(
                    imageVector = FmIcons.Notifications,
                    contentDescription = null,
                    tint = palette.accentLight,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = strings.updateNotificationsToggleLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FmRecessedSwitch(
                checked = preferences.updateNotificationsEnabled,
                onCheckedChange = { next ->
                    if (next && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        pendingActionAfterPermission = { onUpdateNotificationsToggle(true) }
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onUpdateNotificationsToggle(next)
                    }
                },
                interactionSource = toggleInteraction
            )
        }

        Spacer(Modifier.height(FmSpacing.Lg))
    }
}

@Composable
private fun RealDownloadProgressSection(
    status: AppUpdateStatus.Downloading,
    reducedMotion: Boolean,
    label: String
) {
    val palette = LocalFmPalette.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular
    val knownProgress = status.progress
    val animatedFraction by animateFloatAsState(
        targetValue = (knownProgress ?: 0f).coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) tween(0) else tween(durationMillis = 220, easing = LinearEasing),
        label = "update_download_progress"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("updates_progress_container"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary
            )
            if (knownProgress != null) {
                Text(
                    text = "${(animatedFraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = brightCore
                )
            }
        }

        // Recessed M3 Expressive wavy progress track driven by actual downloaded bytes
        FmWavyProgressBar(
            progress = knownProgress,
            reducedMotion = reducedMotion,
            modifier = Modifier.testTag("updates_progress_bar")
        )

        // Live byte & speed telemetry
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("updates_progress_stats"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val downloadedLabel = AppUpdateManager.formatBytes(status.bytesDownloaded)
            val sizeText = if (status.totalBytes > 0L) {
                "$downloadedLabel / ${AppUpdateManager.formatBytes(status.totalBytes)}"
            } else {
                downloadedLabel
            }
            Text(
                text = sizeText,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            if (status.speedBytesPerSec > 0L) {
                Text(
                    text = "${AppUpdateManager.formatBytes(status.speedBytesPerSec)}/s",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.accentLight
                )
            }
        }
    }
}

@Composable
private fun StatusBadgePill(
    text: String,
    highlighted: Boolean,
    testTag: String
) {
    val palette = LocalFmPalette.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(FmRadius.Pill))
            .background(
                if (highlighted) palette.accentPrimary.copy(alpha = 0.16f)
                else palette.surfaceMuted.copy(alpha = 0.45f)
            )
            .border(
                width = 1.dp,
                color = if (highlighted) palette.accentPrimary.copy(alpha = 0.65f)
                else palette.divider.copy(alpha = 0.6f),
                shape = RoundedCornerShape(FmRadius.Pill)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag(testTag)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = if (highlighted) brightCore else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
