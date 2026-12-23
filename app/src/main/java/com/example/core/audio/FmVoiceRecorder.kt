package com.example.core.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import kotlin.math.sqrt

/**
 * Lightweight real Android MediaRecorder wrapper for FutureMe voice capsules.
 * Writes AAC/M4A files into app cache and exposes normalized perceptual microphone amplitude
 * for live waveform rendering.
 */
class FmVoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    var isRecording: Boolean = false
        private set
    var isPaused: Boolean = false
        private set

    @Synchronized
    fun start(): Boolean {
        cancelAndDelete()
        val file = File(context.cacheDir, "futureme_voice_${System.currentTimeMillis()}.m4a")
        return try {
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            outputFile = file
            isRecording = true
            isPaused = false
            true
        } catch (_: Exception) {
            releaseSafely()
            runCatching { if (file.exists()) file.delete() }
            outputFile = null
            isRecording = false
            isPaused = false
            false
        }
    }

    @Synchronized
    fun pause(): Boolean {
        if (!isRecording || isPaused) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                recorder?.pause()
                isPaused = true
                true
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }
    }

    @Synchronized
    fun resume(): Boolean {
        if (!isRecording || !isPaused) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                recorder?.resume()
                isPaused = false
                true
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }
    }

    /** Normalized [0f..1f] live microphone amplitude with perceptual sqrt curve. */
    @Synchronized
    fun readAmplitude(): Float {
        if (!isRecording || isPaused) return 0f
        return try {
            val raw = (recorder?.maxAmplitude ?: 0).coerceIn(0, 32767)
            val linear = raw / 32767f
            sqrt(linear.toDouble()).toFloat().coerceIn(0f, 1f)
        } catch (_: Exception) {
            0f
        }
    }

    @Synchronized
    fun stopAndKeep(): File? {
        val file = outputFile
        if (isRecording) {
            try {
                recorder?.stop()
            } catch (_: Exception) {
                // Stopping immediately after start can throw RuntimeException; clean up file below.
                runCatching { if (file != null && file.exists()) file.delete() }
                releaseSafely()
                outputFile = null
                isRecording = false
                isPaused = false
                return null
            }
        }
        releaseSafely()
        outputFile = null
        isRecording = false
        isPaused = false
        return if (file != null && file.exists() && file.length() > 0L) file else null
    }

    @Synchronized
    fun cancelAndDelete() {
        val file = outputFile
        if (isRecording) {
            runCatching { recorder?.stop() }
        }
        releaseSafely()
        runCatching { if (file != null && file.exists()) file.delete() }
        outputFile = null
        isRecording = false
        isPaused = false
    }

    private fun releaseSafely() {
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
    }
}
