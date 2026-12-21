package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.state.FutureMeViewModel
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FutureMeTheme
import com.example.ui.theme.LocalFmPalette
import kotlinx.coroutines.delay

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
    var showSettings by rememberSaveable { mutableStateOf(false) }

    val targetLanguage = state.preferences.language
    val reducedMotion = state.preferences.reducedMotion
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
        themeStyle = state.preferences.themeStyle
    ) {
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val palette = LocalFmPalette.current
        val context = LocalContext.current
        val view = LocalView.current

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
                    targetState = showSettings,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            val dir = if (targetState) 1 else -1
                            val sign = if (isRtl) -dir else dir
                            (slideInHorizontally(
                                animationSpec = tween(FmMotion.NormalMs, easing = FmMotion.EaseOutElegant),
                                initialOffsetX = { fullWidth -> (fullWidth * 0.16f * sign).toInt() }
                            ) + fadeIn(tween(FmMotion.NormalMs, easing = FmMotion.EaseOutElegant))) togetherWith
                                (slideOutHorizontally(
                                    animationSpec = tween(FmMotion.FastMs, easing = FmMotion.EaseOutElegant),
                                    targetOffsetX = { fullWidth -> (-fullWidth * 0.10f * sign).toInt() }
                                ) + fadeOut(tween(FmMotion.FastMs, easing = FmMotion.EaseOutElegant)))
                        }
                    },
                    label = "home_settings_transition"
                ) { inSettings ->
                    if (inSettings) {
                        SettingsScreen(
                            onBack = { showSettings = false },
                            preferences = state.preferences,
                            activeAccount = state.activeAccount,
                            onThemeStyleChange = viewModel::setThemeStyle,
                            onLanguageChange = viewModel::updateLanguage,
                            onGoldenRainToggle = viewModel::setGoldenRainEnabled,
                            onRainIntensityChange = viewModel::setRainIntensity,
                            onReducedMotionToggle = viewModel::setReducedMotion,
                            onNotificationsToggle = viewModel::setNotificationsEnabled,
                            onUpcomingRemindersToggle = viewModel::setUpcomingRemindersEnabled
                        )
                    } else {
                        HomeScreen(
                            onSettingsClick = { showSettings = true },
                            onSendMessage = { text, deliveryAt ->
                                viewModel.saveTextMessage(
                                    existingId = null,
                                    title = "",
                                    content = text,
                                    deliveryAtMillis = deliveryAt,
                                    recipientId = null,
                                    recipientName = null,
                                    asDraft = false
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
                            rainIntensity = state.preferences.rainIntensity
                        )
                    }
                }
            }
        }
    }
}
