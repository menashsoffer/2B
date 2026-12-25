package com.menash.myself.core.export

import com.menash.myself.core.domain.model.Money
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

sealed class ExportCell {
    data class Text(val value: String) : ExportCell()
    data class Number(val value: BigDecimal) : ExportCell()
    /** Shown as an amount in shekels with two decimals. */
    data class Amount(val value: Money) : ExportCell()
    /** Stored as a real Excel date, shown as dd.mm.yyyy. */
    data class Date(val value: LocalDate) : ExportCell()
    /**
     * Stored as a fraction of a day, shown as [h]:mm. Can pass 24 hours; never negative.
     * Negative [minutes] throw [IllegalArgumentException] when the workbook is written.
     */
    data class Duration(val minutes: Int) : ExportCell()
}

/** A null cell is left empty. */
data class ExportSheet(val name: String, val header: List<String>, val rows: List<List<ExportCell?>>)

/**
 * Amounts use the custom format `#,##0.00 "₪"` (numFmt 164): thousands separators, two decimals,
 * and a shekel sign. Dates use `dd.mm.yyyy` (165). Durations use `[h]:mm` (166).
 */
fun writeXlsx(sheets: List<ExportSheet>): ByteArray {
    require(sheets.isNotEmpty()) { "At least one sheet is required" }
    val names = uniqueSheetNames(sheets.map { it.name })
    val parts = linkedMapOf(
        "[Content_Types].xml" to contentTypes(sheets.size),
        "_rels/.rels" to ROOT_RELS,
        "xl/workbook.xml" to workbookXml(names),
        "xl/_rels/workbook.xml.rels" to workbookRels(sheets.size),
        "xl/styles.xml" to STYLES,
    )
    sheets.forEachIndexed { index, sheet ->
        parts["xl/worksheets/sheet${index + 1}.xml"] = worksheetXml(sheet)
    }
    return zipParts(parts)
}

private const val ZIP_TIME_MS = 315532800000L // 1980-01-01, DOS zip epoch
private val EXCEL_EPOCH = LocalDate.of(1899, 12, 30)
private val MINUTES_PER_DAY = BigDecimal(1440)
private val ILLEGAL_SHEET_CHARS = setOf(':', '\\', '/', '?', '*', '[', ']')

