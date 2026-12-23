package com.example.ui.screens

import android.Manifest
import android.accounts.AccountManager
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.data.model.BackendHealth
import com.example.data.model.TelegramLinkCode
import com.example.data.model.TelegramLinkStatus
import com.example.data.remote.FuturityApi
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
import com.example.ui.state.TelegramFailure
import com.example.ui.state.telegramFailure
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
    ) -> Unit,
    onGetTelegramLink: (suspend () -> Result<TelegramLinkStatus>) = { Result.failure(IllegalStateException("OFFLINE")) },
    onCreateTelegramLink: (suspend () -> Result<TelegramLinkCode>) = { Result.failure(IllegalStateException("OFFLINE")) },
    onUnlinkTelegram: (suspend () -> Result<Unit>) = { Result.failure(IllegalStateException("OFFLINE")) },
    connection: com.example.data.model.ConnectionState = com.example.data.model.ConnectionState(),
    onRefreshConnection: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val isArabic = language == AppLanguage.AR
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalFmPalette.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular

    var tgStatus by remember { mutableStateOf<TelegramLinkStatus?>(null) }
    var tgLinkCode by remember { mutableStateOf<TelegramLinkCode?>(null) }
    var tgBusy by remember { mutableStateOf(false) }
    var tgMessage by remember { mutableStateOf<String?>(null) }
    // Before the first check the state is unknown, so the flow is offered and the server decides.
    val telegramAvailable = connection.signedIn || connection.checkedAt == 0L

    LaunchedEffect(Unit) {
        onGetTelegramLink().onSuccess { tgStatus = it }
    }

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

        HairlineGoldDivider()

        // Live Telegram Bot reminder linking (powered by worker-private /telegram/link)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(FmRadius.Input))
                .background(palette.surfaceElevated.copy(alpha = 0.55f))
                .border(1.dp, palette.divider.copy(alpha = 0.55f), RoundedCornerShape(FmRadius.Input))
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("telegram_bot_link_card"),
            verticalArrangement = Arrangement.spacedBy(FmSpacing.Xs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isArabic) "بوت تيليجرام للتذكيرات" else "Telegram Reminder Bot",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary
                )
                Text(
                    text = when {
                        tgStatus?.linked == true -> if (isArabic) "مربوط" else "Linked"
                        tgStatus?.linked == false -> if (isArabic) "غير مربوط" else "Not linked"
                        else -> if (isArabic) "—" else "—"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (tgStatus?.linked == true) brightCore else palette.textSecondary
                )
            }

            Text(
                text = if (tgStatus?.linked == true) {
                    val userTag = tgStatus?.tgUsername?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: ""
                    if (isArabic) "سيصلك تنبيه بدون كشف محتوى رسائلك $userTag".trim()
                    else "You'll get content-free due alerts $userTag".trim()
                } else {
                    if (isArabic) "تنبيهات فورية عند موعد فتح رسائلك دون إرسال محتوى الرسالة."
                    else "Instant due-date nudges without ever exposing letter contents."
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            tgLinkCode?.let { pending ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FmRadius.Input))
                        .background(palette.accentContainer.copy(alpha = 0.65f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pending.code,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        modifier = Modifier.testTag("telegram_link_code_text")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Futurity Telegram Code", pending.code))
                                tgMessage = if (isArabic) "تم نسخ الكود" else "Code copied"
                            },
                            modifier = Modifier.testTag("telegram_copy_code_button")
                        ) {
                            Text(if (isArabic) "نسخ" else "Copy", color = brightCore)
                        }
                        TextButton(
                            onClick = {
                                if (pending.deepLink.startsWith("https://t.me/")) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(pending.deepLink)))
                                    }
                                }
                            },
                            modifier = Modifier.testTag("telegram_open_bot_button")
                        ) {
                            Text(if (isArabic) "فتح البوت" else "Open Bot", color = brightCore)
                        }
                    }
                }
            }

            if (!tgMessage.isNullOrBlank()) {
                Text(
                    text = tgMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.accentLight
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FmSpacing.Xs)
            ) {
                if (tgStatus?.linked == true) {
                    TextButton(
                        enabled = !tgBusy,
                        onClick = {
                            tgBusy = true
                            tgMessage = null
                            scope.launch {
                                onUnlinkTelegram()
                                    .onSuccess {
                                        tgStatus = TelegramLinkStatus(linked = false)
                                        tgLinkCode = null
                                        tgMessage = if (isArabic) "تم فك الربط" else "Unlinked"
                                    }
                                    .onFailure { failure ->
                                        tgMessage = telegramFailureMessage(telegramFailure(failure), strings)
                                        onRefreshConnection()
                                    }
                                tgBusy = false
                            }
                        },
                        modifier = Modifier.testTag("telegram_unlink_button")
                    ) {
                        Text(if (isArabic) "إلغاء الربط" else "Unlink", color = Color(0xFFD16B6B))
                    }
                } else {
                    TextButton(
                        enabled = !tgBusy && telegramAvailable,
                        onClick = {
                            tgBusy = true
                            tgMessage = null
                            scope.launch {
                                onCreateTelegramLink()
                                    .onSuccess { code ->
                                        tgLinkCode = code
                                        tgMessage = if (isArabic) "افتح البوت واضغط Start لإتمام الربط" else "Open the bot and tap Start to finish linking"
                                    }
                                    .onFailure { failure ->
                                        // Say what actually failed instead of calling a signed-in account "not connected".
                                        tgMessage = telegramFailureMessage(telegramFailure(failure), strings)
                                        onRefreshConnection()
                                    }
                                tgBusy = false
                            }
                        },
                        modifier = Modifier.testTag("telegram_generate_link_button")
                    ) {
                        Text(if (isArabic) "إنشاء كود الربط" else "Generate Link Code", color = brightCore)
                    }
                }

                TextButton(
                    enabled = !tgBusy,
                    onClick = {
                        tgBusy = true
                        tgMessage = null
                        scope.launch {
                            onGetTelegramLink()
                                .onSuccess {
                                    tgStatus = it
                                    if (it.linked) tgLinkCode = null
                                    tgMessage = if (it.linked) {
                                        if (isArabic) "تم تأكيد الربط بنجاح" else "Telegram link verified"
                                    } else {
                                        if (isArabic) "لم يتم الربط بعد" else "Not linked yet"
                                    }
                                }
                                .onFailure { failure ->
                                    tgMessage = telegramFailureMessage(telegramFailure(failure), strings)
                                    onRefreshConnection()
                                }
                            tgBusy = false
                        }
                    },
                    modifier = Modifier.testTag("telegram_refresh_status_button")
                ) {
                    Text(if (isArabic) "تحديث الحالة" else "Refresh", color = palette.textSecondary)
                }
            }
        }

        Text(
            text = if (isArabic) {
                "ملاحظة: يتم حفظ بيانات البريد وواتساب ضمن إعداداتك، بينما التنبيهات الفعلية التلقائية تعمل عبر إشعارات التطبيق وبوت تيليجرام."
            } else {
                "Note: Email and WhatsApp are saved as contact preferences; live automated nudges run through App notifications and the Telegram Bot."
            },
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )

        Spacer(Modifier.height(FmSpacing.Lg))
    }
}

