package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalReducedMotion
import com.example.ui.theme.FmPalette
import com.example.ui.theme.LocalFmPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Reusable pre-allocated path scratchpad to keep 60fps DrawScope passes GC-free.
 */
private class ScenePaths {
    val a = Path()
    val b = Path()
    val c = Path()
    val d = Path()
}

/**
 * Three elevated, real-time 60fps cinematic quiet-luxury scenes for Onboarding:
 * - Page 0: Sculpted gold origami plane with variable-speed glide, depth scale, wingtip contrails & diamond glints
 * - Page 1: Floating matte-linen envelope with heartbeat ripple, rising redacted letter, god-rays & chronograph sweep
 * - Page 2: Precision watchmaker hourglass with surface funnel ripples, multi-tone dunes, dust splash, progress halo & spring-settled 180° flip
 */
@Composable
fun OnboardingLivingScene(
    pageIndex: Int,
    isActive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    // Lightweight clock read strictly inside DrawScope — zero sibling recompositions.
    // Pauses automatically when the slide is offscreen or reduced motion is enabled.
    val timeSec = remember { mutableFloatStateOf(if (reducedMotion) 2.4f else 0f) }

    if (!reducedMotion && isActive) {
        LaunchedEffect(pageIndex, isActive) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { nanos ->
                    if (lastNanos == 0L) {
                        lastNanos = nanos
                        return@withFrameNanos
                    }
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    lastNanos = nanos
                    timeSec.floatValue += dt
                }
            }
        }
    }

    val dustSeeds = remember {
        val rng = Random(20261224L)
        FloatArray(160) { rng.nextFloat() }
    }
    val paths = remember { ScenePaths() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = timeSec.floatValue
        when (pageIndex) {
            0 -> drawFlyingLetterScene(t = t, palette = palette, isRtl = isRtl, seeds = dustSeeds, paths = paths)
            1 -> drawSealedEnvelopeScene(t = t, palette = palette, seeds = dustSeeds, paths = paths)
            2 -> drawRunningHourglassScene(t = t, palette = palette, seeds = dustSeeds, paths = paths)
            else -> drawAtelierCustomizationScene(t = t, palette = palette, seeds = dustSeeds, paths = paths)
        }
    }
}

