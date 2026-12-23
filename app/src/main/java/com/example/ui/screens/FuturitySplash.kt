package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.ui.theme.CaveatFamily
import com.example.ui.theme.FmPalette
import com.example.ui.theme.LocalFmPalette
import com.example.ui.theme.LocalUseSystemFont
import com.example.ui.theme.appSupportingFontFamily
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private const val SPLASH_RAY_COUNT = 18
private const val SPLASH_TICK_COUNT = 36
private const val SPLASH_DURATION_SEC = 2.45f
private const val SPLASH_SETTLED_SEC = 2.15f

/**
 * Reusable pre-allocated path scratchpad to keep 60fps opening animation GC-free.
 */
private class SplashPaths {
    val ray = Path()
    val core = Path()
    val star = Path()
}

private data class SplashEmber(
    val angleRad: Float,
    val startRadiusFactor: Float,
    val travelFactor: Float,
    val sizeDp: Float,
    val delaySec: Float,
    val lifeSec: Float,
    val isDiamond: Boolean,
    val spinRate: Float
)

private fun buildSplashEmbers(): List<SplashEmber> {
    val rng = Random(202607)
    return List(22) { i ->
        val raySlot = (i % 9) * 2
        val baseAngle = (raySlot * (2.0 * PI / SPLASH_RAY_COUNT) - PI / 2.0).toFloat()
        val jitter = (rng.nextFloat() - 0.5f) * 0.28f
        SplashEmber(
            angleRad = baseAngle + jitter,
            startRadiusFactor = 0.26f + rng.nextFloat() * 0.14f,
            travelFactor = 0.22f + rng.nextFloat() * 0.28f,
            sizeDp = if (i % 4 == 0) 3.4f + rng.nextFloat() * 2.0f else 1.1f + rng.nextFloat() * 1.4f,
            delaySec = 0.28f + (raySlot * 0.024f) + rng.nextFloat() * 0.28f,
            lifeSec = 0.72f + rng.nextFloat() * 0.45f,
            isDiamond = i % 4 == 0,
            spinRate = (if (i % 2 == 0) 1f else -1f) * (70f + rng.nextFloat() * 90f)
        )
    }
}

/**
 * Quiet-luxury opening choreography for the Futurity sunburst emblem:
 * 1. Luminous center spark awakens with expanding concentric soundwave ripples
 * 2. All 18 signature sunburst rays blossom sequentially clockwise & settle upright
 * 3. Watchmaker chronograph sweep illuminates 36 radial ticks & diamond sparks radiate outward
 * 4. Diagonal metallic sheen sweeps across the rays and pearl core
 * 5. Engraved "Futurity" wordmark, gold hairline & whisper tagline rise smoothly into focus
 *
 * Fully theme-aware across Black Gold, White Gold, Silver Black, and White Silver.
 */
