package com.example

import android.app.Activity
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.adaptive.FmTabletDestination
import com.example.ui.adaptive.FmTabletRail
import com.example.ui.adaptive.rememberFmWindow
import com.example.core.localization.LocalAppStrings
import com.example.core.notifications.FuturityDeliveryNotifier
import com.example.core.notifications.NotificationTarget
import com.example.core.util.DeleteAuthHelper
import com.example.core.util.FuturityBootPrefs
import com.example.core.util.JoinLink
import com.example.data.model.AppThemeStyle
import com.example.data.model.DeliveryStatus
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FuturitySplash
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.state.AppRoute
import com.example.ui.state.FutureMeViewModel
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FutureMeTheme
import com.example.ui.theme.LocalFmPalette
import android.content.Intent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    companion object {
        /** Instrumentation only: start on the app itself instead of holding the opening moment. */
        const val EXTRA_SKIP_SPLASH = "futurity_skip_splash"
    }

    private val openVaultSignal = androidx.compose.runtime.mutableStateOf(false)

    /** Where a tapped notification asked to land, until the app has navigated there. */
    private val pendingNotification = androidx.compose.runtime.mutableStateOf<NotificationTarget.Target?>(null)

    /** The code from a tapped invite link, until the app is closed. */
    private val joinInviteCode = androidx.compose.runtime.mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setOnExitAnimationListener { splashView -> splashView.remove() }
        super.onCreate(savedInstanceState)
        pendingNotification.value = NotificationTarget.read(intent)
        joinInviteCode.value = JoinLink.codeFromUrl(intent?.dataString)
        val bootTheme = FuturityBootPrefs.loadThemeStyle(this) ?: AppThemeStyle.BLACK_GOLD
        val isBootLight = bootTheme == AppThemeStyle.WHITE_GOLD || bootTheme == AppThemeStyle.WHITE_SILVER
        val bootBgColor = when (bootTheme) {
            AppThemeStyle.WHITE_GOLD -> 0xFFFAF7F0.toInt()
            AppThemeStyle.WHITE_SILVER -> 0xFFF7F8FA.toInt()
            else -> AndroidColor.BLACK
        }
        window.setBackgroundDrawable(ColorDrawable(bootBgColor))
        val barStyle = if (isBootLight) {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        }
        enableEdgeToEdge(
            statusBarStyle = barStyle,
            navigationBarStyle = barStyle
        )
        setContent {
            FutureMeApp(
                skipSplash = intent?.getBooleanExtra(EXTRA_SKIP_SPLASH, false) == true,
                pendingOpenVault = openVaultSignal.value,
                onConsumeOpenVault = { openVaultSignal.value = false },
                pendingNotification = pendingNotification.value,
                onConsumeNotification = { pendingNotification.value = null },
                pendingInviteCode = joinInviteCode.value
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        NotificationTarget.read(intent)?.let { pendingNotification.value = it }
        JoinLink.codeFromUrl(intent.dataString)?.let { joinInviteCode.value = it }
    }
}

