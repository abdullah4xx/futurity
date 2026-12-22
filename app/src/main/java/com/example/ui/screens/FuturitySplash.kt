package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.FmMotion
import com.example.ui.theme.LocalFmPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The opening moment: the sunburst mark settles into place on the app's own background.
 * The platform splash shows the same mark on the same colour, so this continues it rather than
 * replacing it, and the app cuts in only once the mark has landed.
 */
@Composable
fun FuturitySplash(
    reducedMotion: Boolean,
    onFinished: () -> Unit
) {
    val palette = LocalFmPalette.current
    val rays = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val core = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (reducedMotion) {
            delay(360)
            onFinished()
            return@LaunchedEffect
        }
        launch {
            delay(140)
            core.animateTo(1f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
        }
        rays.animateTo(1f, tween(durationMillis = 900, easing = FmMotion.EaseOutElegant))
        delay(140)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backgroundPrimary)
            .drawBehind {
                val glow = rays.value * 0.10f
                if (glow > 0f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.accentPrimary.copy(alpha = glow),
                                palette.accentPrimary.copy(alpha = glow * 0.35f),
                                androidx.compose.ui.graphics.Color.Transparent
                            ),
                            center = center,
                            radius = size.minDimension * 0.34f
                        ),
                        center = center,
                        radius = size.minDimension * 0.34f
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.size(160.dp), contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(R.drawable.ic_splash_rays),
                contentDescription = null,
                modifier = Modifier
                    .size(160.dp)
                    .graphicsLayer {
                        val p = rays.value
                        alpha = p.coerceIn(0f, 1f)
                        val s = 0.82f + 0.18f * p
                        scaleX = s
                        scaleY = s
                        rotationZ = (1f - p) * -22f
                    }
            )
            Image(
                painter = painterResource(R.drawable.ic_splash_core),
                contentDescription = null,
                modifier = Modifier
                    .size(160.dp)
                    .graphicsLayer {
                        val p = core.value
                        alpha = p.coerceIn(0f, 1f)
                        val s = 0.55f + 0.45f * p
                        scaleX = s
                        scaleY = s
                    }
            )
        }
    }
}
