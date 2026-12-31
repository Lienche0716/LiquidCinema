package com.liquidcinema.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager

/**
 * Utility driving left-side window brightness and right-side media stream volume gestures.
 */
object BrightnessVolumeHelper {

    fun getCurrentBrightness(activity: Activity): Float {
        val raw = activity.window.attributes.screenBrightness
        return if (raw in 0f..1f) raw else 0.5f
    }

    fun setBrightness(activity: Activity, fraction: Float): Float {
        val clamped = fraction.coerceIn(0.02f, 1f)
        val lp = activity.window.attributes
        lp.screenBrightness = clamped
        activity.window.attributes = lp
        return clamped
    }

    fun getCurrentVolumeFraction(context: Context): Float {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0.5f
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (current.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    }

    fun setVolumeFraction(context: Context, fraction: Float): Float {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return fraction
        val clamped = fraction.coerceIn(0f, 1f)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (clamped * max).toInt().coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        return target.toFloat() / max.toFloat()
    }
}
