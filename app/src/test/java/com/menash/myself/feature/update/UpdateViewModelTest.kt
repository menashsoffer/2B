package com.menash.myself.feature.update

import com.menash.myself.core.data.session.DefaultErrorReporter
import com.menash.myself.core.domain.model.Money
import com.menash.myself.core.ui.UiEvent
import com.menash.myself.core.ui.UiEvents
import com.menash.myself.feature.hours.data.HoursData
import com.menash.myself.feature.hours.data.HoursRepository
import com.menash.myself.feature.hours.data.HoursSource
import com.menash.myself.feature.hours.data.HoursUpdate
import com.menash.myself.feature.hours.data.UndoPlan
import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.hours.domain.WorkDay
import com.menash.myself.feature.money.FakeMoneyRepository
import com.menash.myself.feature.money.data.MoneyData
import com.menash.myself.feature.money.data.MoneyEntry
import com.menash.myself.feature.money.domain.CarCharge
import com.menash.myself.feature.money.domain.InsuranceKind
import com.menash.myself.feature.money.domain.InsurancePolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

private class RecordingHours(data: HoursData = HoursData(ready = true)) : HoursRepository {
    val state = MutableStateFlow(data)
    val started = mutableListOf<HoursUpdate>()
    var fail = false
    var offline = false
    override fun observe() = state
    override suspend fun write(update: HoursUpdate) {
        started += update
        if (offline) awaitCancellation()
        if (fail) error("refused")
        state.update { it.copy(days = it.days + (update.date to update.after!!)) }
    }
    override suspend fun saveSettings(settings: HoursSettings) = state.update { it.copy(settings = settings) }
    override suspend fun undo(plan: UndoPlan.Restore) = Unit
}

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val day = WorkDay(LocalDate.of(2026, 12, 2), DayType.SICK)
    private val other = WorkDay(LocalDate.of(2026, 12, 3), DayType.VACATION)
    private val charge = CarCharge("sheet-2026-1", 2026, null, 1, BigDecimal("1.5"), BigDecimal("10"))
    private val file = UpdateFile(listOf(charge), listOf(day, other), HoursSettings(breakMinutes = 30))
    private val money = FakeMoneyRepository()
    private val hours = RecordingHours()
    private val inbox = UpdateInbox()
    private val events = UiEvents()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun model() = UpdateViewModel(inbox, money, hours, DefaultErrorReporter(), events, { 7L }, { "id" })

    private fun TestScope.sent(): List<UiEvent> = mutableListOf<UiEvent>().also { list -> backgroundScope.launch { events.events.collect(list::add) } }

    @Test fun oneYesWritesEverythingOnceAndMarksItAsClaude() = runTest(dispatcher) {
        val sent = sent()
        val old = WorkDay(day.date, DayType.LEARNING)
        hours.state.value = HoursData(ready = true, days = mapOf(day.date to old))
        val vm = model()
        assertNull(vm.ui.value)
        inbox.offer(ReadUpdate.Ready(file))
        assertEquals(1, vm.ui.value!!.plan!!.days.replaced)
        assertTrue(money.saved.isEmpty() && hours.started.isEmpty())

        vm.apply()

        assertEquals(listOf(MoneyEntry.ChargeEntry(charge)), money.saved)
        assertEquals(
            listOf(HoursUpdate("id", day.date, HoursSource.CLAUDE, 7, old, day), HoursUpdate("id", other.date, HoursSource.CLAUDE, 7, null, other)),
            hours.started,
        )
        assertEquals(30, hours.state.value.settings.breakMinutes)
        assertEquals(listOf<UiEvent>(UiEvent.MONEY_SAVED), sent)
        assertNull(vm.ui.value)
    }

    @Test fun offlineEveryWriteStartsAndTheSheetCloses() = runTest(dispatcher) {
        val sent = sent()
        hours.offline = true
        val vm = model()
        inbox.offer(ReadUpdate.Ready(file))
        vm.apply()
        assertTrue(vm.ui.value!!.saving)
        vm.dismiss()
        assertNotNull(vm.ui.value)
        assertEquals(2, hours.started.size)
        advanceUntilIdle()
        assertEquals(listOf<UiEvent>(UiEvent.SavedOffline), sent)
        assertNull(vm.ui.value)
    }

    @Test fun aRefusedWriteKeepsTheFileAndCanBeRetried() = runTest(dispatcher) {
        hours.fail = true
        val vm = model()
        inbox.offer(ReadUpdate.Ready(file))
        vm.apply()
        assertNotNull(vm.ui.value!!.saveError)
        assertFalse(vm.ui.value!!.saving)
        hours.fail = false
        vm.apply()
        assertNull(vm.ui.value)
        assertEquals(setOf(day.date, other.date), hours.state.value.days.keys)
    }

    @Test fun nothingIsPlannedBeforeWhatIsStoredWasRead() {
        money.data.value = MoneyData()
        val vm = model()
        inbox.offer(ReadUpdate.Ready(file))
        assertNull(vm.ui.value!!.plan)
        vm.apply()
        assertTrue(money.saved.isEmpty())
        money.data.value = MoneyData(householdReady = true)
        assertNotNull(vm.ui.value!!.plan)
        hours.state.value = HoursData(signedIn = false)
        assertFalse(vm.ui.value!!.signedIn)
    }

    @Test fun policiesWaitForTheHouseholdAndAreSaved() = runTest(dispatcher) {
        val policy = InsurancePolicy(
            "demo-1", InsuranceKind.HEALTH, "חברה לדוגמה", "", listOf("דנה"), Money(1_250), emptySet(), null, day.date,
        )
        money.data.value = MoneyData()
        val vm = model()
        inbox.offer(ReadUpdate.Ready(UpdateFile(policies = listOf(policy))))
        assertNull(vm.ui.value!!.plan)
        money.data.value = MoneyData(householdReady = true)
        vm.apply()
        assertEquals(listOf(MoneyEntry.InsurancePolicyEntry(policy)), money.saved)
        assertNull(vm.ui.value)
    }

    @Test fun anUnreadableFileIsShownAndDismissed() {
        val vm = model()
        inbox.offer(ReadUpdate.Unreadable)
        assertTrue(vm.ui.value!!.unreadable)
        vm.dismiss()
        assertNull(vm.ui.value)
    }
}