@Composable
fun FuturitySplash(
    reducedMotion: Boolean,
    onFinished: () -> Unit
) {
    val palette = LocalFmPalette.current
    val language = LocalAppLanguage.current
    val isArabic = language == AppLanguage.AR
    val useSystemFont = LocalUseSystemFont.current
    val supportingFamily = appSupportingFontFamily(language, useSystemFont)
    val paths = remember { SplashPaths() }
    val embers = remember { buildSplashEmbers() }

    // Driven purely via frame clock and read strictly inside DrawScope / graphicsLayer.
    val timeSec = remember { mutableFloatStateOf(if (reducedMotion) SPLASH_SETTLED_SEC else 0f) }

    val titleBrush = remember(palette.titleGradient) {
        Brush.linearGradient(colors = palette.titleGradient)
    }
    val dividerBrush = remember(palette.accentPrimary) {
        Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                palette.accentPrimary.copy(alpha = 0.85f),
                palette.accentLight.copy(alpha = 0.95f),
                palette.accentPrimary.copy(alpha = 0.85f),
                Color.Transparent
            )
        )
    }
    val titleGlow = remember(palette.isLight, palette.accentPrimary) {
        if (palette.isLight) null else Shadow(
            color = palette.accentPrimary.copy(alpha = 0.30f),
            offset = Offset(0f, 3f),
            blurRadius = 24f
        )
    }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            timeSec.floatValue = SPLASH_SETTLED_SEC
            delay(420L)
            onFinished()
            return@LaunchedEffect
        }
        var startNanos = 0L
        while (true) {
            var done = false
            withFrameNanos { nanos ->
                if (startNanos == 0L) {
                    startNanos = nanos
                }
                val elapsed = (nanos - startNanos) / 1_000_000_000f
                timeSec.floatValue = elapsed.coerceAtMost(SPLASH_DURATION_SEC)
                if (elapsed >= SPLASH_DURATION_SEC) {
                    done = true
                }
            }
            if (done) break
        }
        onFinished()
    }

    val wordmarkProgress: () -> Float = {
        easeOutQuint(segment(timeSec.floatValue, 0.98f, 1.62f))
    }
    val taglineProgress: () -> Float = {
        easeOutCubic(segment(timeSec.floatValue, 1.24f, 1.84f))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backgroundPrimary)
            .drawBehind {
                val t = timeSec.floatValue
                val ambientBuild = easeOutCubic(segment(t, 0.0f, 1.15f))
                val breath = 1f + sin((t * 2.2f).coerceAtLeast(0f)) * 0.045f * segment(t, 1.0f, 2.0f)
                val bloomAlpha = (if (palette.isLight) 0.14f else 0.16f) * ambientBuild * breath

                // Center volumetric bloom behind the emblem
                val haloR = size.minDimension * (0.30f + 0.16f * ambientBuild)
                val haloCenter = Offset(center.x, center.y - 42.dp.toPx())
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.accentLight.copy(alpha = bloomAlpha),
                            palette.accentPrimary.copy(alpha = bloomAlpha * 0.42f),
                            palette.accentDeep.copy(alpha = bloomAlpha * 0.14f),
                            Color.Transparent
                        ),
                        center = haloCenter,
                        radius = haloR
                    ),
                    center = haloCenter,
                    radius = haloR
                )

                // Whisper-thin horizontal celestial horizon filament sweeping outward as core ignites
                val filamentGrow = easeOutQuint(segment(t, 0.05f, 0.85f))
                val filamentFade = 1f - easeOutCubic(segment(t, 1.15f, 2.15f))
                val filamentAlpha = (if (palette.isLight) 0.20f else 0.26f) * filamentGrow * filamentFade
                if (filamentAlpha > 0.004f) {
                    val halfSpan = size.width * 0.46f * filamentGrow
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                palette.accentPrimary.copy(alpha = filamentAlpha * 0.6f),
                                palette.accentSpecular.copy(alpha = filamentAlpha),
                                palette.accentPrimary.copy(alpha = filamentAlpha * 0.6f),
                                Color.Transparent
                            ),
                            startX = haloCenter.x - halfSpan,
                            endX = haloCenter.x + halfSpan
                        ),
                        start = Offset(haloCenter.x - halfSpan, haloCenter.y),
                        end = Offset(haloCenter.x + halfSpan, haloCenter.y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer {
                // Subtle final breathing lift before crossfading seamlessly into the app
                val exitLift = easeOutCubic(segment(timeSec.floatValue, 1.95f, SPLASH_DURATION_SEC))
                translationY = -exitLift * 6.dp.toPx()
            }
        ) {
            // Generous 248dp stage so ripples, watchmaker dial & diamond sparks never clip
            Box(
                modifier = Modifier.size(248.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawSplashSunburstStage(
                        t = timeSec.floatValue,
                        palette = palette,
                        paths = paths,
                        embers = embers
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Brand wordmark engraved smoothly below the sunburst
            Text(
                text = "Futurity",
                style = TextStyle(
                    fontFamily = if (useSystemFont) FontFamily.Default else CaveatFamily,
                    fontSize = 44.sp,
                    lineHeight = 46.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = if (useSystemFont) 1.2.sp else 0.8.sp,
                    brush = titleBrush,
                    shadow = titleGlow,
                    textAlign = TextAlign.Center
                ),
                modifier = Modifier.graphicsLayer {
                    val p = wordmarkProgress()
                    alpha = p
                    translationY = (1f - p) * 14.dp.toPx()
                    val s = 0.94f + 0.06f * p
                    scaleX = s
                    scaleY = s
                }
            )

            Spacer(Modifier.height(10.dp))

            // Center-expanding razor hairline gold divider
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(1.dp)
                    .graphicsLayer {
                        val p = easeOutQuint(segment(timeSec.floatValue, 1.12f, 1.72f))
                        alpha = p
                        scaleX = p
                        transformOrigin = TransformOrigin.Center
                    }
                    .background(dividerBrush)
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = if (isArabic) "رسائل إلى الغد" else "LETTERS TO TOMORROW",
                style = TextStyle(
                    fontFamily = supportingFamily,
                    fontSize = if (isArabic) 13.5.sp else 10.5.sp,
                    lineHeight = if (isArabic) 18.sp else 14.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = if (isArabic) 0.sp else 3.2.sp,
                    color = palette.textSecondary.copy(alpha = 0.82f),
                    textAlign = TextAlign.Center
                ),
                modifier = Modifier.graphicsLayer {
                    val p = taglineProgress()
                    alpha = p
                    translationY = (1f - p) * 8.dp.toPx()
                }
            )
        }
    }
}

