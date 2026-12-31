package com.example.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.LocalAppLanguage
import com.example.core.util.OwnerRule
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.core.update.AppUpdateStatus
import com.example.data.model.AppPreferences
import com.example.data.model.AppThemeStyle
import com.example.data.model.BackendHealth
import com.example.data.model.ConnectionState
import com.example.data.remote.FuturityApi
import com.example.data.model.BackupFrequency
import com.example.data.model.CapsuleMessage
import com.example.data.model.DeliveryChannel
import com.example.data.model.RainIntensity
import com.example.data.model.UserAccount
import com.example.ui.components.FmAtmosphericBackdrop
import com.example.ui.components.FmRecessedSwitch
import com.example.ui.components.FmShinyGoldBackIcon
import com.example.ui.components.FmShinyGoldStarburstIcon
import com.example.ui.components.FmSpotlightTourOverlay
import com.example.ui.components.SettingsTourPreferences
import com.example.ui.components.SpotlightTourStep
import com.example.ui.theme.ArefRuqaaFamily
import com.example.ui.theme.CaveatFamily
import com.example.ui.state.ConnectionSummary
import com.example.ui.state.connectionSummary
import com.example.ui.adaptive.FmTabletIndexRow
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FmSpacing
import com.example.ui.theme.LocalFmPalette
import com.example.ui.theme.LocalUseSystemFont
import com.example.ui.theme.appDisplayFontFamily
import com.example.ui.theme.fmPaletteFor
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class SettingsSection(val testKey: String) {
    ACCOUNT("account"),
    INVITES("invites"),
    DELIVERY("delivery"),
    APPEARANCE("appearance"),
    LANGUAGE("language"),
    NOTIFICATIONS("notifications"),
    BACKUP("backup"),
    CONNECTION("connection"),
    UPDATES("updates")
}

private data class SpeedDialSectionItem(
    val section: SettingsSection,
    val label: String,
    val summary: String,
    val icon: ImageVector,
    val arcInset: Dp,
    val hasBadge: Boolean = false
)

