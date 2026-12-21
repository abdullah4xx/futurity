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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/**
 * Pure serene matte obsidian backdrop:
 * - Deep velvet black (#0A0A09 -> #020202) with zero corner glow behind the Settings icon
 * - Cached GPU-friendly film grain drawn in a single batched drawPoints call (zero lag/overdraw)
 */
@Composable
fun FmAtmosphericBackdrop(
    modifier: Modifier = Modifier,
    strongLightBeam: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val grainNormalized = remember {
        val rng = Random(20261221L)
        FloatArray(960) { rng.nextFloat() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF050505))
            .drawWithCache {
                val w = size.width
                val h = size.height
                val bgBrush = Brush.verticalGradient(
                    0.0f to Color(0xFF0A0A09),
                    0.45f to Color(0xFF050505),
                    1.0f to Color(0xFF020202)
                )
                val grainColor = Color(0xFFF2F0EA).copy(alpha = 0.024f)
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
