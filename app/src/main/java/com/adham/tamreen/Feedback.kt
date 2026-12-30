package com.adham.tamreen

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** rest-timer feedback: system alarm tone + a short buzz, both switchable in settings */
object Feedback {

    private var ring: android.media.MediaPlayer? = null

    fun restOver(ctx: Context, sound: Boolean, vibrate: Boolean) {
        if (vibrate) buzz(ctx, longArrayOf(0, 120, 90, 120, 90, 260))
        if (!sound) return
        stop(ctx)
        var t: android.media.MediaPlayer? = null
        try {
            val uri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM)
                ?: android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
            val p = android.media.MediaPlayer()
            t = p
            p.setDataSource(ctx, uri)
            p.setVolume(1f, 1f)
            p.setOnCompletionListener { it.release(); if (ring === it) ring = null }
            p.setOnErrorListener { m, _, _ -> runCatching { m.release() }; if (ring === m) ring = null; true }
            p.prepare()
            p.start()
            ring = p
        } catch (e: Exception) {
            t?.let { runCatching { it.release() } }
            ring = null
            try {
                android.media.RingtoneManager.getRingtone(ctx,
                    android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
                )?.play()
            } catch (e2: Exception) {}
        }
    }

    /** the «اسكت» button: cuts the alarm tone and the buzz off right away */
    fun stop(ctx: Context) {
        ring?.let { runCatching { it.stop() }; runCatching { it.release() } }
        ring = null
        try { vibrator(ctx)?.cancel() } catch (e: Exception) {}
    }

    fun tap(ctx: Context, vibrate: Boolean) {
        if (vibrate) buzz(ctx, longArrayOf(0, 35))
    }

    private fun vibrator(ctx: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= 31)
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        else @Suppress("DEPRECATION") ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator

    private fun buzz(ctx: Context, pattern: LongArray) {
        try {
            val v = vibrator(ctx) ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= 26) {
                val scaled = LongArray(pattern.size) { pattern[it] }
                v.vibrate(VibrationEffect.createWaveform(scaled, -1))
            } else {
                @Suppress("DEPRECATION") v.vibrate(pattern, -1)
            }
        } catch (e: Exception) {}
    }
}