@Composable
fun NotificationsSectionPanel(
    preferences: AppPreferences,
    onNotificationsToggle: (Boolean) -> Unit,
    onUpcomingRemindersToggle: (Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val isArabic = language == AppLanguage.AR
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = LocalFmPalette.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular

    fun checkOsNotificationsEnabled(): Boolean {
        val managerEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return managerEnabled && runtimeGranted
    }

    var osAllowed by remember { mutableStateOf(checkOsNotificationsEnabled()) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    var openSettingsOnDeny by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                osAllowed = checkOsNotificationsEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val openSystemNotificationSettings: () -> Unit = {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        runCatching { context.startActivity(intent) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val enabledNow = granted && checkOsNotificationsEnabled()
        osAllowed = enabledNow
        val shouldOpenSettings = openSettingsOnDeny
        openSettingsOnDeny = false
        if (enabledNow) {
            onNotificationsToggle(true)
        } else if (shouldOpenSettings) {
            openSystemNotificationSettings()
        }
    }

    val requestEnableNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val alreadyGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (alreadyGranted) {
                // Permission is granted, so OS-level channel/app toggle is off.
                openSystemNotificationSettings()
            } else {
                openSettingsOnDeny = askedOnce
                askedOnce = true
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            openSystemNotificationSettings()
        }
    }

    // Automatically prompt once when opening the Notifications panel if not yet enabled.
    LaunchedEffect(Unit) {
        if (!osAllowed && !askedOnce && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askedOnce = true
            openSettingsOnDeny = false
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("notifications_section_panel"),
        verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
    ) {
        if (!osAllowed) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FmRadius.Input))
                    .background(palette.accentContainer.copy(alpha = 0.72f))
                    .border(1.dp, palette.accentBorder.copy(alpha = 0.45f), RoundedCornerShape(FmRadius.Input))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("notifications_permission_banner"),
                verticalArrangement = Arrangement.spacedBy(FmSpacing.Xs)
            ) {
                Text(
                    text = if (isArabic) "الإشعارات غير مفعّلة على الجهاز" else "Notifications are turned off",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary
                )
                Text(
                    text = if (isArabic) {
                        "فعّل الإشعارات حتى يصلك تنبيه فور حلول موعد فتح رسائلك."
                    } else {
                        "Allow notifications so Futurity can alert you the moment a letter unlocks."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                MetallicPrimaryActionButton(
                    text = if (isArabic) "تفعيل الإشعارات" else "Enable notifications",
                    icon = FmIcons.Notifications,
                    onClick = requestEnableNotifications,
                    testTag = "notifications_enable_button"
                )
            }
        }

        CompactOneLineToggle(
            icon = FmIcons.Notifications,
            label = strings.notificationsLabel,
            checked = preferences.notificationsEnabled && osAllowed,
            onCheckedChange = { wantEnabled ->
                if (wantEnabled && !osAllowed) {
                    requestEnableNotifications()
                } else {
                    onNotificationsToggle(wantEnabled)
                }
            },
            testTag = "toggle_notifications"
        )
        HairlineGoldDivider()
        CompactOneLineToggle(
            icon = FmIcons.Schedule,
            label = strings.upcomingAlertsLabel,
            checked = preferences.upcomingRemindersEnabled,
            onCheckedChange = onUpcomingRemindersToggle,
            testTag = "toggle_upcoming_reminders"
        )

        if (osAllowed) {
            TextButton(
                onClick = openSystemNotificationSettings,
                modifier = Modifier.testTag("notifications_system_settings_button")
            ) {
                Text(
                    text = if (isArabic) "إدارة إشعارات النظام" else "Manage system notification settings",
                    style = MaterialTheme.typography.labelLarge,
                    color = brightCore
                )
            }
        }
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
    onBackupCompleted: (Long) -> Unit,
    onSyncNow: (suspend () -> Result<Int>) = { Result.failure(IllegalStateException("OFFLINE")) }
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val isArabic = language == AppLanguage.AR
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular
    val scope = rememberCoroutineScope()

    var isBackingUp by remember { mutableStateOf(false) }
    val backupProgress = remember { Animatable(0f) }
    var backupDoneBanner by remember { mutableStateOf(false) }
    var backupFeedbackText by remember { mutableStateOf("") }
    var backupErrorText by remember { mutableStateOf<String?>(null) }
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
                            backupErrorText = null
                            scope.launch {
                                backupProgress.snapTo(if (reducedMotion) 0.8f else 0.15f)
                                if (!reducedMotion) {
                                    backupProgress.animateTo(0.72f, animationSpec = tween(420, easing = LinearEasing))
                                }
                                val result = onSyncNow()
                                result.fold(
                                    onSuccess = { count ->
                                        backupProgress.animateTo(1f, animationSpec = tween(if (reducedMotion) 0 else 220))
                                        onBackupCompleted(System.currentTimeMillis())
                                        backupFeedbackText = if (isArabic) {
                                            "تمت المزامنة مع السيرفر ($count رسالة)"
                                        } else {
                                            "Synced with Futurity server ($count items)"
                                        }
                                        backupDoneBanner = true
                                    },
                                    onFailure = {
                                        backupProgress.snapTo(0f)
                                        backupErrorText = if (isArabic) {
                                            "تعذر الاتصال بالسيرفر — تحقق من الإنترنت وحاول مرة أخرى"
                                        } else {
                                            "Couldn't reach the server — check connection and retry"
                                        }
                                    }
                                )
                                isBackingUp = false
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
            SavedStatusBanner(text = backupFeedbackText.ifBlank { strings.backupDoneFeedback })
        }

        AnimatedVisibility(visible = backupErrorText != null) {
            Text(
                text = backupErrorText.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 2.dp)
            )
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
                    val effectiveEmail = preferences.backupAccountEmail.ifBlank { preferences.linkedAccountEmail }
                    Text(
                        text = effectiveEmail.ifBlank { strings.backupAccountUnlinked },
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = if (effectiveEmail.isNotBlank()) brightCore else palette.textPrimary,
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
                    onClick = {
                        showRestoreDialog = false
                        if (!isBackingUp) {
                            isBackingUp = true
                            backupDoneBanner = false
                            backupErrorText = null
                            scope.launch {
                                backupProgress.snapTo(if (reducedMotion) 0.8f else 0.2f)
                                val result = onSyncNow()
                                result.fold(
                                    onSuccess = { count ->
                                        backupProgress.snapTo(1f)
                                        onBackupCompleted(System.currentTimeMillis())
                                        backupFeedbackText = if (isArabic) {
                                            "تمت استعادة ومزامنة $count رسالة من السيرفر"
                                        } else {
                                            "Restored & synced $count items from server"
                                        }
                                        backupDoneBanner = true
                                    },
                                    onFailure = {
                                        backupProgress.snapTo(0f)
                                        backupErrorText = if (isArabic) {
                                            "تعذر الاستعادة من السيرفر — تأكد من الاتصال"
                                        } else {
                                            "Could not restore from server — check connection"
                                        }
                                    }
                                )
                                isBackingUp = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("backup_restore_ok")
                ) {
                    Text(
                        text = if (isArabic) "استعادة الآن" else "Restore now",
                        color = brightCore
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) {
                    Text(text = strings.close, color = palette.textSecondary)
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
    onSaveConnection: (url: String, password: String) -> Unit,
    onProbeBackend: (suspend (String?) -> BackendHealth) = { target ->
        BackendHealth(reachable = false, publicUrl = target ?: FuturityApi.PUBLIC_BASE, errorCode = "offline")
    },
    connection: com.example.data.model.ConnectionState = com.example.data.model.ConnectionState(),
    onRefreshConnection: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val isArabic = language == AppLanguage.AR
    val palette = LocalFmPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular

    val defaultWorkerUrl = FuturityApi.PUBLIC_BASE
    val effectiveServerUrl = preferences.serverUrl.ifBlank { defaultWorkerUrl }
    var url by rememberSaveable(preferences.serverUrl) { mutableStateOf(effectiveServerUrl) }
    var urlError by remember { mutableStateOf<String?>(null) }
    var savedBanner by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    // Only a custom server gets a probe of its own; the app's own server is the shared state.
    var customHealth by remember { mutableStateOf<BackendHealth?>(null) }

    val runProbe: (String) -> Unit = { candidate ->
        val clean = candidate.trim().trimEnd('/').ifBlank { defaultWorkerUrl }
        if (clean == defaultWorkerUrl) {
            customHealth = null
            onRefreshConnection()
        } else if (!checking) {
            checking = true
            scope.launch {
                customHealth = onProbeBackend(clean)
                checking = false
            }
        }
    }

    LaunchedEffect(effectiveServerUrl) {
        runProbe(effectiveServerUrl)
    }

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
                text = if (isArabic) "حالة الخادم (الووركر)" else "Worker Status",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textSecondary
            )
            val shown = customHealth
            val reachable = shown?.reachable ?: connection.reachable
            val pending = checking || (shown == null && connection.checking)
            val latency = shown?.latencyMs ?: connection.latencyMs
            val signedIn = connection.signedIn
            val statusColor = when {
                pending -> palette.accentLight
                !signedIn -> MaterialTheme.colorScheme.error
                reachable -> brightCore
                else -> MaterialTheme.colorScheme.error
            }
            val statusText = when {
                pending -> strings.connectionCheckingValue
                !signedIn -> strings.connectionSignedOutValue
                reachable -> if (isArabic) "متصل • $latency ms" else "Connected • $latency ms"
                else -> if (isArabic) "تعذر الاتصال" else "Unreachable"
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = statusColor
            )
        }

        val privateUrl = (customHealth?.privateBaseUrl ?: connection.privateBaseUrl).orEmpty()
        if (privateUrl.isNotBlank()) {
            Text(
                text = (if (isArabic) "خادم الرسائل الخاص: " else "Private vault worker: ") +
                    privateUrl.removePrefix("https://"),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        HairlineGoldDivider()

        CompactInputField(
            value = url,
            onValueChange = {
                url = it
                urlError = null
            },
            label = if (isArabic) "رابط السيرفر وصفحة الويب" else "Worker & Web Vault URL",
            placeholder = defaultWorkerUrl,
            icon = FmIcons.Language,
            keyboardType = KeyboardType.Uri,
            imeAction = ImeAction.Done,
            errorText = urlError,
            testTag = "connection_url_input"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                FmSculptedButton(
                    text = if (isArabic) "فحص الاتصال" else "Test",
                    icon = FmIcons.Wifi,
                    prominent = false,
                    onClick = { runProbe(url) },
                    testTag = "connection_test_button"
                )
            }
            Box(modifier = Modifier.weight(1.2f)) {
                FmSculptedButton(
                    text = if (isArabic) "فتح صفحة الويب" else "Open Web",
                    icon = FmIcons.Language,
                    prominent = false,
                    onClick = {
                        val openTarget = url.trim().ifBlank { defaultWorkerUrl }
                        val finalUrl = if (openTarget.startsWith("https://", ignoreCase = true)) {
                            openTarget
                        } else {
                            defaultWorkerUrl
                        }
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(finalUrl))
                            )
                        }
                    },
                    testTag = "connection_open_web_button"
                )
            }
        }

        if (url.trim().trimEnd('/') != defaultWorkerUrl) {
            TextButton(
                onClick = {
                    url = defaultWorkerUrl
                    urlError = null
                    onSaveConnection("", "")
                    runProbe(defaultWorkerUrl)
                    savedBanner = true
                },
                modifier = Modifier.testTag("connection_reset_default_button")
            ) {
                Text(
                    text = if (isArabic) "إعادة ضبط للسيرفر الرسمي" else "Reset to official worker",
                    color = palette.accentLight
                )
            }
        }

        MetallicPrimaryActionButton(
            text = strings.save,
            icon = FmIcons.Check,
            onClick = {
                val trimmedUrl = url.trim().trimEnd('/')
                val valid = trimmedUrl.isEmpty() ||
                    trimmedUrl.startsWith("https://", ignoreCase = true)
                if (!valid) {
                    urlError = if (isArabic) "أدخل رابط HTTPS صحيح" else "Enter a valid HTTPS URL"
                } else {
                    val savedValue = if (trimmedUrl == defaultWorkerUrl) "" else trimmedUrl
                    onSaveConnection(savedValue, "")
                    runProbe(trimmedUrl.ifBlank { defaultWorkerUrl })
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

/** One place that turns a Telegram link failure into words, so "not connected" is never a guess. */
private fun telegramFailureMessage(failure: TelegramFailure, strings: AppStrings): String = when (failure) {
    TelegramFailure.SIGNED_OUT -> strings.telegramSignInFirst
    TelegramFailure.SESSION_EXPIRED -> strings.telegramSessionExpired
    TelegramFailure.OFFLINE -> strings.telegramOffline
    TelegramFailure.SERVER -> strings.telegramServerRefused
}
