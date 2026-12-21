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
import com.example.core.localization.LocalReducedMotion
import com.example.data.model.RainIntensity
import com.example.ui.theme.FmColors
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
