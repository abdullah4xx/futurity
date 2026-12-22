package com.example

import android.app.Activity
import android.graphics.Color as AndroidColor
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
import com.example.core.localization.LocalAppStrings
import com.example.core.util.DeleteAuthHelper
import com.example.data.model.DeliveryStatus
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FuturitySplash
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.isLetterLocked
import com.example.ui.state.AppRoute
import com.example.ui.state.FutureMeViewModel
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FutureMeTheme
import com.example.ui.theme.LocalFmPalette
import kotlinx.coroutines.delay

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            FutureMeApp()
        }
    }
}

@Composable
fun FutureMeApp(viewModel: FutureMeViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val updateStatus by viewModel.updateStatus.collectAsStateWithLifecycle()
    var splashFinished by rememberSaveable { mutableStateOf(false) }

    val targetLanguage = state.preferences.language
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
        val context = LocalContext.current
        val view = LocalView.current

        val legacyVaultUnlockLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                viewModel.navigateTo(AppRoute.Vault)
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
                    when (route) {
                        is AppRoute.Splash -> {
                            FuturitySplash(
                                reducedMotion = reducedMotion,
                                onFinished = { splashFinished = true }
                            )
                        }

                        is AppRoute.Onboarding -> {
                            OnboardingScreen(
                                onFinishOnboarding = { viewModel.completeOnboarding() }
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
                                externalError = state.loginError
                            )
                        }

                        is AppRoute.Home -> {
                            HomeScreen(
                                onSettingsClick = { viewModel.navigateTo(AppRoute.Settings) },
                                onVaultClick = {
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
                                },
                                sealedCount = state.messages.count { !it.pendingSeal && isLetterLocked(it, System.currentTimeMillis()) },
                                nextLetterTitle = state.messages
                                    .filter {
                                        !it.pendingSeal && !it.notSealed && !it.unsynced && !it.unreadable &&
                                            isLetterLocked(it, System.currentTimeMillis())
                                    }
                                    .minByOrNull { it.deliveryAtMillis }
                                    ?.let { it.title.ifBlank { it.content.take(60).trim() } }
                                    ?.takeIf { it.isNotBlank() },
                                nextLetterAtMillis = state.messages
                                    .filter {
                                        !it.pendingSeal && !it.notSealed && !it.unsynced && !it.unreadable &&
                                            isLetterLocked(it, System.currentTimeMillis())
                                    }
                                    .minByOrNull { it.deliveryAtMillis }
                                    ?.deliveryAtMillis,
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
                                onVoiceRecorded = { file, durationMs, deliveryAt, done ->
                                    viewModel.saveVoiceMessage(
                                        title = "",
                                        durationSeconds = (durationMs / 1000).toInt(),
                                        localFilePath = file.absolutePath,
                                        isSimulated = false,
                                        waveformPeaks = emptyList(),
                                        deliveryAtMillis = deliveryAt,
                                        onResult = done
                                    )
                                },
                                goldenRainEnabled = state.preferences.goldenRainEnabled,
                                rainIntensity = state.preferences.rainIntensity
                            )
                        }

                        is AppRoute.Settings -> {
                            SettingsScreen(
                                onBack = { viewModel.navigateBack() },
                                preferences = state.preferences,
                                activeAccount = state.activeAccount,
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
                                onSaveCredentials = viewModel::saveAccountCredentials,
                                onLinkAccount = viewModel::linkAccount,
                                onUnlinkAccount = viewModel::unlinkAccount,
                                onVaultLockToggle = viewModel::setVaultLockEnabled,
                                onWipeAccountAndData = viewModel::wipeAccountAndData,
                                onSaveConnectionSettings = viewModel::saveConnectionSettings,
                                currentVersionName = viewModel.appVersionName,
                                currentVersionCode = viewModel.appVersionCode,
                                updateStatus = updateStatus,
                                onCheckForUpdates = viewModel::checkForUpdates,
                                onDownloadUpdate = viewModel::downloadAvailableUpdate,
                                onCancelUpdateDownload = viewModel::cancelUpdateDownload,
                                onOpenDownloadedUpdate = { viewModel.openDownloadedUpdate(context) },
                                onUpdateNotificationsToggle = viewModel::setUpdateNotificationsEnabled
                            )
                        }

                        is AppRoute.Vault -> {
                            VaultScreen(
                                messages = state.messages.filter { it.status != DeliveryStatus.DRAFT },
                                onBack = { viewModel.navigateBack() },
                                onDeleteMessage = { id -> viewModel.deleteMessage(id, "") },
                                openVoice = viewModel::openVoice
                            )
                        }

                        else -> {
                            HomeScreen(
                                onSettingsClick = { viewModel.navigateTo(AppRoute.Settings) },
                                onVaultClick = { viewModel.navigateTo(AppRoute.Vault) },
                                sealedCount = state.messages.count { !it.pendingSeal && isLetterLocked(it, System.currentTimeMillis()) },
                                onSendMessage = { _, _, done -> done(false) },
                                onVoiceRecorded = { _, _, _, done -> done(false) },
                                goldenRainEnabled = state.preferences.goldenRainEnabled,
                                rainIntensity = state.preferences.rainIntensity
                            )
                        }
                    }
                }
            }
        }
    }
}
