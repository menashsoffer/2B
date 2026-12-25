package com.menash.myself.feature.export

import com.menash.myself.core.export.ExportCell
import com.menash.myself.feature.export.ExportTablesTestHelper.empty
import com.menash.myself.feature.export.ExportTablesTestHelper.filled
import com.menash.myself.feature.hours.data.HoursData
import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.Punch
import com.menash.myself.feature.hours.domain.WorkDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ExportTablesHoursTest {

    @Test
    fun hoursSheet_oneRowPerReportedDayOrPunch() {
        val sheet = exportSheets(filled()).single { it.name == "שעות עבודה" }
        assertEquals(listOf("תאריך", "סוג", "כניסה", "יציאה", "שעות", "הערה"), sheet.header)
        assertEquals(4, sheet.rows.size)
        assertEquals(ExportCell.Date(LocalDate.of(2026, 12, 24)), sheet.rows[0][0])
        assertEquals(ExportCell.Text("עבודה"), sheet.rows[0][1])
        assertEquals(ExportCell.Text("08:00"), sheet.rows[0][2])
        assertEquals(ExportCell.Text("12:00"), sheet.rows[0][3])
        assertEquals(ExportCell.Duration(240), sheet.rows[0][4])
        assertEquals(ExportCell.Text("יום של דנה"), sheet.rows[0][5])
        assertEquals(ExportCell.Text("13:00"), sheet.rows[1][2])
        assertNull(sheet.rows[1][3])
        assertNull(sheet.rows[1][4])
        assertNull(sheet.rows[1][5])
        assertEquals(ExportCell.Duration(90), sheet.rows[2][4])
        assertEquals(ExportCell.Text("חופש"), sheet.rows[3][1])
    }

    @Test
    fun badPunch_exitNotAfterEntry_leavesHoursEmptyAndKeepsTimes() {
        val day = WorkDay(
            LocalDate.of(2026, 12, 18), DayType.WORK,
            punches = listOf(
                Punch(LocalTime.of(17, 0), LocalTime.of(9, 0)),
                Punch(LocalTime.of(10, 0), LocalTime.of(10, 0)),
            ),
        )
        val sheet = exportSheets(empty().copy(hours = HoursData(days = mapOf(day.date to day)))).single()
        assertEquals(2, sheet.rows.size)
        assertEquals(ExportCell.Text("17:00"), sheet.rows[0][2])
        assertEquals(ExportCell.Text("09:00"), sheet.rows[0][3])
        assertNull(sheet.rows[0][4])
        assertEquals(ExportCell.Text("10:00"), sheet.rows[1][2])
        assertEquals(ExportCell.Text("10:00"), sheet.rows[1][3])
        assertNull(sheet.rows[1][4])
    }

    @Test
    fun rule6_hoursRowsFollowPunchesWithoutDeductingABreak() {
        val sheet = exportSheets(filled()).single { it.name == "שעות עבודה" }
        assertEquals(240, (sheet.rows[0][4] as ExportCell.Duration).minutes)
        assertEquals(punchMinutes(LocalTime.of(8, 0), LocalTime.of(12, 0)), 240)
        assertNull(sheet.rows[1][3])
        assertNull(sheet.rows[1][4])
        assertEquals(90, (sheet.rows[2][4] as ExportCell.Duration).minutes)
        assertEquals("יום של דנה", (sheet.rows[0][5] as ExportCell.Text).value)
        assertNull(sheet.rows[1][5])
    }
}
