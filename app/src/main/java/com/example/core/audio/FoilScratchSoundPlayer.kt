package com.example.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import android.os.SystemClock
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Real-time physical-modeling metallic foil-scratch audio synthesizer.
 *
 * Synthesizes authentic stick-slip coin/fingernail friction over cardstock & 24k gold leaf
 * on a dedicated low-latency streaming [AudioTrack] thread:
 * - 2x-oversampled State-Variable resonators for crystal-clear stability up to high foil air
 * - Zero looping buzz/clicks or choppy PlaybackParams stalls
 * - Dedicated tactile events for tap nick, velocity-reactive scraping (dp/sec), and peel reveal
 */
internal class FoilScratchSoundPlayer {
    private val sampleRate = 44100
    private val oversampledRate = sampleRate * 2.0
    private val chunkFrames = 441 // ~10 ms per block for immediate gesture response
    private val running = AtomicBoolean(true)
    private val wakeLock = Object()

    @Volatile private var targetEnergy = 0f
    @Volatile private var targetSpeed = 0.35f
    @Volatile private var lastMotionUptimeMs = 0L
    @Volatile private var pendingNickImpulse = 0f
    @Volatile private var pendingPeelBurst = 0f

    private val audioThread: Thread

    init {
        audioThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            runSynthesisLoop()
        }, "FoilScratchAudio").apply {
            isDaemon = true
            start()
        }
    }

    private fun createTrack(): AudioTrack? {
        return runCatching {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val bufferBytes = maxOf(minBuf, chunkFrames * 4 * 2)
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferBytes)
                .build()
        }.getOrNull()
    }

    private fun runSynthesisLoop() {
        val track = createTrack() ?: return
        val pcm = ShortArray(chunkFrames)
        val rng = Random(SystemClock.uptimeMillis())

        // Envelope & organic pressure walk states
        var envEnergy = 0f
        var envSpeed = 0.35f
        var pressureWalk = 0.85f
        var crackleDecay = 0f
        var nickEnv = 0f
        var peelEnv = 0f

        // 3 coupled State-Variable Filters (2x oversampled for unconditional stability):
        // 1) Cardstock tactile body (~580..820 Hz)
        var bodyLow = 0f
        var bodyBand = 0f
        // 2) Coin/nail grit bite (~1.65..3.15 kHz)
        var gritLow = 0f
        var gritBand = 0f
        // 3) Foil crisp metallic sheen (~4.6..8.2 kHz)
        var foilLow = 0f
        var foilBand = 0f

        var prevRaw = 0f
        var trackPlaying = false
        var silentChunks = 0

        try {
            while (running.get()) {
                val now = SystemClock.uptimeMillis()
                // Smoothly release friction if finger stops moving for > 55 ms
                if (targetEnergy > 0f && now - lastMotionUptimeMs > 55L) {
                    targetEnergy = 0f
                }

                val nickTrigger = pendingNickImpulse
                if (nickTrigger > 0f) {
                    pendingNickImpulse = 0f
                    nickEnv = nickTrigger
                }
                val peelTrigger = pendingPeelBurst
                if (peelTrigger > 0f) {
                    pendingPeelBurst = 0f
                    peelEnv = peelTrigger
                }

                val isIdle = targetEnergy < 0.002f &&
                    envEnergy < 0.002f &&
                    nickEnv < 0.002f &&
                    peelEnv < 0.002f

                if (isIdle) {
                    if (trackPlaying) {
                        silentChunks++
                        if (silentChunks >= 6) {
                            runCatching {
                                track.pause()
                                track.flush()
                            }
                            trackPlaying = false
                            silentChunks = 0
                        } else {
                            pcm.fill(0)
                            track.write(pcm, 0, pcm.size)
                            continue
                        }
                    }
                    synchronized(wakeLock) {
                        while (running.get() &&
                            targetEnergy < 0.002f &&
                            pendingNickImpulse <= 0f &&
                            pendingPeelBurst <= 0f
                        ) {
                            wakeLock.wait(250L)
                        }
                    }
                    continue
                }

                silentChunks = 0
                if (!trackPlaying) {
                    runCatching {
                        track.setVolume(1f)
                        track.play()
                    }
                    trackPlaying = true
                }

                val spd = envSpeed.coerceIn(0f, 1f)
                // 2x oversampled cutoff coefficients (max f < 0.62, unconditionally stable)
                val bodyF = (2.0 * sin(PI * (580.0 + spd * 240.0) / oversampledRate)).toFloat()
                val gritF = (2.0 * sin(PI * (1650.0 + spd * 1500.0) / oversampledRate)).toFloat()
                val foilF = (2.0 * sin(PI * (4600.0 + spd * 3600.0) / oversampledRate)).toFloat()

                val bodyQ = 0.62f
                val gritQ = 0.48f
                val foilQ = 0.68f

                for (i in 0 until chunkFrames) {
                    // Fast attack, natural surface damping release
                    val attackRate = if (targetEnergy > envEnergy) 0.020f else 0.0042f
                    envEnergy += (targetEnergy - envEnergy) * attackRate
                    envSpeed += (targetSpeed - envSpeed) * 0.0028f

                    // Non-periodic organic hand-pressure micro-variation
                    if ((i and 15) == 0) {
                        pressureWalk = (pressureWalk + (rng.nextFloat() - 0.5f) * 0.14f)
                            .coerceIn(0.48f, 1.24f)
                    }

                    // Stochastic stick-slip micro-impulses (foil ridges & paper fibers)
                    val white = rng.nextFloat() * 2f - 1f
                    val stickSlipProb = 0.032f + envSpeed * 0.088f
                    val grain = if (rng.nextFloat() < stickSlipProb) {
                        (rng.nextFloat() * 2f - 1f) * 2.5f
                    } else {
                        0f
                    }

                    // Occasional crisp gold-leaf edge crinkle transient
                    if (envEnergy > 0.08f && rng.nextFloat() < (0.0014f + envSpeed * 0.0024f)) {
                        crackleDecay = 0.8f + rng.nextFloat() * 0.6f
                    } else {
                        crackleDecay *= 0.985f
                    }

                    val exciter = ((white * 0.30f + grain * 0.70f) * envEnergy * pressureWalk) +
                        (white * crackleDecay * envEnergy * 0.48f) +
                        (white * nickEnv * 1.15f) +
                        ((white * 0.55f + grain * 0.45f) * peelEnv * 0.95f)

                    // First-order differentiator emphasizes crisp contact transients
                    val edgeSignal = exciter - 0.36f * prevRaw
                    prevRaw = exciter

                    // Run 2x oversampled SVF ticks per audio sample
                    var outSample = 0f
                    for (sub in 0 until 2) {
                        val bodyHigh = edgeSignal - bodyLow - bodyQ * bodyBand
                        bodyBand += bodyF * bodyHigh
                        bodyLow += bodyF * bodyBand

                        val gritHigh = edgeSignal - gritLow - gritQ * gritBand
                        gritBand += gritF * gritHigh
                        gritLow += gritF * gritBand

                        val foilHigh = edgeSignal - foilLow - foilQ * foilBand
                        foilBand += foilF * foilHigh
                        foilLow += foilF * foilBand

                        if (sub == 1) {
                            outSample = bodyBand * 0.44f +
                                gritBand * (0.78f + envSpeed * 0.28f) +
                                foilBand * (0.64f + envSpeed * 0.48f) +
                                foilHigh * 0.14f
                        }
                    }

                    nickEnv *= 0.9960f
                    peelEnv *= 0.9993f

                    val out = tanh((outSample * 1.65f).toDouble()).toFloat()
                    pcm[i] = (out * Short.MAX_VALUE * 0.92f).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                }

                track.write(pcm, 0, pcm.size)
            }
        } catch (_: InterruptedException) {
            // Normal shutdown
        } finally {
            runCatching {
                track.pause()
                track.flush()
                track.release()
            }
        }
    }

    fun playTapNick() {
        lastMotionUptimeMs = SystemClock.uptimeMillis()
        pendingNickImpulse = 0.72f
        synchronized(wakeLock) { wakeLock.notifyAll() }
    }

    fun updateScratchVelocity(dpPerSec: Float) {
        val normSpeed = ((dpPerSec - 45f) / 1050f).coerceIn(0f, 1f)
        lastMotionUptimeMs = SystemClock.uptimeMillis()
        targetSpeed = normSpeed
        targetEnergy = 0.44f + normSpeed * 0.56f
        synchronized(wakeLock) { wakeLock.notifyAll() }
    }

    fun playRevealPeel() {
        targetEnergy = 0f
        targetSpeed = 0.90f
        pendingPeelBurst = 0.92f
        synchronized(wakeLock) { wakeLock.notifyAll() }
    }

    fun pause() {
        targetEnergy = 0f
    }

    fun release() {
        running.set(false)
        targetEnergy = 0f
        synchronized(wakeLock) { wakeLock.notifyAll() }
        audioThread.interrupt()
    }
}