private fun DrawScope.drawSplashSunburstStage(
    t: Float,
    palette: FmPalette,
    paths: SplashPaths,
    embers: List<SplashEmber>
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val markDiameter = size.minDimension * (162f / 248f)

    // Exact proportions matching ic_splash_sunburst.xml (160 viewport)
    val coreBaseRadius = markDiameter * (23.55f / 160f)
    val rayInnerR = markDiameter * (20.2f / 160f)
    val rayLongOuterR = markDiameter * (61.5f / 160f)
    val rayShortOuterR = markDiameter * (43.4f / 160f)
    val dialRingR = markDiameter * 0.495f
    val outerHairlineR = markDiameter * 0.56f

    // 1. Dual expanding concentric light ripples triggered as the heart awakens
    drawRippleRing(
        center = Offset(cx, cy),
        progress = easeOutCubic(segment(t, 0.06f, 0.92f)),
        startR = coreBaseRadius * 0.9f,
        endR = outerHairlineR * 1.18f,
        strokeWidth = 1.4.dp.toPx(),
        color = palette.accentLight.copy(alpha = if (palette.isLight) 0.36f else 0.46f)
    )
    drawRippleRing(
        center = Offset(cx, cy),
        progress = easeOutCubic(segment(t, 0.24f, 1.18f)),
        startR = coreBaseRadius * 1.0f,
        endR = outerHairlineR * 1.32f,
        strokeWidth = 0.9.dp.toPx(),
        color = palette.accentPrimary.copy(alpha = if (palette.isLight) 0.24f else 0.30f)
    )

    // 2. Whisper-thin outer halo ring gently breathing open
    val outerHaloP = easeOutQuint(segment(t, 0.52f, 1.38f))
    if (outerHaloP > 0.01f) {
        val breathe = 1f + sin((t - 1.2f).coerceAtLeast(0f) * 2.4f) * 0.012f
        val r = outerHairlineR * (0.86f + 0.14f * outerHaloP) * breathe
        drawCircle(
            color = palette.accentPrimary.copy(alpha = (if (palette.isLight) 0.16f else 0.14f) * outerHaloP),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 0.75.dp.toPx())
        )
    }

    // 3. Precision watchmaker dial ring + 36 sequential compass ticks
    val sweepP = easeInOutCubic(segment(t, 0.34f, 1.22f))
    if (sweepP > 0.005f) {
        val sweepDeg = sweepP * 360f
        val dialAlpha = if (palette.isLight) 0.48f else 0.44f
        drawArc(
            brush = Brush.sweepGradient(
                0.0f to palette.accentDeep.copy(alpha = dialAlpha * 0.25f),
                0.6f to palette.accentPrimary.copy(alpha = dialAlpha * 0.8f),
                0.92f to palette.accentSpecular.copy(alpha = dialAlpha * 1.1f),
                1.0f to palette.accentPrimary.copy(alpha = dialAlpha * 0.4f),
                center = Offset(cx, cy)
            ),
            startAngle = -90f,
            sweepAngle = sweepDeg,
            useCenter = false,
            topLeft = Offset(cx - dialRingR, cy - dialRingR),
            size = Size(dialRingR * 2f, dialRingR * 2f),
            style = Stroke(width = 0.95.dp.toPx(), cap = StrokeCap.Round)
        )

        // Bright leading chronograph bead while sweeping
        val headFade = 1f - segment(t, 1.12f, 1.38f)
        if (headFade > 0.01f && sweepP < 0.999f) {
            val headRad = ((-90f + sweepDeg) * PI / 180f).toFloat()
            val hx = cx + cos(headRad) * dialRingR
            val hy = cy + sin(headRad) * dialRingR
            drawCircle(
                color = palette.accentSpecular.copy(alpha = 0.35f * headFade),
                radius = 5.5.dp.toPx(),
                center = Offset(hx, hy)
            )
            drawCircle(
                color = palette.accentSpecular.copy(alpha = 0.95f * headFade),
                radius = 1.9.dp.toPx(),
                center = Offset(hx, hy)
            )
        }

        // Sequential radial ticks illuminated as the sweep passes each angle
        val tickInnerBase = dialRingR + 4.dp.toPx()
        for (i in 0 until SPLASH_TICK_COUNT) {
            val tickFrac = i.toFloat() / SPLASH_TICK_COUNT
            val tickAppear = easeOutCubic(((sweepP - tickFrac * 0.92f) / 0.14f).coerceIn(0f, 1f))
            if (tickAppear <= 0.01f) continue
            val isMajor = i % 9 == 0
            val isMedium = i % 3 == 0 && !isMajor
            val tickLen = when {
                isMajor -> 6.8.dp.toPx()
                isMedium -> 4.2.dp.toPx()
                else -> 2.4.dp.toPx()
            } * tickAppear
            val angle = (tickFrac * 2.0 * PI - PI / 2.0).toFloat()
            val cosA = cos(angle)
            val sinA = sin(angle)
            val strokeW = if (isMajor) 1.3.dp.toPx() else 0.8.dp.toPx()
            val tickAlpha = (if (isMajor) 0.72f else if (isMedium) 0.42f else 0.24f) * tickAppear
            drawLine(
                color = (if (isMajor) palette.accentLight else palette.accentPrimary).copy(alpha = tickAlpha),
                start = Offset(cx + cosA * tickInnerBase, cy + sinA * tickInnerBase),
                end = Offset(cx + cosA * (tickInnerBase + tickLen), cy + sinA * (tickInnerBase + tickLen)),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
    }

    // 4. Radiating micro-embers & 4-point diamond star sparks
    for (ember in embers) {
        val local = (t - ember.delaySec) / ember.lifeSec
        if (local <= 0f || local >= 1f) continue
        val eased = easeOutCubic(local)
        val dist = markDiameter * (ember.startRadiusFactor + ember.travelFactor * eased)
        val ex = cx + cos(ember.angleRad) * dist
        val ey = cy + sin(ember.angleRad) * dist
        val twinkle = sin(local * PI.toFloat()).pow(0.75f)
        val sizePx = ember.sizeDp.dp.toPx() * (0.45f + 0.55f * twinkle)
        if (ember.isDiamond) {
            drawFourPointStar(
                path = paths.star,
                center = Offset(ex, ey),
                radius = sizePx,
                rotationDeg = local * ember.spinRate,
                color = palette.accentSpecular.copy(alpha = twinkle * if (palette.isLight) 0.72f else 0.90f)
            )
        } else {
            drawCircle(
                color = palette.accentLight.copy(alpha = twinkle * if (palette.isLight) 0.52f else 0.72f),
                radius = sizePx,
                center = Offset(ex, ey)
            )
        }
    }

    // 5. All 18 sculpted sunburst rays blossoming clockwise into upright lock-in
    val globalRotProgress = easeOutQuint(segment(t, 0.10f, 1.28f))
    val subtleDrift = sin((t - 1.3f).coerceAtLeast(0f) * 1.1f) * 0.9f * segment(t, 1.3f, 2.2f)
    val emblemRotation = (1f - globalRotProgress) * -28f + subtleDrift

    // Diagonal metallic light sheen plane sweeping top-left -> bottom-right across emblem
    val sheenProgress = segment(t, 0.92f, 1.56f)
    val sheenPos = -1.35f + sheenProgress * 2.70f // projected normalized coordinate

    rotate(degrees = emblemRotation, pivot = Offset(cx, cy)) {
        val step = (2.0 * PI / SPLASH_RAY_COUNT).toFloat()
        val halfBaseAngle = 0.088f // crisp sculpted triangle wedge width beneath core

        for (i in 0 until SPLASH_RAY_COUNT) {
            val isLong = i % 2 == 0
            // Slight stagger around the clock: long rays slightly lead
            val rayDelay = 0.12f + i * 0.022f + if (isLong) 0f else 0.045f
            val rawGrowth = segment(t, rayDelay, rayDelay + 0.44f)
            if (rawGrowth <= 0.002f) continue

            // Crisp damped overshoot settle so every ray snaps gently like watch hands
            val growth = easeOutOvershootSoft(rawGrowth)
            val targetOuterR = if (isLong) rayLongOuterR else rayShortOuterR
            val currentOuterR = rayInnerR + (targetOuterR - rayInnerR) * growth
            if (currentOuterR <= rayInnerR + 0.5f) continue

            val baseAngle = (i * step - (PI / 2.0).toFloat())
            val cosA = cos(baseAngle)
            val sinA = sin(baseAngle)

            // Ray center projected along diagonal sheen axis (-0.707, -0.707) -> (+0.707, +0.707)
            val midNorm = (currentOuterR * 0.65f) / rayLongOuterR
            val diagProj = midNorm * (cosA * 0.7071f + sinA * 0.7071f)
            val sheenBand = if (sheenProgress in 0.001f..0.999f) {
                exp(-((diagProj - sheenPos) * (diagProj - sheenPos)) / 0.10f)
            } else 0f

            val tipX = cx + cosA * currentOuterR
            val tipY = cy + sinA * currentOuterR
            val leftX = cx + cos(baseAngle - halfBaseAngle) * rayInnerR
            val leftY = cy + sin(baseAngle - halfBaseAngle) * rayInnerR
            val rightX = cx + cos(baseAngle + halfBaseAngle) * rayInnerR
            val rightY = cy + sin(baseAngle + halfBaseAngle) * rayInnerR

            paths.ray.reset()
            paths.ray.moveTo(leftX, leftY)
            paths.ray.lineTo(tipX, tipY)
            paths.ray.lineTo(rightX, rightY)
            paths.ray.close()

            // Hot tip glow on emergence fades smoothly into sculpted antique gold gradient
            val emergenceHeat = (1f - easeOutCubic(rawGrowth)).coerceIn(0f, 1f) * 0.65f
            val baseColor = lerp(palette.accentDeep, palette.accentPrimary, if (isLong) 0.78f else 0.58f)
            val midColor = lerp(palette.accentPrimary, palette.accentLight, (sheenBand * 0.85f).coerceIn(0f, 1f))
            val tipColor = lerp(
                if (isLong) palette.accentLight else palette.accentPrimary,
                palette.accentSpecular,
                (emergenceHeat + sheenBand * 0.92f).coerceIn(0f, 1f)
            )
            val rayAlpha = easeOutCubic(rawGrowth).coerceIn(0f, 1f)

            drawPath(
                path = paths.ray,
                brush = Brush.linearGradient(
                    0.0f to baseColor.copy(alpha = rayAlpha),
                    0.55f to midColor.copy(alpha = rayAlpha),
                    1.0f to tipColor.copy(alpha = rayAlpha),
                    start = Offset(cx + cosA * rayInnerR, cy + sinA * rayInnerR),
                    end = Offset(tipX, tipY)
                )
            )

            // Crisp pinpoint starlight glint right on the tip of emerging long rays
            if (isLong && rawGrowth in 0.15f..0.95f) {
                val sparkA = sin(rawGrowth * PI.toFloat()).pow(1.4f) * 0.85f
                drawCircle(
                    color = palette.accentSpecular.copy(alpha = sparkA),
                    radius = 2.6.dp.toPx() * sparkA,
                    center = Offset(tipX, tipY)
                )
            }
        }
    }

    // 6. Luminous pearl core awakening from a hot seed spark into matte ivory porcelain
    val coreAwaken = easeOutOvershootSoft(segment(t, 0.0f, 0.52f))
    val coreBreath = 1f + sin((t - 0.6f).coerceAtLeast(0f) * 2.5f) * 0.018f * segment(t, 0.6f, 1.3f)
    val coreRadius = (coreBaseRadius * (0.14f + 0.86f * coreAwaken) * coreBreath).coerceAtLeast(2.dp.toPx())

    // Soft tight aura directly behind the core separating it cleanly from the ray roots
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                palette.accentSpecular.copy(alpha = (if (palette.isLight) 0.35f else 0.42f) * coreAwaken.coerceIn(0f, 1f)),
                palette.accentPrimary.copy(alpha = (if (palette.isLight) 0.18f else 0.22f) * coreAwaken.coerceIn(0f, 1f)),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = coreRadius * 1.95f
        ),
        center = Offset(cx, cy),
        radius = coreRadius * 1.95f
    )

    val coreTop = if (palette.isLight) Color(0xFFFFFFFF) else palette.textPrimary
    val coreBottom = if (palette.isLight) palette.surfaceElevated else lerp(palette.textPrimary, palette.accentLight, 0.22f)

    paths.core.reset()
    paths.core.addOval(
        Rect(
            left = cx - coreRadius,
            top = cy - coreRadius,
            right = cx + coreRadius,
            bottom = cy + coreRadius
        )
    )
    drawPath(
        path = paths.core,
        brush = Brush.radialGradient(
            0.0f to coreTop,
            0.68f to coreTop.copy(alpha = 0.98f),
            1.0f to coreBottom,
            center = Offset(cx - coreRadius * 0.24f, cy - coreRadius * 0.28f),
            radius = coreRadius * 1.35f
        )
    )

    // Metallic diagonal sheen flash gliding smoothly inside the core
    if (sheenProgress in 0.01f..0.99f) {
        val bandOffset = (-1.6f + sheenProgress * 3.2f) * coreRadius
        clipPath(paths.core) {
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = if (palette.isLight) 0.72f else 0.45f),
                        Color.Transparent
                    ),
                    start = Offset(cx + bandOffset - coreRadius * 0.65f, cy + bandOffset + coreRadius * 0.65f),
                    end = Offset(cx + bandOffset + coreRadius * 0.65f, cy + bandOffset - coreRadius * 0.65f)
                ),
                start = Offset(cx + bandOffset - coreRadius, cy - coreRadius * 1.4f),
                end = Offset(cx + bandOffset + coreRadius, cy + coreRadius * 1.4f),
                strokeWidth = coreRadius * 0.85f
            )
        }
    }

    // Crisp micro-metallic rim around core
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                palette.accentSpecular.copy(alpha = 0.75f),
                palette.accentPrimary.copy(alpha = 0.45f),
                palette.accentDeep.copy(alpha = 0.55f)
            ),
            start = Offset(cx - coreRadius, cy - coreRadius),
            end = Offset(cx + coreRadius, cy + coreRadius)
        ),
        radius = coreRadius,
        center = Offset(cx, cy),
        style = Stroke(width = 1.dp.toPx())
    )
}

