package com.menash.myself.feature.export

import com.menash.myself.core.export.ExportCell
import com.menash.myself.feature.export.ExportTablesTestHelper.filled
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ExportTablesLearningTest {

    @Test
    fun learningSheet_oneRowPerVideo() {
        val sheet = exportSheets(filled()).single { it.name == "למידה" }
        assertEquals(listOf("תאריך", "כותרת", "נושא", "מה למדתי", "מקור", "קישור"), sheet.header)
        assertEquals(ExportCell.Date(LocalDate.of(2026, 12, 21)), sheet.rows[0][0])
        assertEquals(ExportCell.Text("שיעור של דנה"), sheet.rows[0][1])
        assertEquals(ExportCell.Text("כסף"), sheet.rows[0][2])
        assertEquals(ExportCell.Text("לשמור קבלות"), sheet.rows[0][3])
        assertEquals(ExportCell.Text("מצאתי לבד"), sheet.rows[0][4])
        assertEquals(ExportCell.Text("https://example.test/dana"), sheet.rows[0][5])
        assertEquals(ExportCell.Text("אינסטינקט"), sheet.rows[1][4])
    }
}
