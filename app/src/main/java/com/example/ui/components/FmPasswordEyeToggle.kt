package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalReducedMotion
import com.example.ui.theme.LocalFmPalette

/**
 * Minimalist outlined almond eye with circular iris ring matching the Futurity reference animation:
 * - When [visible] is true (password shown): eyelids spring open and the circular iris ring
 *   smoothly glances right -> center -> left -> center with natural micro-blinks.
 * - When [visible] is false (password hidden): upper eyelid glides down to form a calm closed
 *   eyelid arc while the iris gently tucks beneath the lid.
 */
@Composable
fun FmAnimatedPasswordEye(
    visible: Boolean,
    tint: Color = LocalFmPalette.current.textSecondary,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current

    // 1f = open almond eye, 0f = closed resting eyelid
    val openness by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (reducedMotion) {
            tween(0)
        } else {
            spring(
                dampingRatio = 0.68f,
                stiffness = Spring.StiffnessMedium
            )
        },
        label = "eye_openness"
    )

    // Expressive initial peek whenever visibility flips on (matches 00:00 -> 00:01 -> 00:02 glance)
    val togglePeek = remember { Animatable(0f) }
    LaunchedEffect(visible, reducedMotion) {
        if (!reducedMotion && visible) {
            togglePeek.snapTo(0f)
            togglePeek.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 760
                    0f at 0 using FastOutSlowInEasing
                    1f at 220 using FastOutSlowInEasing
                    -0.45f at 500 using FastOutSlowInEasing
                    0f at 760 using FastOutSlowInEasing
                }
            )
        } else {
            togglePeek.snapTo(0f)
        }
    }

    // Living horizontal iris glance loop while open (matches continuous look-around motion)
    val infiniteTransition = rememberInfiniteTransition(label = "eye_glance_loop")
    val loopGlance by if (!reducedMotion && visible) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 3600
                    0f at 0
                    0f at 650
                    1f at 1120 using FastOutSlowInEasing
                    1f at 1500
                    0f at 1950 using FastOutSlowInEasing
                    -0.85f at 2450 using FastOutSlowInEasing
                    -0.85f at 2780
                    0f at 3220 using FastOutSlowInEasing
                    0f at 3600
                },
                repeatMode = RepeatMode.Restart
            ),
            label = "eye_iris_glance"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    // Gentle natural blink every ~4.6 seconds while watching open
    val blinkClosure by if (!reducedMotion && visible) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 4600
                    0f at 0
                    0f at 4250
                    0.82f at 4380 using LinearEasing
                    0f at 4530 using FastOutSlowInEasing
                    0f at 4600
                },
                repeatMode = RepeatMode.Restart
            ),
            label = "eye_natural_blink"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val glanceOffset = (togglePeek.value + loopGlance).coerceIn(-1f, 1f)
    val effectiveOpen = (openness * (1f - blinkClosure)).coerceIn(0f, 1f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = (w * 0.088f).coerceIn(1.5.dp.toPx(), 2.8.dp.toPx())

        val leftX = w * 0.09f
        val rightX = w * 0.91f
        val midY = h * 0.50f

        // Closed state forms a calm downward arc at y = +0.16h; open state arcs symmetrically up & down
        val closedDip = h * 0.14f
        val openLift = h * 0.36f
        val upperCtrlY = midY + closedDip * (1f - effectiveOpen) - openLift * effectiveOpen
        val lowerCtrlY = midY + closedDip * (1f - effectiveOpen) + (openLift * 0.96f) * effectiveOpen
        val cornerY = midY - h * 0.02f * (1f - effectiveOpen)

        val upperPath = Path().apply {
            moveTo(leftX, cornerY)
            cubicTo(
                w * 0.32f, upperCtrlY,
                w * 0.68f, upperCtrlY,
                rightX, cornerY
            )
        }
        val lowerPath = Path().apply {
            moveTo(leftX, cornerY)
            cubicTo(
                w * 0.32f, lowerCtrlY,
                w * 0.68f, lowerCtrlY,
                rightX, cornerY
            )
        }

        // Clipped almond aperture for the circular outlined iris ring
        if (effectiveOpen > 0.08f) {
            val eyeClip = Path().apply {
                moveTo(leftX, cornerY)
                cubicTo(
                    w * 0.32f, upperCtrlY,
                    w * 0.68f, upperCtrlY,
                    rightX, cornerY
                )
                cubicTo(
                    w * 0.68f, lowerCtrlY,
                    w * 0.32f, lowerCtrlY,
                    leftX, cornerY
                )
                close()
            }

            clipPath(eyeClip) {
                val irisRadius = w * 0.155f * (0.65f + 0.35f * effectiveOpen)
                val maxTravelX = w * 0.105f
                val irisCenter = Offset(
                    x = w * 0.50f + glanceOffset * maxTravelX,
                    y = midY + (1f - effectiveOpen) * (h * 0.04f)
                )
                drawCircle(
                    color = tint.copy(alpha = (tint.alpha * effectiveOpen).coerceIn(0f, 1f)),
                    radius = irisRadius,
                    center = irisCenter,
                    style = Stroke(width = strokePx)
                )
            }
        }

        // Upper & lower rounded eyelids
        val strokeStyle = Stroke(
            width = strokePx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        drawPath(path = upperPath, color = tint, style = strokeStyle)
        if (effectiveOpen > 0.03f) {
            drawPath(
                path = lowerPath,
                color = tint.copy(alpha = tint.alpha * (0.35f + 0.65f * effectiveOpen)),
                style = strokeStyle
            )
        }

        // Subtle calm lash accents fade in only as the eyelid closes so "hidden" is unmistakable at a glance
        val closedAlpha = ((1f - effectiveOpen * 1.45f)).coerceIn(0f, 1f)
        if (closedAlpha > 0.02f) {
            val lashColor = tint.copy(alpha = tint.alpha * closedAlpha * 0.85f)
            val lashStroke = (strokePx * 0.86f)
            val lashTopCenterY = cornerY + closedDip * 0.72f
            val lashTips = listOf(
                Offset(w * 0.30f, lashTopCenterY - h * 0.02f) to Offset(w * 0.25f, lashTopCenterY + h * 0.11f),
                Offset(w * 0.50f, lashTopCenterY + h * 0.01f) to Offset(w * 0.50f, lashTopCenterY + h * 0.15f),
                Offset(w * 0.70f, lashTopCenterY - h * 0.02f) to Offset(w * 0.75f, lashTopCenterY + h * 0.11f)
            )
            lashTips.forEach { (start, end) ->
                drawLine(
                    color = lashColor,
                    start = start,
                    end = end,
                    strokeWidth = lashStroke,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

/**
 * Drop-in 48.dp password visibility IconButton wrapping [FmAnimatedPasswordEye].
 */
@Composable
fun FmPasswordEyeIconButton(
    visible: Boolean,
    onToggle: () -> Unit,
    contentDescription: String,
    tint: Color = LocalFmPalette.current.textSecondary,
    iconSize: Dp = 21.dp,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onToggle,
        modifier = modifier.size(48.dp)
    ) {
        FmAnimatedPasswordEye(
            visible = visible,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}