private fun zipParts(parts: Map<String, String>): ByteArray {
    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zip ->
        parts.forEach { (name, xml) ->
            val entry = ZipEntry(name)
            entry.time = ZIP_TIME_MS
            zip.putNextEntry(entry)
            zip.write(xml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    }
    return out.toByteArray()
}

private fun uniqueSheetNames(rawNames: List<String>): List<String> {
    val used = mutableSetOf<String>()
    return rawNames.map { raw ->
        val base = baseSheetName(raw)
        var candidate = base
        var n = 2
        while (!used.add(candidate.lowercase())) {
            val suffix = " ($n)"
            val stem = trimSheetEdges(takeUtf16(base, (31 - suffix.length).coerceAtLeast(0))).ifEmpty { "גיליון" }
            candidate = stem + suffix
            n++
        }
        candidate
    }
}

private fun baseSheetName(name: String): String {
    val valid = sanitizeXml(name)
    val spaced = buildString { valid.forEach { append(if (it == '\t' || it == '\n' || it == '\r') ' ' else it) } }
    val replaced = buildString { spaced.forEach { append(if (it in ILLEGAL_SHEET_CHARS) ' ' else it) } }
    val cut = takeUtf16(replaced.trim(), 31)
    return trimSheetEdges(cut).ifEmpty { "גיליון" }
}

/** Excel counts sheet names in UTF-16 units. Never leave a trailing high surrogate. */
private fun takeUtf16(text: String, max: Int): String {
    if (max <= 0) return ""
    if (text.length <= max) return text
    val end = if (text[max - 1].isHighSurrogate()) max - 1 else max
    return text.substring(0, end)
}

/** Drops leading and trailing spaces and apostrophes until the name is stable. */
private fun trimSheetEdges(value: String): String {
    var start = 0
    var end = value.length
    while (start < end && (value[start].isWhitespace() || value[start] == '\'')) start++
    while (end > start && (value[end - 1].isWhitespace() || value[end - 1] == '\'')) end--
    return value.substring(start, end)
}

private fun worksheetXml(sheet: ExportSheet): String {
    val columnCount = maxOf(sheet.header.size, sheet.rows.maxOfOrNull { it.size } ?: 0)
    val widths = IntArray(columnCount) { 8 }
    sheet.header.forEachIndexed { index, title ->
        widths[index] = maxOf(widths[index], displayWidth(sanitizeXml(title)))
    }
    val body = StringBuilder()
    if (sheet.header.isNotEmpty()) body.append(headerRow(sheet.header))
    sheet.rows.forEachIndexed { rowIndex, row ->
        val excelRow = rowIndex + 2
        val cells = StringBuilder()
        row.forEachIndexed { col, cell ->
            if (cell == null) return@forEachIndexed
            cells.append(cellXml(cellRef(col, excelRow), cell))
            widths[col] = maxOf(widths[col], cellWidth(cell))
        }
        if (cells.isNotEmpty()) body.append("<row r=\"$excelRow\">$cells</row>")
    }
    val cols = if (columnCount == 0) {
        ""
    } else {
        val colXml = widths.mapIndexed { index, width ->
            val clamped = width.coerceIn(8, 50)
            "<col min=\"${index + 1}\" max=\"${index + 1}\" width=\"$clamped\" customWidth=\"1\"/>"
        }.joinToString("")
        "<cols>$colXml</cols>"
    }
    return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetViews><sheetView rightToLeft="1" workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>$cols<sheetData>$body</sheetData></worksheet>"""
}

private fun headerRow(header: List<String>): String {
    val cells = header.mapIndexed { col, title -> inlineCell(cellRef(col, 1), title, style = 1) }.joinToString("")
    return "<row r=\"1\">$cells</row>"
}

private fun cellXml(ref: String, cell: ExportCell): String = when (cell) {
    is ExportCell.Text -> inlineCell(ref, cell.value, style = 0)
    is ExportCell.Number -> numberCell(ref, cell.value.toPlainString(), style = 0)
    is ExportCell.Amount -> numberCell(ref, BigDecimal.valueOf(cell.value.agorot, 2).toPlainString(), style = 2)
    is ExportCell.Date -> numberCell(ref, ChronoUnit.DAYS.between(EXCEL_EPOCH, cell.value).toString(), style = 3)
    is ExportCell.Duration -> {
        require(cell.minutes >= 0) { "Duration minutes must not be negative" }
        val fraction = BigDecimal(cell.minutes).divide(MINUTES_PER_DAY, 10, RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString()
        numberCell(ref, fraction, style = 4)
    }
}

private fun inlineCell(ref: String, raw: String, style: Int): String {
    val text = escapeXml(sanitizeXml(raw))
    return "<c r=\"$ref\" t=\"inlineStr\" s=\"$style\"><is><t xml:space=\"preserve\">$text</t></is></c>"
}

private fun numberCell(ref: String, plain: String, style: Int) =
    "<c r=\"$ref\" s=\"$style\"><v>$plain</v></c>"

private fun cellWidth(cell: ExportCell): Int = when (cell) {
    is ExportCell.Text -> displayWidth(sanitizeXml(cell.value))
    is ExportCell.Number -> displayWidth(cell.value.toPlainString())
    is ExportCell.Amount -> displayWidth(amountDisplay(cell.value))
    is ExportCell.Date -> 10
    is ExportCell.Duration -> displayWidth(durationDisplay(cell.minutes))
}

private fun amountDisplay(money: Money): String {
    val plain = BigDecimal.valueOf(money.agorot, 2).toPlainString()
    val negative = plain.startsWith("-")
    val digits = if (negative) plain.drop(1) else plain
    val whole = digits.substringBefore('.')
    val grouped = whole.reversed().chunked(3).joinToString(",").reversed()
    return (if (negative) "-" else "") + grouped + digits.substring(whole.length) + " ₪"
}

private fun durationDisplay(minutes: Int): String {
    val hours = minutes / 60
    val mins = minutes % 60
    return "$hours:${mins.toString().padStart(2, '0')}"
}

private fun displayWidth(text: String) = text.codePointCount(0, text.length)

private fun cellRef(col: Int, row: Int): String {
    var n = col + 1
    val letters = StringBuilder()
    while (n > 0) {
        n--
        letters.append('A' + n % 26)
        n /= 26
    }
    return letters.reverse().toString() + row
}

private fun sanitizeXml(raw: String): String {
    val out = StringBuilder()
    var i = 0
    while (i < raw.length) {
        val cp = raw.codePointAt(i)
        i += Character.charCount(cp)
        if (allowedXml(cp)) out.appendCodePoint(cp)
    }
    return out.toString()
}

private fun allowedXml(cp: Int) =
    cp == 0x9 || cp == 0xA || cp == 0xD || cp in 0x20..0xD7FF || cp in 0xE000..0xFFFD || cp in 0x10000..0x10FFFF

private fun escapeXml(text: String) = buildString {
    text.forEach { ch ->
        when (ch) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&apos;")
            else -> append(ch)
        }
    }
}

private fun escapeAttr(text: String) = escapeXml(sanitizeXml(text))

private fun contentTypes(sheetCount: Int) = buildString {
    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
    append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
    append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
    append("""<Default Extension="xml" ContentType="application/xml"/>""")
    append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
    append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
    repeat(sheetCount) { index ->
        append("""<Override PartName="/xl/worksheets/sheet${index + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
    }
    append("</Types>")
}

private fun workbookXml(names: List<String>) = buildString {
    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
    append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
    names.forEachIndexed { index, name ->
        append("""<sheet name="${escapeAttr(name)}" sheetId="${index + 1}" r:id="rId${index + 1}"/>""")
    }
    append("</sheets></workbook>")
}

private fun workbookRels(sheetCount: Int) = buildString {
    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
    append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
    repeat(sheetCount) { index ->
        append("""<Relationship Id="rId${index + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${index + 1}.xml"/>""")
    }
    append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
    append("</Relationships>")
}

private const val ROOT_RELS =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""

private const val STYLES =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><numFmts count="3"><numFmt numFmtId="164" formatCode="#,##0.00 &quot;₪&quot;"/><numFmt numFmtId="165" formatCode="dd.mm.yyyy"/><numFmt numFmtId="166" formatCode="[h]:mm"/></numFmts><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts><fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="5"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/><xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="166" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/></cellXfs></styleSheet>"""
