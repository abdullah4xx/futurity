package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.localization.LocalAppStrings
import com.example.data.model.DeliveryStatus
import com.example.ui.components.GoldenRainMode
import com.example.ui.components.GoldenRainOverlay
import com.example.ui.screens.ComposerScreen
import com.example.ui.screens.FamilyScreen
import com.example.ui.screens.FutureMeNavShell
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MessageDetailsScreen
import com.example.ui.screens.MessagesLibraryScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StatisticsScreen
import com.example.ui.screens.TimelineScreen
import com.example.ui.screens.VoiceRecorderScreen
import com.example.ui.state.AppRoute
import com.example.ui.state.FutureMeViewModel
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing
import com.example.ui.theme.FutureMeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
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

    FutureMeTheme(
        language = state.preferences.language,
        reducedMotion = state.preferences.reducedMotion
    ) {
        val strings = LocalAppStrings.current
        val snackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(state.feedbackMessage) {
            val msg = state.feedbackMessage
            if (msg != null) {
                snackbarHostState.showSnackbar(
                    message = msg,
                    duration = SnackbarDuration.Short
                )
                viewModel.clearFeedback()
            }
        }

        val isTopLevelTab = state.currentRoute is AppRoute.Home ||
            state.currentRoute is AppRoute.Messages ||
            state.currentRoute is AppRoute.Timeline ||
            state.currentRoute is AppRoute.Statistics ||
            state.currentRoute is AppRoute.Settings

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(FmColors.BackgroundPrimary)
        ) {
            AnimatedContent(
                targetState = state.currentRoute,
                transitionSpec = {
                    val dur = if (state.preferences.reducedMotion) 1 else FmMotion.NormalMs
                    fadeIn(FmMotion.smoothTween(dur)) togetherWith fadeOut(FmMotion.smoothTween(dur))
                },
                label = "route_transition"
            ) { route ->
                when {
                    route is AppRoute.Splash -> {
                        SplashScreen(
                            goldenRainEnabled = state.preferences.goldenRainEnabled,
                            intensity = state.preferences.rainIntensity
                        )
                    }
                    route is AppRoute.Onboarding -> {
                        OnboardingScreen(
                            goldenRainEnabled = state.preferences.goldenRainEnabled,
                            intensity = state.preferences.rainIntensity,
                            onLanguageChange = viewModel::updateLanguage,
                            onComplete = viewModel::completeOnboarding
                        )
                    }
                    route is AppRoute.Login -> {
                        LoginScreen(
                            demoAccounts = state.familyMembers,
                            isLoading = state.loginLoading,
                            errorCode = state.loginError,
                            goldenRainEnabled = state.preferences.goldenRainEnabled,
                            intensity = state.preferences.rainIntensity,
                            onSignIn = viewModel::signIn,
                            onClearError = viewModel::clearLoginError,
                            onLanguageChange = viewModel::updateLanguage
                        )
                    }
                    route is AppRoute.Composer -> {
                        val editing = route.editMessageId?.let { viewModel.messageById(it) }
                        ComposerScreen(
                            existingMessage = editing,
                            activeAccount = state.activeAccount,
                            familyMembers = state.familyMembers,
                            defaultDateMillis = viewModel.defaultFutureDateMillis(),
                            goldenRainEnabled = state.preferences.goldenRainEnabled,
                            intensity = state.preferences.rainIntensity,
                            onSave = { title, content, deliveryAt, recId, recName, asDraft ->
                                viewModel.saveTextMessage(
                                    existingId = editing?.id,
                                    title = title,
                                    content = content,
                                    deliveryAtMillis = deliveryAt,
                                    recipientId = recId,
                                    recipientName = recName,
                                    asDraft = asDraft
                                )
                                if (asDraft) {
                                    viewModel.showFeedback(strings.draftSavedToast)
                                }
                            },
                            onBack = {
                                if (!viewModel.navigateBack()) viewModel.navigateTopTab(AppRoute.Home)
                            }
                        )
                    }
                    route is AppRoute.VoiceRecorder -> {
                        VoiceRecorderScreen(
                            defaultDateMillis = viewModel.defaultFutureDateMillis(),
                            goldenRainEnabled = state.preferences.goldenRainEnabled,
                            intensity = state.preferences.rainIntensity,
                            onSave = { title, durSec, path, simulated, peaks, deliveryAt ->
                                viewModel.saveVoiceMessage(
                                    title = title,
                                    durationSeconds = durSec,
                                    localFilePath = path,
                                    isSimulated = simulated,
                                    waveformPeaks = peaks,
                                    deliveryAtMillis = deliveryAt
                                )
                            },
                            onBack = {
                                if (!viewModel.navigateBack()) viewModel.navigateTopTab(AppRoute.Home)
                            }
                        )
                    }
                    route is AppRoute.MessageDetails -> {
                        val msg = viewModel.messageById(route.messageId)
                        if (msg != null) {
                            MessageDetailsScreen(
                                message = msg,
                                goldenRainEnabled = state.preferences.goldenRainEnabled,
                                intensity = state.preferences.rainIntensity,
                                onBack = {
                                    if (!viewModel.navigateBack()) viewModel.navigateTopTab(AppRoute.Messages())
                                },
                                onEditDraft = {
                                    viewModel.navigateTo(AppRoute.Composer(editMessageId = msg.id))
                                },
                                onDelete = {
                                    viewModel.deleteMessage(msg.id, strings.deletedToast)
                                    if (!viewModel.navigateBack()) viewModel.navigateTopTab(AppRoute.Messages())
                                }
                            )
                        } else {
                            LaunchedEffect(Unit) { viewModel.navigateTopTab(AppRoute.Messages()) }
                        }
                    }
                    route is AppRoute.Family -> {
                        FamilyScreen(
                            activeAccount = state.activeAccount,
                            members = state.familyMembers,
                            onBack = {
                                if (!viewModel.navigateBack()) viewModel.navigateTopTab(AppRoute.Settings)
                            },
                            onSwitchAccount = { member ->
                                viewModel.switchAccount(
                                    member.id,
                                    strings.switchedToast(member.localizedName(state.preferences.language))
                                )
                                viewModel.navigateTopTab(AppRoute.Home)
                            },
                            onAddMember = { name, user, rel, pass ->
                                viewModel.addFamilyMember(name, user, rel, pass).also { res ->
                                    if (res.isSuccess) viewModel.showFeedback(strings.memberCreatedToast)
                                }
                            },
                            onUpdateMember = { id, name, rel ->
                                viewModel.updateFamilyMember(id, name, rel).also { res ->
                                    if (res.isSuccess) viewModel.showFeedback(strings.memberUpdatedToast)
                                }
                            },
                            onSetActive = { id, active ->
                                viewModel.setFamilyMemberActive(id, active)
                            }
                        )
                    }
                    isTopLevelTab -> {
                        FutureMeNavShell(
                            currentRoute = route,
                            onSelectRoute = { viewModel.navigateTopTab(it) }
                        ) { contentModifier ->
                            Box(modifier = contentModifier) {
                                // Subtle ambient Golden Rain behind primary vault screens
                                GoldenRainOverlay(
                                    modifier = Modifier.fillMaxSize(),
                                    mode = GoldenRainMode.AMBIENT,
                                    enabled = state.preferences.goldenRainEnabled,
                                    intensity = state.preferences.rainIntensity
                                )

                                when (route) {
                                    is AppRoute.Home -> HomeScreen(
                                        account = state.activeAccount,
                                        messages = state.messages,
                                        onOpenSettings = { viewModel.navigateTopTab(AppRoute.Settings) },
                                        onOpenFamily = { viewModel.navigateTo(AppRoute.Family) },
                                        onNewTextMessage = { viewModel.navigateTo(AppRoute.Composer()) },
                                        onOpenVoiceRecorder = { viewModel.navigateTo(AppRoute.VoiceRecorder) },
                                        onOpenMessage = { msg -> viewModel.navigateTo(AppRoute.MessageDetails(msg.id)) },
                                        onViewAllMessages = {
                                            viewModel.navigateTopTab(AppRoute.Messages(initialTab = DeliveryStatus.UPCOMING))
                                        }
                                    )
                                    is AppRoute.Messages -> MessagesLibraryScreen(
                                        messages = state.messages,
                                        searchQuery = state.librarySearch,
                                        statusFilter = state.libraryStatusFilter,
                                        typeFilter = state.libraryTypeFilter,
                                        sort = state.librarySort,
                                        onSearchChange = viewModel::setLibrarySearch,
                                        onStatusFilterChange = viewModel::setLibraryStatusFilter,
                                        onTypeFilterChange = viewModel::setLibraryTypeFilter,
                                        onSortChange = viewModel::setLibrarySort,
                                        onClearFilters = viewModel::clearLibraryFilters,
                                        onOpenMessage = { msg -> viewModel.navigateTo(AppRoute.MessageDetails(msg.id)) },
                                        onEditMessage = { msg -> viewModel.navigateTo(AppRoute.Composer(editMessageId = msg.id)) },
                                        onDeleteMessage = { msg -> viewModel.deleteMessage(msg.id, strings.deletedToast) },
                                        onCreateMessage = { viewModel.navigateTo(AppRoute.Composer()) }
                                    )
                                    is AppRoute.Timeline -> TimelineScreen(
                                        messages = state.messages,
                                        onOpenMessage = { msg -> viewModel.navigateTo(AppRoute.MessageDetails(msg.id)) },
                                        onCreateMessage = { viewModel.navigateTo(AppRoute.Composer()) }
                                    )
                                    is AppRoute.Statistics -> StatisticsScreen(
                                        stats = state.statistics,
                                        selectedRange = state.statsRange,
                                        onRangeChange = viewModel::setStatsRange,
                                        onOpenFiltered = { status, type ->
                                            viewModel.navigateTopTab(AppRoute.Messages(initialTab = status, initialType = type))
                                        }
                                    )
                                    is AppRoute.Settings -> SettingsScreen(
                                        activeAccount = state.activeAccount,
                                        preferences = state.preferences,
                                        onLanguageChange = viewModel::updateLanguage,
                                        onGoldenRainToggle = viewModel::setGoldenRainEnabled,
                                        onIntensityChange = viewModel::setRainIntensity,
                                        onReducedMotionToggle = viewModel::setReducedMotion,
                                        onNotificationsToggle = viewModel::setNotificationsEnabled,
                                        onUpcomingAlertsToggle = viewModel::setUpcomingRemindersEnabled,
                                        onOpenFamily = { viewModel.navigateTo(AppRoute.Family) },
                                        onSignOut = viewModel::signOut
                                    )
                                    else -> Unit
                                }
                            }
                        }
                    }
                }
            }

            // One-shot Golden Rain interaction shimmer overlay on account switch / toggle
            if (state.goldenRainBurstKey > 0 && state.goldenRainBurstMode == "INTERACTION") {
                GoldenRainOverlay(
                    modifier = Modifier.fillMaxSize(),
                    mode = GoldenRainMode.INTERACTION,
                    enabled = state.preferences.goldenRainEnabled,
                    intensity = state.preferences.rainIntensity,
                    burstKey = state.goldenRainBurstKey
                )
            }

            // Refined matte-black feedback snackbar
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (isTopLevelTab) 76.dp else FmSpacing.Md, start = FmSpacing.Md, end = FmSpacing.Md)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = FmColors.SurfaceElevated,
                    contentColor = FmColors.GoldLight,
                    shape = RoundedCornerShape(FmRadius.Input)
                )
            }
        }
    }
}
