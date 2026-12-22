package com.example.ui.screens

import android.accounts.AccountManager
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.core.util.DateUtils
import com.example.data.model.AppPreferences
import com.example.data.model.BackupFrequency
import com.example.data.model.CapsuleMessage
import com.example.data.model.DeliveryChannel
import com.example.data.model.MessageType
import com.example.ui.components.FmRecessedSwitch
import com.example.ui.components.FmSculptedButton
import com.example.ui.components.FmWavyProgressBar
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing
import com.example.ui.theme.LocalFmPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Clean, minimal Delivery Channels panel matching the weightless Account style.
 */
@Composable
fun DeliveryChannelsSectionPanel(
    preferences: AppPreferences,
    onSaveDeliveryChannels: (
        email: String,
        whatsappPhone: String,
        telegramHandle: String,
        primaryChannel: DeliveryChannel,
        enableFallback: Boolean
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = LocalFmPalette.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular

    var email by rememberSaveable(preferences.contactEmail) { mutableStateOf(preferences.contactEmail) }
    var whatsapp by rememberSaveable(preferences.whatsappPhone) { mutableStateOf(preferences.whatsappPhone) }
    var telegram by rememberSaveable(preferences.telegramHandle) { mutableStateOf(preferences.telegramHandle) }
    var primaryChannel by rememberSaveable(preferences.primaryDeliveryChannel) {
        mutableStateOf(preferences.primaryDeliveryChannel)
    }
    var fallbackEnabled by rememberSaveable(preferences.enableBackupChannelFallback) {
        mutableStateOf(preferences.enableBackupChannelFallback)
    }

    var emailError by remember { mutableStateOf<String?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }
    var telegramError by remember { mutableStateOf<String?>(null) }
    var savedBannerVisible by remember { mutableStateOf(false) }

    LaunchedEffect(savedBannerVisible) {
        if (savedBannerVisible) {
            delay(2200L)
            savedBannerVisible = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("delivery_channels_panel"),
        verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
    ) {
        CompactInputField(
            value = email,
            onValueChange = {
                email = it
                emailError = null
            },
            label = strings.deliveryEmailLabel,
            placeholder = strings.deliveryEmailHint,
            icon = FmIcons.AlternateEmail,
            keyboardType = KeyboardType.Email,
            errorText = emailError,
            testTag = "delivery_email_input"
        )

        CompactInputField(
            value = whatsapp,
            onValueChange = {
                whatsapp = it
                phoneError = null
            },
            label = strings.deliveryWhatsappLabel,
            placeholder = strings.deliveryWhatsappHint,
            icon = FmIcons.Phone,
            keyboardType = KeyboardType.Phone,
            errorText = phoneError,
            testTag = "delivery_whatsapp_input"
        )

        CompactInputField(
            value = telegram,
            onValueChange = {
                telegram = it
                telegramError = null
            },
            label = strings.deliveryTelegramLabel,
            placeholder = strings.deliveryTelegramHint,
            icon = FmIcons.Chat,
            keyboardType = KeyboardType.Text,
            errorText = telegramError,
            imeAction = ImeAction.Done,
            testTag = "delivery_telegram_input"
        )

        Spacer(Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FmSpacing.Xs)
        ) {
            listOf(
                Triple(DeliveryChannel.EMAIL, strings.deliveryChannelEmail, FmIcons.AlternateEmail),
                Triple(DeliveryChannel.WHATSAPP, strings.deliveryChannelWhatsapp, FmIcons.Phone),
                Triple(DeliveryChannel.TELEGRAM, strings.deliveryChannelTelegram, FmIcons.Chat)
            ).forEach { (channel, label, icon) ->
                CompactChannelChip(
                    label = label,
                    icon = icon,
                    selected = primaryChannel == channel,
                    onClick = { primaryChannel = channel },
                    modifier = Modifier.weight(1f),
                    testTag = "delivery_primary_${channel.testKey}"
                )
            }
        }

        HairlineGoldDivider()

        CompactOneLineToggle(
            icon = FmIcons.Send,
            label = strings.deliveryFallbackLabel,
            checked = fallbackEnabled,
            onCheckedChange = { fallbackEnabled = it },
            testTag = "toggle_delivery_fallback"
        )

        Spacer(Modifier.height(2.dp))

        MetallicPrimaryActionButton(
            text = strings.deliverySaveButton,
            icon = FmIcons.Check,
            onClick = {
                val trimmedEmail = email.trim()
                val trimmedPhone = whatsapp.trim()
                val trimmedTelegram = telegram.trim()

                val eErr = if (trimmedEmail.isNotEmpty() && (!trimmedEmail.contains("@") || !trimmedEmail.contains("."))) {
                    strings.deliveryInvalidEmail
                } else null
                val pErr = if (trimmedPhone.isNotEmpty() && trimmedPhone.count { it.isDigit() } < 8) {
                    strings.deliveryInvalidPhone
                } else null
                val tErr = if (trimmedTelegram.isNotEmpty() && trimmedTelegram.removePrefix("@").length < 4) {
                    strings.deliveryInvalidTelegram
                } else null

                emailError = eErr
                phoneError = pErr
                telegramError = tErr

                if (eErr == null && pErr == null && tErr == null) {
                    val normalizedTelegram = when {
                        trimmedTelegram.isEmpty() -> ""
                        trimmedTelegram.startsWith("@") -> trimmedTelegram
                        else -> "@$trimmedTelegram"
                    }
                    telegram = normalizedTelegram
                    onSaveDeliveryChannels(
                        trimmedEmail,
                        trimmedPhone,
                        normalizedTelegram,
                        primaryChannel,
                        fallbackEnabled
                    )
                    savedBannerVisible = true
                }
            },
            testTag = "delivery_save_button"
        )

        AnimatedVisibility(
            visible = savedBannerVisible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(220))
        ) {
            SavedStatusBanner(text = strings.deliverySavedFeedback)
        }

        Spacer(Modifier.height(FmSpacing.Lg))
    }
}

