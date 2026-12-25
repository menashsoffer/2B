package com.menash.myself.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * Colour roles. Names describe the job, not the hue.
 * A new palette is another [PaletteFamily]. [ActivePalette] is the only line that selects it.
 */
data class Palette(
    val background: Color,
    val card: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentStrong: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val successSoft: Color,
    val warningSoft: Color,
    val mint: Color,
    val mintSoft: Color,
)

data class PaletteFamily(
    val light: Palette,
    val dark: Palette,
)

private val LiquidDark = Palette(
    background = Color(0xFF090C10),
    card = Color(0xFF191C22),
    cardBorder = Color(0xFF2B3038),
    textPrimary = Color(0xFFF2F3F5),
    textSecondary = Color(0xFFA3A9B4),
    accent = Color(0xFF5CF2E3),
    accentStrong = Color(0xFF7DFBEF),
    accentSoft = Color(0xFF123236),
    onAccent = Color(0xFF06262A),
    success = Color(0xFF9CE8B4),
    warning = Color(0xFFFFC08A),
    danger = Color(0xFFFF9DA8),
    successSoft = Color(0xFF16302A),
    warningSoft = Color(0xFF35271B),
    mint = Color(0xFF9CE8D0),
    mintSoft = Color(0xFF14302B),
)

/** "נוזל": dark by design, so it looks the same whatever the phone is set to. */
val Liquid = PaletteFamily(light = LiquidDark, dark = LiquidDark)

val ActivePalette: PaletteFamily = Liquid
