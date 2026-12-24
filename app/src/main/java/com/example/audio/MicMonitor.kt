package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlin.concurrent.thread
import kotlin.math.sqrt

/**
 * Monitors ambient microphone RMS level on a background thread.
 * Automatically returns zero if permission is denied or microphone is disabled.
 */
class MicMonitor(private val context: Context) {
    @Volatile
    private var running = false

    @Volatile
    var rawLevel: Float = 0f
        private set

    @Volatile
    var isAvailable: Boolean = false
        private set

    private var worker: Thread? = null

    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (running || !hasPermission()) return
        val sampleRate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) {
            isAvailable = false
            return
        }
        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf.coerceAtLeast(2048),
            )
        } catch (_: Exception) {
            isAvailable = false
            return
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            isAvailable = false
            return
        }

        running = true
        isAvailable = true
        worker = thread(name = "LaTorreMic", isDaemon = true) {
            val buffer = ShortArray(1024)
            var smoothed = 0f
            try {
                recorder.startRecording()
                while (running) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sum = 0.0
                        for (i in 0 until read) {
                            val norm = buffer[i] / 32768.0
                            sum += norm * norm
                        }
                        val rms = sqrt(sum / read).toFloat()
                        // Map typical breathing (0.008–0.04) and sharp noises (>0.09) nicely to 0..1
                        val boosted = (rms * 11f).coerceIn(0f, 1f)
                        smoothed = if (boosted > smoothed) {
                            smoothed * 0.45f + boosted * 0.55f
                        } else {
                            smoothed * 0.85f + boosted * 0.15f
                        }
                        rawLevel = smoothed
                    }
                }
            } catch (_: Exception) {
                isAvailable = false
            } finally {
                try {
                    recorder.stop()
                } catch (_: Exception) {
                }
                recorder.release()
                rawLevel = 0f
                running = false
            }
        }
    }

    fun stop() {
        running = false
        rawLevel = 0f
        worker = null
    }
}
