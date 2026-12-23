package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFmPalette
import kotlin.random.Random

/**
 * Theme-aware atmospheric canvas backdrop (obsidian matte black or warm/pearl silk white)
 * with subtle cached film grain drawn in a single batched drawPoints call.
 */
@Composable
fun FmAtmosphericBackdrop(
    modifier: Modifier = Modifier,
    strongLightBeam: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalFmPalette.current
    val grainNormalized = remember {
        val rng = Random(20261221L)
        FloatArray(960) { rng.nextFloat() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.backgroundPrimary)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val bgBrush = Brush.verticalGradient(
                    0.0f to palette.backdropTop,
                    0.45f to palette.backdropMid,
                    1.0f to palette.backdropBottom
                )
                val grainColor = palette.grainTint
                val pointStrokePx = (1.dp.toPx() * 0.85f).coerceAtLeast(1f)
                val points = ArrayList<Offset>(grainNormalized.size / 2)
                var i = 0
                while (i + 1 < grainNormalized.size) {
                    val gx = grainNormalized[i] * w
                    val gy = grainNormalized[i + 1] * h
                    if (gy < h * 0.72f || (i % 4 == 0)) {
                        points.add(Offset(gx, gy))
                    }
                    i += 2
                }
                onDrawBehind {
                    if (w > 0f && h > 0f) {
                        drawRect(brush = bgBrush)
                        if (points.isNotEmpty()) {
                            drawPoints(
                                points = points,
                                pointMode = PointMode.Points,
                                color = grainColor,
                                strokeWidth = pointStrokePx
                            )
                        }
                    }
                }
            }
    ) {
        content()
    }
}
