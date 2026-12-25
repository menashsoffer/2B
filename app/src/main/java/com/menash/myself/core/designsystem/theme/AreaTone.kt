package com.menash.myself.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * One colour per area of life, the same on its tile, its icon and its bars, so a screen is recognised before it
 * is read. Text never takes these colours. Adjacent parts of one split use [color], [mid] and [low].
 */
enum class AreaTone(val color: Color, val mid: Color, val low: Color) {
    /** Money that comes and goes, and work hours. */
    Teal(Color(0xFF35D6C8), Color(0xFF2A9A92), Color(0xFF1F6864)),
    /** Learning, maaser, and anything that waits for attention. */
    Amber(Color(0xFFF0B24A), Color(0xFFB08238), Color(0xFF6B5633)),
    /** Investments. */
    Violet(Color(0xFFA79DF2), Color(0xFF7D74BE), Color(0xFF57508F)),
    /** Insurance. */
    Pink(Color(0xFFF08DB0), Color(0xFFB9607F), Color(0xFF8A4560)),
    /** Car and pension. */
    Blue(Color(0xFF7CB2F5), Color(0xFF5580B5), Color(0xFF3E5F8A)),
    /** Goals. */
    Green(Color(0xFF9CE8B4), Color(0xFF6BA880), Color(0xFF456B53));

    /** The shade of part [index] of a split; it repeats the last one rather than invent a colour. */
    fun shade(index: Int): Color = when (index) {
        0 -> color
        1 -> mid
        else -> low
    }
}