/**
 * Clean, open-canvas WhatsApp Drive-style Cloud Backup panel matching Account style.
 */
@Composable
fun CloudBackupSectionPanel(
    preferences: AppPreferences,
    messages: List<CapsuleMessage>,
    onBackupAccountEmailChange: (String) -> Unit,
    onBackupFrequencyChange: (BackupFrequency) -> Unit,
    onBackupCompleted: (Long) -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular
    val scope = rememberCoroutineScope()

    var isBackingUp by remember { mutableStateOf(false) }
    val backupProgress = remember { Animatable(0f) }
    var backupDoneBanner by remember { mutableStateOf(false) }
    var showPickerUnavailableDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }

    val googleAccountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val chosenEmail = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            if (!chosenEmail.isNullOrBlank()) {
                onBackupAccountEmailChange(chosenEmail)
            }
        }
    }

    val voiceCount = remember(messages) { messages.count { it.type == MessageType.VOICE } }
    val totalChars = remember(messages) { messages.sumOf { it.content.length + it.title.length } }
    val estimatedSizeLabel = remember(messages, voiceCount, totalChars, language) {
        val textBytes = (totalChars * 2L).coerceAtLeast(if (messages.isNotEmpty()) 2_048L else 0L)
        val voiceBytes = voiceCount * 240_000L
        val totalKb = (textBytes + voiceBytes) / 1024.0
        when {
            totalKb <= 0.0 -> "0 KB"
            totalKb >= 1024.0 -> String.format("%.1f MB", totalKb / 1024.0)
            else -> "${totalKb.toInt().coerceAtLeast(1)} KB"
        }
    }

    val lastBackupText = remember(preferences.lastBackupAtMillis, strings) {
        if (preferences.lastBackupAtMillis <= 0L) {
            strings.backupNever
        } else {
            "${DateUtils.formatShortDate(preferences.lastBackupAtMillis, strings)} • ${
                DateUtils.formatTime(preferences.lastBackupAtMillis)
            }"
        }
    }

    LaunchedEffect(backupDoneBanner) {
        if (backupDoneBanner) {
            delay(2400L)
            backupDoneBanner = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cloud_backup_panel"),
        verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
    ) {
        // Open-canvas status header (zero heavy card box)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FmSpacing.Md)
        ) {
            Icon(
                imageVector = FmIcons.CloudUpload,
                contentDescription = null,
                tint = brightCore,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = lastBackupText,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${messages.size} ${strings.backupItemsLabel} • $estimatedSizeLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            Icon(
                imageVector = FmIcons.Encryption,
                contentDescription = null,
                tint = palette.accentLight,
                modifier = Modifier.size(18.dp)
            )
        }

        AnimatedVisibility(visible = isBackingUp) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FmWavyProgressBar(
                    progress = backupProgress.value,
                    reducedMotion = reducedMotion
                )
                Text(
                    text = "${strings.backupInProgress} ${(backupProgress.value * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = brightCore
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
        ) {
            Box(modifier = Modifier.weight(1.6f)) {
                MetallicPrimaryActionButton(
                    text = if (isBackingUp) strings.backupInProgress else strings.backupNowButton,
                    icon = FmIcons.CloudUpload,
                    enabled = !isBackingUp,
                    onClick = {
                        if (!isBackingUp) {
                            isBackingUp = true
                            backupDoneBanner = false
                            scope.launch {
                                backupProgress.snapTo(0f)
                                if (reducedMotion) {
                                    backupProgress.snapTo(1f)
                                } else {
                                    backupProgress.animateTo(
                                        targetValue = 1f,
                                        animationSpec = tween(durationMillis = 1250, easing = LinearEasing)
                                    )
                                }
                                onBackupCompleted(System.currentTimeMillis())
                                isBackingUp = false
                                backupDoneBanner = true
                            }
                        }
                    },
                    testTag = "backup_now_button"
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                FmSculptedButton(
                    text = strings.backupRestoreButton,
                    icon = FmIcons.Restore,
                    prominent = false,
                    onClick = { showRestoreDialog = true },
                    testTag = "backup_restore_button"
                )
            }
        }

        AnimatedVisibility(visible = backupDoneBanner) {
            SavedStatusBanner(text = strings.backupDoneFeedback)
        }

        HairlineGoldDivider()

        // Linked Google Account Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(FmRadius.Input))
                .clickable {
                    try {
                        val intent = AccountManager.newChooseAccountIntent(
                            null,
                            null,
                            arrayOf("com.google"),
                            null,
                            null,
                            null,
                            null
                        )
                        googleAccountPickerLauncher.launch(intent)
                    } catch (_: Exception) {
                        showPickerUnavailableDialog = true
                    }
                }
                .padding(vertical = 4.dp)
                .testTag("backup_account_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
            ) {
                Icon(
                    imageVector = FmIcons.Person,
                    contentDescription = null,
                    tint = palette.accentLight,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.backupAccountLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    Text(
                        text = preferences.backupAccountEmail.ifBlank { strings.backupAccountUnlinked },
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = if (preferences.backupAccountEmail.isNotBlank()) brightCore else palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = FmIcons.SwitchAccount,
                contentDescription = strings.backupAccountLabel,
                tint = palette.accentLight,
                modifier = Modifier.size(20.dp)
            )
        }

        HairlineGoldDivider()

        // Auto Backup Frequency
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FmSpacing.Xs)
        ) {
            listOf(
                BackupFrequency.OFF to strings.backupFreqOff,
                BackupFrequency.DAILY to strings.backupFreqDaily,
                BackupFrequency.WEEKLY to strings.backupFreqWeekly,
                BackupFrequency.MONTHLY to strings.backupFreqMonthly
            ).forEach { (freq, label) ->
                FrequencyOptionChip(
                    label = label,
                    selected = preferences.backupFrequency == freq,
                    onClick = { onBackupFrequencyChange(freq) },
                    modifier = Modifier.weight(1f),
                    testTag = "backup_freq_${freq.testKey}"
                )
            }
        }

        Spacer(Modifier.height(FmSpacing.Lg))
    }

    if (showPickerUnavailableDialog) {
        AlertDialog(
            onDismissRequest = { showPickerUnavailableDialog = false },
            containerColor = palette.surfaceElevated,
            title = {
                Text(
                    text = strings.backupGooglePickerUnavailableTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = strings.backupGooglePickerUnavailableBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { showPickerUnavailableDialog = false },
                    modifier = Modifier.testTag("backup_picker_unavailable_ok")
                ) {
                    Text(text = strings.done, color = brightCore)
                }
            }
        )
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            containerColor = palette.surfaceElevated,
            icon = {
                Icon(
                    imageVector = FmIcons.Restore,
                    contentDescription = null,
                    tint = brightCore
                )
            },
            title = {
                Text(
                    text = strings.backupRestoreTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = strings.backupRestoreBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { showRestoreDialog = false },
                    modifier = Modifier.testTag("backup_restore_ok")
                ) {
                    Text(text = strings.done, color = brightCore)
                }
            }
        )
    }
}

