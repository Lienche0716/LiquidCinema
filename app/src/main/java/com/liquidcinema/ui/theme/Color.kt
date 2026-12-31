package com.liquidcinema.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Semantic palette tokens for Deep Sea and Twilight cinema themes.
 * Text colors over content scrims are calibrated to meet WCAG AA contrast ratios.
 */
@Immutable
data class LiquidCinemaPalette(
    val canvasBase: Color,
    val canvasElevated: Color,
    val contentScrim: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val accentOnColor: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val glassSurfaceTint: Color,
    val glassSurfaceSelectedTint: Color,
    val glassFallbackSurface: Color,
    val glassOpaqueSurface: Color,
    val glassBorderHighlight: Color,
    val glassBorderSubtle: Color,
    val ambientGlowTop: Color,
    val ambientGlowBottom: Color,
    val statusSuccess: Color,
    val statusWarning: Color,
    val statusError: Color
)

val DeepSeaPalette = LiquidCinemaPalette(
    canvasBase = Color(0xFF040914),
    canvasElevated = Color(0xFF0A1526),
    contentScrim = Color(0xBF050B16), // 75% opaque deep abyss scrim for high readability
    accentPrimary = Color(0xFF38BDF8),
    accentSecondary = Color(0xFF22D3EE),
    accentOnColor = Color(0xFF02111E),
    textPrimary = Color(0xFFF4F8FF),   // >15:1 contrast over canvasBase
    textSecondary = Color(0xFFB5C7DF), // >9:1 contrast over canvasBase
    textTertiary = Color(0xFF7D95B3),  // >5.2:1 contrast over canvasBase
    glassSurfaceTint = Color(0x4A0B1B30),
    glassSurfaceSelectedTint = Color(0x5238BDF8),
    glassFallbackSurface = Color(0xCC0D1C31),
    glassOpaqueSurface = Color(0xFF102036),
    glassBorderHighlight = Color(0x99E0F2FE),
    glassBorderSubtle = Color(0x4094C5E8),
    ambientGlowTop = Color(0xFF0E3A64),
    ambientGlowBottom = Color(0xFF071B34),
    statusSuccess = Color(0xFF34D399),
    statusWarning = Color(0xFFFBBF24),
    statusError = Color(0xFFFB7185)
)

val TwilightPalette = LiquidCinemaPalette(
    canvasBase = Color(0xFF0B0713),
    canvasElevated = Color(0xFF181026),
    contentScrim = Color(0xC20C0815), // 76% opaque velvet twilight scrim
    accentPrimary = Color(0xFFF59E0B),
    accentSecondary = Color(0xFFFB7185),
    accentOnColor = Color(0xFF1B0E02),
    textPrimary = Color(0xFFFAF6FF),
    textSecondary = Color(0xFFCBBFD9),
    textTertiary = Color(0xFF9484A8),
    glassSurfaceTint = Color(0x4F201433),
    glassSurfaceSelectedTint = Color(0x52F59E0B),
    glassFallbackSurface = Color(0xCC1E1430),
    glassOpaqueSurface = Color(0xFF221736),
    glassBorderHighlight = Color(0x99FDE68A),
    glassBorderSubtle = Color(0x40D8B4FE),
    ambientGlowTop = Color(0xFF4C1D4E),
    ambientGlowBottom = Color(0xFF2B1328),
    statusSuccess = Color(0xFF4ADE80),
    statusWarning = Color(0xFFFBBF24),
    statusError = Color(0xFFFB7185)
)
