package com.menash.myself.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.menash.myself.core.designsystem.theme.ActivePalette
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Liquid
import com.menash.myself.core.designsystem.theme.LiquidColors
import com.menash.myself.core.designsystem.theme.Palette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class PaletteGuardTest {

    @Test
    fun activePalette_isChosenOnOneLine() {
        assertSame(Liquid, ActivePalette)
        // Dark by design, whatever the phone is set to.
        assertPalette(ActivePalette.light, liquidHex)
        assertPalette(ActivePalette.dark, liquidHex)
    }

    @Test
    fun statusColours_meetWcagAaOnCard() {
        assertContrastAtLeast(ActivePalette.light.success, ActivePalette.light.card, 4.5)
        assertContrastAtLeast(ActivePalette.light.warning, ActivePalette.light.card, 4.5)
        assertContrastAtLeast(ActivePalette.light.danger, ActivePalette.light.card, 4.5)
        assertContrastAtLeast(ActivePalette.dark.success, ActivePalette.dark.card, 4.5)
        assertContrastAtLeast(ActivePalette.dark.warning, ActivePalette.dark.card, 4.5)
        assertContrastAtLeast(ActivePalette.dark.danger, ActivePalette.dark.card, 4.5)
    }

    /** An area's colour marks bars and icons, so it needs the 3:1 of graphics on the card. */
    @Test
    fun areaColours_standOutOnTheCard() {
        AreaTone.entries.forEach { assertContrastAtLeast(it.color, ActivePalette.dark.card, 3.0) }
    }

    /** The calendar writes light text on every shade of a worked day. */
    @Test
    fun calendarShades_carryLightText() {
        listOf(LiquidColors.dayFull, LiquidColors.dayPart, LiquidColors.dayLittle)
            .forEach { assertContrastAtLeast(ActivePalette.dark.textPrimary, it, 4.5) }
    }

    @Test
    fun noNewHardCodedColoursOutsideTheme() {
        assertAllowList(colorAllowList) { text -> "Color(0x" in text }
    }

    @Test
    fun noLegacyChromeOutsideAllowList() {
        val pattern = Regex(
            """Color\.White\b|Color\.Black\b|Color\.Gray\b|Color\.LightGray\b|TopAppBar\(|containerColor = MaterialTheme\.colorScheme\.primary\b"""
        )
        assertAllowList(legacyChromeAllowList) { text -> pattern.containsMatchIn(text) }
    }

    @Test
    fun noNewRawSpOutsideTheme() {
        val pattern = Regex("""(?<![A-Za-z0-9_])\d+(?:\.\d+)?\.sp\b""")
        assertAllowList(fontSizeAllowList) { text -> pattern.containsMatchIn(text) }
    }

    private fun assertPalette(palette: Palette, expected: Map<String, Int>) {
        val actual = mapOf(
            "background" to palette.background.toArgb(),
            "card" to palette.card.toArgb(),
            "cardBorder" to palette.cardBorder.toArgb(),
            "textPrimary" to palette.textPrimary.toArgb(),
            "textSecondary" to palette.textSecondary.toArgb(),
            "accent" to palette.accent.toArgb(),
            "accentStrong" to palette.accentStrong.toArgb(),
            "accentSoft" to palette.accentSoft.toArgb(),
            "onAccent" to palette.onAccent.toArgb(),
            "success" to palette.success.toArgb(),
            "warning" to palette.warning.toArgb(),
            "danger" to palette.danger.toArgb(),
            "successSoft" to palette.successSoft.toArgb(),
            "warningSoft" to palette.warningSoft.toArgb(),
            "mint" to palette.mint.toArgb(),
            "mintSoft" to palette.mintSoft.toArgb(),
        )
        assertEquals(expected, actual)
    }

    private fun assertContrastAtLeast(foreground: Color, background: Color, minimum: Double) {
        val ratio = contrast(foreground, background)
        assertTrue("contrast $ratio was below $minimum", ratio >= minimum)
    }

    private fun contrast(foreground: Color, background: Color): Double {
        val lighter = max(luminance(foreground), luminance(background))
        val darker = min(luminance(foreground), luminance(background))
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun luminance(color: Color): Double {
        fun channel(c: Float): Double {
            return if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    private fun assertAllowList(allowList: Set<String>, matches: (String) -> Boolean) {
        val root = mainSourceRoot()
        val themePrefix = "java/com/menash/myself/core/designsystem/theme/"
        val offenders = mutableListOf<String>()
        val seen = mutableSetOf<String>()
        root.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            val rel = root.toPath().relativize(file.toPath()).toString().replace('\\', '/')
            if (rel.startsWith(themePrefix)) return@forEach
            val text = file.readText()
            if (!matches(text)) return@forEach
            seen += rel
            if (rel !in allowList) offenders += rel
        }
        val stale = allowList - seen
        assertTrue("New hard-coded usage outside the allow-list: $offenders", offenders.isEmpty())
        assertTrue("Allow-list entries with nothing left to allow: $stale", stale.isEmpty())
    }

    private fun mainSourceRoot(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".")
        repeat(6) {
            val current = dir ?: return@repeat
            val appMain = File(current, "app/src/main")
            if (appMain.isDirectory) return appMain
            val moduleMain = File(current, "src/main")
            if (File(moduleMain, "java/com/menash/myself").isDirectory) return moduleMain
            dir = current.parentFile
        }
        error("Could not find app/src/main from ${System.getProperty("user.dir")}")
    }

    private val liquidHex = mapOf(
        "background" to 0xFF0B0E12.toInt(),
        "card" to 0xFF161B21.toInt(),
        "cardBorder" to 0xFF232A32.toInt(),
        "textPrimary" to 0xFFF2F3F5.toInt(),
        "textSecondary" to 0xFFA9B1BC.toInt(),
        "accent" to 0xFF35D6C8.toInt(),
        "accentStrong" to 0xFF7DFBEF.toInt(),
        "accentSoft" to 0xFF123236.toInt(),
        "onAccent" to 0xFF06262A.toInt(),
        "success" to 0xFF9CE8B4.toInt(),
        "warning" to 0xFFF0B24A.toInt(),
        "danger" to 0xFFFF9DA8.toInt(),
        "successSoft" to 0xFF16302A.toInt(),
        "warningSoft" to 0xFF2B2416.toInt(),
        "mint" to 0xFF9CE8D0.toInt(),
        "mintSoft" to 0xFF14302B.toInt(),
    )

    private val colorAllowList = setOf(
        "java/com/menash/myself/feature/household/ui/HouseholdCardComponents.kt",
    )

    private val legacyChromeAllowList = setOf(
        "java/com/menash/myself/core/auth/SignInScreen.kt",
        "java/com/menash/myself/feature/household/ui/HouseholdCardComponents.kt",
        "java/com/menash/myself/feature/household/ui/HouseholdScreen.kt",
        "java/com/menash/myself/feature/settings/ui/SettingsDialog.kt",
    )

    private val fontSizeAllowList = setOf(
        "java/com/menash/myself/core/auth/SignInScreen.kt",
        "java/com/menash/myself/feature/household/ui/HouseholdCardComponents.kt",
        "java/com/menash/myself/feature/settings/ui/SettingsDialog.kt",
    )
}
