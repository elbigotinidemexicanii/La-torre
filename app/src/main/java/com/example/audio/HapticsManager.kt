package com.example.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class HapticsManager(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    @Volatile
    var enabled: Boolean = true

    fun heartbeat(intensity: Float) {
        if (!enabled || vibrator?.hasVibrator() != true) return
        val amp = (intensity.coerceIn(0.15f, 1f) * 200f).toInt().coerceIn(30, 255)
        val softer = (amp * 0.55f).toInt().coerceIn(20, 200)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = VibrationEffect.createWaveform(
                longArrayOf(0L, 42L, 95L, 32L),
                intArrayOf(0, amp, 0, softer),
                -1,
            )
            vibrator.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(longArrayOf(0L, 42L, 95L, 32L), -1)
        }
    }

    fun knockThud() {
        if (!enabled || vibrator?.hasVibrator() != true) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(55L, 210))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(55L)
        }
    }

    fun subtleTick() {
        if (!enabled || vibrator?.hasVibrator() != true) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(22L, 90))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(22L)
        }
    }

    fun alertPulse() {
        if (!enabled || vibrator?.hasVibrator() != true) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = VibrationEffect.createWaveform(
                longArrayOf(0L, 90L, 60L, 120L),
                intArrayOf(0, 220, 0, 255),
                -1,
            )
            vibrator.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(220L)
        }
    }
}
