package com.menash.myself.feature.hours

import com.menash.myself.feature.hours.data.HoursDocuments
import com.menash.myself.feature.hours.data.HoursSource
import com.menash.myself.feature.hours.data.HoursUpdate
import com.menash.myself.feature.hours.data.UndoPlan
import com.menash.myself.feature.hours.data.planUndo
import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.hours.domain.Punch
import com.menash.myself.feature.hours.domain.WorkDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class HoursDocumentsTest {
    private val date = LocalDate.of(2026, 12, 2)
    private val day = WorkDay(
        date, DayType.WORK, listOf(Punch(LocalTime.of(7, 30), LocalTime.of(12, 0)), Punch(LocalTime.of(13, 0))),
        manualMinutes = 300, requiredMinutes = 400, note = "הערה", shortFast = true,
    )

    @Test
    fun aDay_comesBackAsItWasSaved() {
        assertEquals(day, HoursDocuments.day("2026-12-02", HoursDocuments.encode(day)))
        val plain = WorkDay(date, DayType.SICK)
        assertEquals(plain, HoursDocuments.day("2026-12-02", HoursDocuments.encode(plain)))
        assertEquals(plain, HoursDocuments.day("2026-12-02", mapOf("type" to "SICK")))
    }

    @Test
    fun settingsAndUpdates_comeBackAsTheyWereSaved() {
        val settings = HoursSettings(monthlyTargets = mapOf(YearMonth.of(2026, 12) to 10_000), breakMinutes = 15)
        assertEquals(settings, HoursDocuments.settings(HoursDocuments.encode(settings)))
        val update = HoursUpdate("u1", date, HoursSource.CLAUDE, 5, before = null, after = day)
        assertEquals(update, HoursDocuments.update("u1", HoursDocuments.encode(update)))
        val removed = update.copy(before = day, after = null, undone = true)
        assertEquals(removed, HoursDocuments.update("u1", HoursDocuments.encode(removed)))
    }

    @Test
    fun brokenDocuments_areRefused_neverFilledIn() {
        val good = HoursDocuments.encode(day)
        listOf(
            good - "type", good + ("type" to "PARTY"), good + ("punches" to listOf(mapOf("out" to "08:00"))),
            good + ("punches" to "x"), good + ("manualMinutes" to -5L), good + ("v" to 9L), good + ("note" to 3L),
        ).forEach { bad -> assertThrows(IllegalArgumentException::class.java) { HoursDocuments.day("2026-12-02", bad) } }
        assertThrows(IllegalArgumentException::class.java) { HoursDocuments.day("yesterday", good) }
        assertThrows(IllegalArgumentException::class.java) { HoursDocuments.settings(HoursDocuments.encode(HoursSettings()) - "dailyMinutes") }
        assertThrows(IllegalArgumentException::class.java) { HoursDocuments.update("u", mapOf("date" to "2026-12-02")) }
    }

    @Test
    fun undo_restoresTheDay_onlyWhileNothingNewerWasWritten() {
        val before = day.copy(note = "קודם")
        val update = HoursUpdate("u1", date, HoursSource.CLAUDE, 5, before, day)
        assertEquals(UndoPlan.Restore(update.copy(undone = true), before), planUndo(update, day))
        assertEquals(UndoPlan.Conflict, planUndo(update, day.copy(note = "חדש")))
        assertEquals(UndoPlan.Conflict, planUndo(update, null))
        assertEquals(UndoPlan.Conflict, planUndo(update.copy(undone = true), day))
        assertEquals(UndoPlan.Restore(update.copy(before = null, undone = true), null), planUndo(update.copy(before = null), day))
    }
}
