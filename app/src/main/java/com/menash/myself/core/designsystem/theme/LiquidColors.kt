package com.menash.myself.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/** Colours only the liquid itself uses. Everything around it takes the [Palette] roles. */
object LiquidColors {
    val vessel = Color(0xFF12161C)
    val vesselBorder = Color(0xFF3A404B)
    val top = Color(0xFF7DFBEF)
    val middle = Color(0xFF35D6C8)
    val bottom = Color(0xFF0B7C86)
    val crest = Color(0xFFDFFFFB)
    val backWave = Color(0x525CF2E3)
    val bubble = Color(0xA6EBFFFD)
    val textInAir = Color(0xFFF2F3F5)
    val textInLiquid = Color(0xFF06262A)
    /** The light that runs along a level bar. */
    val shine = Color(0x47FFFFFF)
    val emptyBar = Color(0xFF232A32)

    /** Shades of a worked day in the hours calendar: above the target, on its way, and a short day. */
    val dayFull = Color(0xFF176E69)
    val dayPart = Color(0xFF14534F)
    val dayLittle = Color(0xFF183B3B)
}
