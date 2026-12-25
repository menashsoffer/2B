package com.menash.myself.core.export

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.importer.Cell
import com.menash.myself.feature.money.importer.readWorkbook
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.util.zip.ZipInputStream

class XlsxWriterTest {

    @Test
    fun zipPackageHasRequiredPartsAndNoSharedStrings() {
        val bytes = writeXlsx(listOf(sheet("גיליון", listOf("שם"), listOf(listOf(ExportCell.Text("דנה"))))))
        val parts = unzip(bytes)
        assertEquals(
            listOf(
                "[Content_Types].xml",
                "_rels/.rels",
                "xl/workbook.xml",
                "xl/_rels/workbook.xml.rels",
                "xl/styles.xml",
                "xl/worksheets/sheet1.xml",
            ),
            parts.keys.toList(),
        )
        assertTrue(parts.getValue("xl/styles.xml").contains("fonts count=\"2\""))
        assertTrue(parts.getValue("xl/styles.xml").contains("fills count=\"2\""))
        assertTrue(parts.getValue("xl/styles.xml").contains("borders count=\"1\""))
        assertTrue(parts.getValue("xl/styles.xml").contains("cellXfs count=\"5\""))
        assertEquals("דנה", text(readWorkbook(bytes).sheets.single().cell(1, 0)))
    }

    @Test
    fun textIsInlineStringAndKeepsFormulaLookalikesAndSpaces() {
        val bytes = writeXlsx(
            listOf(sheet("טקסט", listOf("ערך"), listOf(listOf(ExportCell.Text("=1+1")), listOf(ExportCell.Text("  דנה  "))))),
        )
        val xml = unzip(bytes).getValue("xl/worksheets/sheet1.xml")
        assertTrue(xml.contains("t=\"inlineStr\""))
        assertTrue(xml.contains("xml:space=\"preserve\""))
        assertFalse(xml.contains("<f>"))
        assertEquals("=1+1", text(readWorkbook(bytes).sheets.single().cell(1, 0)))
        assertEquals("  דנה  ", text(readWorkbook(bytes).sheets.single().cell(2, 0)))
    }

    @Test
    fun xmlEscapesAndDropsForbiddenCharsWhileKeepingHebrewEmojiAndBreaks() {
        val emoji = "😀"
        val raw = "דנה & <גיליון> \"x\" 'y'\nשורה$emoji\u0001\uFFFE\uFFFF" + "\uD800"
        val bytes = writeXlsx(listOf(sheet("תווים", listOf("תוכן"), listOf(listOf(ExportCell.Text(raw))))))
        val xml = unzip(bytes).getValue("xl/worksheets/sheet1.xml")
        assertTrue(xml.contains("דנה &amp; &lt;גיליון&gt; &quot;x&quot; &apos;y&apos;"))
        assertFalse(xml.contains("\u0001"))
        assertFalse(xml.contains("\uFFFE"))
        val read = text(readWorkbook(bytes).sheets.single().cell(1, 0))
        assertEquals("דנה & <גיליון> \"x\" 'y'\nשורה$emoji", read)
    }

    @Test
    fun sheetsAreRightToLeftWithBoldFrozenHeaderAndClampedWidths() {
        val long = "א".repeat(60)
        val bytes = writeXlsx(
            listOf(
                sheet(
                    "כיוון",
                    listOf("קצר", "ארוך"),
                    listOf(listOf(ExportCell.Text("דנה"), ExportCell.Text(long))),
                ),
            ),
        )
        val xml = unzip(bytes).getValue("xl/worksheets/sheet1.xml")
        val styles = unzip(bytes).getValue("xl/styles.xml")
        assertTrue(xml.contains("rightToLeft=\"1\""))
        assertTrue(xml.contains("ySplit=\"1\""))
        assertTrue(xml.contains("topLeftCell=\"A2\""))
        assertTrue(xml.contains("state=\"frozen\""))
        assertTrue(xml.contains("s=\"1\""))
        assertTrue(styles.contains("<b/>"))
        assertTrue(xml.contains("width=\"8\""))
        assertTrue(xml.contains("width=\"50\""))
    }

