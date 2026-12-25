package com.menash.myself.feature.hours

import com.menash.myself.core.data.session.DefaultErrorReporter
import com.menash.myself.feature.hours.data.HoursData
import com.menash.myself.feature.hours.data.HoursRepository
import com.menash.myself.feature.hours.data.HoursSource
import com.menash.myself.feature.hours.data.HoursUpdate
import com.menash.myself.feature.hours.data.UndoPlan
import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.hours.domain.Punch
import com.menash.myself.feature.hours.domain.WorkDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

private class FakeHoursRepository(data: HoursData) : HoursRepository {
    val state = MutableStateFlow(data)
    var fail = false
    override fun observe() = state
    override suspend fun write(update: HoursUpdate) = put(update, update.after)
    override suspend fun saveSettings(settings: HoursSettings) {
        if (fail) error("offline")
        state.update { it.copy(settings = settings) }
    }
    override suspend fun undo(plan: UndoPlan.Restore) = put(plan.original, plan.restore)
    private fun put(log: HoursUpdate, day: WorkDay?) {
        if (fail) error("offline")
        state.update { old ->
            old.copy(
                days = if (day == null) old.days - log.date else old.days + (log.date to day),
                updates = listOf(log) + old.updates.filter { it.id != log.id },
            )
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HoursViewModelTest {
    private val today = LocalDate.of(2026, 12, 23)
    private var now = LocalTime.of(7, 30)
    private val sick = WorkDay(today.minusDays(1), DayType.SICK)

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private var ids = 0
    private fun viewModel(repo: HoursRepository) =
        HoursViewModel(repo, { today }, DefaultErrorReporter(), days = flowOf(today), now = { now }, millis = { 7 }, newId = { "u${ids++}" })

    @Test
    fun nothingWorks_untilTheDaysAreRead() {
        val repo = FakeHoursRepository(HoursData(signedIn = false))
        val vm = viewModel(repo)
        vm.clock()
        vm.edit(today)
        assertNull(vm.ui.value.editor)
        assertNull(vm.ui.value.month)
        assertFalse(vm.ui.value.signedIn)
        assertTrue(repo.state.value.days.isEmpty())
    }

    @Test
    fun theClock_writesTheDay_andItsLogLine() {
        val repo = FakeHoursRepository(HoursData(ready = true))
        val vm = viewModel(repo)
        vm.clock()
        assertEquals(LocalTime.of(7, 30), vm.ui.value.atWorkSince)
        now = LocalTime.of(16, 0)
        vm.clock()
        assertNull(vm.ui.value.atWorkSince)
        assertFalse(vm.ui.value.clockBusy)
        assertEquals(510.0, vm.ui.value.month!!.credited, 0.001)
        val log = repo.state.value.updates.first()
        assertEquals(HoursSource.APP, log.source)
        assertNotNull(log.before)
        assertEquals(repo.state.value.days[today], log.after)
        now = LocalTime.of(9, 0)
        vm.clock()
        assertNotNull(vm.ui.value.editor)
    }

    @Test
    fun months_moveAndComeBack() {
        val vm = viewModel(FakeHoursRepository(HoursData(ready = true)))
        assertTrue(vm.ui.value.isCurrentMonth)
        vm.moveMonth(1)
        assertEquals(YearMonth.of(2027, 1), vm.ui.value.month!!.month)
        assertFalse(vm.ui.value.isCurrentMonth)
        vm.moveMonth(-1)
        assertTrue(vm.ui.value.isCurrentMonth)
    }

    @Test
    fun aDay_isEditedSavedAndDeleted() {
        val repo = FakeHoursRepository(HoursData(ready = true, days = mapOf(sick.date to sick)))
        val vm = viewModel(repo)
        vm.edit(sick.date)
        vm.update { it.copy(type = DayType.WORK) }
        vm.save()
        assertEquals(DayError.EMPTY, vm.ui.value.editor!!.error)
        vm.update { it.copy(total = "8") }
        assertNull(vm.ui.value.editor!!.error)
        vm.save()
        assertNull(vm.ui.value.editor)
        assertEquals(480, repo.state.value.days[sick.date]!!.manualMinutes)
        vm.edit(sick.date)
        vm.save()
        assertEquals("an unchanged day is not written again", 1, repo.state.value.updates.size)
        vm.edit(sick.date)
        vm.requestDelete(true)
        assertTrue(vm.ui.value.editor!!.confirmDelete)
        vm.delete()
        assertNull(repo.state.value.days[sick.date])
        vm.edit(sick.date)
        vm.delete()
        assertNotNull("there is nothing to delete", vm.ui.value.editor)
        vm.dismiss()
        assertNull(vm.ui.value.editor)
    }

    @Test
    fun aDayChangedMeanwhile_isNotOverwrittenSilently() {
        val repo = FakeHoursRepository(HoursData(ready = true, days = mapOf(sick.date to sick)))
        val vm = viewModel(repo)
        vm.edit(sick.date)
        vm.update { it.copy(type = DayType.VACATION) }
        val newer = sick.copy(note = "חדש")
        repo.state.update { it.copy(days = mapOf(sick.date to newer)) }
        vm.save()
        assertEquals(DayError.CHANGED, vm.ui.value.editor!!.error)
        assertEquals(newer, repo.state.value.days[sick.date])
        vm.save()
        assertEquals(DayType.VACATION, repo.state.value.days[sick.date]!!.type)
        assertEquals(newer, repo.state.value.updates.single().before)
    }

    @Test
    fun aFailedSave_keepsTheForm() {
        val repo = FakeHoursRepository(HoursData(ready = true)).apply { fail = true }
        val vm = viewModel(repo)
        vm.edit(today)
        vm.update { it.copy(punches = listOf(PunchDraft("7:00", "9:00"))) }
        vm.save()
        assertNotNull(vm.ui.value.editor!!.saveError)
        assertFalse(vm.ui.value.editor!!.saving)
        vm.clock()
        assertFalse(vm.ui.value.clockBusy)
    }

    @Test
    fun settings_areSaved_andMoveTheTarget() {
        val repo = FakeHoursRepository(HoursData(ready = true))
        val vm = viewModel(repo)
        vm.editSettings()
        vm.updateSettings { it.copy(monthTarget = "x") }
        vm.saveSettings()
        assertTrue(vm.ui.value.settings!!.invalid)
        vm.updateSettings { it.copy(monthTarget = "150:30") }
        repo.fail = true
        vm.saveSettings()
        assertNotNull(vm.ui.value.settings!!.saveError)
        repo.fail = false
        vm.saveSettings()
        assertNull(vm.ui.value.settings)
        assertEquals(9_030.0, vm.ui.value.month!!.target, 0.001)
        vm.editSettings()
        assertEquals("150:30", vm.ui.value.settings!!.draft.monthTarget)
        vm.dismissSettings()
        assertNull(vm.ui.value.settings)
    }

    @Test
    fun claudeUpdates_canBeUndone_onlyWhileNothingNewerWasWritten() {
        val day = WorkDay(today, DayType.WORK, listOf(Punch(LocalTime.of(8, 0), LocalTime.of(9, 0))))
        val good = HoursUpdate("c1", today, HoursSource.CLAUDE, 5, null, day)
        val stale = HoursUpdate("c2", sick.date, HoursSource.CLAUDE, 4, null, sick.copy(note = "ישן"))
        val repo = FakeHoursRepository(HoursData(ready = true, days = mapOf(today to day, sick.date to sick), updates = listOf(good, stale)))
        val vm = viewModel(repo)
        assertEquals(listOf(true, false), vm.ui.value.claude.map { it.undoable })
        vm.undo(stale)
        assertEquals(sick, repo.state.value.days[sick.date])
        vm.undo(good)
        assertNull(repo.state.value.days[today])
        assertEquals(listOf("c2"), vm.ui.value.claude.map { it.update.id })
    }
}
