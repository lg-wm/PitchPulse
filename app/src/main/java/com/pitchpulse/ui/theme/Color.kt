package com.pitchpulse.ui.theme

import androidx.compose.ui.graphics.Color

// Pure OLED Black & Cool Universal Ambient Glows (One UI / ColorOS / OxygenOS / HyperOS friendly)
val OledBlack = Color(0xFF000000)
val AmbientSlateBlue = Color(0xFF1A3A6E)   // ~28% alpha deep slate blue glow
val AmbientIndigoTeal = Color(0xFF1E2E4A)  // ~20% alpha soft indigo / cool teal glow

// Flat 2D Single-Color Milky Frosted Glass Card Surface (no two-tone top/bottom gradient)
val GlassCardFillDark = Color(0xFF0E131B).copy(alpha = 0.35f)
val GlassCardFrostedTintDark = Color.White.copy(alpha = 0.08f)
val GlassCardSubtleFillDark = Color(0xFF0E131B).copy(alpha = 0.26f)
val GlassCardBorderDark = Color.White.copy(alpha = 0.22f)
val GlassChipFillDark = Color(0xFF0E131B).copy(alpha = 0.30f)
val GlassChromeFillDark = Color(0xFF10141A).copy(alpha = 0.28f) // Ultra-translucent floating bar glass (UNTOUCHED)

val GlassCardFillLight = Color.White.copy(alpha = 0.72f)
val GlassCardBorderLight = Color.Black.copy(alpha = 0.08f)
val GlassChipFillLight = Color.White.copy(alpha = 0.65f)
val GlassChromeFillLight = Color(0xFFF4F7FB).copy(alpha = 0.65f)

// Crisp Specular Top-Edge Border Highlight for floating chrome bars (UNTOUCHED)
val GlassBorderTopDark = Color.White.copy(alpha = 0.35f)
val GlassBorderMidDark = Color.White.copy(alpha = 0.14f)
val GlassBorderBottomDark = Color.White.copy(alpha = 0.06f)

val GlassBorderTopLight = Color.White.copy(alpha = 0.85f)
val GlassBorderBottomLight = Color.Black.copy(alpha = 0.08f)

// Specular top sheen for floating chrome bars (UNTOUCHED)
val GlassSheenTop = Color.White.copy(alpha = 0.10f)
val GlassSheenBottom = Color.White.copy(alpha = 0.01f)

// High-Contrast Universal Text Hierarchy
val TextPrimaryDark = Color(0xFFFFFFFF)
val TextSecondaryDark = Color(0xFF9CA3AF)
val TextPrimaryLight = Color(0xFF0F172A)
val TextSecondaryLight = Color(0xFF475569)

// Crisp Cobalt / One UI Blue Default Accent & Coral Red Live-Only Indicator
val CobaltBlue = Color(0xFF3B82F6)
val CobaltBlueSoft = Color(0xFF60A5FA)
val LiveCoral = Color(0xFFEF4444)
val CardAmber = Color(0xFFF59E0B)
val FormWin = Color(0xFF22C55E) // Used strictly inside tiny W form badges

// Pitch grass (used exclusively inside FootballPitchLineup canvas)
val PitchGreenDark = Color(0xFF0F3D24)
val PitchGreenLight = Color(0xFF14532D)

// Compatibility aliases mapped to the default Cobalt system (dynamic accent flows through MaterialTheme/LocalAccentColor)
val AccentPrimary = CobaltBlue
val PitchGreen = CobaltBlue
val LiveRed = LiveCoral
val InfoBlue = CobaltBlueSoft
val SlateBg = OledBlack
val SlateSurface = Color(0xFF0E131B)
val SlateSurfaceHigh = Color(0xFF161E2B)
val SlateBorder = Color.White.copy(alpha = 0.14f)

// Light Mode
val LightBg = Color(0xFFEEF2F7)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceHigh = Color(0xFFE3E9F2)
val LightBorder = Color(0xFFCBD5E1)

enum class AccentPreset(
    val key: String,
    val label: String,
    val primaryHex: Long,
    val softHex: Long,
    val glowPrimaryHex: Long,
    val glowSecondaryHex: Long,
    val onPrimaryDark: Boolean = false,
) {
    COBALT("cobalt", "Cobalt", 0xFF3B82F6, 0xFF60A5FA, 0xFF1A3A6E, 0xFF1E2E4A),
    EMERALD("emerald", "Emerald", 0xFF10B981, 0xFF34D399, 0xFF065F46, 0xFF0F3D3E),
    CRIMSON("crimson", "Crimson", 0xFFEF4444, 0xFFF87171, 0xFF7F1D1D, 0xFF4C1D24),
    VIOLET("violet", "Violet", 0xFF8B5CF6, 0xFFA78BFA, 0xFF4C1D95, 0xFF2E1A5E),
    AMBER("amber", "Amber", 0xFFF59E0B, 0xFFFBBF24, 0xFF78350F, 0xFF45230A, onPrimaryDark = true),
    SILVER("silver", "Silver", 0xFFE5E7EB, 0xFFF3F4F6, 0xFF374151, 0xFF1F2937, onPrimaryDark = true),
    ;

    val primary: Color get() = Color(primaryHex)
    val soft: Color get() = Color(softHex)
    val glowPrimary: Color get() = Color(glowPrimaryHex)
    val glowSecondary: Color get() = Color(glowSecondaryHex)
    val onPrimary: Color get() = if (onPrimaryDark) Color(0xFF0F172A) else Color.White

    companion object {
        fun fromKey(key: String?): AccentPreset =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: COBALT
    }
}
