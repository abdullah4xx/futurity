package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalReducedMotion
import com.example.data.model.RainIntensity
import com.example.ui.theme.FmColors
import com.example.ui.theme.LocalFmPalette
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class GoldenRainMode {
    /** Very subtle, slow background gold dust drifting across matte black. */
    AMBIENT,
    /** Controlled localized cascade around a saved capsule confirmation. */
    SAVE,
    /** Delicate rising/drifting particles orbiting the microphone while recording. */
    RECORDING,
    /** Expressive yet restrained golden veil when opening a delivered capsule. */
    REVEAL,
    /** Brief tiny golden shimmer triggered by key gold actions. */
    INTERACTION
}

private class GoldParticle(
    var x: Float,          // normalized [0..1]
    var y: Float,          // normalized [0..1]
    var radiusDp: Float,
    var speedY: Float,     // normalized units / sec
    var driftAmp: Float,   // normalized horizontal sway
    var driftFreq: Float,
    var phase: Float,
    var baseAlpha: Float,
    var colorIndex: Int,   // 0 = primary, 1 = light, 2 = muted
    var life: Float = 1f,  // used for finite bursts
    var age: Float = 0f
)

private val GoldShades = arrayOf(
    FmColors.GoldPrimary,
    FmColors.GoldLight,
    FmColors.GoldMuted
)

/**
 * Reusable, zero-allocation-per-frame Golden Rain particle engine.
 * Pauses automatically when disabled, inactive, or when reduced motion is enabled.
 */
@Composable
fun GoldenRainOverlay(
    modifier: Modifier = Modifier,
    mode: GoldenRainMode = GoldenRainMode.AMBIENT,
    enabled: Boolean = true,
    active: Boolean = true,
    intensity: RainIntensity = RainIntensity.BALANCED,
    burstKey: Int = 0
) {
    val reducedMotion = LocalReducedMotion.current
    if (!enabled || reducedMotion || !active) return

    val isFiniteBurst = mode == GoldenRainMode.SAVE ||
        mode == GoldenRainMode.REVEAL ||
        mode == GoldenRainMode.INTERACTION

    val particleCount = remember(mode, intensity) {
        val base = when (mode) {
            GoldenRainMode.AMBIENT -> 22
            GoldenRainMode.SAVE -> 46
            GoldenRainMode.RECORDING -> 28
            GoldenRainMode.REVEAL -> 52
            GoldenRainMode.INTERACTION -> 18
        }
        (base * intensity.particleFactor).toInt().coerceIn(10, 84)
    }

    val particles = remember(mode, particleCount, burstKey) {
        val rng = Random(System.nanoTime() xor burstKey.toLong())
        Array(particleCount) { idx ->
            createParticle(rng, mode, initialSpread = !isFiniteBurst, index = idx, total = particleCount)
        }
    }

    // State tick forces lightweight Canvas redraw without recomposing siblings
    val frameTick = remember { mutableLongStateOf(0L) }

    LaunchedEffect(mode, particleCount, burstKey, enabled, active, reducedMotion) {
        var lastNanos = 0L
        var elapsed = 0f
        val maxDuration = when (mode) {
            GoldenRainMode.SAVE -> 4.2f
            GoldenRainMode.REVEAL -> 5.0f
            GoldenRainMode.INTERACTION -> 1.8f
            else -> Float.POSITIVE_INFINITY
        }

        while (elapsed < maxDuration) {
            withFrameNanos { nanos ->
                if (lastNanos == 0L) {
                    lastNanos = nanos
                    return@withFrameNanos
                }
                val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = nanos
                elapsed += dt

                var anyAlive = false
                for (i in particles.indices) {
                    val p = particles[i]
                    p.age += dt
                    p.y += p.speedY * dt
                    if (isFiniteBurst) {
                        val fadeOut = (1f - (p.age / p.life)).coerceIn(0f, 1f)
                        if (fadeOut > 0.01f && p.y <= 1.15f) anyAlive = true
                    } else {
                        anyAlive = true
                        if (p.y > 1.08f) {
                            p.y = -0.06f
                            p.x = ((p.x + 0.37f) % 1f)
                        } else if (p.y < -0.10f) {
                            p.y = 1.05f
                        }
                    }
                }
                frameTick.longValue = nanos
                if (isFiniteBurst && !anyAlive) {
                    elapsed = maxDuration
                }
            }
        }
    }

    Canvas(modifier = modifier) {
        // Read frameTick inside DrawScope to localize invalidation strictly to draw phase
        val _tick = frameTick.longValue
        val timeSec = (_tick / 1_000_000_000.0).toFloat()
        drawGoldenParticles(
            particles = particles,
            mode = mode,
            timeSec = timeSec,
            isFiniteBurst = isFiniteBurst
        )
    }
}