private fun DrawScope.drawRippleRing(
    center: Offset,
    progress: Float,
    startR: Float,
    endR: Float,
    strokeWidth: Float,
    color: Color
) {
    if (progress <= 0.005f || progress >= 0.995f) return
    val radius = startR + (endR - startR) * progress
    val fade = (1f - progress).pow(1.6f)
    drawCircle(
        color = color.copy(alpha = color.alpha * fade),
        radius = radius,
        center = center,
        style = Stroke(width = strokeWidth * (0.4f + 0.6f * (1f - progress)))
    )
}

private fun DrawScope.drawFourPointStar(
    path: Path,
    center: Offset,
    radius: Float,
    rotationDeg: Float,
    color: Color
) {
    if (radius <= 0.5f || color.alpha <= 0.01f) return
    val inner = radius * 0.24f
    rotate(degrees = rotationDeg, pivot = center) {
        path.reset()
        path.moveTo(center.x, center.y - radius)
        path.quadraticTo(center.x + inner, center.y - inner, center.x + radius, center.y)
        path.quadraticTo(center.x + inner, center.y + inner, center.x, center.y + radius)
        path.quadraticTo(center.x - inner, center.y + inner, center.x - radius, center.y)
        path.quadraticTo(center.x - inner, center.y - inner, center.x, center.y - radius)
        path.close()
        drawPath(path = path, color = color)
    }
}

private fun segment(t: Float, start: Float, end: Float): Float =
    ((t - start) / (end - start).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)

private fun easeOutCubic(x: Float): Float {
    val inv = 1f - x.coerceIn(0f, 1f)
    return 1f - inv * inv * inv
}

private fun easeOutQuint(x: Float): Float {
    val inv = 1f - x.coerceIn(0f, 1f)
    return 1f - inv * inv * inv * inv * inv
}

private fun easeInOutCubic(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return if (t < 0.5f) 4f * t * t * t else 1f - ((-2f * t + 2f).pow(3f)) / 2f
}

/**
 * Critically gentle overshoot settle for mechanical horology snap without rubbery bounce.
 */
private fun easeOutOvershootSoft(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    val c1 = 1.08f
    val c3 = c1 + 1f
    return 1f + c3 * (t - 1f).pow(3f) + c1 * (t - 1f).pow(2f)
}