    @Test
    fun sheetNamesAreSanitizedTruncatedAndMadeUnique() {
        val long = "א".repeat(40)
        val spaced = "ב".repeat(30) + " " + "ג".repeat(9)
        val bytes = writeXlsx(
            listOf(
                sheet("דוח:שנתי/1", listOf("א"), emptyList()),
                sheet("דוח:שנתי/1", listOf("א"), emptyList()),
                sheet("דוח:שנתי/1", listOf("א"), emptyList()),
                sheet("?*[]", listOf("א"), emptyList()),
                sheet(long, listOf("א"), emptyList()),
                sheet(long, listOf("א"), emptyList()),
                sheet("Sales", listOf("א"), emptyList()),
                sheet("sales", listOf("א"), emptyList()),
                sheet(spaced, listOf("א"), emptyList()),
                sheet(spaced, listOf("א"), emptyList()),
                sheet("'דנה'", listOf("א"), emptyList()),
                sheet("''", listOf("א"), emptyList()),
                sheet("'  '", listOf("א"), emptyList()),
            ),
        )
        val names = readWorkbook(bytes).sheets.map { it.name }
        assertEquals("דוח שנתי 1", names[0])
        assertEquals("דוח שנתי 1 (2)", names[1])
        assertEquals("דוח שנתי 1 (3)", names[2])
        assertEquals("גיליון", names[3])
        assertEquals(31, names[4].length)
        assertTrue(names[5].endsWith(" (2)"))
        assertEquals(31, names[5].length)
        assertEquals("Sales", names[6])
        assertEquals("sales (2)", names[7])
        assertEquals("ב".repeat(30), names[8])
        assertFalse(names[8].endsWith(" "))
        assertEquals("ב".repeat(27) + " (2)", names[9])
        assertFalse(names[9].contains("  "))
        assertEquals(31, names[9].length)
        assertEquals("דנה", names[10])
        assertEquals("גיליון (2)", names[11])
        assertEquals("גיליון (3)", names[12])
        names.forEach { name ->
            assertFalse(name.startsWith("'") || name.endsWith("'") || name.startsWith(" ") || name.endsWith(" "))
        }
        assertEquals(names.size, names.map { it.lowercase() }.toSet().size)
        val workbook = unzip(bytes).getValue("xl/workbook.xml")
        assertTrue(workbook.contains("name=\"דוח שנתי 1\""))
    }

    @Test
    fun sheetNamesDropInvalidXmlWhitespaceAndKeepSurrogatePairs() {
        val emoji = "😀"
        val straddling = "א".repeat(30) + emoji + "ב"
        val longEmoji = emoji + "א".repeat(40)
        val bytes = writeXlsx(
            listOf(
                sheet("A\u0001", listOf("א"), emptyList()),
                sheet("A", listOf("א"), emptyList()),
                sheet("A\tB", listOf("א"), emptyList()),
                sheet("C\nD", listOf("א"), emptyList()),
                sheet("E\rF", listOf("א"), emptyList()),
                sheet(straddling, listOf("א"), emptyList()),
                sheet(longEmoji, listOf("א"), emptyList()),
                sheet(longEmoji, listOf("א"), emptyList()),
            ),
        )
        val names = readWorkbook(bytes).sheets.map { it.name }
        assertEquals("A", names[0])
        assertEquals("A (2)", names[1])
        assertEquals("A B", names[2])
        assertEquals("C D", names[3])
        assertEquals("E F", names[4])
        assertEquals("א".repeat(30), names[5])
        assertFalse(hasLoneSurrogate(names[5]))
        assertFalse(hasLoneSurrogate(names[6]))
        assertFalse(hasLoneSurrogate(names[7]))
        assertTrue(names[7].endsWith(" (2)"))
        assertTrue(names[6].length <= 31)
        assertTrue(names[7].length <= 31)
        val workbook = unzip(bytes).getValue("xl/workbook.xml")
        assertTrue(workbook.contains("name=\"A\""))
        assertTrue(workbook.contains("name=\"A (2)\""))
        assertFalse(workbook.contains("\u0001"))
    }

    @Test
    fun sheetNamesStayWithinExcelUtf16Limit() {
        val emoji = "😀"
        val cases = listOf("q".repeat(30) + emoji, emoji.repeat(20), emoji.repeat(16), emoji.repeat(16))
        val names = readWorkbook(writeXlsx(cases.map { sheet(it, listOf("א"), emptyList()) })).sheets.map { it.name }
        names.forEach { name ->
            assertTrue(name.length <= 31)
            assertFalse(hasLoneSurrogate(name))
        }
        assertEquals(names.size, names.map { it.lowercase() }.toSet().size)
        assertTrue(names[2].contains(" (") && names[3].endsWith(" (3)"))
    }

