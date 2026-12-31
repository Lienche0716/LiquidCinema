package com.liquidcinema.ui.theme

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * Runtime Liquid Glass capability and accessibility degradation policy.
 * Respects system Reduced Motion, High Contrast, Power Save Mode, and Android API level.
 */
@Immutable
data class LiquidGlassPolicy(
    val apiLevel: Int = Build.VERSION.SDK_INT,
    val isReducedMotion: Boolean = false,
    val isHighContrast: Boolean = false,
    val isPowerSaveMode: Boolean = false,
    val forceOpaqueFallback: Boolean = false
) {
    /** True when glass overlays must degrade to solid high-contrast surfaces. */
    val useOpaqueFallback: Boolean
        get() = forceOpaqueFallback || isPowerSaveMode || isHighContrast

    /** True when RenderEffect blur (API 31+) is active and permitted. */
    val supportsLiveBlur: Boolean
        get() = !useOpaqueFallback && apiLevel >= Build.VERSION_CODES.S

    /** True when AGSL SDF lens refraction & chromatic dispersion (API 33+) are active. */
    val supportsAgslLens: Boolean
        get() = !useOpaqueFallback && apiLevel >= Build.VERSION_CODES.TIRAMISU

    /** True when spring bounce and drag distortion animations are allowed. */
    val animationsEnabled: Boolean
        get() = !isReducedMotion && !isPowerSaveMode

    val tierLabel: String
        get() = when {
            useOpaqueFallback -> "高对比/省电降级 (不透明)"
            supportsAgslLens -> "完整液态玻璃 (API $apiLevel AGSL 折射+模糊)"
            supportsLiveBlur -> "动态模糊模式 (API $apiLevel RenderEffect)"
            else -> "经典半透降级 (API $apiLevel 描边高光)"
        }
}

@Composable
fun rememberLiquidGlassPolicy(
    forceOpaqueFallback: Boolean = false
): LiquidGlassPolicy {
    val context = LocalContext.current
    var snapshot by remember(context, forceOpaqueFallback) {
        mutableStateOf(readSystemGlassPolicy(context, forceOpaqueFallback))
    }

    DisposableEffect(context, forceOpaqueFallback) {
        val powerFilter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        val powerReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                snapshot = readSystemGlassPolicy(context, forceOpaqueFallback)
            }
        }
        context.registerReceiver(powerReceiver, powerFilter)

        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                snapshot = readSystemGlassPolicy(context, forceOpaqueFallback)
            }
        }
        val resolver = context.contentResolver
        runCatching {
            resolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false,
                observer
            )
            resolver.registerContentObserver(
                Settings.Secure.getUriFor("high_text_contrast_enabled"),
                false,
                observer
            )
        }

        onDispose {
            runCatching { context.unregisterReceiver(powerReceiver) }
            runCatching { resolver.unregisterContentObserver(observer) }
        }
    }

    return snapshot
}

private fun readSystemGlassPolicy(
    context: Context,
    forceOpaqueFallback: Boolean
): LiquidGlassPolicy {
    val resolver = context.contentResolver
    val animScale = runCatching {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)
    val highContrast = runCatching {
        Settings.Secure.getInt(resolver, "high_text_contrast_enabled", 0) == 1
    }.getOrDefault(false)
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val powerSave = powerManager?.isPowerSaveMode == true

    return LiquidGlassPolicy(
        apiLevel = Build.VERSION.SDK_INT,
        isReducedMotion = animScale == 0f,
        isHighContrast = highContrast,
        isPowerSaveMode = powerSave,
        forceOpaqueFallback = forceOpaqueFallback
    )
}