/**
 * Minimal open-canvas Connection panel with URL and Password fields.
 */
@Composable
fun ConnectionSectionPanel(
    preferences: AppPreferences,
    onSaveConnection: (url: String, password: String) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = LocalFmPalette.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular

    var url by rememberSaveable(preferences.serverUrl) { mutableStateOf(preferences.serverUrl) }
    var password by rememberSaveable(preferences.serverPassword) { mutableStateOf(preferences.serverPassword) }
    var passwordVisible by remember { mutableStateOf(false) }
    var urlError by remember { mutableStateOf<String?>(null) }
    var savedBanner by remember { mutableStateOf(false) }

    LaunchedEffect(savedBanner) {
        if (savedBanner) {
            delay(2200L)
            savedBanner = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("connection_panel"),
        verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.connectionLabel,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textSecondary
            )
            Text(
                text = if (preferences.serverUrl.isNotBlank()) {
                    strings.connectionConfiguredBadge
                } else {
                    strings.connectionOfflineValue
                },
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = if (preferences.serverUrl.isNotBlank()) brightCore else palette.accentLight
            )
        }

        HairlineGoldDivider()

        CompactInputField(
            value = url,
            onValueChange = {
                url = it
                urlError = null
            },
            label = strings.connectionUrlLabel,
            placeholder = strings.connectionUrlHint,
            icon = FmIcons.Language,
            keyboardType = KeyboardType.Uri,
            errorText = urlError,
            testTag = "connection_url_input"
        )

        CompactInputField(
            value = password,
            onValueChange = { password = it },
            label = strings.connectionPasswordLabel,
            placeholder = "••••••••",
            icon = FmIcons.Key,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(
                    onClick = { passwordVisible = !passwordVisible },
                    modifier = Modifier.testTag("connection_password_visibility")
                ) {
                    Icon(
                        imageVector = if (passwordVisible) FmIcons.VisibilityOff else FmIcons.Visibility,
                        contentDescription = strings.connectionPasswordLabel,
                        tint = palette.textSecondary
                    )
                }
            },
            testTag = "connection_password_input"
        )

        Spacer(Modifier.height(2.dp))

        MetallicPrimaryActionButton(
            text = strings.save,
            icon = FmIcons.Check,
            onClick = {
                val trimmedUrl = url.trim()
                val valid = trimmedUrl.isEmpty() ||
                    trimmedUrl.startsWith("https://", ignoreCase = true) ||
                    trimmedUrl.startsWith("http://", ignoreCase = true)
                if (!valid) {
                    urlError = strings.connectionInvalidUrl
                } else {
                    onSaveConnection(trimmedUrl, password)
                    savedBanner = true
                }
            },
            testTag = "connection_save_button"
        )

        AnimatedVisibility(
            visible = savedBanner,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(220))
        ) {
            SavedStatusBanner(text = strings.connectionSavedFeedback)
        }

        Spacer(Modifier.height(FmSpacing.Lg))
    }
}