    @Test
    fun amountsComeFromAgorotWithoutExponentAndUseShekelFormat() {
        val bytes = writeXlsx(
            listOf(
                sheet(
                    "סכומים",
                    listOf("סכום", "מספר"),
                    listOf(
                        listOf(ExportCell.Amount(Money(123456)), ExportCell.Number(BigDecimal("1E+3"))),
                        listOf(ExportCell.Amount(Money(-50)), ExportCell.Number(BigDecimal("0.10"))),
                    ),
                ),
            ),
        )
        val xml = unzip(bytes).getValue("xl/worksheets/sheet1.xml")
        val styles = unzip(bytes).getValue("xl/styles.xml")
        assertTrue(xml.contains("<v>1234.56</v>"))
        assertTrue(xml.contains("<v>-0.50</v>"))
        assertTrue(xml.contains("<v>1000</v>"))
        assertFalse(xml.contains("E+"))
        assertFalse(xml.contains("e+"))
        assertTrue(styles.contains("#,##0.00 &quot;₪&quot;"))
        assertEquals(1234.56, number(readWorkbook(bytes).sheets.single().cell(1, 0)), 0.0)
        assertEquals(-0.5, number(readWorkbook(bytes).sheets.single().cell(2, 0)), 0.0)
    }

    @Test
    fun emptySheetListThrowsAndHeaderOnlySheetKeepsHeader() {
        assertThrows(IllegalArgumentException::class.java) { writeXlsx(emptyList()) }
        val bytes = writeXlsx(listOf(sheet("ריק", listOf("שם", "סכום"), emptyList())))
        val book = readWorkbook(bytes).sheets.single()
        assertEquals("שם", text(book.cell(0, 0)))
        assertEquals("סכום", text(book.cell(0, 1)))
        assertEquals(1, book.rows.size)
        val empty = writeXlsx(listOf(sheet("ריק", emptyList(), emptyList())))
        val emptyXml = unzip(empty).getValue("xl/worksheets/sheet1.xml")
        assertFalse(emptyXml.contains("<cols"))
        assertFalse(emptyXml.contains("<row"))
        assertTrue(emptyXml.contains("<sheetData></sheetData>"))
    }

    @Test
    fun sameInputProducesSameBytesAndFixedZipTimes() {
        val sheets = listOf(sheet("קבוע", listOf("שם"), listOf(listOf(ExportCell.Text("דנה")))))
        val first = writeXlsx(sheets)
        val second = writeXlsx(sheets)
        assertArrayEquals(first, second)
        ZipInputStream(ByteArrayInputStream(first)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                assertEquals(315532800000L, entry.time)
            }
        }
    }

    @Test
    fun datesAreExcelSerialsAndDurationsAreDayFractions() {
        val date = LocalDate.of(2026, 12, 25)
        val bytes = writeXlsx(
            listOf(
                sheet(
                    "זמן",
                    listOf("תאריך", "משך"),
                    listOf(listOf(ExportCell.Date(date), ExportCell.Duration(1500))),
                ),
            ),
        )
        val xml = unzip(bytes).getValue("xl/worksheets/sheet1.xml")
        val styles = unzip(bytes).getValue("xl/styles.xml")
        val serial = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.of(1899, 12, 30), date)
        assertTrue(xml.contains("<v>$serial</v>"))
        assertTrue(xml.contains("<v>1.0416666667</v>"))
        assertTrue(styles.contains("dd.mm.yyyy"))
        assertTrue(styles.contains("[h]:mm"))
        assertEquals(serial.toDouble(), number(readWorkbook(bytes).sheets.single().cell(1, 0)), 0.0)
        assertThrows(IllegalArgumentException::class.java) {
            writeXlsx(listOf(sheet("זמן", listOf("משך"), listOf(listOf(ExportCell.Duration(-1))))))
        }
    }

    private fun sheet(name: String, header: List<String>, rows: List<List<ExportCell?>>) =
        ExportSheet(name, header, rows)
    private fun text(cell: Cell?) = (cell as Cell.Text).value
    private fun number(cell: Cell?) = (cell as Cell.Number).value

    private fun hasLoneSurrogate(text: String): Boolean {
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch.isHighSurrogate() -> {
                    if (i + 1 >= text.length || !text[i + 1].isLowSurrogate()) return true
                    i += 2
                }
                ch.isLowSurrogate() -> return true
                else -> i++
            }
        }
        return false
    }

    private fun unzip(bytes: ByteArray): LinkedHashMap<String, String> {
        val parts = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                parts[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        return parts
    }
}
