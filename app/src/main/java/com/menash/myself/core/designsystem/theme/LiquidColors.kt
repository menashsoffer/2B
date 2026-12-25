package com.menash.myself.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/** Colours only the liquid itself uses. Everything around it takes the [Palette] roles. */
object LiquidColors {
    val bottom = Color(0xFF0B7C86)
    /** The light that runs along a level bar. */
    val shine = Color(0x47FFFFFF)

    /** Shades of a worked day in the hours calendar: above the target, on its way, and a short day. */
    val dayFull = Color(0xFF176E69)
    val dayPart = Color(0xFF14534F)
    val dayLittle = Color(0xFF183B3B)
}