/**
 * Settings screen featuring:
 * - Precision-aligned single-axis header: golden back dart, Caveat / Aref Ruqaa title,
 *   and golden starburst constellation trigger.
 * - Box-free Liquid-Gold Constellation Arc Speed Dial: tapping the starburst launches a
 *   curved golden light-ribbon downward along a crescent arc, blooming orbital arc-ringed
 *   icon nodes and compact floating typography with tapering comet-tail underlines.
 * - Weightless open-canvas section controls without bulky rectangles or heavy borders.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    preferences: AppPreferences = AppPreferences(),
    activeAccount: UserAccount? = null,
    messages: List<CapsuleMessage> = emptyList(),
    onThemeStyleChange: (AppThemeStyle) -> Unit = {},
    onLanguageChange: (AppLanguage) -> Unit = {},
    onGoldenRainToggle: (Boolean) -> Unit = {},
    onRainIntensityChange: (RainIntensity) -> Unit = {},
    onReducedMotionToggle: (Boolean) -> Unit = {},
    onUseSystemFontToggle: (Boolean) -> Unit = {},
    onNotificationsToggle: (Boolean) -> Unit = {},
    onUpcomingRemindersToggle: (Boolean) -> Unit = {},
    onSaveDeliveryChannels: (String, String, String, DeliveryChannel, Boolean) -> Unit = { _, _, _, _, _ -> },
    onBackupAccountEmailChange: (String) -> Unit = {},
    onBackupFrequencyChange: (BackupFrequency) -> Unit = {},
    onBackupCompleted: (Long) -> Unit = {},
    onSaveProfile: (String, String, String) -> Unit = { _, _, _ -> },
    onProfileAvatarPathChange: (String) -> Unit = {},
    onProfileAvatarSync: (suspend (localPath: String, dataUrl: String) -> Boolean) = { _, _ -> false },
    isAvatarSyncing: Boolean = false,
    onSaveCredentials: suspend (String, String) -> Boolean = { _, _ -> false },
    onLinkAccount: (String, String) -> Unit = { _, _ -> },
    onUnlinkAccount: () -> Unit = {},
    onVaultLockToggle: (Boolean) -> Unit = {},
    onWipeAccountAndData: () -> Unit = {},
    pendingSyncCount: Int = 0,
    onRetryPendingSync: (suspend () -> Int) = { 0 },
    onSignOutAllDevices: () -> Unit = {},
    onDeleteAccount: (suspend (password: String) -> Result<Unit>) = { Result.failure(IllegalStateException("UNSUPPORTED")) },
    onGetTelegramLink: (suspend () -> Result<com.example.data.model.TelegramLinkStatus>) = { Result.failure(IllegalStateException("OFFLINE")) },
    onCreateTelegramLink: (suspend () -> Result<com.example.data.model.TelegramLinkCode>) = { Result.failure(IllegalStateException("OFFLINE")) },
    onUnlinkTelegram: (suspend () -> Result<Unit>) = { Result.failure(IllegalStateException("OFFLINE")) },
    connection: com.example.data.model.ConnectionState = com.example.data.model.ConnectionState(),
    onRefreshConnection: () -> Unit = {},
    onSaveConnectionSettings: (String, String) -> Unit = { _, _ -> },
    onSyncVaultNow: (suspend () -> Result<Int>) = { Result.failure(IllegalStateException("OFFLINE")) },
    onProbeBackend: (suspend (String?) -> BackendHealth) = { target ->
        BackendHealth(reachable = false, publicUrl = target ?: FuturityApi.PUBLIC_BASE, errorCode = "offline")
    },
    onListInvites: (suspend () -> Result<List<com.example.data.model.InviteCodeItem>>) = { Result.success(emptyList()) },
    onCreateInvite: (suspend (note: String, expiresInDays: Int) -> Result<com.example.data.model.InviteCodeItem>) = { _, _ -> Result.failure(IllegalStateException("OFFLINE")) },
    onRevokeInvite: (suspend (inviteId: String) -> Result<Unit>) = { Result.failure(IllegalStateException("OFFLINE")) },
    currentVersionName: String = BuildConfig.VERSION_NAME,
    currentVersionCode: Int = BuildConfig.VERSION_CODE,
    initialSectionKey: String? = null,
    onConsumeInitialSection: () -> Unit = {},
    updateStatus: AppUpdateStatus = AppUpdateStatus.Idle,
    onCheckForUpdates: () -> Unit = {},
    onDownloadUpdate: () -> Unit = {},
    onCancelUpdateDownload: () -> Unit = {},
    onOpenDownloadedUpdate: () -> Unit = {},
    onUpdateNotificationsToggle: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    tablet: Boolean = false,
    onNavigateHome: () -> Unit = {},
    onNavigateVault: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val reducedMotion = LocalReducedMotion.current
    val palette = LocalFmPalette.current
    val context = LocalContext.current
    val isArabic = language == AppLanguage.AR
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    // Opening Settings re-checks the connection, so the row is never a stale guess.
    LaunchedEffect(Unit) { onRefreshConnection() }

    val openWebVault: () -> Unit = {
        val target = preferences.serverUrl.trim().takeIf { it.startsWith("https://") } ?: FuturityApi.PUBLIC_BASE
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
        }
    }

    var speedDialExpanded by rememberSaveable { mutableStateOf(true) }
    var selectedSection by rememberSaveable { mutableStateOf<SettingsSection?>(null) }
    var openTileSection by rememberSaveable { mutableStateOf<SettingsSection?>(null) }

    // A notification for updates opens this screen with that section already open.
    LaunchedEffect(initialSectionKey) {
        val key = initialSectionKey ?: return@LaunchedEffect
        SettingsSection.entries.firstOrNull { it.testKey == key }?.let { section ->
            selectedSection = section
            openTileSection = section
            speedDialExpanded = false
        }
        onConsumeInitialSection()
    }

    BackHandler {
        if (selectedSection != null && !speedDialExpanded) {
            selectedSection = null
            speedDialExpanded = true
        } else {
            onBack()
        }
    }

    val appearanceSummary = remember(preferences.themeStyle, strings) {
        when (preferences.themeStyle) {
            AppThemeStyle.BLACK_GOLD -> strings.themeBlackGold
            AppThemeStyle.WHITE_GOLD -> strings.themeWhiteGold
            AppThemeStyle.SILVER_BLACK -> strings.themeSilverBlack
            AppThemeStyle.WHITE_SILVER -> strings.themeWhiteSilver
        }
    }

    val rainSummary = remember(preferences, strings) {
        val levelLabel = when (preferences.rainIntensity) {
            RainIntensity.SUBTLE -> strings.intensitySubtle
            RainIntensity.BALANCED -> strings.intensityBalanced
            RainIntensity.EXPRESSIVE -> strings.intensityExpressive
        }
        if (preferences.goldenRainEnabled) levelLabel else strings.appearanceRainOffShort
    }

    val appearanceMotionSummary = remember(appearanceSummary, rainSummary) {
        "$appearanceSummary • $rainSummary"
    }

    val deliverySummary = remember(preferences, strings) {
        val count = listOf(
            preferences.contactEmail,
            preferences.whatsappPhone,
            preferences.telegramHandle
        ).count { it.isNotBlank() }
        if (count == 0) {
            strings.deliverySummaryEmpty
        } else {
            when (preferences.primaryDeliveryChannel) {
                DeliveryChannel.EMAIL -> strings.deliveryChannelEmail
                DeliveryChannel.WHATSAPP -> strings.deliveryChannelWhatsapp
                DeliveryChannel.TELEGRAM -> strings.deliveryChannelTelegram
            }
        }
    }

    val backupSummary = remember(preferences, strings) {
        when (preferences.backupFrequency) {
            BackupFrequency.OFF -> strings.backupFreqOff
            BackupFrequency.DAILY -> strings.backupFreqDaily
            BackupFrequency.WEEKLY -> strings.backupFreqWeekly
            BackupFrequency.MONTHLY -> strings.backupFreqMonthly
        }
    }

    val accountSummary = remember(preferences, activeAccount, language, strings) {
        preferences.profileName.ifBlank {
            preferences.linkedAccountEmail.ifBlank {
                activeAccount?.localizedName(language) ?: strings.accountDefaultName
            }
        }
    }

    val updateSummary = remember(updateStatus, currentVersionName, strings) {
        when (updateStatus) {
            is AppUpdateStatus.UpdateAvailable -> strings.updateAvailableBadge
            is AppUpdateStatus.Downloading -> {
                val pct = updateStatus.progress?.let { "${(it * 100).toInt()}%" } ?: strings.updateDownloadingLabel
                pct
            }
            is AppUpdateStatus.Downloaded -> strings.updateReadyTitle
            is AppUpdateStatus.Checking -> strings.updateCheckingShort
            else -> strings.updateVersionShort(currentVersionName)
        }
    }
    val hasUpdateBadge = updateStatus is AppUpdateStatus.UpdateAvailable ||
        updateStatus is AppUpdateStatus.Downloaded

    // Balanced 9-node crescent arc sweeping inward from the starburst.
    // The owner rule is the one the worker applies (see OwnerRule and worker/src/owner.js).
    val isOwner = remember(activeAccount) { OwnerRule.isOwner(activeAccount?.username) }

    val sections = remember(
        strings,
        preferences,
        isOwner,
        accountSummary,
        appearanceMotionSummary,
        deliverySummary,
        backupSummary,
        updateSummary,
        hasUpdateBadge
    ) {
        buildList {
            add(
                SpeedDialSectionItem(
                    section = SettingsSection.ACCOUNT,
                    label = strings.sectionAccount,
                    summary = accountSummary,
                    icon = FmIcons.Person,
                    arcInset = 10.dp
                )
            )
            add(
                SpeedDialSectionItem(
                    section = SettingsSection.DELIVERY,
                    label = strings.sectionDelivery,
                    summary = deliverySummary,
                    icon = FmIcons.Send,
                    arcInset = 28.dp
                )
            )
            add(
                SpeedDialSectionItem(
                    section = SettingsSection.APPEARANCE,
                    label = strings.sectionAppearanceAndMotion,
                    summary = appearanceMotionSummary,
                    icon = FmIcons.Theme,
                    arcInset = 42.dp
                )
            )
            add(
                SpeedDialSectionItem(
                    section = SettingsSection.LANGUAGE,
                    label = strings.sectionLanguage,
                    summary = preferences.language.nativeName,
                    icon = FmIcons.Language,
                    arcInset = 44.dp
                )
            )
            add(
                SpeedDialSectionItem(
                    section = SettingsSection.NOTIFICATIONS,
                    label = strings.sectionNotifications,
                    summary = if (preferences.notificationsEnabled) strings.done else strings.close,
                    icon = FmIcons.Notifications,
                    arcInset = 34.dp
                )
            )
            add(
                SpeedDialSectionItem(
                    section = SettingsSection.BACKUP,
                    label = strings.sectionBackup,
                    summary = backupSummary,
                    icon = FmIcons.CloudUpload,
                    arcInset = 22.dp
                )
            )
            add(
                SpeedDialSectionItem(
                    section = SettingsSection.CONNECTION,
                    label = strings.sectionConnection,
                    summary = connectionSummaryLabel(connection, strings),
                    icon = FmIcons.Offline,
                    arcInset = 12.dp
                )
            )
            add(
                SpeedDialSectionItem(
                    section = SettingsSection.UPDATES,
                    label = strings.sectionUpdates,
                    summary = updateSummary,
                    icon = FmIcons.SystemUpdate,
                    arcInset = 4.dp,
                    hasBadge = hasUpdateBadge
                )
            )
            if (isOwner) {
                add(
                    SpeedDialSectionItem(
                        section = SettingsSection.INVITES,
                        label = strings.sectionInvites,
                        summary = strings.inviteSectionSummary,
                        icon = FmIcons.Key,
                        arcInset = 0.dp
                    )
                )
            }
        }
    }
    // Orchestrated constellation ribbon + staggered orbital bloom physics
    var renderMenu by remember { mutableStateOf(speedDialExpanded) }
    val scrimAlpha = remember { Animatable(if (speedDialExpanded) 1f else 0f) }
    val trailProgress = remember { Animatable(if (speedDialExpanded) 1f else 0f) }
    val itemProgress = remember(sections.size) {
        List(sections.size) { Animatable(if (speedDialExpanded) 1f else 0f) }
    }

    LaunchedEffect(speedDialExpanded, reducedMotion) {
        if (speedDialExpanded) {
            renderMenu = true
            if (reducedMotion) {
                scrimAlpha.snapTo(1f)
                trailProgress.snapTo(1f)
                itemProgress.forEach { it.snapTo(1f) }
            } else {
                coroutineScope {
                    launch { scrimAlpha.animateTo(1f, tween(240, easing = FmMotion.EaseOutElegant)) }
                    launch {
                        trailProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 480, easing = FmMotion.EaseOutElegant)
                        )
                    }
                    itemProgress.forEachIndexed { index, anim ->
                        launch {
                            delay(55L + index * 48L)
                            anim.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = 0.58f,
                                    stiffness = 320f
                                )
                            )
                        }
                    }
                }
            }
        } else {
            if (reducedMotion) {
                scrimAlpha.snapTo(0f)
                trailProgress.snapTo(0f)
                itemProgress.forEach { it.snapTo(0f) }
                renderMenu = false
            } else {
                coroutineScope {
                    launch { scrimAlpha.animateTo(0f, tween(210, easing = FmMotion.EaseOutElegant)) }
                    launch { trailProgress.animateTo(0f, tween(220, easing = FmMotion.EaseOutElegant)) }
                    itemProgress.forEachIndexed { index, anim ->
                        launch {
                            val reverseIndex = itemProgress.lastIndex - index
                            delay(reverseIndex * 22L)
                            anim.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 165, easing = FmMotion.EaseOutElegant)
                            )
                        }
                    }
                }
                renderMenu = false
            }
        }
    }

    val starburstRotation by animateFloatAsState(
        targetValue = if (speedDialExpanded) 180f else 0f,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = 0.55f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "settings_starburst_spin"
    )

    val starburstGlow by animateFloatAsState(
        targetValue = if (speedDialExpanded) 1f else 0f,
        animationSpec = if (reducedMotion) tween(0) else tween(260, easing = FmMotion.EaseOutElegant),
        label = "settings_starburst_glow"
    )

    // Coordinates captured for pixel-exact cubic Bezier trail through every orbital icon center
    var menuCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val nodeCenters = remember(sections.size) {
        mutableStateListOf<Offset?>().apply { repeat(sections.size) { add(null) } }
    }

    // Coordinates & state for the interactive Settings spotlight tour pointing directly at every node
    var tourRootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var webVaultRect by remember { mutableStateOf(Rect.Zero) }
    val sectionRects = remember { mutableStateMapOf<SettingsSection, Rect>() }
    val menuScrollState = rememberScrollState()
    var showSettingsTour by remember { mutableStateOf(false) }
    var settingsTourStep by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        if (!SettingsTourPreferences.hasSeen(context)) {
            delay(580L)
            if (!SettingsTourPreferences.hasSeen(context) && selectedSection == null) {
                speedDialExpanded = true
                settingsTourStep = 0
                showSettingsTour = true
            }
        }
    }

    val settingsTourSteps = remember(isArabic, isOwner, webVaultRect, sectionRects.toMap()) {
        buildList {
            if (webVaultRect != Rect.Zero) {
                add(
                    SpotlightTourStep(
                        key = "settings_web_vault",
                        eyebrow = if (isArabic) "خزنة الويب" else "WEB VAULT",
                        title = if (isArabic) "الموقع المتزامن" else "Open Web Vault",
                        body = if (isArabic) {
                            "افتح خزنتك من المتصفح بنفس التشفير والثيمات الأربعة والخط الزمني والإحصائيات المتزامنة لحظياً مع التطبيق."
                        } else {
                            "Launch your encrypted vault in any browser with the same 4 themes, timeline, insights, and live sync."
                        },
                        chips = if (isArabic) listOf("متزامن", "تشفير كامل", "إحصائيات")
                        else listOf("Live Sync", "E2E Encrypted", "Web Access"),
                        icon = FmIcons.Language,
                        targetRect = webVaultRect,
                        isCircle = true,
                        paddingDp = 7.dp
                    )
                )
            }
            sectionRects[SettingsSection.ACCOUNT]?.let { rect ->
                add(
                    SpotlightTourStep(
                        key = "settings_account",
                        eyebrow = if (isArabic) "الحساب والأمان" else "ACCOUNT & SECURITY",
                        title = if (isArabic) "الحساب وقفل البصمة" else "Account & Vault Lock",
                        body = if (isArabic) {
                            "حدّث اسمك وصورتك وكلمة المرور مع أيقونة العين التفاعلية، وفعّل قفل الخزنة بالبصمة، وأدر جلساتك على كل الأجهزة."
                        } else {
                            "Update your profile, avatar, and password with the animated eye toggle, enable Biometric Vault Lock, and manage sessions."
                        },
                        chips = if (isArabic) listOf("حسابك", "قفل البصمة", "كلمة المرور")
                        else listOf("Profile", "Biometric Lock", "Sessions"),
                        icon = FmIcons.Person,
                        targetRect = rect,
                        isCircle = false,
                        cornerRadiusDp = 24.dp,
                        paddingDp = 10.dp
                    )
                )
            }
            sectionRects[SettingsSection.DELIVERY]?.let { rect ->
                add(
                    SpotlightTourStep(
                        key = "settings_delivery",
                        eyebrow = if (isArabic) "التوصيل والتنبيه" else "DELIVERY & TELEGRAM",
                        title = if (isArabic) "قنوات التوصيل" else "Delivery Channels",
                        body = if (isArabic) {
                            "أضف بريدك الإلكتروني أو واتساب أو اربط بوت تيليجرام الرسمي ليصلك تنبيه فوري عند وصول أي كبسولة."
                        } else {
                            "Configure Email, WhatsApp, or link our official Telegram bot for instant content-free arrival alerts."
                        },
                        chips = if (isArabic) listOf("تيليجرام", "البريد", "واتساب")
                        else listOf("Telegram Bot", "Email", "WhatsApp"),
                        icon = FmIcons.Send,
                        targetRect = rect,
                        isCircle = false,
                        cornerRadiusDp = 24.dp,
                        paddingDp = 10.dp
                    )
                )
            }
            sectionRects[SettingsSection.APPEARANCE]?.let { rect ->
                add(
                    SpotlightTourStep(
                        key = "settings_appearance",
                        eyebrow = if (isArabic) "المظهر والهوية" else "APPEARANCE",
                        title = if (isArabic) "المظهر والثيمات الأربعة" else "4 Luxury Themes & Rain",
                        body = if (isArabic) {
                            "بدّل بين 4 ثيمات (الأسود الذهبي، الأسود الفضي، الأبيض الذهبي، الأبيض الفضي)، وتحكم في مطر الذهب وكثافته، ونوع الخط وتقليل الحركة."
                        } else {
                            "Choose from 4 luxury themes (Obsidian Gold/Silver & Ivory Gold/Silver), tune Golden Rain intensity, font style, and reduced motion."
                        },
                        chips = if (isArabic) listOf("4 ثيمات", "مطر الذهب", "نوع الخط")
                        else listOf("4 Themes", "Golden Rain", "Typography"),
                        icon = FmIcons.Theme,
                        targetRect = rect,
                        isCircle = false,
                        cornerRadiusDp = 24.dp,
                        paddingDp = 10.dp
                    )
                )
            }
            sectionRects[SettingsSection.LANGUAGE]?.let { rect ->
                add(
                    SpotlightTourStep(
                        key = "settings_language",
                        eyebrow = if (isArabic) "اللغة" else "LANGUAGE",
                        title = if (isArabic) "العربية والإنجليزية" else "Arabic & English",
                        body = if (isArabic) {
                            "بدّل واجهة التطبيق كاملة بين العربية والإنجليزية باتجاه أصلي متقن وفي لحظة واحدة."
                        } else {
                            "Switch seamlessly between Arabic RTL and English LTR across every screen in the app."
                        },
                        chips = if (isArabic) listOf("عربي أصلي", "English")
                        else listOf("Arabic RTL", "English LTR"),
                        icon = FmIcons.Language,
                        targetRect = rect,
                        isCircle = false,
                        cornerRadiusDp = 24.dp,
                        paddingDp = 10.dp
                    )
                )
            }
            sectionRects[SettingsSection.NOTIFICATIONS]?.let { rect ->
                add(
                    SpotlightTourStep(
                        key = "settings_notifications",
                        eyebrow = if (isArabic) "التنبيهات" else "NOTIFICATIONS",
                        title = if (isArabic) "إشعارات الوصول" else "Arrival Notifications",
                        body = if (isArabic) {
                            "تحكم في إشعارات وصول الرسائل في موعدها والتذكيرات المسبقة قبل الفتح."
                        } else {
                            "Control capsule arrival notifications and upcoming schedule reminders."
                        },
                        chips = if (isArabic) listOf("تنبيه فوري", "تذكيرات")
                        else listOf("Instant Alerts", "Reminders"),
                        icon = FmIcons.Notifications,
                        targetRect = rect,
                        isCircle = false,
                        cornerRadiusDp = 24.dp,
                        paddingDp = 10.dp
                    )
                )
            }
            sectionRects[SettingsSection.BACKUP]?.let { rect ->
                add(
                    SpotlightTourStep(
                        key = "settings_backup",
                        eyebrow = if (isArabic) "النسخ السحابي" else "GOOGLE BACKUP",
                        title = if (isArabic) "حساب جوجل والنسخ الاحتياطي" else "Google Account Backup",
                        body = if (isArabic) {
                            "اربط حساب جوجل واضبط النسخ الاحتياطي التلقائي المشفّر يومياً أو أسبوعياً أو شهرياً لحماية رسائلك وأرشيفك."
                        } else {
                            "Select your Google account and schedule encrypted daily, weekly, or monthly backups of your vault and archive."
                        },
                        chips = if (isArabic) listOf("حساب جوجل", "نسخ تلقائي", "تشفير كامل")
                        else listOf("Google Account", "Auto Schedule", "Encrypted"),
                        icon = FmIcons.CloudUpload,
                        targetRect = rect,
                        isCircle = false,
                        cornerRadiusDp = 24.dp,
                        paddingDp = 10.dp
                    )
                )
            }
            sectionRects[SettingsSection.CONNECTION]?.let { rect ->
                add(
                    SpotlightTourStep(
                        key = "settings_connection",
                        eyebrow = if (isArabic) "الشبكة والمزامنة" else "CONNECTION & OFFLINE",
                        title = if (isArabic) "الاتصال والعمل دون إنترنت" else "Connection & Sync",
                        body = if (isArabic) {
                            "تحقق من اتصال الخادم، وزامن الرسائل المعلقة التي كُتبت دون إنترنت فور عودة الشبكة."
                        } else {
                            "Inspect backend health and manually sync pending offline capsules anytime."
                        },
                        chips = if (isArabic) listOf("دون إنترنت", "مزامنة فورية")
                        else listOf("Offline Queue", "Health Check"),
                        icon = FmIcons.Offline,
                        targetRect = rect,
                        isCircle = false,
                        cornerRadiusDp = 24.dp,
                        paddingDp = 10.dp
                    )
                )
            }
            sectionRects[SettingsSection.UPDATES]?.let { rect ->
                add(
                    SpotlightTourStep(
                        key = "settings_updates",
                        eyebrow = if (isArabic) "الإصدارات" else "APP UPDATES",
                        title = if (isArabic) "تحديثات التطبيق" else "App Updates",
                        body = if (isArabic) {
                            "افحص وجود إصدارات جديدة موقّعة من التطبيق وحمّلها وثبّتها بضغطة واحدة."
                        } else {
                            "Check for signed app releases, download progress, and install updates right from here."
                        },
                        chips = if (isArabic) listOf("تحديث مباشر", "إصدارات موقّعة")
                        else listOf("Direct Update", "Signed APK"),
                        icon = FmIcons.SystemUpdate,
                        targetRect = rect,
                        isCircle = false,
                        cornerRadiusDp = 24.dp,
                        paddingDp = 10.dp
                    )
                )
            }
        }
    }

    // Automatically smooth-scroll the Constellation menu so every spotlighted Settings node is clearly visible
    LaunchedEffect(showSettingsTour, settingsTourStep, settingsTourSteps.size) {
        if (showSettingsTour && settingsTourSteps.isNotEmpty() && menuScrollState.maxValue > 0) {
            val activeKey = settingsTourSteps[settingsTourStep.coerceIn(0, settingsTourSteps.lastIndex)].key
            val targetScroll = when (activeKey) {
                "settings_web_vault", "settings_account", "settings_delivery", "settings_appearance" -> 0
                "settings_language", "settings_notifications" -> (menuScrollState.maxValue * 0.45f).toInt()
                else -> menuScrollState.maxValue
            }
            menuScrollState.animateScrollTo(targetScroll)
        }
    }

    if (tablet) {
        FmTabletSettingsSnake(
            openSection = openTileSection,
            onOpenSection = { openTileSection = it },
            onCloseSection = { openTileSection = null },
            sections = sections,
            selectedSection = selectedSection ?: SettingsSection.ACCOUNT,
            onSelectSection = { selectedSection = it },
            onNavigateHome = onNavigateHome,
            onNavigateVault = onNavigateVault,
            panel = { section ->
                OpenCanvasSectionPanel(
                    section = section,
                    preferences = preferences,
                    activeAccount = activeAccount,
                    messages = messages,
                    onThemeStyleChange = onThemeStyleChange,
                    onLanguageChange = onLanguageChange,
                    onGoldenRainToggle = onGoldenRainToggle,
                    onRainIntensityChange = onRainIntensityChange,
                    onReducedMotionToggle = onReducedMotionToggle,
                    onUseSystemFontToggle = onUseSystemFontToggle,
                    onNotificationsToggle = onNotificationsToggle,
                    onUpcomingRemindersToggle = onUpcomingRemindersToggle,
                    onSaveDeliveryChannels = onSaveDeliveryChannels,
                    onBackupAccountEmailChange = onBackupAccountEmailChange,
                    onBackupFrequencyChange = onBackupFrequencyChange,
                    onBackupCompleted = onBackupCompleted,
                    onSaveProfile = onSaveProfile,
                    onProfileAvatarPathChange = onProfileAvatarPathChange,
                    onProfileAvatarSync = onProfileAvatarSync,
                    isAvatarSyncing = isAvatarSyncing,
                    onSaveCredentials = onSaveCredentials,
                    onLinkAccount = onLinkAccount,
                    onUnlinkAccount = onUnlinkAccount,
                    onVaultLockToggle = onVaultLockToggle,
                    onWipeAccountAndData = onWipeAccountAndData,
                    pendingSyncCount = pendingSyncCount,
                    onRetryPendingSync = onRetryPendingSync,
                    onSignOutAllDevices = onSignOutAllDevices,
                    onDeleteAccount = onDeleteAccount,
                    onGetTelegramLink = onGetTelegramLink,
                    onCreateTelegramLink = onCreateTelegramLink,
                    onUnlinkTelegram = onUnlinkTelegram,
                    connection = connection,
                    onRefreshConnection = onRefreshConnection,
                    onOpenWebVault = openWebVault,
                    onSaveConnectionSettings = onSaveConnectionSettings,
                    onSyncVaultNow = onSyncVaultNow,
                    onProbeBackend = onProbeBackend,
                    currentVersionName = currentVersionName,
                    currentVersionCode = currentVersionCode,
                    updateStatus = updateStatus,
                    onCheckForUpdates = onCheckForUpdates,
                    onDownloadUpdate = onDownloadUpdate,
                    onCancelUpdateDownload = onCancelUpdateDownload,
                    onOpenDownloadedUpdate = onOpenDownloadedUpdate,
                    onCreateInvite = onCreateInvite,
                    onListInvites = onListInvites,
                    onRevokeInvite = onRevokeInvite,
                    onUpdateNotificationsToggle = onUpdateNotificationsToggle,
                    onOpenConnectionSettings = { openTileSection = SettingsSection.CONNECTION },
                    onClose = { openTileSection = null }
                )
            }
        )
        return
    }

    FmAtmosphericBackdrop(strongLightBeam = false) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .onGloballyPositioned { tourRootCoords = it }
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("settings_screen")
        ) {
            // Open-canvas borderless settings detail panel (zero heavy boxes)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 82.dp)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = FmSpacing.Sm),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedContent(
                    targetState = selectedSection,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            (fadeIn(tween(300, easing = FmMotion.EaseOutElegant)) +
                                slideInVertically(
                                    animationSpec = tween(320, easing = FmMotion.EaseOutElegant),
                                    initialOffsetY = { -it / 12 }
                                )) togetherWith
                                (fadeOut(tween(150)) +
                                    slideOutVertically(
                                        animationSpec = tween(150),
                                        targetOffsetY = { -it / 12 }
                                    ))
                        }
                    },
                    label = "settings_section_content"
                ) { section ->
                    if (section != null) {
                        OpenCanvasSectionPanel(
                            section = section,
                            preferences = preferences,
                            activeAccount = activeAccount,
                            messages = messages,
                            onThemeStyleChange = onThemeStyleChange,
                            onLanguageChange = onLanguageChange,
                            onGoldenRainToggle = onGoldenRainToggle,
                            onRainIntensityChange = onRainIntensityChange,
                            onReducedMotionToggle = onReducedMotionToggle,
                            onUseSystemFontToggle = onUseSystemFontToggle,
                            onNotificationsToggle = onNotificationsToggle,
                            onUpcomingRemindersToggle = onUpcomingRemindersToggle,
                            onSaveDeliveryChannels = onSaveDeliveryChannels,
                            onBackupAccountEmailChange = onBackupAccountEmailChange,
                            onBackupFrequencyChange = onBackupFrequencyChange,
                            onBackupCompleted = onBackupCompleted,
                            onSaveProfile = onSaveProfile,
                            onProfileAvatarPathChange = onProfileAvatarPathChange,
                            onProfileAvatarSync = onProfileAvatarSync,
                            isAvatarSyncing = isAvatarSyncing,
                            onSaveCredentials = onSaveCredentials,
                            onLinkAccount = onLinkAccount,
                            onUnlinkAccount = onUnlinkAccount,
                            onVaultLockToggle = onVaultLockToggle,
                            onWipeAccountAndData = onWipeAccountAndData,
                            pendingSyncCount = pendingSyncCount,
                            onRetryPendingSync = onRetryPendingSync,
                            onSignOutAllDevices = onSignOutAllDevices,
                            onDeleteAccount = onDeleteAccount,
                            onGetTelegramLink = onGetTelegramLink,
                            onCreateTelegramLink = onCreateTelegramLink,
                            onUnlinkTelegram = onUnlinkTelegram,
                            connection = connection,
                            onRefreshConnection = onRefreshConnection,
                            onOpenWebVault = openWebVault,
                            onSaveConnectionSettings = onSaveConnectionSettings,
                            onSyncVaultNow = onSyncVaultNow,
                            onProbeBackend = onProbeBackend,
                            currentVersionName = currentVersionName,
                            currentVersionCode = currentVersionCode,
                            updateStatus = updateStatus,
                            onCheckForUpdates = onCheckForUpdates,
                            onDownloadUpdate = onDownloadUpdate,
                            onCancelUpdateDownload = onCancelUpdateDownload,
                            onOpenDownloadedUpdate = onOpenDownloadedUpdate,
                            onCreateInvite = onCreateInvite,
                            onListInvites = onListInvites,
                            onRevokeInvite = onRevokeInvite,
                            onUpdateNotificationsToggle = onUpdateNotificationsToggle,
                            onOpenConnectionSettings = { selectedSection = SettingsSection.CONNECTION },
                            onClose = {
                                selectedSection = null
                                speedDialExpanded = true
                            }
                        )
                    }
                }
            }

            // Atmospheric scrim behind the floating constellation
            if (renderMenu) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = scrimAlpha.value }
                        .background(palette.speedDialScrim)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { speedDialExpanded = false }
                        )
                        .testTag("settings_speed_dial_scrim")
                )
            }

            // Aligned Header + Curved Constellation Arc Speed Dial
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                // Single-axis aligned 48dp top header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val backInteraction = remember { MutableInteractionSource() }
                        val backPressed by backInteraction.collectIsPressedAsState()
                        IconButton(
                            onClick = {
                                if (selectedSection != null && !speedDialExpanded) {
                                    selectedSection = null
                                    speedDialExpanded = true
                                } else {
                                    onBack()
                                }
                            },
                            interactionSource = backInteraction,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("top_bar_back")
                        ) {
                            FmShinyGoldBackIcon(
                                iconSize = 21.dp,
                                pressed = backPressed,
                                contentDescription = strings.back
                            )
                        }

                        Spacer(Modifier.width(6.dp))

                        Text(
                            text = strings.settingsTitle,
                            color = Color.White,
                            style = TextStyle(
                                fontFamily = appDisplayFontFamily(language, LocalUseSystemFont.current),
                                fontWeight = FontWeight.Normal,
                                fontSize = if (isArabic) 29.sp else 34.sp,
                                lineHeight = if (isArabic) 34.sp else 36.sp,
                                letterSpacing = if (isArabic) 0.sp else 0.2.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                lineHeightStyle = LineHeightStyle(
                                    alignment = LineHeightStyle.Alignment.Center,
                                    trim = LineHeightStyle.Trim.Both
                                )
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .offset(y = if (isArabic) (-4).dp else (-3).dp)
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                .drawWithContent {
                                    drawContent()
                                    drawRect(
                                        brush = Brush.linearGradient(
                                            colors = palette.titleGradient,
                                            start = Offset(0f, 0f),
                                            end = Offset(size.width, size.height)
                                        ),
                                        blendMode = BlendMode.SrcIn
                                    )
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("settings_title_text")
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = openWebVault,
                            modifier = Modifier
                                .size(48.dp)
                                .onGloballyPositioned { coords ->
                                    val parent = tourRootCoords
                                    if (parent != null && parent.isAttached && coords.isAttached) {
                                        val r = parent.localBoundingBoxOf(coords, clipBounds = false)
                                        if (r != webVaultRect) webVaultRect = r
                                    }
                                }
                                .testTag("settings_open_web_button")
                        ) {
                            Icon(
                                imageVector = FmIcons.Language,
                                contentDescription = if (isArabic) "فتح موقع الخزنة على الويب" else "Open Web Vault",
                                tint = palette.accentLight,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        val dialInteraction = remember { MutableInteractionSource() }
                        val dialPressed by dialInteraction.collectIsPressedAsState()
                        IconButton(
                            onClick = { speedDialExpanded = !speedDialExpanded },
                            interactionSource = dialInteraction,
                            modifier = Modifier
                                .size(48.dp)
                                .drawBehind {
                                    if (starburstGlow > 0.01f) {
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    palette.accentSpecular.copy(alpha = 0.28f * starburstGlow),
                                                    palette.accentPrimary.copy(alpha = 0.10f * starburstGlow),
                                                    Color.Transparent
                                                )
                                            ),
                                            radius = size.minDimension * 0.78f * starburstGlow
                                        )
                                    }
                                }
                                .testTag("settings_speed_dial_button")
                        ) {
                            FmShinyGoldStarburstIcon(
                                iconSize = 25.dp,
                                pressed = dialPressed,
                                contentDescription = strings.settingsTitle,
                                modifier = Modifier.graphicsLayer { rotationZ = starburstRotation }
                            )
                        }
                    }
                }

                // Floating Constellation Arc Menu (zero boxes, zero squares)
                if (renderMenu) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 56.dp)
                            .verticalScroll(menuScrollState)
                            .padding(bottom = 24.dp)
                            .onGloballyPositioned { menuCoords = it }
                            .testTag("settings_speed_dial_menu")
                    ) {
                        // Curved liquid-gold ribbon weaving smoothly AROUND each orbital icon node (never across it)
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val centers = nodeCenters.filterNotNull()
                            val tp = trailProgress.value.coerceIn(0f, 1f)
                            if (centers.size >= 2 && tp > 0.01f) {
                                val wrapR = 26.dp.toPx()
                                val outerDir = if (isRtl) -1f else 1f
                                // Angles & unit trig for +/-62 deg arc wraps around 0 deg (right) or 180 deg (left)
                                val cos62 = 0.4695f
                                val sin62 = 0.8829f
                                val tangentHandle = 11.dp.toPx()

                                val fullPath = Path().apply {
                                    val first = centers.first()
                                    val startX = if (isRtl) 24.dp.toPx() else size.width - 24.dp.toPx()
                                    moveTo(startX, -4.dp.toPx())

                                    var prevExitX = startX
                                    var prevExitY = -4.dp.toPx()
                                    var prevTx = 0f
                                    var prevTy = 1f

                                    centers.forEachIndexed { idx, c ->
                                        // Alternate wrapping outer vs inner around each icon for an organic serpentine wave
                                        val wrapRight = if (idx % 2 == 0) (outerDir > 0f) else (outerDir < 0f)
                                        val sideSign = if (wrapRight) 1f else -1f

                                        val entryX = c.x + sideSign * wrapR * cos62
                                        val entryY = c.y - wrapR * sin62
                                        val exitX = c.x + sideSign * wrapR * cos62
                                        val exitY = c.y + wrapR * sin62

                                        // Incoming tangent matches clockwise (+1) or counter-clockwise (-1) wrap direction
                                        val inTx = sideSign * sin62
                                        val inTy = cos62
                                        // Outgoing tangent leaves cleanly along the wrap exit
                                        val outTx = -sideSign * sin62
                                        val outTy = cos62

                                        cubicTo(
                                            prevExitX + prevTx * tangentHandle,
                                            prevExitY + prevTy * tangentHandle,
                                            entryX - inTx * tangentHandle,
                                            entryY - inTy * tangentHandle,
                                            entryX,
                                            entryY
                                        )

                                        val oval = androidx.compose.ui.geometry.Rect(
                                            left = c.x - wrapR,
                                            top = c.y - wrapR,
                                            right = c.x + wrapR,
                                            bottom = c.y + wrapR
                                        )
                                        if (wrapRight) {
                                            arcTo(
                                                rect = oval,
                                                startAngleDegrees = -62f,
                                                sweepAngleDegrees = 124f,
                                                forceMoveTo = false
                                            )
                                        } else {
                                            arcTo(
                                                rect = oval,
                                                startAngleDegrees = 242f,
                                                sweepAngleDegrees = -124f,
                                                forceMoveTo = false
                                            )
                                        }

                                        prevExitX = exitX
                                        prevExitY = exitY
                                        prevTx = outTx
                                        prevTy = outTy
                                    }

                                    // Delicate trailing tail beneath the final icon wrap
                                    val last = centers.last()
                                    cubicTo(
                                        prevExitX + prevTx * (tangentHandle * 0.8f),
                                        prevExitY + prevTy * (tangentHandle * 0.8f),
                                        last.x,
                                        prevExitY + 12.dp.toPx(),
                                        last.x,
                                        prevExitY + 18.dp.toPx()
                                    )
                                }

                                val measure = PathMeasure()
                                measure.setPath(fullPath, false)
                                val segment = Path()
                                val targetDist = measure.length * tp
                                measure.getSegment(0f, targetDist, segment, true)

                                val ribbonCore = if (palette.isLight) palette.accentLight else palette.accentSpecular
                                // Soft atmospheric trail glow
                                drawPath(
                                    path = segment,
                                    color = palette.accentPrimary.copy(alpha = 0.16f * tp),
                                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                                )
                                // Razor-fine luminous metallic ribbon
                                drawPath(
                                    path = segment,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            ribbonCore,
                                            palette.accentPrimary.copy(alpha = 0.88f),
                                            palette.accentMuted.copy(alpha = 0.36f)
                                        )
                                    ),
                                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                                )
                                // Traveling comet spark at the leading tip while drawing
                                if (tp in 0.02f..0.98f) {
                                    val tip = measure.getPosition(targetDist)
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                palette.accentSpecular,
                                                palette.accentPrimary.copy(alpha = 0.55f),
                                                Color.Transparent
                                            ),
                                            center = tip,
                                            radius = 12.dp.toPx()
                                        ),
                                        radius = 12.dp.toPx(),
                                        center = tip
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            sections.forEachIndexed { index, item ->
                                val itemSelected = selectedSection == item.section
                                ConstellationSpeedDialNode(
                                    item = item,
                                    index = index,
                                    isRtl = isRtl,
                                    progressProvider = { itemProgress[index].value },
                                    selected = itemSelected,
                                    onNodePositioned = { coords ->
                                        val parent = menuCoords
                                        if (parent != null && parent.isAttached && coords.isAttached) {
                                            val localCenter = parent.localPositionOf(
                                                coords,
                                                Offset(coords.size.width / 2f, coords.size.height / 2f)
                                            )
                                            nodeCenters[index] = localCenter
                                        }
                                    },
                                    onRowPositioned = { coords ->
                                        val parent = tourRootCoords
                                        if (parent != null && parent.isAttached && coords.isAttached) {
                                            val r = parent.localBoundingBoxOf(coords, clipBounds = false)
                                            if (sectionRects[item.section] != r) {
                                                sectionRects[item.section] = r
                                            }
                                        }
                                    },
                                    onClick = {
                                        selectedSection = item.section
                                        speedDialExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        FmSpotlightTourOverlay(
            visible = showSettingsTour && speedDialExpanded && selectedSection == null && settingsTourSteps.isNotEmpty(),
            currentStep = settingsTourStep,
            steps = settingsTourSteps,
            onStepChange = { settingsTourStep = it },
            onFinish = {
                SettingsTourPreferences.markSeen(context)
                showSettingsTour = false
            },
            bottomAnchorPadding = 24.dp,
            topAnchorPadding = 72.dp,
            testTagPrefix = "settings_tour"
        )
        }
    }
}

@Composable
private fun ConstellationSpeedDialNode(
    item: SpeedDialSectionItem,
    index: Int,
    isRtl: Boolean,
    progressProvider: () -> Float,
    selected: Boolean,
    onNodePositioned: (LayoutCoordinates) -> Unit,
    onRowPositioned: (LayoutCoordinates) -> Unit,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    val palette = LocalFmPalette.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier
            .padding(end = item.arcInset)
            .onGloballyPositioned(onRowPositioned)
            .testTag("speed_dial_item_${item.section.testKey}")
    ) {
        // Floating borderless typography + tapering metallic comet-tail underline (zero bulky box!)
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .graphicsLayer {
                    val p = progressProvider()
                    alpha = p.coerceIn(0f, 1f)
                    val horizontalSign = if (isRtl) -1f else 1f
                    translationX = (1f - p) * 28f * density.density * horizontalSign
                    translationY = -(1f - p) * (10f + index * 4f) * density.density
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .testTag("speed_dial_label_${item.section.testKey}")
        ) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.15.sp
                ),
                color = if (selected) brightCore else palette.textPrimary,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(2.dp))

            Text(
                text = item.summary,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = if (selected) palette.accentPrimary else palette.textSecondary,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("speed_dial_summary_${item.section.testKey}")
            )

            Spacer(Modifier.height(5.dp))

            // Tapering metallic ray extending out from the icon node beneath the floating text
            Box(
                modifier = Modifier
                    .widthIn(min = 56.dp, max = 140.dp)
                    .fillMaxWidth(0.32f)
                    .height(if (selected) 1.6.dp else 1.dp)
                    .graphicsLayer {
                        val p = progressProvider().coerceIn(0f, 1f)
                        scaleX = p
                        transformOrigin = TransformOrigin(if (isRtl) 0f else 1f, 0.5f)
                    }
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = if (isRtl) {
                                listOf(
                                    brightCore.copy(alpha = if (selected) 0.95f else 0.72f),
                                    palette.accentPrimary.copy(alpha = 0.45f),
                                    Color.Transparent
                                )
                            } else {
                                listOf(
                                    Color.Transparent,
                                    palette.accentPrimary.copy(alpha = 0.45f),
                                    brightCore.copy(alpha = if (selected) 0.95f else 0.72f)
                                )
                            }
                        )
                    )
            )
        }

        // Open orbital arc-ringed icon node (48dp touch target, NO solid box or square)
        Box(
            modifier = Modifier
                .size(48.dp)
                .onGloballyPositioned(onNodePositioned)
                .graphicsLayer {
                    val p = progressProvider()
                    alpha = p.coerceIn(0f, 1f)
                    val s = 0.30f + 0.70f * p
                    scaleX = s
                    scaleY = s
                    translationY = -(1f - p) * (20f + index * 10f) * density.density
                }
                .drawBehind {
                    val orbitAngle = -32f
                    val radius = size.minDimension * 0.39f
                    val arcRectSize = Size(radius * 2f, radius * 2f)
                    val arcTopLeft = Offset(
                        (size.width - arcRectSize.width) / 2f,
                        (size.height - arcRectSize.height) / 2f
                    )

                    // Soft radial star glow behind the icon
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                brightCore.copy(alpha = if (selected) 0.30f else 0.14f),
                                palette.accentPrimary.copy(alpha = if (selected) 0.12f else 0.04f),
                                Color.Transparent
                            )
                        ),
                        radius = size.minDimension * 0.56f
                    )

                    // Crisp stationary split orbital arcs framing the icon
                    val arcBrush = Brush.sweepGradient(
                        colors = listOf(
                            brightCore,
                            palette.accentPrimary,
                            palette.accentMuted.copy(alpha = 0.25f),
                            brightCore
                        )
                    )
                    drawArc(
                        brush = arcBrush,
                        startAngle = orbitAngle,
                        sweepAngle = 115f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcRectSize,
                        style = Stroke(width = if (selected) 1.8.dp.toPx() else 1.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = arcBrush,
                        startAngle = orbitAngle + 180f,
                        sweepAngle = 115f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcRectSize,
                        style = Stroke(width = if (selected) 1.8.dp.toPx() else 1.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
                .testTag("speed_dial_fab_${item.section.testKey}"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                tint = if (selected) brightCore else palette.accentLight,
                modifier = Modifier.size(20.dp)
            )
            if (item.hasBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(brightCore)
                )
            }
        }
    }
}

@Composable
private fun OpenCanvasSectionPanel(
    section: SettingsSection,
    preferences: AppPreferences,
    activeAccount: UserAccount?,
    messages: List<CapsuleMessage>,
    onThemeStyleChange: (AppThemeStyle) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onGoldenRainToggle: (Boolean) -> Unit,
    onRainIntensityChange: (RainIntensity) -> Unit,
    onReducedMotionToggle: (Boolean) -> Unit,
    onUseSystemFontToggle: (Boolean) -> Unit,
    onNotificationsToggle: (Boolean) -> Unit,
    onUpcomingRemindersToggle: (Boolean) -> Unit,
    onSaveDeliveryChannels: (String, String, String, DeliveryChannel, Boolean) -> Unit,
    onBackupAccountEmailChange: (String) -> Unit,
    onBackupFrequencyChange: (BackupFrequency) -> Unit,
    onBackupCompleted: (Long) -> Unit,
    onSaveProfile: (String, String, String) -> Unit,
    onProfileAvatarPathChange: (String) -> Unit,
    onProfileAvatarSync: suspend (localPath: String, dataUrl: String) -> Boolean,
    isAvatarSyncing: Boolean,
    onSaveCredentials: suspend (String, String) -> Boolean,
    onLinkAccount: (String, String) -> Unit,
    onUnlinkAccount: () -> Unit,
    onVaultLockToggle: (Boolean) -> Unit,
    onWipeAccountAndData: () -> Unit,
    pendingSyncCount: Int,
    onRetryPendingSync: suspend () -> Int,
    onSignOutAllDevices: () -> Unit,
    onDeleteAccount: suspend (password: String) -> Result<Unit>,
    onGetTelegramLink: suspend () -> Result<com.example.data.model.TelegramLinkStatus>,
    onCreateTelegramLink: suspend () -> Result<com.example.data.model.TelegramLinkCode>,
    onUnlinkTelegram: suspend () -> Result<Unit>,
    connection: com.example.data.model.ConnectionState,
    onRefreshConnection: () -> Unit,
    onOpenWebVault: () -> Unit,
    onSaveConnectionSettings: (String, String) -> Unit,
    onSyncVaultNow: suspend () -> Result<Int>,
    onProbeBackend: suspend (String?) -> BackendHealth,
    currentVersionName: String,
    currentVersionCode: Int,
    updateStatus: AppUpdateStatus,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onOpenDownloadedUpdate: () -> Unit,
    onCreateInvite: suspend (note: String, expiresInDays: Int) -> Result<com.example.data.model.InviteCodeItem>,
    onListInvites: suspend () -> Result<List<com.example.data.model.InviteCodeItem>>,
    onRevokeInvite: suspend (inviteId: String) -> Result<Unit>,
    onUpdateNotificationsToggle: (Boolean) -> Unit,
    onOpenConnectionSettings: () -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val palette = LocalFmPalette.current

    val title = when (section) {
        SettingsSection.ACCOUNT -> strings.sectionAccount
        SettingsSection.INVITES -> strings.sectionInvites
        SettingsSection.DELIVERY -> strings.sectionDelivery
        SettingsSection.APPEARANCE -> strings.sectionAppearanceAndMotion
        SettingsSection.LANGUAGE -> strings.sectionLanguage
        SettingsSection.NOTIFICATIONS -> strings.sectionNotifications
        SettingsSection.BACKUP -> strings.sectionBackup
        SettingsSection.CONNECTION -> strings.sectionConnection
        SettingsSection.UPDATES -> strings.sectionUpdates
    }
    val icon = when (section) {
        SettingsSection.ACCOUNT -> FmIcons.Person
        SettingsSection.INVITES -> FmIcons.Key
        SettingsSection.DELIVERY -> FmIcons.Send
        SettingsSection.APPEARANCE -> FmIcons.Theme
        SettingsSection.LANGUAGE -> FmIcons.Language
        SettingsSection.NOTIFICATIONS -> FmIcons.Notifications
        SettingsSection.BACKUP -> FmIcons.CloudUpload
        SettingsSection.CONNECTION -> FmIcons.Offline
        SettingsSection.UPDATES -> FmIcons.SystemUpdate
    }

    // Weightless open-canvas layout with zero rectangular card frame eating the screen
    Column(
        modifier = Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .testTag("settings_section_card_${section.testKey}"),
        verticalArrangement = Arrangement.spacedBy(FmSpacing.Md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.accentLight,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.textPrimary
                )
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("settings_section_close")
            ) {
                Icon(
                    imageVector = FmIcons.Close,
                    contentDescription = strings.close,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Tapering hairline metallic divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            palette.accentPrimary.copy(alpha = 0.72f),
                            Color.Transparent
                        )
                    )
                )
        )

        Spacer(Modifier.height(2.dp))

        when (section) {
            SettingsSection.INVITES -> {
                InvitesSectionPanel(
                    onCreateInvite = onCreateInvite,
                    onListInvites = onListInvites,
                    onRevokeInvite = onRevokeInvite
                )
            }
            SettingsSection.ACCOUNT -> {
                AccountSectionPanel(
                    preferences = preferences,
                    activeAccount = activeAccount,
                    messages = messages,
                    onSaveProfile = onSaveProfile,
                    onProfileAvatarPathChange = onProfileAvatarPathChange,
                    onProfileAvatarSync = onProfileAvatarSync,
                    isAvatarSyncing = isAvatarSyncing,
                    onSaveCredentials = onSaveCredentials,
                    onLinkAccount = onLinkAccount,
                    onUnlinkAccount = onUnlinkAccount,
                    onVaultLockToggle = onVaultLockToggle,
                    onWipeAccountAndData = onWipeAccountAndData,
                    pendingSyncCount = pendingSyncCount,
                    onRetryPendingSync = onRetryPendingSync,
                    onSignOutAllDevices = onSignOutAllDevices,
                    onDeleteAccount = onDeleteAccount,
                    onOpenWebVault = onOpenWebVault
                )
            }

            SettingsSection.DELIVERY -> {
                DeliveryChannelsSectionPanel(
                    preferences = preferences,
                    onSaveDeliveryChannels = onSaveDeliveryChannels,
                    onGetTelegramLink = onGetTelegramLink,
                    onCreateTelegramLink = onCreateTelegramLink,
                    onUnlinkTelegram = onUnlinkTelegram,
                    connection = connection,
                    onRefreshConnection = onRefreshConnection
                )
            }

            SettingsSection.APPEARANCE -> {
                val themeOptions = listOf(
                    AppThemeStyle.BLACK_GOLD to strings.themeBlackGold,
                    AppThemeStyle.WHITE_GOLD to strings.themeWhiteGold,
                    AppThemeStyle.SILVER_BLACK to strings.themeSilverBlack,
                    AppThemeStyle.WHITE_SILVER to strings.themeWhiteSilver
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = FmSpacing.Xs),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    themeOptions.forEach { (style, label) ->
                        val optionPalette = fmPaletteFor(style)
                        ThemeSplitCircleSwatch(
                            accessibilityLabel = label,
                            bgSwatch = optionPalette.previewBgSwatch,
                            accentSwatch = optionPalette.previewAccentSwatch,
                            accentHighlight = if (optionPalette.isLight) optionPalette.accentPrimary else optionPalette.accentSpecular,
                            selected = preferences.themeStyle == style,
                            onClick = { onThemeStyleChange(style) },
                            testTag = "theme_option_${style.testKey}"
                        )
                    }
                }

                OpenHairlineDivider()

                CompactToggleRow(
                    icon = FmIcons.GoldenRain,
                    label = strings.goldenRainLabel,
                    checked = preferences.goldenRainEnabled,
                    onCheckedChange = onGoldenRainToggle,
                    testTag = "toggle_golden_rain"
                )

                AnimatedVisibility(
                    visible = preferences.goldenRainEnabled,
                    enter = expandVertically(tween(220, easing = FmMotion.EaseOutElegant)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180, easing = FmMotion.EaseOutElegant)) + fadeOut(tween(140))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = FmSpacing.Xs),
                        horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
                    ) {
                        listOf(
                            RainIntensity.SUBTLE to strings.intensitySubtle,
                            RainIntensity.BALANCED to strings.intensityBalanced,
                            RainIntensity.EXPRESSIVE to strings.intensityExpressive
                        ).forEach { (level, label) ->
                            OpenUnderlinedOption(
                                label = label,
                                selected = preferences.rainIntensity == level,
                                onClick = { onRainIntensityChange(level) },
                                modifier = Modifier.weight(1f),
                                testTag = "rain_intensity_${level.name.lowercase()}"
                            )
                        }
                    }
                }

                OpenHairlineDivider()

                CompactToggleRow(
                    icon = FmIcons.Tune,
                    label = strings.reducedMotionLabel,
                    checked = preferences.reducedMotion,
                    onCheckedChange = onReducedMotionToggle,
                    testTag = "toggle_reduced_motion"
                )
                OpenHairlineDivider()
                CompactToggleRow(
                    icon = FmIcons.TextFields,
                    label = strings.useSystemFontLabel,
                    checked = preferences.useSystemFont,
                    onCheckedChange = onUseSystemFontToggle,
                    testTag = "toggle_system_font"
                )
                Spacer(Modifier.height(FmSpacing.Lg))
            }

            SettingsSection.LANGUAGE -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FmSpacing.Lg)
                ) {
                    val useSystemFont = LocalUseSystemFont.current
                    listOf(AppLanguage.EN, AppLanguage.AR).forEach { lang ->
                        OpenUnderlinedOption(
                            label = lang.nativeName,
                            selected = preferences.language == lang,
                            onClick = { onLanguageChange(lang) },
                            fontFamilyOverride = appDisplayFontFamily(lang, useSystemFont),
                            modifier = Modifier.weight(1f),
                            testTag = "language_option_${lang.code}"
                        )
                    }
                }
            }

            SettingsSection.NOTIFICATIONS -> {
                NotificationsSectionPanel(
                    preferences = preferences,
                    onNotificationsToggle = onNotificationsToggle,
                    onUpcomingRemindersToggle = onUpcomingRemindersToggle
                )
            }

            SettingsSection.BACKUP -> {
                CloudBackupSectionPanel(
                    preferences = preferences,
                    messages = messages,
                    onBackupAccountEmailChange = onBackupAccountEmailChange,
                    onBackupFrequencyChange = onBackupFrequencyChange,
                    onBackupCompleted = onBackupCompleted,
                    onSyncNow = onSyncVaultNow
                )
            }

            SettingsSection.CONNECTION -> {
                ConnectionSectionPanel(
                    preferences = preferences,
                    onSaveConnection = onSaveConnectionSettings,
                    onProbeBackend = onProbeBackend,
                    connection = connection,
                    onRefreshConnection = onRefreshConnection
                )
            }

            SettingsSection.UPDATES -> {
                UpdatesSectionPanel(
                    preferences = preferences,
                    currentVersionName = currentVersionName,
                    currentVersionCode = currentVersionCode,
                    updateStatus = updateStatus,
                    onCheckForUpdates = onCheckForUpdates,
                    onDownloadUpdate = onDownloadUpdate,
                    onCancelDownload = onCancelUpdateDownload,
                    onOpenDownloadedUpdate = onOpenDownloadedUpdate,
                    onUpdateNotificationsToggle = onUpdateNotificationsToggle,
                    onOpenConnectionSettings = onOpenConnectionSettings
                )
            }
        }
    }
}

@Composable
private fun OpenHairlineDivider() {
    val palette = LocalFmPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(palette.divider.copy(alpha = 0.55f))
    )
}

@Composable
private fun ThemeSplitCircleSwatch(
    accessibilityLabel: String,
    bgSwatch: Color,
    accentSwatch: Color,
    accentHighlight: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular
    val interactionSource = remember { MutableInteractionSource() }

    val discScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 0.96f,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "theme_swatch_scale"
    )
    val ringAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = if (reducedMotion) tween(0) else tween(FmMotion.NormalMs),
        label = "theme_swatch_ring"
    )

    Box(
        modifier = Modifier
            .size(58.dp)
            .semantics { contentDescription = accessibilityLabel }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(
                    bounded = false,
                    radius = 29.dp,
                    color = brightCore
                ),
                role = androidx.compose.ui.semantics.Role.RadioButton,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(50.dp)
                .graphicsLayer {
                    scaleX = discScale
                    scaleY = discScale
                }
        ) {
            val outerR = size.minDimension / 2f
            val discR = outerR - 4.5.dp.toPx()
            val cx = size.width / 2f
            val cy = size.height / 2f
            val ovalTopLeft = Offset(cx - discR, cy - discR)
            val ovalSize = Size(discR * 2f, discR * 2f)

            // Soft selection halo + crisp double metallic ring around selected split circle
            if (ringAlpha > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            brightCore.copy(alpha = 0.24f * ringAlpha),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = outerR * 1.18f
                    ),
                    radius = outerR * 1.18f,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(brightCore, palette.accentPrimary, palette.accentMuted),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    ),
                    radius = outerR - 1.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.9.dp.toPx()),
                    alpha = ringAlpha
                )
            }

            // Left / Top-Left Half: Theme background swatch
            drawArc(
                color = bgSwatch,
                startAngle = 135f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = ovalTopLeft,
                size = ovalSize
            )

            // Right / Bottom-Right Half: Theme metallic accent swatch with subtle sheen
            drawArc(
                brush = Brush.linearGradient(
                    colors = listOf(accentHighlight, accentSwatch),
                    start = Offset(cx - discR * 0.2f, cy - discR * 0.5f),
                    end = Offset(cx + discR, cy + discR)
                ),
                startAngle = -45f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = ovalTopLeft,
                size = ovalSize
            )

            // Crisp diagonal split seam between the two halves
            val diagOffset = discR * 0.7071f
            drawLine(
                color = Color.Black.copy(alpha = if (palette.isLight) 0.18f else 0.48f),
                start = Offset(cx - diagOffset, cy + diagOffset),
                end = Offset(cx + diagOffset, cy - diagOffset),
                strokeWidth = 1.dp.toPx()
            )

            // Inner specular dome & crisp outer rim so dark/light halves stay sharp on any theme
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.22f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.28f)
                    )
                ),
                radius = discR,
                center = Offset(cx, cy),
                style = Stroke(width = 1.1.dp.toPx())
            )
            drawCircle(
                color = if (selected) brightCore.copy(alpha = 0.88f) else palette.divider.copy(alpha = 0.85f),
                radius = discR,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx())
            )
        }
    }
}

@Composable
private fun CompactToggleRow(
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
private fun OpenUnderlinedOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontFamilyOverride: androidx.compose.ui.text.font.FontFamily? = null,
    testTag: String
) {
    val palette = LocalFmPalette.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular
    val lineScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = FmMotion.NormalMs, easing = FmMotion.EaseOutElegant),
        label = "option_underline_scale"
    )

    Column(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = FmSpacing.Xs)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = fontFamilyOverride ?: MaterialTheme.typography.titleMedium.fontFamily,
                fontSize = 21.sp,
                fontWeight = FontWeight.Normal
            ),
            color = if (selected) brightCore else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(2.dp)
                .graphicsLayer {
                    scaleX = lineScale
                    alpha = lineScale
                }
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            brightCore,
                            palette.accentPrimary,
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

/** The Settings row's one-line answer, read from the shared connection state. */
private fun connectionSummaryLabel(connection: ConnectionState, strings: AppStrings): String =
    when (connectionSummary(connection)) {
        ConnectionSummary.CONNECTED -> strings.connectionConnectedValue
        ConnectionSummary.CHECKING -> strings.connectionCheckingValue
        ConnectionSummary.SIGNED_OUT -> strings.connectionSignedOutValue
        ConnectionSummary.OFFLINE -> strings.connectionOfflineValue
        ConnectionSummary.UNCHECKED -> strings.connectionUncheckedValue
    }