// ---------------------------------------------------------------------------
// SCENE 1: Aerodynamic Gold Paper Plane, Wingtip Contrails & Diamond Glints
// ---------------------------------------------------------------------------
private fun DrawScope.drawFlyingLetterScene(
    t: Float,
    palette: FmPalette,
    isRtl: Boolean,
    seeds: FloatArray,
    paths: ScenePaths
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    val cx = w * 0.5f
    val cy = h * 0.52f
    val dir = if (isRtl) -1f else 1f
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular
    val shadowGold = if (palette.isLight) palette.accentDeep else Color(0xFF6B4E1E)
    val midGold = palette.accentPrimary
    val lightGold = palette.accentLight

    // Variable-speed aerodynamic phase: accelerates gently on descents, lingers gracefully on crests
    fun warpPhase(time: Float): Float {
        val base = time * 0.82f
        return base - 0.14f * sin(base * 2f)
    }

    fun flightPoint(time: Float): Offset {
        val u = warpPhase(time)
        val xAmp = w * 0.25f
        val yAmp = h * 0.135f
        val x = cx + dir * sin(u) * xAmp
        val y = cy - cos(u * 2f) * yAmp * 0.56f - sin(u) * (h * 0.042f)
        return Offset(x, y)
    }

    fun depthScale(time: Float): Float {
        val u = warpPhase(time)
        // Sweeps subtly closer on the forward pass and recedes smoothly on the return arc
        return 0.90f + 0.18f * (0.5f + 0.5f * cos(u))
    }

    // Soft atmospheric sky halo behind flight zone
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                midGold.copy(alpha = if (palette.isLight) 0.13f else 0.18f),
                midGold.copy(alpha = 0.05f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = size.minDimension * 0.64f
        ),
        radius = size.minDimension * 0.64f,
        center = Offset(cx, cy)
    )

    // Faint silk wind filaments gliding calmly across the sky
    for (i in 0 until 5) {
        val fSpeed = 0.08f + seeds[i] * 0.06f
        val progress = ((t * fSpeed + seeds[i + 10]) % 1f)
        val startX = if (isRtl) progress * (w + 180.dp.toPx()) - 90.dp.toPx()
        else w - progress * (w + 180.dp.toPx()) + 90.dp.toPx()
        val fy = (0.20f + i * 0.14f + seeds[i + 20] * 0.05f) * h
        val fLen = (48f + seeds[i + 30] * 58f).dp.toPx()
        val fAlpha = sin(progress * PI.toFloat()) * (if (palette.isLight) 0.12f else 0.16f)
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, midGold.copy(alpha = fAlpha), Color.Transparent),
                startX = startX - fLen * 0.5f,
                endX = startX + fLen * 0.5f
            ),
            start = Offset(startX - fLen * 0.5f, fy),
            end = Offset(startX + fLen * 0.5f, fy),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // Parallax starfield drifting smoothly opposite the plane
    for (i in 0 until 26) {
        val sx = seeds[i * 3]
        val sy = seeds[i * 3 + 1]
        val sz = seeds[i * 3 + 2]
        val speed = 0.022f + sz * 0.052f
        val px = (((sx - dir * t * speed) % 1f) + 1f) % 1f * w
        val py = (0.10f + sy * 0.80f) * h
        val twinkle = 0.35f + 0.65f * ((sin(t * (1.2f + sz) + i * 1.3f) + 1f) * 0.5f)
        drawCircle(
            color = brightCore.copy(alpha = twinkle * (if (palette.isLight) 0.38f else 0.62f)),
            radius = (0.7f + sz * 1.4f).dp.toPx(),
            center = Offset(px, py)
        )
    }

    val planePos = flightPoint(t)
    val aheadPos = flightPoint(t + 0.035f)
    val headingRad = atan2(aheadPos.y - planePos.y, aheadPos.x - planePos.x)
    val headingDeg = (headingRad * 180.0 / PI).toFloat()
    val camScale = depthScale(t)

    // Delicate dual wingtip vortex contrails + luminous center comet ribbon
    val trailSamples = 42
    val tailSpanSec = 2.25f
    var prevCenter = flightPoint(t - tailSpanSec)
    var prevUpper = prevCenter
    var prevLower = prevCenter
    val sBase = (size.minDimension * 0.205f).coerceIn(56.dp.toPx(), 88.dp.toPx())

    for (i in 1..trailSamples) {
        val frac = i.toFloat() / trailSamples
        val st = t - tailSpanSec * (1f - frac)
        val pt = flightPoint(st)
        val ptAhead = flightPoint(st + 0.03f)
        val ang = atan2(ptAhead.y - pt.y, ptAhead.x - pt.x)
        val nx = -sin(ang)
        val ny = cos(ang)
        val localWing = sBase * depthScale(st) * (0.28f + 0.08f * (1f - frac))

        val upperPt = Offset(pt.x + nx * localWing, pt.y + ny * localWing)
        val lowerPt = Offset(pt.x - nx * localWing, pt.y - ny * localWing)
        val fade = frac * frac

        if (i > 1) {
            // Feather-thin upper & lower wingtip contrails
            val tipAlpha = (0.04f + 0.26f * fade)
            drawLine(
                color = lightGold.copy(alpha = tipAlpha),
                start = prevUpper,
                end = upperPt,
                strokeWidth = (0.5f + 1.1f * fade).dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = midGold.copy(alpha = tipAlpha * 0.85f),
                start = prevLower,
                end = lowerPt,
                strokeWidth = (0.5f + 1.1f * fade).dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Main silk center wake ribbon (soft outer glow + sharp champagne core)
        val wakeW = (0.7f + 3.0f * fade).dp.toPx()
        drawLine(
            color = midGold.copy(alpha = 0.05f + 0.34f * fade),
            start = prevCenter,
            end = pt,
            strokeWidth = wakeW * 2.2f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = brightCore.copy(alpha = 0.08f + 0.78f * fade),
            start = prevCenter,
            end = pt,
            strokeWidth = wakeW * 0.50f,
            cap = StrokeCap.Round
        )

        prevCenter = pt
        prevUpper = upperPt
        prevLower = lowerPt
    }

    // Shimmering stardust + rotating 4-point diamond glints trailing along the flight path
    for (i in 0 until 28) {
        val ageNorm = (t * 0.48f + i / 28f) % 1f
        val spawnT = t - ageNorm * 2.35f
        val base = flightPoint(spawnT)
        val spreadSeed = (seeds[(i * 2) % seeds.size] - 0.5f) * 2f
        val px = base.x + spreadSeed * (12f + ageNorm * 34f).dp.toPx()
        val py = base.y + ageNorm * 30.dp.toPx() + sin(t * 2.2f + i) * 5.dp.toPx()
        val pAlpha = (1f - ageNorm).pow(1.55f) * 0.88f
        if (pAlpha <= 0.02f) continue

        if (i % 5 == 0) {
            // Crisp rotating 4-point champagne glint diamond
            val glintR = ((1f - ageNorm * 0.45f) * 4.2f).dp.toPx()
            val glintPath = paths.d.apply {
                reset()
                moveTo(0f, -glintR)
                lineTo(glintR * 0.28f, -glintR * 0.28f)
                lineTo(glintR, 0f)
                lineTo(glintR * 0.28f, glintR * 0.28f)
                lineTo(0f, glintR)
                lineTo(-glintR * 0.28f, glintR * 0.28f)
                lineTo(-glintR, 0f)
                lineTo(-glintR * 0.28f, -glintR * 0.28f)
                close()
            }
            translate(px, py) {
                rotate(degrees = t * 42f + i * 35f, pivot = Offset.Zero) {
                    drawPath(glintPath, color = brightCore.copy(alpha = pAlpha))
                }
            }
        } else {
            val pr = ((1f - ageNorm * 0.5f) * (1.0f + (i % 3) * 0.65f)).dp.toPx()
            drawCircle(
                color = (if (i % 2 == 0) brightCore else midGold).copy(alpha = pAlpha),
                radius = pr,
                center = Offset(px, py)
            )
        }
    }

    // Sculpted 3D-shaded metallic gold origami paper airplane
    val s = sBase * camScale
    val wingBreath = 0.88f + 0.12f * sin(t * 3.0f)
    val bankTilt = sin(warpPhase(t) * 2f) * 0.11f

    translate(left = planePos.x, top = planePos.y) {
        rotate(degrees = headingDeg, pivot = Offset.Zero) {
            // Warm glowing halo trailing beneath the plane
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        brightCore.copy(alpha = if (palette.isLight) 0.18f else 0.30f),
                        midGold.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(-s * 0.05f, 0f),
                    radius = s * 1.05f
                ),
                radius = s * 1.05f,
                center = Offset(-s * 0.05f, 0f)
            )

            val nose = Offset(s * 0.60f, 0f)
            val topWingTip = Offset(-s * 0.44f, -s * (0.43f * wingBreath + bankTilt))
            val innerTopFold = Offset(-s * 0.24f, -s * 0.07f)
            val keelDrop = Offset(-s * 0.30f, s * 0.185f)
            val bottomWingTip = Offset(-s * 0.40f, s * (0.37f * wingBreath - bankTilt))
            val innerBotFold = Offset(-s * 0.22f, s * 0.03f)

            // Upper wing
            paths.a.apply {
                reset()
                moveTo(nose.x, nose.y)
                lineTo(topWingTip.x, topWingTip.y)
                lineTo(innerTopFold.x, innerTopFold.y)
                close()
            }
            drawPath(
                path = paths.a,
                brush = Brush.linearGradient(
                    colors = listOf(brightCore, lightGold, midGold),
                    start = nose,
                    end = topWingTip
                )
            )

            // Deep folded keel shadow
            paths.b.apply {
                reset()
                moveTo(nose.x, nose.y)
                lineTo(innerTopFold.x, innerTopFold.y)
                lineTo(keelDrop.x, keelDrop.y)
                lineTo(innerBotFold.x, innerBotFold.y)
                close()
            }
            drawPath(
                path = paths.b,
                brush = Brush.linearGradient(
                    colors = listOf(midGold, shadowGold),
                    start = nose,
                    end = keelDrop
                )
            )

            // Near wing
            paths.c.apply {
                reset()
                moveTo(nose.x, nose.y)
                lineTo(innerBotFold.x, innerBotFold.y)
                lineTo(bottomWingTip.x, bottomWingTip.y)
                close()
            }
            drawPath(
                path = paths.c,
                brush = Brush.linearGradient(
                    colors = listOf(brightCore, midGold, palette.accentMuted),
                    start = nose,
                    end = bottomWingTip
                )
            )

            // Crisp specular creases + sparkling nose point
            drawLine(brightCore.copy(alpha = 0.94f), nose, topWingTip, 1.15.dp.toPx(), cap = StrokeCap.Round)
            drawLine(brightCore.copy(alpha = 0.86f), nose, innerBotFold, 1.0.dp.toPx(), cap = StrokeCap.Round)
            drawLine(brightCore.copy(alpha = 0.38f), nose, bottomWingTip, 0.8.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(color = brightCore.copy(alpha = 0.35f), radius = 6.5.dp.toPx(), center = nose)
            drawCircle(color = brightCore, radius = 2.5.dp.toPx(), center = nose)
        }
    }
}

