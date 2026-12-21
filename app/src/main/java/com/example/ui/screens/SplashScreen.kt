package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.data.model.RainIntensity
import com.example.ui.components.FmBrandMark
import com.example.ui.components.GoldenRainMode
import com.example.ui.components.GoldenRainOverlay
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FmSpacing

@Composable
fun SplashScreen(
    goldenRainEnabled: Boolean,
    intensity: RainIntensity
) {
    val strings = LocalAppStrings.current
    val reducedMotion = LocalReducedMotion.current
    var visible by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(Unit) { visible = true }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = FmMotion.smoothTween(680),
        label = "splash_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.BackgroundPrimary),
        contentAlignment = Alignment.Center
    ) {
        GoldenRainOverlay(
            modifier = Modifier.fillMaxSize(),
            mode = GoldenRainMode.AMBIENT,
            enabled = goldenRainEnabled,
            intensity = intensity
        )

        Column(
            modifier = Modifier
                .alpha(alpha)
                .padding(horizontal = FmSpacing.Xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            FmBrandMark(size = 64.dp, tint = FmColors.GoldPrimary)
            Spacer(Modifier.height(FmSpacing.Lg))
            Text(
                text = strings.appName,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 44.sp,
                    letterSpacing = 1.5.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = FmColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(FmSpacing.Xs))
            Text(
                text = strings.localDemoBadge,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                color = FmColors.GoldMuted
            )
        }
    }
}