/**
 * Tablet settings: the phone's snake, wound across the screen. The same gold ring per section with
 * its icon, the same name and current value beside it, threaded on one continuous ribbon, but the
 * path runs in two or three sweeps across the width instead of one column down the screen.
 */
@Composable
private fun FmTabletSettingsSnake(
    openSection: SettingsSection?,
    onOpenSection: (SettingsSection) -> Unit,
    onCloseSection: () -> Unit,
    sections: List<SpeedDialSectionItem>,
    selectedSection: SettingsSection,
    onSelectSection: (SettingsSection) -> Unit,
    onNavigateHome: () -> Unit,
    onNavigateVault: () -> Unit,
    panel: @Composable (SettingsSection) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = LocalFmPalette.current
    val language = LocalAppLanguage.current
    val isArabic = language == AppLanguage.AR
    val useSystemFont = LocalUseSystemFont.current
    val reducedMotion = LocalReducedMotion.current
    val panelScroll = rememberScrollState()

    FmAtmosphericBackdrop(strongLightBeam = false) {
        Box(modifier = Modifier.fillMaxSize().testTag("settings_tablet_split")) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 44.dp, top = 30.dp, end = 44.dp, bottom = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.settingsTitle,
                        style = TextStyle(
                            fontFamily = appDisplayFontFamily(language, useSystemFont),
                            fontWeight = FontWeight.Normal,
                            fontSize = if (isArabic) 30.sp else 34.sp,
                            lineHeight = if (isArabic) 36.sp else 38.sp,
                            letterSpacing = if (isArabic) 0.sp else 0.2.sp
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("settings_tablet_title")
                    )
                    Text(
                        text = if (isArabic) "كل ما يخص حسابك وخزنتك في مكان واحد" else "Everything about your account and vault, in one place",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        color = palette.textSecondary.copy(alpha = 0.78f),
                        textAlign = TextAlign.End
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    palette.accentPrimary.copy(alpha = 0.45f),
                                    palette.accentPrimary.copy(alpha = 0.10f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Spacer(Modifier.height(8.dp))
                // With reduced motion the thread is simply there: no draw-in to wait on, and the
                // screen is never a half-drawn frame if it is photographed or rotated at once.
                val reveal = remember { Animatable(if (reducedMotion) 1f else 0f) }
                LaunchedEffect(reducedMotion) {
                    if (reducedMotion) {
                        reveal.snapTo(1f)
                    } else {
                        reveal.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 1250, easing = FmMotion.EaseOutElegant)
                        )
                    }
                }
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    // Every node and label is placed by an absolute x measured from the physical
                    // left edge. Under a right-to-left layout the Box anchors its children to the
                    // right edge instead, so those offsets carried the nodes off the screen and
                    // left the labels clipped along the right side. The thread itself is laid out
                    // left to right; the Arabic reading order comes from the mirrored column
                    // order below and from the labels' own end alignment.
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    val perRow = if (maxWidth >= 1000.dp) 3 else 2
                    val rows = ((sections.size + perRow - 1) / perRow).coerceAtLeast(1)
                    val startPad = 26.dp
                    val colWidth = (maxWidth - startPad * 2) / perRow
                    val rowHeight = (maxHeight - 8.dp) / rows
                    val nodeSize = 52.dp

                    val points = sections.mapIndexed { index, _ ->
                        val row = index / perRow
                        val inRow = index % perRow
                        // Boustrophedon: the line runs one way, drops a row and comes back, so the
                        // whole width is used and the ribbon stays one unbroken thread.
                        val snakeColumn = if (row % 2 == 0) inRow else perRow - 1 - inRow
                        // Arabic reads from the right, so the thread starts there.
                        val column = if (isArabic) perRow - 1 - snakeColumn else snakeColumn
                        val cx = startPad + colWidth * (column + 0.5f)
                        val cy = 8.dp + rowHeight * (row + 0.5f)
                        Offset(cx.value, cy.value)
                    }
                    val density = LocalDensity.current

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (points.size >= 2) {
                            val px = points.map { Offset(it.x * density.density, it.y * density.density) }
                            val path = Path()
                            path.moveTo(px.first().x, px.first().y)
                            for (i in 0 until px.size - 1) {
                                val p0 = px[if (i - 1 >= 0) i - 1 else 0]
                                val p1 = px[i]
                                val p2 = px[i + 1]
                                val p3 = px[if (i + 2 < px.size) i + 2 else px.lastIndex]
                                val c1 = Offset(p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f)
                                val c2 = Offset(p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f)
                                path.cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
                            }
                            // The thread draws itself along the whole sweep, as on the phone.
                            val measure = PathMeasure().apply { setPath(path, false) }
                            val drawn = Path()
                            measure.getSegment(0f, measure.length * reveal.value.coerceIn(0f, 1f), drawn, true)
                            // A soft halo under a thin bright core, the same metallic thread as the phone.
                            drawPath(
                                path = drawn,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        palette.accentPrimary.copy(alpha = 0.10f),
                                        palette.accentPrimary.copy(alpha = 0.22f),
                                        palette.accentPrimary.copy(alpha = 0.10f)
                                    ),
                                    start = Offset(0f, 0f),
                                    end = Offset(size.width, size.height)
                                ),
                                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawPath(
                                path = drawn,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        palette.accentPrimary.copy(alpha = 0.55f),
                                        palette.accentSpecular.copy(alpha = 0.95f),
                                        palette.accentPrimary.copy(alpha = 0.55f)
                                    ),
                                    start = Offset(0f, 0f),
                                    end = Offset(size.width, size.height)
                                ),
                                style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }

                    sections.forEachIndexed { index, item ->
                        val point = points[index]
                        val isSelected = openSection == item.section
                        // Node
                        Box(
                            modifier = Modifier
                                .absoluteOffset(x = (point.x.dp - nodeSize / 2), y = (point.y.dp - nodeSize / 2))
                                .size(nodeSize)
                                .graphicsLayer {
                                    val start = 0.10f + index * 0.075f
                                    val p = ((reveal.value - start) / 0.32f).coerceIn(0f, 1f)
                                    alpha = p
                                    scaleX = 0.86f + 0.14f * p
                                    scaleY = 0.86f + 0.14f * p
                                }
                                .testTag("settings_tile_${item.section.testKey}")
                                .clickable { onOpenSection(item.section) },
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            palette.accentPrimary.copy(alpha = if (isSelected) 0.22f else 0.12f),
                                            Color.Transparent
                                        )
                                    ),
                                    radius = size.minDimension * 0.62f
                                )
                                drawCircle(
                                    color = palette.accentPrimary.copy(alpha = if (isSelected) 0.85f else 0.45f),
                                    radius = size.minDimension * 0.46f,
                                    style = Stroke(width = 1.dp.toPx())
                                )
                            }
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = if (isSelected) palette.accentSpecular else palette.accentLight,
                                modifier = Modifier.size(19.dp)
                            )
                            if (item.hasBadge) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 6.dp)
                                        .size(7.dp)
                                        .background(palette.accentPrimary, CircleShape)
                                )
                            }
                        }

                        // Name and current value, clear of the thread: above the node, or under it
                        // where the line comes down into the node from the row above.
                        val rowIndex = index / perRow
                        val columnIndex = index % perRow
                        val labelAbove = !(columnIndex == 0 && rowIndex > 0)
                        val labelWidth = colWidth - nodeSize - 12.dp
                        // Kept inside the box: a label on the last row would otherwise hang off
                        // the bottom edge and lose its value.
                        val labelX = (if (isArabic) {
                            point.x.dp - nodeSize / 2 - labelWidth
                        } else {
                            point.x.dp - nodeSize / 2
                        }).coerceIn(0.dp, (maxWidth - labelWidth).coerceAtLeast(0.dp))
                        val labelY = (if (labelAbove) {
                            point.y.dp - nodeSize / 2 - 10.dp - 52.dp
                        } else {
                            point.y.dp + nodeSize / 2 + 10.dp
                        }).coerceIn(0.dp, (maxHeight - 52.dp).coerceAtLeast(0.dp))
                        Box(
                            contentAlignment = when {
                                labelAbove && isArabic -> Alignment.BottomEnd
                                labelAbove -> Alignment.BottomStart
                                isArabic -> Alignment.TopEnd
                                else -> Alignment.TopStart
                            },
                            modifier = Modifier
                                .absoluteOffset(x = labelX, y = labelY)
                                .width(labelWidth)
                                .height(52.dp)
                                .graphicsLayer {
                                    val start = 0.16f + index * 0.075f
                                    val p = ((reveal.value - start) / 0.30f).coerceIn(0f, 1f)
                                    alpha = p
                                    translationY = (1f - p) * 10f * this.density
                                }
                                .clickable { onOpenSection(item.section) }
                        ) {
                            Column(
                                horizontalAlignment = if (isArabic) Alignment.End else Alignment.Start,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = 0.15.sp
                                ),
                                color = if (isSelected) palette.accentSpecular else palette.textPrimary,
                                textAlign = if (isArabic) TextAlign.End else TextAlign.Start,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.summary,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                color = palette.textSecondary,
                                textAlign = if (isArabic) TextAlign.End else TextAlign.Start,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(5.dp))
                            Box(
                                modifier = Modifier
                                    .width(58.dp)
                                    .height(1.dp)
                                    .align(if (isArabic) Alignment.End else Alignment.Start)
                                    .background(
                                        Brush.horizontalGradient(
                                            if (isArabic) {
                                                listOf(Color.Transparent, palette.accentPrimary.copy(alpha = 0.75f))
                                            } else {
                                                listOf(palette.accentPrimary.copy(alpha = 0.75f), Color.Transparent)
                                            }
                                        )
                                    )
                            )
                            }
                        }
                    }
                    }
                }
            }

            AnimatedVisibility(
                visible = openSection != null,
                enter = fadeIn(tween(if (reducedMotion) 0 else 220)) + slideInHorizontally(
                    animationSpec = tween(if (reducedMotion) 0 else 280, easing = FmMotion.EaseOutElegant),
                    initialOffsetX = { it / 3 }
                ),
                exit = fadeOut(tween(if (reducedMotion) 0 else 160)) + slideOutHorizontally(
                    animationSpec = tween(if (reducedMotion) 0 else 200, easing = FmMotion.EaseOutElegant),
                    targetOffsetX = { it / 4 }
                )
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.scrim.copy(alpha = 0.62f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onCloseSection() }
                            )
                            .testTag("settings_tile_scrim")
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(560.dp)
                            .fillMaxHeight()
                            .background(palette.backgroundPrimary)
                            .padding(horizontal = 32.dp, vertical = 28.dp)
                            .testTag("settings_tile_panel")
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(panelScroll)
                        ) {
                            openSection?.let { section -> panel(section) }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 560.dp)
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        palette.accentPrimary.copy(alpha = 0.45f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }
            }
        }
    }
}