@Composable
fun FutureMeApp(
    viewModel: FutureMeViewModel = viewModel(),
    skipSplash: Boolean = false,
    pendingOpenVault: Boolean = false,
    onConsumeOpenVault: () -> Unit = {},
    pendingNotification: NotificationTarget.Target? = null,
    onConsumeNotification: () -> Unit = {},
    pendingInviteCode: String? = null
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val updateStatus by viewModel.updateStatus.collectAsStateWithLifecycle()
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val appScope = androidx.compose.runtime.rememberCoroutineScope()
    var splashFinished by rememberSaveable { mutableStateOf(skipSplash) }

    val targetLanguage = com.example.core.localization.AppLanguage.AR
    val reducedMotion = state.preferences.reducedMotion
    // Reduced motion asks for no animation, so there is no opening moment to hold.
    val visibleRoute = if (splashFinished || reducedMotion) state.currentRoute else AppRoute.Splash
    var displayedLanguage by remember { mutableStateOf(targetLanguage) }
    val languageReveal = remember { Animatable(1f) }

    // Two-phase full-screen dissolve & reverse-reconstruct choreography on language switch
    LaunchedEffect(targetLanguage, reducedMotion) {
        if (targetLanguage != displayedLanguage) {
            if (reducedMotion) {
                displayedLanguage = targetLanguage
                languageReveal.snapTo(1f)
            } else {
                languageReveal.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 260, easing = FastOutLinearInEasing)
                )
                displayedLanguage = targetLanguage
                delay(55L)
                languageReveal.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 380, easing = FmMotion.EaseOutElegant)
                )
            }
        } else if (languageReveal.value < 1f) {
            languageReveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 260, easing = FmMotion.EaseOutElegant)
            )
        }
    }

    FutureMeTheme(
        language = displayedLanguage,
        reducedMotion = reducedMotion,
        themeStyle = state.preferences.themeStyle,
        useSystemFont = state.preferences.useSystemFont
    ) {
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val palette = LocalFmPalette.current
        val strings = LocalAppStrings.current
        val fmWindow = rememberFmWindow()
        val tablet = fmWindow.isTablet
        val context = LocalContext.current
        val view = LocalView.current

        val legacyVaultUnlockLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                viewModel.navigateTo(AppRoute.Vault)
            }
        }

        LaunchedEffect(pendingNotification, state.activeAccount, state.currentRoute) {
            val target = pendingNotification
            if (target != null && state.currentRoute !is AppRoute.Splash) {
                onConsumeNotification()
                if (state.activeAccount == null) {
                    // Nothing to open yet: sign in, and the notification's screen is one tap away.
                    viewModel.navigateTo(AppRoute.Login, clearBackStack = true)
                    return@LaunchedEffect
                }
                if (target.kind == NotificationTarget.UPDATES) {
                    viewModel.openUpdatesFromNotification()
                    return@LaunchedEffect
                }
                viewModel.setVaultFocusFromNotification(target.capsuleId)
                if (state.preferences.vaultLockEnabled) {
                    DeleteAuthHelper.authenticateForDelete(
                        context = context,
                        title = strings.accountVaultUnlockTitle,
                        subtitle = strings.accountVaultUnlockSub,
                        onSuccess = { viewModel.navigateTo(AppRoute.Vault) },
                        onCancelled = {},
                        onRequestLegacyCredentialIntent = { intent ->
                            legacyVaultUnlockLauncher.launch(intent)
                        },
                        onUnavailable = { viewModel.navigateTo(AppRoute.Vault) }
                    )
                } else {
                    viewModel.navigateTo(AppRoute.Vault)
                }
            }
        }

        LaunchedEffect(palette.isLight, view) {
            val window = (context as? ComponentActivity)?.window ?: return@LaunchedEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = palette.isLight
            controller.isAppearanceLightNavigationBars = palette.isLight
        }

        val rootBg by animateColorAsState(
            targetValue = palette.backgroundPrimary,
            animationSpec = tween(durationMillis = if (reducedMotion) 0 else 280, easing = FmMotion.EaseOutElegant),
            label = "root_bg_color"
        )

        val openVault: () -> Unit = {
            if (state.preferences.vaultLockEnabled) {
                DeleteAuthHelper.authenticateForDelete(
                    context = context,
                    title = strings.accountVaultUnlockTitle,
                    subtitle = strings.accountVaultUnlockSub,
                    onSuccess = { viewModel.navigateTo(AppRoute.Vault) },
                    onCancelled = {},
                    onRequestLegacyCredentialIntent = { intent ->
                        legacyVaultUnlockLauncher.launch(intent)
                    },
                    onUnavailable = { viewModel.navigateTo(AppRoute.Vault) }
                )
            } else {
                viewModel.navigateTo(AppRoute.Vault)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(rootBg)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = languageReveal.value
                        alpha = p
                        val scale = 0.955f + 0.045f * p
                        scaleX = scale
                        scaleY = scale
                        translationY = -(1f - p) * 12f * density
                    }
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (tablet && (visibleRoute is AppRoute.Home || visibleRoute is AppRoute.Vault || visibleRoute is AppRoute.Settings || visibleRoute is AppRoute.Login || visibleRoute is AppRoute.Onboarding)) {
                        FmTabletRail(
                            current = when (visibleRoute) {
                                is AppRoute.Vault -> FmTabletDestination.VAULT
                                is AppRoute.Settings, is AppRoute.Login, is AppRoute.Onboarding -> FmTabletDestination.SETTINGS
                                else -> FmTabletDestination.WRITE
                            },
                            onSelect = { destination ->
                                when (destination) {
                                    FmTabletDestination.WRITE -> viewModel.navigateTo(AppRoute.Home)
                                    FmTabletDestination.VAULT -> openVault()
                                    FmTabletDestination.SETTINGS -> viewModel.navigateTo(AppRoute.Settings)
                                }
                            },
                            modifier = Modifier.fillMaxHeight()
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                AnimatedContent(
                    targetState = visibleRoute,
                    transitionSpec = {
                        val from = initialState
                        val to = targetState
                        val directional = to is AppRoute.Settings || to is AppRoute.Vault ||
                            from is AppRoute.Settings || from is AppRoute.Vault
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else if (directional) {
                            val dir = when {
                                to is AppRoute.Settings -> 1
                                to is AppRoute.Vault -> -1
                                from is AppRoute.Vault -> 1
                                else -> -1
                            }
                            val sign = if (isRtl) -dir else dir
                            (slideInHorizontally(
                                animationSpec = tween(FmMotion.NormalMs, easing = FmMotion.EaseOutElegant),
                                initialOffsetX = { fullWidth -> (fullWidth * 0.16f * sign).toInt() }
                            ) + fadeIn(tween(FmMotion.NormalMs, easing = FmMotion.EaseOutElegant))) togetherWith
                                (slideOutHorizontally(
                                    animationSpec = tween(FmMotion.FastMs, easing = FmMotion.EaseOutElegant),
                                    targetOffsetX = { fullWidth -> (-fullWidth * 0.10f * sign).toInt() }
                                ) + fadeOut(tween(FmMotion.FastMs, easing = FmMotion.EaseOutElegant)))
                        } else {
                            (fadeIn(tween(FmMotion.NormalMs, easing = FmMotion.EaseOutElegant))) togetherWith
                                (fadeOut(tween(FmMotion.FastMs, easing = FmMotion.EaseOutElegant)))
                        }
                    },
                    label = "app_route_transition"
                ) { route ->
                    when (if (route is AppRoute.Onboarding || route is AppRoute.Login) AppRoute.Settings else route) {
                        is AppRoute.Splash -> {
                            FuturitySplash(
                                reducedMotion = reducedMotion,
                                onFinished = { splashFinished = true }
                            )
                        }

                        is AppRoute.Onboarding -> {
                            OnboardingScreen(
                                onFinishOnboarding = { viewModel.completeOnboarding() },
                                goldenRainEnabled = state.preferences.goldenRainEnabled,
                                rainIntensity = state.preferences.rainIntensity,
                                onLanguageChange = viewModel::updateLanguage
                            )
                        }

                        is AppRoute.Login -> {
                            AuthScreen(
                                onLoginSuccess = { username, password ->
                                    viewModel.signIn(username, password)
                                },
                                onBack = {
                                    viewModel.navigateBack()
                                },
                                isLoading = state.loginLoading,
                                externalError = state.loginError,
                                goldenRainEnabled = state.preferences.goldenRainEnabled,
                                rainIntensity = state.preferences.rainIntensity,
                                savedBiometricUsername = state.savedBiometricUsername,
                                pendingBiometricEnrollmentUsername = state.pendingBiometricEnrollment?.username,
                                onCompleteBiometricEnrollment = { enrolled ->
                                    viewModel.completeBiometricEnrollment(enrolled)
                                },
                                onBiometricSignIn = { viewModel.signInWithBiometrics() },
                                onClearBiometricCredentials = { viewModel.clearBiometricCredentials() },
                                onLanguageChange = viewModel::updateLanguage,
                                pendingInviteCode = pendingInviteCode,
                                tablet = tablet
                            )
                        }

                        is AppRoute.Home -> {
                            HomeScreen(
                                onSettingsClick = { viewModel.navigateTo(AppRoute.Settings) },
                                onVaultClick = openVault,
                                sealedCount = state.messages.count { it.status != DeliveryStatus.DRAFT && it.id !in state.archivedMessageIds },
                                deliveredReadyCount = state.messages.count { it.status == DeliveryStatus.DELIVERED && it.id !in state.archivedMessageIds },
                                onSendMessage = { text, deliveryAt, done ->
                                    viewModel.saveTextMessage(
                                        existingId = null,
                                        title = "",
                                        content = text,
                                        deliveryAtMillis = deliveryAt,
                                        recipientId = null,
                                        recipientName = null,
                                        asDraft = false,
                                        onResult = done
                                    )
                                },
                                onVoiceRecorded = { file, durationMs, deliveryAt ->
                                    viewModel.saveVoiceMessage(
                                        title = "",
                                        durationSeconds = (durationMs / 1000).toInt(),
                                        localFilePath = file.absolutePath,
                                        isSimulated = false,
                                        waveformPeaks = emptyList(),
                                        deliveryAtMillis = deliveryAt
                                    )
                                },
                                goldenRainEnabled = state.preferences.goldenRainEnabled,
                                rainIntensity = state.preferences.rainIntensity,
                                tablet = tablet
                            )
                        }

                        is AppRoute.Settings -> {
                            SettingsScreen(
                                onBack = { },
                                preferences = state.preferences,
                                activeAccount = state.activeAccount ?: com.example.data.model.UserAccount(
                                    id = "preview-owner",
                                    username = "abdullahf1f5bb",
                                    displayName = "Abdullah",
                                    displayNameAr = "عبدالله",
                                    relation = "",
                                    relationAr = ""
                                ),
                                messages = state.messages.filter { it.status != DeliveryStatus.DRAFT },
                                onThemeStyleChange = viewModel::setThemeStyle,
                                onLanguageChange = viewModel::updateLanguage,
                                onGoldenRainToggle = viewModel::setGoldenRainEnabled,
                                onRainIntensityChange = viewModel::setRainIntensity,
                                onReducedMotionToggle = viewModel::setReducedMotion,
                                onUseSystemFontToggle = viewModel::setUseSystemFont,
                                onNotificationsToggle = viewModel::setNotificationsEnabled,
                                onUpcomingRemindersToggle = viewModel::setUpcomingRemindersEnabled,
                                onSaveDeliveryChannels = viewModel::saveDeliveryChannels,
                                onBackupAccountEmailChange = viewModel::setBackupAccountEmail,
                                onBackupFrequencyChange = viewModel::setBackupFrequency,
                                onBackupCompleted = viewModel::recordBackupTimestamp,
                                onSaveProfile = viewModel::saveProfile,
                                onProfileAvatarPathChange = viewModel::setProfileAvatarPath,
                                onProfileAvatarSync = viewModel::syncProfileAvatar,
                                isAvatarSyncing = state.avatarSyncing,
                                onSaveCredentials = viewModel::saveAccountCredentials,
                                onLinkAccount = viewModel::linkAccount,
                                onUnlinkAccount = viewModel::unlinkAccount,
                                onVaultLockToggle = viewModel::setVaultLockEnabled,
                                onWipeAccountAndData = viewModel::wipeAccountAndData,
                                pendingSyncCount = state.pendingSyncCount,
                                onRetryPendingSync = viewModel::retryPendingUploads,
                                onSignOutAllDevices = viewModel::signOutAllDevices,
                                onDeleteAccount = viewModel::deleteAccountWithPassword,
                                onGetTelegramLink = viewModel::getTelegramLink,
                                onCreateTelegramLink = viewModel::createTelegramLink,
                                onUnlinkTelegram = viewModel::unlinkTelegram,
                                connection = connection,
                                onRefreshConnection = { appScope.launch { viewModel.refreshConnection() } },
                                onListInvites = viewModel::listInvites,
                                onCreateInvite = viewModel::createInvite,
                                onRevokeInvite = viewModel::revokeInvite,
                                onSaveConnectionSettings = viewModel::saveConnectionSettings,
                                onSyncVaultNow = viewModel::syncVaultNow,
                                onProbeBackend = viewModel::probeBackend,
                                initialSectionKey = state.settingsSectionKey,
                                onConsumeInitialSection = viewModel::consumeSettingsSection,
                                currentVersionName = viewModel.appVersionName,
                                currentVersionCode = viewModel.appVersionCode,
                                updateStatus = updateStatus,
                                onCheckForUpdates = viewModel::checkForUpdates,
                                onDownloadUpdate = viewModel::downloadAvailableUpdate,
                                onCancelUpdateDownload = viewModel::cancelUpdateDownload,
                                onOpenDownloadedUpdate = { viewModel.openDownloadedUpdate(context) },
                                onUpdateNotificationsToggle = viewModel::setUpdateNotificationsEnabled,
                                tablet = tablet,
                                onNavigateHome = { viewModel.navigateTo(AppRoute.Home) },
                                onNavigateVault = { viewModel.navigateTo(AppRoute.Vault) }
                            )
                        }

                        is AppRoute.Vault -> {
                            VaultScreen(
                                messages = state.messages.filter { it.status != DeliveryStatus.DRAFT },
                                archivedIds = state.archivedMessageIds,
                                onArchiveMessage = viewModel::archiveMessage,
                                onBack = { viewModel.navigateBack() },
                                onDeleteMessage = { id -> viewModel.deleteMessage(id, "") },
                                openVoice = viewModel::openVoiceDetailed,
                                onRetryVoiceUpload = { viewModel.retryVoiceUpload() },
                                onRefreshVault = { viewModel.refreshVaultNow() },
                                tablet = tablet,
                                onNavigateHome = { viewModel.navigateTo(AppRoute.Home) },
                                onNavigateSettings = { viewModel.navigateTo(AppRoute.Settings) },
                                initialFocusId = state.vaultFocusId,
                                onConsumeInitialFocus = viewModel::consumeVaultFocus
                            )
                        }

                        else -> {
                            HomeScreen(
                                onSettingsClick = { viewModel.navigateTo(AppRoute.Settings) },
                                onVaultClick = { viewModel.navigateTo(AppRoute.Vault) },
                                sealedCount = state.messages.count { it.status != DeliveryStatus.DRAFT },
                                onSendMessage = { _, _, done -> done(false) },
                                onVoiceRecorded = { _, _, _ -> },
                                goldenRainEnabled = state.preferences.goldenRainEnabled,
                                rainIntensity = state.preferences.rainIntensity,
                                tablet = tablet
                            )
                        }
                    }
                }
                    }
                }
            }
        }
    }
}
