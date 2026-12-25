package com.menash.myself.feature.export

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.menash.myself.core.data.session.ErrorReporter
import com.menash.myself.core.export.writeXlsx
import com.menash.myself.core.ui.BaseViewModel
import com.menash.myself.core.ui.UiEvent
import com.menash.myself.core.ui.UiEvents
import com.menash.myself.feature.hours.data.HoursRepository
import com.menash.myself.feature.learning.data.LearningRepository
import com.menash.myself.feature.money.data.MoneyRepository
import com.menash.myself.feature.money.data.TransactionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

sealed interface ExportState {
    data object Idle : ExportState
    data object Working : ExportState
    data class Ready(val fileName: String, val bytes: ByteArray) : ExportState
    data object Empty : ExportState
    data object Failed : ExportState
}

/** Builds one Excel file from every source. Nothing is read until [export] is tapped. */
class ExportViewModel(
    private val money: MoneyRepository,
    private val transactions: TransactionRepository,
    private val hours: HoursRepository,
    private val learning: LearningRepository,
    private val today: () -> LocalDate,
    errorReporter: ErrorReporter,
    private val events: UiEvents? = null,
    private val work: CoroutineDispatcher = Dispatchers.Default,
) : BaseViewModel(errorReporter) {

    private val mutableState = MutableStateFlow<ExportState>(ExportState.Idle)
    val state: StateFlow<ExportState> = mutableState.asStateFlow()

    fun export() {
        if (mutableState.value == ExportState.Working || mutableState.value is ExportState.Ready) return
        mutableState.value = ExportState.Working
        viewModelScope.launch {
            try {
                val input = readOnce()
                if (input == null) {
                    fail()
                    return@launch
                }
                val sheets = withContext(work) { exportSheets(input) }
                if (sheets.isEmpty()) {
                    mutableState.value = ExportState.Empty
                    events?.send(UiEvent.ExportEmpty)
                    return@launch
                }
                val bytes = withContext(work) { writeXlsx(sheets) }
                mutableState.value = ExportState.Ready("Matzpen-${today()}.xlsx", bytes)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                fail()
            }
        }
    }

    /** The share sheet is opened once. A later rotation sees [ExportState.Idle]. */
    fun onReadyHandled() {
        if (mutableState.value is ExportState.Ready) mutableState.value = ExportState.Idle
    }

    fun onShareFailed() {
        fail()
    }

    private suspend fun readOnce(): ExportInput? = try {
        withTimeoutOrNull(READ_TIMEOUT_MS) {
            coroutineScope {
                val moneyData = async { money.observeForImport().first() }
                val lines = async { transactions.observeTransactionsForImport().first() }
                val memory = async { transactions.observeMemoryForImport().first() }
                val hoursData = async { hours.observe().first { it.ready } }
                val learningData = async { learning.observe().first { it.ready } }
                ExportInput(
                    money = moneyData.await(),
                    transactions = lines.await(),
                    memory = memory.await(),
                    hours = hoursData.await(),
                    lessons = learningData.await().lessons,
                    today = today(),
                )
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun fail() {
        mutableState.value = ExportState.Failed
        events?.send(UiEvent.ExportFailed)
    }

    companion object {
        const val READ_TIMEOUT_MS = 15_000L

        fun factory(
            money: MoneyRepository,
            transactions: TransactionRepository,
            hours: HoursRepository,
            learning: LearningRepository,
            today: () -> LocalDate,
            errorReporter: ErrorReporter,
            events: UiEvents? = null,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ExportViewModel(money, transactions, hours, learning, today, errorReporter, events) as T
        }
    }
}