@Composable
private fun CompactInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    icon: ImageVector,
    keyboardType: KeyboardType,
    errorText: String? = null,
    imeAction: ImeAction = ImeAction.Next,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
    testTag: String
) {
    val palette = LocalFmPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                label = { Text(label) },
                placeholder = {
                    Text(
                        text = placeholder,
                        color = palette.textSecondary.copy(alpha = 0.55f)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = palette.accentLight,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = trailingIcon,
                visualTransformation = visualTransformation,
                isError = errorText != null,
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboardType,
                    imeAction = imeAction
                ),
                shape = RoundedCornerShape(FmRadius.Input),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accentPrimary,
                    unfocusedBorderColor = palette.divider.copy(alpha = 0.65f),
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    cursorColor = palette.accentPrimary,
                    focusedContainerColor = palette.surfaceMuted.copy(alpha = 0.24f),
                    unfocusedContainerColor = palette.surfaceMuted.copy(alpha = 0.12f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag)
            )
        }
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun CompactChannelChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val palette = LocalFmPalette.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular

    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(FmRadius.Pill))
            .background(
                if (selected) palette.accentPrimary.copy(alpha = 0.16f) else Color.Transparent
            )
            .border(
                width = 1.dp,
                color = if (selected) palette.accentPrimary.copy(alpha = 0.8f) else palette.divider.copy(alpha = 0.45f),
                shape = RoundedCornerShape(FmRadius.Pill)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) brightCore else palette.textSecondary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) brightCore else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FrequencyOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val palette = LocalFmPalette.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular
    val lineScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = FmMotion.NormalMs, easing = FmMotion.EaseOutElegant),
        label = "backup_freq_line"
    )

    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(FmRadius.Input))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 14.sp
            ),
            color = if (selected) brightCore else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(1.8.dp)
                .graphicsLayer {
                    scaleX = lineScale
                    alpha = lineScale
                }
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, brightCore, palette.accentPrimary, Color.Transparent)
                    )
                )
        )
    }
}

@Composable
private fun MetallicPrimaryActionButton(
    text: String,
    icon: ImageVector,
    enabled: Boolean = true,
    onClick: () -> Unit,
    testTag: String
) {
    FmSculptedButton(
        text = text,
        icon = icon,
        enabled = enabled,
        prominent = true,
        onClick = onClick,
        testTag = testTag
    )
}

@Composable
private fun CompactOneLineToggle(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val palette = LocalFmPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(
                    bounded = true,
                    color = palette.accentPrimary.copy(alpha = 0.20f)
                ),
                onClick = { onCheckedChange(!checked) }
            )
            .padding(vertical = 2.dp)
            .testTag(testTag),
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
                imageVector = icon,
                contentDescription = null,
                tint = palette.accentLight,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FmRecessedSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            interactionSource = interactionSource
        )
    }
}

@Composable
private fun SavedStatusBanner(text: String) {
    val palette = LocalFmPalette.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = FmIcons.Check,
            contentDescription = null,
            tint = brightCore,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = brightCore
        )
    }
}

@Composable
private fun HairlineGoldDivider() {
    val palette = LocalFmPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(palette.divider.copy(alpha = 0.50f))
    )
}
