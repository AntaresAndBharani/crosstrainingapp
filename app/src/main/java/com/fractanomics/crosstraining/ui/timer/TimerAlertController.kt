package com.fractanomics.crosstraining.ui.timer

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Hardware abstraction for workout timer audio beeps and haptic vibrations.
 * Decouples [TimerEngine] from Android framework APIs for deterministic JVM unit testing.
 */
interface TimerAlertController {
    fun playBeep(high: Boolean)
    fun stopTone()
    fun vibrateShort()
    fun vibrateLong()
    fun cancelVibration()
    fun release()
}

/**
 * Default Android implementation backed by [ToneGenerator] and [Vibrator].
 * All hardware calls degrade gracefully via try/catch so audio or haptic faults
 * never interrupt the active timer loop.
 */
class AndroidTimerAlertController(context: Context? = null) : TimerAlertController {

    private var toneGenerator: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 100)
    } catch (_: Exception) {
        null
    }

    private val vibrator: Vibrator? = context?.let { ctx ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    override fun playBeep(high: Boolean) {
        try {
            val type = if (high) ToneGenerator.TONE_CDMA_HIGH_L else ToneGenerator.TONE_PROP_BEEP
            val duration = if (high) 400 else 200
            toneGenerator?.startTone(type, duration)
        } catch (_: Exception) {}
    }

    override fun stopTone() {
        try {
            toneGenerator?.stopTone()
        } catch (_: Exception) {}
    }

    override fun vibrateShort() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(100, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(100)
            }
        } catch (_: Exception) {}
    }

    override fun vibrateLong() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(500)
            }
        } catch (_: Exception) {}
    }

    override fun cancelVibration() {
        try {
            vibrator?.cancel()
        } catch (_: Exception) {}
    }

    override fun release() {
        stopTone()
        cancelVibration()
        try {
            toneGenerator?.release()
        } catch (_: Exception) {}
        toneGenerator = null
    }
}