private fun DrawScope.drawGoldenParticles(
    particles: Array<GoldParticle>,
    mode: GoldenRainMode,
    timeSec: Float,
    isFiniteBurst: Boolean
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    for (i in particles.indices) {
        val p = particles[i]
        val lifeAlpha = if (isFiniteBurst) {
            val t = (p.age / p.life).coerceIn(0f, 1f)
            val enter = (t / 0.12f).coerceIn(0f, 1f)
            val exit = (1f - t).let { it * it }
            enter * exit
        } else {
            // Soft edge fade at top & bottom for seamless ambient drift
            val topFade = (p.y / 0.12f).coerceIn(0f, 1f)
            val bottomFade = ((1f - p.y) / 0.15f).coerceIn(0f, 1f)
            topFade * bottomFade
        }

        val twinkle = 0.72f + 0.28f * sin(timeSec * (1.2f + p.driftFreq) + p.phase)
        val alpha = (p.baseAlpha * lifeAlpha * twinkle).coerceIn(0f, 0.92f)
        if (alpha <= 0.01f) continue

        val sway = sin((p.age * p.driftFreq + p.phase).toDouble()).toFloat() * p.driftAmp
        val cx = ((p.x + sway).coerceIn(0.01f, 0.99f)) * w
        val cy = p.y * h
        val r = p.radiusDp * density
        val tint: Color = GoldShades[p.colorIndex]

        // Subtle outer soft halo only for brightest particles
        if (p.colorIndex == 1 && mode != GoldenRainMode.AMBIENT) {
            drawCircle(
                color = tint.copy(alpha = alpha * 0.22f),
                radius = r * 2.6f,
                center = Offset(cx, cy)
            )
        }
        drawCircle(
            color = tint.copy(alpha = alpha),
            radius = r,
            center = Offset(cx, cy)
        )
    }
}

private fun createParticle(
    rng: Random,
    mode: GoldenRainMode,
    initialSpread: Boolean,
    index: Int,
    total: Int
): GoldParticle {
    val spreadX = when (mode) {
        GoldenRainMode.RECORDING -> 0.5f + (rng.nextFloat() - 0.5f) * 0.58f
        GoldenRainMode.SAVE -> 0.5f + (rng.nextFloat() - 0.5f) * 0.72f
        GoldenRainMode.INTERACTION -> 0.5f + (rng.nextFloat() - 0.5f) * 0.5f
        else -> (index.toFloat() / total.coerceAtLeast(1) + rng.nextFloat() * 0.08f) % 1f
    }
    val startY = when {
        initialSpread -> rng.nextFloat()
        mode == GoldenRainMode.SAVE -> -0.05f - rng.nextFloat() * 0.25f
        mode == GoldenRainMode.REVEAL -> -0.08f - rng.nextFloat() * 0.35f
        mode == GoldenRainMode.INTERACTION -> 0.25f + rng.nextFloat() * 0.25f
        else -> rng.nextFloat()
    }
    val speedY = when (mode) {
        GoldenRainMode.AMBIENT -> 0.022f + rng.nextFloat() * 0.032f
        GoldenRainMode.RECORDING -> 0.038f + rng.nextFloat() * 0.045f
        GoldenRainMode.SAVE -> 0.16f + rng.nextFloat() * 0.18f
        GoldenRainMode.REVEAL -> 0.11f + rng.nextFloat() * 0.16f
        GoldenRainMode.INTERACTION -> 0.12f + rng.nextFloat() * 0.14f
    }
    val radius = when (mode) {
        GoldenRainMode.AMBIENT -> 0.9f + rng.nextFloat() * 1.4f
        GoldenRainMode.RECORDING -> 1.0f + rng.nextFloat() * 1.5f
        else -> 1.1f + rng.nextFloat() * 2.0f
    }
    val baseAlpha = when (mode) {
        GoldenRainMode.AMBIENT -> 0.18f + rng.nextFloat() * 0.28f
        GoldenRainMode.RECORDING -> 0.26f + rng.nextFloat() * 0.34f
        else -> 0.42f + rng.nextFloat() * 0.44f
    }
    val life = when (mode) {
        GoldenRainMode.SAVE -> 2.4f + rng.nextFloat() * 1.7f
        GoldenRainMode.REVEAL -> 3.0f + rng.nextFloat() * 1.9f
        GoldenRainMode.INTERACTION -> 0.9f + rng.nextFloat() * 0.8f
        else -> 999f
    }
    return GoldParticle(
        x = spreadX.coerceIn(0.02f, 0.98f),
        y = startY,
        radiusDp = radius,
        speedY = speedY,
        driftAmp = 0.012f + rng.nextFloat() * 0.024f,
        driftFreq = 0.6f + rng.nextFloat() * 1.4f,
        phase = rng.nextFloat() * (2f * PI.toFloat()),
        baseAlpha = baseAlpha,
        colorIndex = rng.nextInt(3),
        life = life
    )
}

