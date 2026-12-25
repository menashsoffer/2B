package com.menash.myself.feature.export

import com.menash.myself.core.data.session.DefaultErrorReporter
import com.menash.myself.core.domain.model.Money
import com.menash.myself.core.ui.UiEvent
import com.menash.myself.core.ui.UiEvents
import com.menash.myself.feature.hours.data.HoursData
import com.menash.myself.feature.hours.data.HoursRepository
import com.menash.myself.feature.hours.data.HoursUpdate
import com.menash.myself.feature.hours.data.UndoPlan
import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.learning.data.LearningData
import com.menash.myself.feature.learning.data.LearningRepository
import com.menash.myself.feature.learning.domain.LearningSettings
import com.menash.myself.feature.learning.domain.Lesson
import com.menash.myself.feature.learning.domain.LessonSource
import com.menash.myself.feature.money.FakeMoneyRepository
import com.menash.myself.feature.money.FakeTransactionRepository
import com.menash.myself.feature.money.data.MoneyData
import com.menash.myself.feature.money.data.MoneyRepository
import com.menash.myself.feature.money.data.TransactionRepository
import com.menash.myself.feature.money.domain.Donation
import com.menash.myself.feature.money.importer.Cell
import com.menash.myself.feature.money.importer.ImportMemory
import com.menash.myself.feature.money.importer.StoredTransaction
import com.menash.myself.feature.money.importer.readWorkbook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ExportViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 12, 25)

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun success_writesAWorkbookThatReadsBack() = runTest(dispatcher) {
        val vm = viewModel(money = filledMoney())
        vm.export()
        advanceUntilIdle()
        val ready = vm.state.value as ExportState.Ready
        assertEquals("Matzpen-2026-12-25.xlsx", ready.fileName)
        val book = readWorkbook(ready.bytes)
        assertEquals("תרומות", book.sheets.single().name)
        assertEquals("עמותת דמו", (book.sheets.single().cell(1, 1) as Cell.Text).value)
    }

    @Test
    fun nothingToExport_isEmpty() = runTest(dispatcher) {
        val events = UiEvents()
        val seen = mutableListOf<UiEvent>()
        val job = launch { events.events.collect { seen += it } }
        val vm = viewModel(events = events)
        vm.export()
        advanceUntilIdle()
        assertEquals(ExportState.Empty, vm.state.value)
        assertEquals(listOf(UiEvent.ExportEmpty), seen)
        job.cancel()
    }

    @Test
    fun moneyFailure_isFailedAndWritesNothing() = runTest(dispatcher) {
        assertFailed(money = failingMoney())
    }

    @Test
    fun transactionsFailure_isFailedAndWritesNothing() = runTest(dispatcher) {
        assertFailed(transactions = failingTransactions())
    }

    @Test
    fun memoryFailure_isFailedAndWritesNothing() = runTest(dispatcher) {
        assertFailed(transactions = failingMemory())
    }

    @Test
    fun hoursFailure_isFailedAndWritesNothing() = runTest(dispatcher) {
        assertFailed(hours = failingHours())
    }

    @Test
    fun learningFailure_isFailedAndWritesNothing() = runTest(dispatcher) {
        assertFailed(learning = failingLearning())
    }

    @Test
    fun sourceThatNeverAnswers_failsAfterFifteenSeconds() = runTest(dispatcher) {
        val vm = viewModel(hours = hangingHours())
        vm.export()
        advanceTimeBy(ExportViewModel.READ_TIMEOUT_MS - 1)
        assertEquals(ExportState.Working, vm.state.value)
        advanceTimeBy(1)
        advanceUntilIdle()
        assertEquals(ExportState.Failed, vm.state.value)
    }

    @Test
    fun doubleTap_runsOnce() = runTest(dispatcher) {
        val hours = countingHours()
        val vm = viewModel(money = filledMoney(), hours = hours)
        vm.export()
        vm.export()
        advanceUntilIdle()
        assertEquals(1, hours.reads)
        assertTrue(vm.state.value is ExportState.Ready)
    }

    @Test
    fun tapWhileWorking_isIgnored() = runTest(dispatcher) {
        val hours = countingHours()
        val vm = viewModel(money = filledMoney(), hours = hours)
        vm.export()
        assertEquals(ExportState.Working, vm.state.value)
        vm.export()
        advanceUntilIdle()
        assertEquals(1, hours.reads)
        assertTrue(vm.state.value is ExportState.Ready)
    }

    @Test
    fun ready_isHandledOnce() = runTest(dispatcher) {
        val vm = viewModel(money = filledMoney())
        vm.export()
        advanceUntilIdle()
        assertTrue(vm.state.value is ExportState.Ready)
        vm.onReadyHandled()
        assertEquals(ExportState.Idle, vm.state.value)
        vm.onReadyHandled()
        assertEquals(ExportState.Idle, vm.state.value)
    }

    private suspend fun kotlinx.coroutines.test.TestScope.assertFailed(
        money: MoneyRepository = FakeMoneyRepository(MoneyData(householdReady = true)),
        transactions: TransactionRepository = FakeTransactionRepository(),
        hours: HoursRepository = readyHours(),
        learning: LearningRepository = readyLearning(),
    ) {
        val vm = viewModel(money, transactions, hours, learning)
        vm.export()
        advanceUntilIdle()
        assertEquals(ExportState.Failed, vm.state.value)
    }

    private fun viewModel(
        money: MoneyRepository = FakeMoneyRepository(MoneyData(householdReady = true)),
        transactions: TransactionRepository = FakeTransactionRepository(),
        hours: HoursRepository = readyHours(),
        learning: LearningRepository = readyLearning(),
        events: UiEvents? = null,
    ) = ExportViewModel(money, transactions, hours, learning, { today }, DefaultErrorReporter(), events, dispatcher)

    private fun filledMoney() = FakeMoneyRepository(
        MoneyData(
            householdReady = true,
            donations = listOf(Donation("don-dana", today, Money(180_00), "עמותת דמו")),
        ),
    )

    private fun failingMoney() = object : MoneyRepository by FakeMoneyRepository() {
        override fun observeForImport(): Flow<MoneyData> = flow { error("money") }
    }

    private fun failingTransactions() = object : TransactionRepository by FakeTransactionRepository() {
        override fun observeTransactionsForImport(): Flow<List<StoredTransaction>> = flow { error("lines") }
    }

    private fun failingMemory() = object : TransactionRepository by FakeTransactionRepository() {
        override fun observeMemoryForImport(): Flow<ImportMemory> = flow { error("memory") }
    }

    private fun readyHours() = object : HoursRepository {
        override fun observe() = MutableStateFlow(HoursData(ready = true))
        override suspend fun write(update: HoursUpdate) = Unit
        override suspend fun saveSettings(settings: HoursSettings) = Unit
        override suspend fun undo(plan: UndoPlan.Restore) = Unit
    }

    private fun failingHours() = object : HoursRepository {
        override fun observe(): Flow<HoursData> = flow { error("hours") }
        override suspend fun write(update: HoursUpdate) = Unit
        override suspend fun saveSettings(settings: HoursSettings) = Unit
        override suspend fun undo(plan: UndoPlan.Restore) = Unit
    }

    private fun hangingHours() = object : HoursRepository {
        override fun observe() = MutableStateFlow(HoursData(ready = false))
        override suspend fun write(update: HoursUpdate) = Unit
        override suspend fun saveSettings(settings: HoursSettings) = Unit
        override suspend fun undo(plan: UndoPlan.Restore) = Unit
    }

    private fun countingHours() = object : HoursRepository {
        var reads = 0
        override fun observe(): Flow<HoursData> = flow {
            reads++
            emit(HoursData(ready = true))
        }
        override suspend fun write(update: HoursUpdate) = Unit
        override suspend fun saveSettings(settings: HoursSettings) = Unit
        override suspend fun undo(plan: UndoPlan.Restore) = Unit
    }

    private fun readyLearning() = object : LearningRepository {
        override fun observe() = MutableStateFlow(LearningData(ready = true))
        override suspend fun save(lesson: Lesson) = Unit
        override suspend fun delete(id: String) = Unit
        override suspend fun saveSettings(settings: LearningSettings) = Unit
    }

    private fun failingLearning() = object : LearningRepository {
        override fun observe(): Flow<LearningData> = flow { error("learning") }
        override suspend fun save(lesson: Lesson) = Unit
        override suspend fun delete(id: String) = Unit
        override suspend fun saveSettings(settings: LearningSettings) = Unit
    }
}
