package com.liquidcinema.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.liquidcinema.domain.model.AppThemeMode

val LocalLiquidPalette = staticCompositionLocalOf { DeepSeaPalette }
val LocalLiquidGlassPolicy = staticCompositionLocalOf { LiquidGlassPolicy() }

@Composable
fun LiquidCinemaTheme(
    themeMode: AppThemeMode = AppThemeMode.DEEP_SEA,
    forceOpaqueFallback: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = when (themeMode) {
        AppThemeMode.DEEP_SEA -> DeepSeaPalette
        AppThemeMode.TWILIGHT -> TwilightPalette
    }
    val policy = rememberLiquidGlassPolicy(forceOpaqueFallback = forceOpaqueFallback)

    val colorScheme = darkColorScheme(
        primary = palette.accentPrimary,
        onPrimary = palette.accentOnColor,
        secondary = palette.accentSecondary,
        onSecondary = palette.accentOnColor,
        background = palette.canvasBase,
        onBackground = palette.textPrimary,
        surface = palette.canvasElevated,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.glassOpaqueSurface,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.glassBorderSubtle,
        error = palette.statusError
    )

    CompositionLocalProvider(
        LocalLiquidPalette provides palette,
        LocalLiquidGlassPolicy provides policy
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LiquidCinemaTypography,
            content = content
        )
    }
}