// ---------------------------------------------------------------------------
// SCENE 2: Floating Wax-Sealed Envelope, Light Breach & Watchmaker Chronograph
// ---------------------------------------------------------------------------
private fun DrawScope.drawSealedEnvelopeScene(
    t: Float,
    palette: FmPalette,
    seeds: FloatArray,
    paths: ScenePaths
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    val cx = w * 0.5f
    val cy = h * 0.53f
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular
    val midGold = palette.accentPrimary
    val deepGold = palette.accentMuted

    // Smooth breathing cycle: calm float + graceful flap anticipation revealing warm golden light
    val bobY = sin(t * 1.12f) * 7.5.dp.toPx()
    val tiltDeg = sin(t * 0.68f) * 2.1f
    val breathCycle = (t * 0.24f) % 1f
    val breathOpen = sin(breathCycle * PI.toFloat()).pow(2.4f) // gentle peak every ~4.1s

    val dialR = (size.minDimension * 0.43f).coerceAtMost(164.dp.toPx())

    // Soft ambient illumination expanding when the flap breathes open
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                midGold.copy(alpha = if (palette.isLight) 0.11f else 0.15f + 0.10f * breathOpen),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = dialR * 1.32f
        ),
        radius = dialR * 1.32f,
        center = Offset(cx, cy)
    )

    // Delicate expanding concentric heartbeat ripple radiating from behind the seal
    for (rIdx in 0..1) {
        val rp = ((t * 0.34f + rIdx * 0.5f) % 1f)
        val rippleR = 24.dp.toPx() + rp * dialR * 0.92f
        val rippleAlpha = (1f - rp).pow(2.0f) * (if (palette.isLight) 0.24f else 0.32f)
        drawCircle(
            color = brightCore.copy(alpha = rippleAlpha),
            radius = rippleR,
            center = Offset(cx, cy + bobY),
            style = Stroke(width = (1.6f * (1f - rp * 0.5f)).dp.toPx())
        )
    }

    // Watchmaker precision dial halo (60 ticks + luminous sweeping chronograph arc)
    val handAngleRad = (t * 0.48f) - (PI / 2.0).toFloat()
    val handDeg = (handAngleRad * 180.0 / PI).toFloat()
    drawArc(
        brush = Brush.sweepGradient(
            colors = listOf(
                Color.Transparent,
                midGold.copy(alpha = 0.0f),
                midGold.copy(alpha = 0.30f),
                brightCore.copy(alpha = 0.78f),
                Color.Transparent
            ),
            center = Offset(cx, cy)
        ),
        startAngle = handDeg - 70f,
        sweepAngle = 72f,
        useCenter = false,
        topLeft = Offset(cx - dialR, cy - dialR),
        size = Size(dialR * 2f, dialR * 2f),
        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
    )

    for (i in 0 until 60) {
        val a = (i / 60f) * (2f * PI.toFloat()) - (PI / 2f).toFloat()
        val isMajor = i % 5 == 0
        val inner = dialR - (if (isMajor) 9.dp.toPx() else 4.5.dp.toPx())
        val angleDist = abs(atan2(sin(a - handAngleRad), cos(a - handAngleRad)))
        val lit = (1f - (angleDist / 0.72f)).coerceIn(0f, 1f)
        drawLine(
            color = if (lit > 0.05f) brightCore.copy(alpha = 0.24f + 0.74f * lit)
            else palette.accentBorder.copy(alpha = if (isMajor) 0.34f else 0.14f),
            start = Offset(cx + cos(a) * inner, cy + sin(a) * inner),
            end = Offset(cx + cos(a) * dialR, cy + sin(a) * dialR),
            strokeWidth = (if (isMajor) 1.55f else 0.9f).dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // Rising golden dust embers accelerated softly by the warm light spill
    for (i in 0 until 24) {
        val p = (t * (0.20f + seeds[i] * 0.08f) + seeds[i + 40] * 2f) % 1f
        val px = cx + (seeds[(i * 3) % seeds.size] - 0.5f) * w * 0.56f + sin(t * 1.25f + i) * 9.dp.toPx()
        val py = cy + 38.dp.toPx() - p * dialR * 1.52f
        val alpha = sin(p * PI.toFloat()) * (0.30f + 0.55f * breathOpen)
        drawCircle(
            color = (if (i % 2 == 0) brightCore else midGold).copy(alpha = alpha),
            radius = (0.9f + seeds[(i * 5) % seeds.size] * 1.6f).dp.toPx(),
            center = Offset(px, py)
        )
    }

    val envW = (w * 0.62f).coerceIn(194.dp.toPx(), 262.dp.toPx())
    val envH = envW * 0.64f
    val left = -envW / 2f
    val top = -envH / 2f
    val right = envW / 2f
    val bottom = envH / 2f
    val corner = 15.dp.toPx()

    translate(left = cx, top = cy + bobY) {
        rotate(degrees = tiltDeg, pivot = Offset.Zero) {
            // Soft floating shadow
            drawRoundRect(
                color = Color.Black.copy(alpha = if (palette.isLight) 0.14f else 0.56f),
                topLeft = Offset(left + 8.dp.toPx(), top + 20.dp.toPx()),
                size = Size(envW - 16.dp.toPx(), envH),
                cornerRadius = CornerRadius(corner * 1.5f, corner * 1.5f)
            )

            // Volumetric upward fan of golden light beams spilling out as flap opens
            if (breathOpen > 0.04f) {
                paths.d.apply {
                    reset()
                    moveTo(-envW * 0.36f, top + 4.dp.toPx())
                    lineTo(-envW * 0.56f, top - envH * (0.38f + 0.28f * breathOpen))
                    lineTo(envW * 0.56f, top - envH * (0.38f + 0.28f * breathOpen))
                    lineTo(envW * 0.36f, top + 4.dp.toPx())
                    close()
                }
                drawPath(
                    path = paths.d,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            midGold.copy(alpha = 0.09f * breathOpen),
                            brightCore.copy(alpha = 0.30f * breathOpen)
                        ),
                        startY = top - envH * 0.65f,
                        endY = top + 6.dp.toPx()
                    )
                )
            }

            // Envelope matte body
            val envPath = paths.a.apply {
                reset()
                addRoundRect(
                    RoundRect(left, top, right, bottom, CornerRadius(corner, corner))
                )
            }
            val envTopFill = if (palette.isLight) Color(0xFFF6F1E6) else Color(0xFF1A1815)
            val envBotFill = if (palette.isLight) Color(0xFFE7DEC9) else Color(0xFF0E0D0B)
            drawPath(
                path = envPath,
                brush = Brush.verticalGradient(listOf(envTopFill, envBotFill), startY = top, endY = bottom)
            )

            clipPath(envPath) {
                // Rising glowing inner letter with miniature shimmering redacted gold writing bars
                val letterLift = breathOpen * 26.dp.toPx()
                if (letterLift > 1.5f) {
                    val letterW = envW * 0.80f
                    val lTop = top + 8.dp.toPx() - letterLift
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                if (palette.isLight) Color(0xFFFFFCF5) else Color(0xFF282218),
                                if (palette.isLight) Color(0xFFF3E6CA) else Color(0xFF18140D)
                            )
                        ),
                        topLeft = Offset(-letterW / 2f, lTop),
                        size = Size(letterW, envH * 0.62f),
                        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                    )
                    drawRoundRect(
                        color = brightCore.copy(alpha = 0.65f * breathOpen),
                        topLeft = Offset(-letterW / 2f, lTop),
                        size = Size(letterW, envH * 0.62f),
                        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx())
                    )
                    // Delicate redacted gold text lines hinting at the sealed message inside
                    val barY = lTop + 10.dp.toPx()
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(midGold, brightCore, midGold)),
                        topLeft = Offset(-letterW * 0.36f, barY),
                        size = Size(letterW * 0.56f, 3.2.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    drawRoundRect(
                        color = midGold.copy(alpha = 0.65f),
                        topLeft = Offset(-letterW * 0.36f, barY + 8.dp.toPx()),
                        size = Size(letterW * 0.40f, 3.2.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }

                // Crisp linen envelope fold seams
                val foldColor = if (palette.isLight) palette.accentBorder.copy(alpha = 0.36f) else Color(0xFF2D2921)
                drawLine(foldColor, Offset(left, bottom), Offset(0f, top + envH * 0.50f), 1.dp.toPx())
                drawLine(foldColor, Offset(right, bottom), Offset(0f, top + envH * 0.50f), 1.dp.toPx())

                // Diagonal metallic specular sheen sweeping smoothly over the linen paper
                val sweepProgress = ((t * 0.28f) % 1.5f) - 0.25f
                val sweepX = left + sweepProgress * (envW + 110.dp.toPx()) - 55.dp.toPx()
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, brightCore.copy(alpha = 0.09f), Color.Transparent),
                        start = Offset(sweepX, top),
                        end = Offset(sweepX + 68.dp.toPx(), bottom)
                    ),
                    topLeft = Offset(left, top),
                    size = Size(envW, envH)
                )
            }

            // Crisp metallic outer frame
            drawPath(
                path = envPath,
                brush = Brush.linearGradient(
                    colors = listOf(brightCore.copy(alpha = 0.74f), midGold.copy(alpha = 0.44f), deepGold.copy(alpha = 0.28f)),
                    start = Offset(left, top),
                    end = Offset(right, bottom)
                ),
                style = Stroke(width = 1.25.dp.toPx())
            )

            // Breathing upper flap
            val apexY = top + envH * 0.55f - breathOpen * envH * 0.25f
            val flapPath = paths.b.apply {
                reset()
                moveTo(left + 4.dp.toPx(), top + 2.dp.toPx())
                lineTo(right - 4.dp.toPx(), top + 2.dp.toPx())
                lineTo(0f, apexY)
                close()
            }
            drawPath(
                path = flapPath,
                brush = Brush.verticalGradient(
                    colors = if (palette.isLight) {
                        listOf(Color(0xFFFAF5EA), Color(0xFFEBE2CE))
                    } else {
                        listOf(Color(0xFF232019), Color(0xFF14120E))
                    },
                    startY = top,
                    endY = apexY
                )
            )
            drawPath(
                path = flapPath,
                brush = Brush.linearGradient(
                    colors = listOf(midGold.copy(alpha = 0.35f), brightCore.copy(alpha = 0.88f), midGold.copy(alpha = 0.35f)),
                    start = Offset(left, top),
                    end = Offset(right, top)
                ),
                style = Stroke(width = 1.15.dp.toPx(), join = StrokeJoin.Round)
            )

            // Sculpted molten-gold wax seal with rotating 12-ray sunburst + live sheen highlight
            val sealCenter = Offset(0f, apexY - 2.dp.toPx())
            val sealR = 23.5.dp.toPx()
            val sealPulse = 1f + 0.045f * breathOpen

            scale(scale = sealPulse, pivot = sealCenter) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(brightCore.copy(alpha = 0.34f + 0.16f * breathOpen), Color.Transparent),
                        center = sealCenter,
                        radius = sealR * 2.0f
                    ),
                    radius = sealR * 2.0f,
                    center = sealCenter
                )
                val waxPath = paths.c.apply {
                    reset()
                    val pts = 24
                    for (i in 0 until pts) {
                        val ang = (i.toFloat() / pts) * (2f * PI.toFloat())
                        val wobble = 1f + 0.055f * sin(ang * 3f + 0.6f) + 0.035f * cos(ang * 5f)
                        val px = sealCenter.x + cos(ang) * sealR * wobble
                        val py = sealCenter.y + sin(ang) * sealR * wobble
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                val sheenAngle = t * 0.9f
                drawPath(
                    path = waxPath,
                    brush = Brush.linearGradient(
                        colors = listOf(brightCore, midGold, palette.accentDeep),
                        start = Offset(
                            sealCenter.x + cos(sheenAngle) * sealR,
                            sealCenter.y + sin(sheenAngle) * sealR
                        ),
                        end = Offset(
                            sealCenter.x - cos(sheenAngle) * sealR,
                            sealCenter.y - sin(sheenAngle) * sealR
                        )
                    )
                )
                drawCircle(
                    color = palette.accentDeep.copy(alpha = 0.72f),
                    radius = sealR * 0.72f,
                    center = sealCenter,
                    style = Stroke(width = 1.1.dp.toPx())
                )

                // Slowly rotating embossed sunburst emblem
                rotate(degrees = t * 15f, pivot = sealCenter) {
                    val rayPath = paths.d.apply { reset() }
                    val rayCount = 12
                    val step = (2.0 * PI) / rayCount
                    val halfBase = step * 0.25
                    val outerL = sealR * 0.56f
                    val outerS = sealR * 0.40f
                    val innerR = sealR * 0.14f
                    for (i in 0 until rayCount) {
                        val a = i * step - PI / 2.0
                        val tipR = if (i % 2 == 0) outerL else outerS
                        rayPath.moveTo(
                            sealCenter.x + (cos(a - halfBase) * innerR).toFloat(),
                            sealCenter.y + (sin(a - halfBase) * innerR).toFloat()
                        )
                        rayPath.lineTo(
                            sealCenter.x + (cos(a) * tipR).toFloat(),
                            sealCenter.y + (sin(a) * tipR).toFloat()
                        )
                        rayPath.lineTo(
                            sealCenter.x + (cos(a + halfBase) * innerR).toFloat(),
                            sealCenter.y + (sin(a + halfBase) * innerR).toFloat()
                        )
                        rayPath.close()
                    }
                    drawPath(path = rayPath, color = palette.onAccent.copy(alpha = 0.80f))
                    drawCircle(color = brightCore.copy(alpha = 0.92f), radius = innerR * 1.1f, center = sealCenter)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// SCENE 3: Swiss-Horologist Golden Hourglass (Gravity, Ripples & Spring Flip)
// ---------------------------------------------------------------------------
private fun DrawScope.drawRunningHourglassScene(
    t: Float,
    palette: FmPalette,
    seeds: FloatArray,
    paths: ScenePaths
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    val cx = w * 0.5f
    val cy = h * 0.51f
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular
    val midGold = palette.accentPrimary
    val deepGold = palette.accentDeep

    // 9.4s horology loop:
    // 0.0..7.7s: steady real pouring with funnel ripples & rising dune
    // 7.7..8.05s: subtle calm anticipation dip (-5°)
    // 8.05..9.4s: silky 180° weighted flip with damped spring overshoot settle
    val cycleLen = 9.4f
    val localT = t % cycleLen
    val drainEnd = 7.7f
    val anticEnd = 8.05f

    val progress: Float
    val rotationDeg: Float
    val isPouring: Boolean
    val haloFrac: Float
    when {
        localT < drainEnd -> {
            progress = (localT / drainEnd).coerceIn(0f, 1f)
            rotationDeg = 0f
            isPouring = true
            haloFrac = progress
        }
        localT < anticEnd -> {
            val f = ((localT - drainEnd) / (anticEnd - drainEnd)).coerceIn(0f, 1f)
            progress = 1f
            rotationDeg = -5.5f * sin(f * PI.toFloat() * 0.5f)
            isPouring = false
            haloFrac = 1f
        }
        else -> {
            val f = ((localT - anticEnd) / (cycleLen - anticEnd)).coerceIn(0f, 1f)
            // Critically-damped elegant overshoot settle around 180°
            val settle = 1f - exp(-5.2f * f) * cos(f * PI.toFloat() * 2.1f)
            progress = 1f
            rotationDeg = -5.5f * (1f - f) + settle * 185.5f * (1f - 0.029f * f.pow(2f))
                .let { if (f > 0.99f) 180f else it }
                .let { it.coerceIn(-8f, 186f) }
            isPouring = false
            haloFrac = (1f - f).coerceIn(0f, 1f)
        }
    }

    val glassH = (h * 0.62f).coerceIn(192.dp.toPx(), 268.dp.toPx())
    val halfH = glassH / 2f
    val bulbW = glassH * 0.42f
    val halfW = bulbW / 2f
    val neckR = 4.2.dp.toPx()

    // Outer horological progress ring tracing elapsed sand time around the hourglass
    val ringR = glassH * 0.60f
    drawCircle(
        color = palette.accentBorder.copy(alpha = 0.16f),
        radius = ringR,
        center = Offset(cx, cy),
        style = Stroke(width = 1.dp.toPx())
    )
    if (haloFrac > 0.005f) {
        drawArc(
            brush = Brush.sweepGradient(
                colors = listOf(midGold.copy(alpha = 0.35f), brightCore, midGold),
                center = Offset(cx, cy)
            ),
            startAngle = -90f,
            sweepAngle = 360f * haloFrac,
            useCenter = false,
            topLeft = Offset(cx - ringR, cy - ringR),
            size = Size(ringR * 2f, ringR * 2f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }

    // Soft glowing volumetric halo behind the glass
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                midGold.copy(alpha = if (palette.isLight) 0.13f else 0.19f),
                midGold.copy(alpha = 0.05f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = glassH * 0.68f
        ),
        radius = glassH * 0.68f,
        center = Offset(cx, cy)
    )

    // Subtle floating plinth reflection beneath the bottom cap
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                midGold.copy(alpha = if (palette.isLight) 0.12f else 0.22f),
                Color.Transparent
            ),
            center = Offset(cx, cy + halfH + 22.dp.toPx()),
            radius = bulbW * 0.72f
        ),
        topLeft = Offset(cx - bulbW * 0.70f, cy + halfH + 14.dp.toPx()),
        size = Size(bulbW * 1.40f, 16.dp.toPx())
    )

    translate(left = cx, top = cy) {
        rotate(degrees = rotationDeg, pivot = Offset.Zero) {
            // Vertical brushed-gold frame pillars
            val pillarOffsetX = halfW + 14.dp.toPx()
            val pillarBrush = Brush.verticalGradient(
                colors = listOf(brightCore, midGold, deepGold, midGold, brightCore),
                startY = -halfH,
                endY = halfH
            )
            drawLine(pillarBrush, Offset(-pillarOffsetX, -halfH), Offset(-pillarOffsetX, halfH), 2.3.dp.toPx())
            drawLine(pillarBrush, Offset(pillarOffsetX, -halfH), Offset(pillarOffsetX, halfH), 2.3.dp.toPx())

            // Blown-glass upper and lower bulb silhouettes
            val upperGlass = paths.a.apply {
                reset()
                moveTo(-halfW, -halfH + 4.dp.toPx())
                cubicTo(-halfW * 1.04f, -halfH * 0.36f, -neckR * 2.2f, -12.dp.toPx(), -neckR, 0f)
                lineTo(neckR, 0f)
                cubicTo(neckR * 2.2f, -12.dp.toPx(), halfW * 1.04f, -halfH * 0.36f, halfW, -halfH + 4.dp.toPx())
                close()
            }
            val lowerGlass = paths.b.apply {
                reset()
                moveTo(-neckR, 0f)
                cubicTo(-neckR * 2.2f, 12.dp.toPx(), -halfW * 1.04f, halfH * 0.36f, -halfW, halfH - 4.dp.toPx())
                lineTo(halfW, halfH - 4.dp.toPx())
                cubicTo(halfW * 1.04f, halfH * 0.36f, neckR * 2.2f, 12.dp.toPx(), neckR, 0f)
                close()
            }

            val glassFill = Brush.horizontalGradient(
                colors = if (palette.isLight) {
                    listOf(Color(0x168A631B), Color(0x06FFFFFF), Color(0x168A631B))
                } else {
                    listOf(Color(0x1AFFFFFF), Color(0x08D6AF62), Color(0x1AFFFFFF))
                },
                startX = -halfW,
                endX = halfW
            )
            drawPath(upperGlass, brush = glassFill)
            drawPath(lowerGlass, brush = glassFill)

            val sandBrush = Brush.verticalGradient(
                colors = listOf(brightCore, midGold, palette.accentMuted),
                startY = -halfH,
                endY = halfH
            )

            // UPPER DRAINING SAND with authentic concave funnel + living surface ripple
            val upperFrac = (1f - progress).coerceIn(0f, 1f)
            if (upperFrac > 0.015f) {
                clipPath(upperGlass) {
                    val fillHeight = (halfH * 0.72f) * sqrt(upperFrac)
                    val topY = -fillHeight
                    val rippleWobble = if (isPouring) sin(t * 5.2f) * 1.6.dp.toPx() else 0f
                    val dip = (if (isPouring) 12.dp.toPx() else 2.dp.toPx()) * (1f - upperFrac * 0.35f) + rippleWobble

                    paths.c.apply {
                        reset()
                        moveTo(-halfW * 1.1f, topY)
                        quadraticTo(0f, topY + dip, halfW * 1.1f, topY)
                        lineTo(halfW * 1.1f, 2.dp.toPx())
                        lineTo(-halfW * 1.1f, 2.dp.toPx())
                        close()
                    }
                    drawPath(paths.c, brush = sandBrush)
                    // Specular shimmer crest on upper sand surface
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, brightCore.copy(alpha = 0.88f), Color.Transparent)
                        ),
                        start = Offset(-halfW * 0.65f, topY + dip * 0.45f),
                        end = Offset(halfW * 0.65f, topY + dip * 0.45f),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // LOWER FILLING SAND DUNE with multi-tone depth & glowing impact peak
            val lowerFrac = progress.coerceIn(0f, 1f)
            val moundPeakY = if (lowerFrac > 0.01f) {
                val baseH = (halfH * 0.70f) * sqrt(lowerFrac)
                (halfH - 4.dp.toPx()) - baseH
            } else {
                halfH - 4.dp.toPx()
            }

            if (lowerFrac > 0.01f) {
                clipPath(lowerGlass) {
                    val moundSpread = halfW * (0.45f + 0.65f * lowerFrac)
                    paths.c.apply {
                        reset()
                        moveTo(-halfW * 1.1f, halfH)
                        lineTo(-moundSpread, halfH - 4.dp.toPx())
                        quadraticTo(0f, moundPeakY - 9.dp.toPx() * (1f - lowerFrac * 0.35f), moundSpread, halfH - 4.dp.toPx())
                        lineTo(halfW * 1.1f, halfH)
                        close()
                    }
                    drawPath(paths.c, brush = sandBrush)

                    // Subtle side-edge depth contour for real sculptural dune feel
                    drawPath(
                        paths.c,
                        brush = Brush.horizontalGradient(
                            colors = listOf(deepGold.copy(alpha = 0.42f), Color.Transparent, deepGold.copy(alpha = 0.42f)),
                            startX = -halfW,
                            endX = halfW
                        )
                    )

                    if (isPouring) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(brightCore.copy(alpha = 0.88f), midGold.copy(alpha = 0.28f), Color.Transparent),
                                center = Offset(0f, moundPeakY),
                                radius = 20.dp.toPx()
                            ),
                            radius = 20.dp.toPx(),
                            center = Offset(0f, moundPeakY)
                        )
                    }
                }
            }

            // REAL FALLING GOLD STREAM + GRAVITY-ACCELERATED GRAINS + IMPACT SPLASH
            if (isPouring && upperFrac > 0.01f) {
                val streamBottom = moundPeakY.coerceAtLeast(4.dp.toPx())
                val streamPulse = 1.6f + 0.65f * sin(t * 14f)
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(brightCore, midGold.copy(alpha = 0.92f), brightCore.copy(alpha = 0.82f)),
                        startY = 0f,
                        endY = streamBottom
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(0f, streamBottom),
                    strokeWidth = streamPulse.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // 34 individual sparkling grains accelerating quadratically downward
                for (i in 0 until 34) {
                    val phaseG = (t * (1.75f + seeds[i] * 0.75f) + seeds[(i * 3) % seeds.size]) % 1f
                    val fallDist = phaseG * phaseG * streamBottom
                    val jitterX = (seeds[(i * 5) % seeds.size] - 0.5f) * 7.dp.toPx() * phaseG
                    val gr = (0.65f + seeds[(i * 7) % seeds.size] * 1.15f).dp.toPx()
                    drawCircle(
                        color = (if (i % 2 == 0) brightCore else midGold).copy(alpha = 0.62f + 0.38f * (1f - phaseG)),
                        radius = gr,
                        center = Offset(jitterX, fallDist)
                    )
                }

                // Bouncing sparkle splashes rebounding outward off the dune peak
                for (i in 0 until 12) {
                    val sp = (t * 2.4f + i / 12f) % 1f
                    val side = if (i % 2 == 0) 1f else -1f
                    val sx = side * sp * (16f + seeds[i] * 22f).dp.toPx()
                    val sy = moundPeakY - sin(sp * PI.toFloat()) * (11f + seeds[(i * 2) % seeds.size] * 9f).dp.toPx()
                    drawCircle(
                        color = brightCore.copy(alpha = (1f - sp).pow(1.4f) * 0.82f),
                        radius = (1.0f + (1f - sp) * 0.7f).dp.toPx(),
                        center = Offset(sx, sy)
                    )
                }
            }

            // Glass outlines + crisp curved specular reflections
            val rimBrush = Brush.linearGradient(
                colors = listOf(brightCore.copy(alpha = 0.80f), midGold.copy(alpha = 0.36f), brightCore.copy(alpha = 0.68f)),
                start = Offset(-halfW, -halfH),
                end = Offset(halfW, halfH)
            )
            drawPath(upperGlass, brush = rimBrush, style = Stroke(width = 1.35.dp.toPx()))
            drawPath(lowerGlass, brush = rimBrush, style = Stroke(width = 1.35.dp.toPx()))

            paths.d.apply {
                reset()
                moveTo(-halfW * 0.74f, -halfH + 22.dp.toPx())
                quadraticTo(-halfW * 0.62f, -halfH * 0.42f, -neckR * 2.6f, -18.dp.toPx())
            }
            drawPath(
                paths.d,
                color = Color.White.copy(alpha = if (palette.isLight) 0.45f else 0.25f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
            paths.d.apply {
                reset()
                moveTo(-halfW * 0.74f, halfH - 22.dp.toPx())
                quadraticTo(-halfW * 0.62f, halfH * 0.42f, -neckR * 2.6f, 18.dp.toPx())
            }
            drawPath(
                paths.d,
                color = Color.White.copy(alpha = if (palette.isLight) 0.36f else 0.19f),
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
            )

            // Brushed antique-gold caps + finial rivets
            val capW = bulbW + 46.dp.toPx()
            val capH = 9.5.dp.toPx()
            val capBrush = Brush.horizontalGradient(
                colors = listOf(deepGold, midGold, brightCore, midGold, deepGold),
                startX = -capW / 2f,
                endX = capW / 2f
            )
            drawRoundRect(
                brush = capBrush,
                topLeft = Offset(-capW / 2f, -halfH - capH * 0.5f),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(capH / 2f, capH / 2f)
            )
            drawRoundRect(
                brush = capBrush,
                topLeft = Offset(-capW / 2f, halfH - capH * 0.5f),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(capH / 2f, capH / 2f)
            )
            listOf(
                Offset(-pillarOffsetX, -halfH - capH * 0.5f),
                Offset(pillarOffsetX, -halfH - capH * 0.5f),
                Offset(-pillarOffsetX, halfH + capH * 0.5f),
                Offset(pillarOffsetX, halfH + capH * 0.5f)
            ).forEach { rivet ->
                drawCircle(color = brightCore, radius = 2.4.dp.toPx(), center = rivet)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// SCENE 4: Atelier Constellation — 4 Luxury Themes, Cloud Sync & Full Controls
// ---------------------------------------------------------------------------
private fun DrawScope.drawAtelierCustomizationScene(
    t: Float,
    palette: FmPalette,
    seeds: FloatArray,
    paths: ScenePaths
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    val cx = w * 0.5f
    val cy = h * 0.52f
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular
    val midGold = palette.accentPrimary
    val deepGold = palette.accentMuted
    val orbitR = (size.minDimension * 0.34f).coerceIn(92.dp.toPx(), 134.dp.toPx())

    // Soft atmospheric radial nebula behind constellation
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                midGold.copy(alpha = if (palette.isLight) 0.14f else 0.20f),
                midGold.copy(alpha = 0.05f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = orbitR * 1.45f
        ),
        radius = orbitR * 1.45f,
        center = Offset(cx, cy)
    )

    // Drifting ambient dust stars
    for (i in 0 until 22) {
        val sx = seeds[i * 3]
        val sy = seeds[i * 3 + 1]
        val sz = seeds[i * 3 + 2]
        val twinkle = 0.30f + 0.70f * ((sin(t * (1.1f + sz) + i * 1.7f) + 1f) * 0.5f)
        drawCircle(
            color = brightCore.copy(alpha = twinkle * (if (palette.isLight) 0.35f else 0.55f)),
            radius = (0.7f + sz * 1.3f).dp.toPx(),
            center = Offset(cx + (sx - 0.5f) * w * 0.82f, cy + (sy - 0.5f) * h * 0.72f)
        )
    }

    // Outer & inner orbital precision dials
    drawCircle(
        color = palette.accentBorder.copy(alpha = 0.22f),
        radius = orbitR,
        center = Offset(cx, cy),
        style = Stroke(width = 1.dp.toPx())
    )
    drawCircle(
        color = palette.accentBorder.copy(alpha = 0.14f),
        radius = orbitR * 0.62f,
        center = Offset(cx, cy),
        style = Stroke(width = 0.9.dp.toPx())
    )

    val sweepDeg = (t * 28f) % 360f
    drawArc(
        brush = Brush.sweepGradient(
            colors = listOf(Color.Transparent, midGold.copy(alpha = 0.32f), brightCore.copy(alpha = 0.88f), Color.Transparent),
            center = Offset(cx, cy)
        ),
        startAngle = sweepDeg - 75f,
        sweepAngle = 78f,
        useCenter = false,
        topLeft = Offset(cx - orbitR, cy - orbitR),
        size = Size(orbitR * 2f, orbitR * 2f),
        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
    )

    // 4 Theme & Control orbital spheres (Obsidian Gold, Obsidian Silver, Ivory Gold, Ivory Silver)
    val themeNodes = listOf(
        Pair(Color(0xFF151412), Color(0xFFD4AF37)),
        Pair(Color(0xFF181A20), Color(0xFFC4CCD8)),
        Pair(Color(0xFFF6F1E6), Color(0xFFC9A040)),
        Pair(Color(0xFFF2F5FA), Color(0xFF8C97A8))
    )
    val baseOrbitRad = t * 0.32f
    themeNodes.forEachIndexed { idx, (fillC, rimC) ->
        val ang = baseOrbitRad + idx * (PI.toFloat() * 0.5f)
        val nx = cx + cos(ang) * orbitR
        val ny = cy + sin(ang) * orbitR
        val nodeR = 13.5.dp.toPx() + 1.5.dp.toPx() * sin(t * 2.0f + idx)

        // Link filament from core starburst to orbital node
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(brightCore.copy(alpha = 0.28f), rimC.copy(alpha = 0.16f)),
                start = Offset(cx, cy),
                end = Offset(nx, ny)
            ),
            start = Offset(cx, cy),
            end = Offset(nx, ny),
            strokeWidth = 0.9.dp.toPx()
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(rimC.copy(alpha = 0.34f), Color.Transparent),
                center = Offset(nx, ny),
                radius = nodeR * 1.8f
            ),
            radius = nodeR * 1.8f,
            center = Offset(nx, ny)
        )
        drawCircle(color = fillC, radius = nodeR, center = Offset(nx, ny))
        drawCircle(
            color = rimC,
            radius = nodeR,
            center = Offset(nx, ny),
            style = Stroke(width = 1.6.dp.toPx())
        )
        drawCircle(
            color = rimC.copy(alpha = 0.85f),
            radius = 3.2.dp.toPx(),
            center = Offset(nx, ny)
        )
    }

    // Center rotating quiet-luxury Futurity Starburst Emblem
    val hubR = 29.dp.toPx()
    val pulseScale = 1f + 0.04f * sin(t * 1.9f)
    scale(scale = pulseScale, pivot = Offset(cx, cy)) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(brightCore.copy(alpha = 0.34f), midGold.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(cx, cy),
                radius = hubR * 1.75f
            ),
            radius = hubR * 1.75f,
            center = Offset(cx, cy)
        )
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(if (palette.isLight) Color(0xFFFAF5EA) else Color(0xFF1F1B15), if (palette.isLight) Color(0xFFE9DFC8) else Color(0xFF100E0B)),
                start = Offset(cx - hubR, cy - hubR),
                end = Offset(cx + hubR, cy + hubR)
            ),
            radius = hubR,
            center = Offset(cx, cy)
        )
        drawCircle(
            brush = Brush.linearGradient(listOf(brightCore, midGold, deepGold)),
            radius = hubR,
            center = Offset(cx, cy),
            style = Stroke(width = 1.5.dp.toPx())
        )
        rotate(degrees = t * 14f, pivot = Offset(cx, cy)) {
            val rayPath = paths.a.apply { reset() }
            val rayCount = 8
            val step = (2.0 * PI) / rayCount
            val halfBase = step * 0.24
            val outerL = hubR * 0.62f
            val outerS = hubR * 0.42f
            val innerR = hubR * 0.14f
            for (i in 0 until rayCount) {
                val a = i * step - PI / 2.0
                val tipR = if (i % 2 == 0) outerL else outerS
                rayPath.moveTo(
                    cx + (cos(a - halfBase) * innerR).toFloat(),
                    cy + (sin(a - halfBase) * innerR).toFloat()
                )
                rayPath.lineTo(
                    cx + (cos(a) * tipR).toFloat(),
                    cy + (sin(a) * tipR).toFloat()
                )
                rayPath.lineTo(
                    cx + (cos(a + halfBase) * innerR).toFloat(),
                    cy + (sin(a + halfBase) * innerR).toFloat()
                )
                rayPath.close()
            }
            drawPath(
                path = rayPath,
                brush = Brush.linearGradient(
                    colors = listOf(brightCore, midGold),
                    start = Offset(cx - hubR, cy - hubR),
                    end = Offset(cx + hubR, cy + hubR)
                )
            )
            drawCircle(color = brightCore, radius = innerR * 1.15f, center = Offset(cx, cy))
        }
    }
}