private class CrystalFlake(
    var x: Float,          // normalized [0..1]
    var y: Float,          // normalized [0..0.54]
    val layer: Int,        // 0 = fine silk dust, 1 = angled gold-leaf facet, 2 = soft macro bokeh
    val sizeDp: Float,
    val speedY: Float,     // ultra-slow weightless liquid descent
    val swayAmp: Float,
    val swayFreq: Float,
    val swayPhase: Float,
    val glintFreq: Float,
    val glintPhase: Float,
    val baseAngleDeg: Float,
    val spinSpeed: Float,
    val baseAlpha: Float,
    val shadeIdx: Int
)

private val CrystalGoldShades = arrayOf(
    Color(0xFF9C7B32), // antique bronze gold
    Color(0xFFC9A44C), // muted champagne gold
    Color(0xFFE5C46D), // warm silk gold
    Color(0xFFFFF0BD)  // soft pale champagne sheen
)

/**
 * Calm, cinematic slow-motion Golden Rain suspension:
 * - Pure black backdrop preserved (zero hazy wash behind the top Settings icon)
 * - Ultra-slow weightless drift (~25-55s from top edge to mid-screen) like gold leaf in calm dark water
 * - Three organic depth layers: fine antique dust, slender slowly rotating gold-leaf diamond slivers,
 *   and rare soft out-of-focus macro bokeh circles (no harsh blinking or digital cross flares)
 * - Silky smoothstep disappearance reaching 0 exactly at mid-screen (50% height)
 */
@Composable
fun GoldenRainCascadeOverlay(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    maxHeightFraction: Float = 0.50f,
    intensity: RainIntensity = RainIntensity.BALANCED
) {
    val reducedMotion = LocalReducedMotion.current
    val palette = LocalFmPalette.current
    if (!enabled) return

    val flakes = remember {
        val rng = Random(20261223L)
        val totalCount = 156
        Array(totalCount) { i ->
            val layer = when {
                i < 92 -> 0 // whisper-fine silk gold dust
                i < 142 -> 1 // slowly tumbling diamond gold-leaf facets
                else -> 2   // rare soft out-of-focus macro bokeh orbs
            }
            val sizeDp = when (layer) {
                0 -> 0.55f + rng.nextFloat() * 0.50f
                1 -> 1.15f + rng.nextFloat() * 0.95f
                else -> 2.45f + rng.nextFloat() * 1.90f
            }
            val speedY = when (layer) {
                0 -> 0.0055f + rng.nextFloat() * 0.0055f
                1 -> 0.0085f + rng.nextFloat() * 0.0080f
                else -> 0.0065f + rng.nextFloat() * 0.0050f
            }
            val baseAlpha = when (layer) {
                0 -> 0.28f + rng.nextFloat() * 0.30f
                1 -> 0.40f + rng.nextFloat() * 0.38f
                else -> 0.18f + rng.nextFloat() * 0.15f
            }
            val shadeIdx = when (layer) {
                0 -> rng.nextInt(3)
                1 -> 1 + rng.nextInt(3)
                else -> 1 + rng.nextInt(2)
            }
            CrystalFlake(
                x = rng.nextFloat(),
                y = rng.nextFloat() * maxHeightFraction,
                layer = layer,
                sizeDp = sizeDp,
                speedY = speedY,
                swayAmp = 0.008f + rng.nextFloat() * 0.018f,
                swayFreq = 0.18f + rng.nextFloat() * 0.28f,
                swayPhase = rng.nextFloat() * (2f * PI.toFloat()),
                glintFreq = 0.32f + rng.nextFloat() * 0.52f,
                glintPhase = rng.nextFloat() * (2f * PI.toFloat()),
                baseAngleDeg = rng.nextFloat() * 180f,
                spinSpeed = (if (rng.nextBoolean()) 1f else -1f) * (6f + rng.nextFloat() * 14f),
                baseAlpha = baseAlpha,
                shadeIdx = shadeIdx
            )
        }
    }

    val activeCount = when (intensity) {
        RainIntensity.SUBTLE -> 68
        RainIntensity.BALANCED -> 124
        RainIntensity.EXPRESSIVE -> flakes.size
    }

    val frameTick = remember { mutableLongStateOf(0L) }
    val facetPath = remember { androidx.compose.ui.graphics.Path() }

    if (!reducedMotion) {
        LaunchedEffect(enabled, maxHeightFraction, activeCount) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { nanos ->
                    if (lastNanos == 0L) {
                        lastNanos = nanos
                        return@withFrameNanos
                    }
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    lastNanos = nanos
                    val wrapLimit = maxHeightFraction + 0.025f
                    for (i in 0 until activeCount) {
                        val f = flakes[i]
                        f.y += f.speedY * dt
                        if (f.y > wrapLimit) {
                            f.y = -0.02f
                            f.x = (f.x + 0.381966f) % 1f
                        }
                    }
                    frameTick.longValue = nanos
                }
            }
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Read frameTick inside DrawScope to isolate invalidation strictly to the draw phase
        val tick = frameTick.longValue
        val timeSec = if (reducedMotion) 2.5f else (tick / 1_000_000_000.0).toFloat()

        val endFadeStart = maxHeightFraction * 0.42f
        val endFadeRange = (maxHeightFraction - endFadeStart).coerceAtLeast(0.01f)
        val piOver180 = PI / 180.0
        val shades = palette.rainShades
        val sparkleHalo = shades[2]
        val specularTint = shades[3]

        for (i in 0 until activeCount) {
            val f = flakes[i]
            if (f.y < -0.02f || f.y >= maxHeightFraction) continue

            // Gentle top entrance + silky smoothstep dissolution before reaching mid-screen
            val enterT = (f.y / 0.07f).coerceIn(0f, 1f)
            val enterAlpha = enterT * enterT * (3f - 2f * enterT)

            val exitT = ((maxHeightFraction - f.y) / endFadeRange).coerceIn(0f, 1f)
            val exitAlpha = exitT * exitT * (3f - 2f * exitT)

            val verticalFade = enterAlpha * exitAlpha
            if (verticalFade <= 0.004f) continue

            // Slow breathing metallic sheen (never harsh flickering)
            val wave = 0.5f + 0.5f * sin(timeSec * f.glintFreq + f.glintPhase)
            val sheen = 0.38f + 0.62f * (wave * wave)
            val alpha = (f.baseAlpha * verticalFade * sheen).coerceIn(0f, 0.88f)
            if (alpha <= 0.008f) continue

            val sway = sin((timeSec * f.swayFreq + f.swayPhase).toDouble()).toFloat() * f.swayAmp
            val cx = ((f.x + sway) % 1f + 1f) % 1f * w
            val cy = f.y * h
            val r = f.sizeDp * density
            val baseShade = shades[f.shadeIdx.coerceIn(0, shades.lastIndex)]
            val tint = if (wave > 0.82f && f.layer == 1) specularTint else baseShade
            val center = Offset(cx, cy)

            when (f.layer) {
                0 -> {
                    // Calm antique silk gold dust
                    drawCircle(
                        color = tint.copy(alpha = alpha),
                        radius = r,
                        center = center
                    )
                }
                1 -> {
                    // Slender angled gold-leaf diamond facet drifting & slowly turning
                    val angleRad = (f.baseAngleDeg + timeSec * f.spinSpeed) * piOver180
                    val tumbleScale = 0.32f + 0.68f * kotlin.math.abs(sin(timeSec * f.glintFreq * 0.85f + f.glintPhase))
                    val longLen = r * 1.45f
                    val shortLen = r * 0.62f * tumbleScale
                    val cosA = kotlin.math.cos(angleRad).toFloat()
                    val sinA = kotlin.math.sin(angleRad).toFloat()

                    facetPath.reset()
                    facetPath.moveTo(cx + cosA * longLen, cy + sinA * longLen)
                    facetPath.lineTo(cx - sinA * shortLen, cy + cosA * shortLen)
                    facetPath.lineTo(cx - cosA * longLen, cy - sinA * longLen)
                    facetPath.lineTo(cx + sinA * shortLen, cy - cosA * shortLen)
                    facetPath.close()

                    // Zero-allocation soft optical glow using layered translucent circles
                    if (wave > 0.72f) {
                        drawCircle(color = sparkleHalo.copy(alpha = alpha * 0.12f), radius = r * 2.5f, center = center)
                        drawCircle(color = sparkleHalo.copy(alpha = alpha * 0.20f), radius = r * 1.55f, center = center)
                    }
                    drawPath(path = facetPath, color = tint.copy(alpha = alpha))
                }
                else -> {
                    // Soft optical macro bokeh orb (3 lightweight circles, zero per-frame Shader allocation)
                    drawCircle(color = tint.copy(alpha = alpha * 0.14f), radius = r * 2.35f, center = center)
                    drawCircle(color = tint.copy(alpha = alpha * 0.32f), radius = r * 1.50f, center = center)
                    drawCircle(color = tint.copy(alpha = alpha * 0.64f), radius = r * 0.85f, center = center)
                }
            }
        }
    }
}
