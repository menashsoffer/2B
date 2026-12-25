package com.menash.myself.feature.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.menash.myself.core.data.session.ErrorReporter
import com.menash.myself.core.ui.BaseViewModel
import com.menash.myself.core.ui.ErrorMapper
import com.menash.myself.core.ui.UiEvent
import com.menash.myself.core.ui.UiEvents
import com.menash.myself.feature.hours.data.HoursData
import com.menash.myself.feature.hours.data.HoursRepository
import com.menash.myself.feature.hours.data.HoursSource
import com.menash.myself.feature.hours.data.HoursUpdate
import com.menash.myself.feature.money.data.MoneyData
import com.menash.myself.feature.money.data.MoneyEntry
import com.menash.myself.feature.money.data.MoneyRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

data class UpdateUi(
    val unreadable: Boolean = false,
    val signedIn: Boolean = true,
    /** Null until what is stored was read, so nothing is replaced unseen. */
    val plan: UpdatePlan? = null,
    val saving: Boolean = false,
    val saveError: String? = null,
)

/** Shows what an update file from Claude would change, and writes it after one yes. */
@OptIn(ExperimentalCoroutinesApi::class)
class UpdateViewModel(
    private val inbox: UpdateInbox,
    private val money: MoneyRepository,
    private val hours: HoursRepository,
    errorReporter: ErrorReporter,
    private val events: UiEvents,
    private val millis: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : BaseViewModel(errorReporter) {

    /** [plan] is held while it is written, so the numbers on screen do not count down. */
    private data class Saving(val plan: UpdatePlan? = null, val error: String? = null)

    private val saving = MutableStateFlow(Saving())

    /** Null when no file waits. The money and the hours are read only while one does. */
    val ui: StateFlow<UpdateUi?> = inbox.pending.flatMapLatest { pending ->
        when (val next = pending.firstOrNull()) {
            null -> flowOf(null)
            ReadUpdate.Unreadable -> flowOf(UpdateUi(unreadable = true))
            is ReadUpdate.Ready -> planned(next.file)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private fun planned(file: UpdateFile): Flow<UpdateUi?> =
        combine(money.observe(), hours.observe(), saving) { money, hours, saving ->
            UpdateUi(
                signedIn = hours.signedIn,
                plan = saving.plan ?: if (isReady(file, money, hours)) plan(file, money, hours) else null,
                saving = saving.plan != null,
                saveError = saving.error,
            )
        }

    private fun plan(file: UpdateFile, money: MoneyData, hours: HoursData) =
        planUpdate(file, money.charges, hours.days, hours.settings, money.investments, money.insurancePolicies)

    private fun isReady(file: UpdateFile, money: MoneyData, hours: HoursData) =
        hours.ready && ((file.charges.isEmpty() && file.investments.isEmpty && file.policies.isEmpty()) || money.householdReady)

    fun apply() {
        val plan = ui.value?.takeUnless { it.saving }?.plan ?: return
        saving.value = Saving(plan)
        safeLaunch("applyUpdate", onError = { error ->
            // What was written before the failure is no longer in the next plan, so a retry sends only the rest.
            saving.value = Saving(error = ErrorMapper.toFriendlyMessage(error))
        }, reportError = false) {
            val acknowledged = withTimeoutOrNull(ACK_MILLIS) { write(plan); true } == true
            events.send(if (acknowledged) UiEvent.MONEY_SAVED else UiEvent.SavedOffline)
            inbox.done()
            saving.value = Saving()
        }
    }

    fun dismiss() {
        if (saving.value.plan != null) return
        saving.value = Saving()
        inbox.done()
    }

    /** All writes start together: offline each one waits on the device, and none waits for another. */
    private suspend fun write(plan: UpdatePlan) {
        val stored = if (plan.days.write.isEmpty()) emptyMap() else hours.observe().first { it.ready }.days
        val at = millis()
        coroutineScope {
            plan.charges.write.chunked(BATCH).forEach { part -> launch { money.saveAll(part.map(MoneyEntry::ChargeEntry)) } }
            with(plan.investments) {
                val entries = trades.write.map(MoneyEntry::TradeEntry) + flows.write.map(MoneyEntry::CashFlowEntry) +
                    events.write.map(MoneyEntry::AccountEventEntry) + payments.write.map(MoneyEntry::ChomeshPaymentEntry) +
                    listOfNotNull(quote?.let(MoneyEntry::InvestmentQuoteEntry))
                entries.chunked(BATCH).forEach { part -> launch { money.saveAll(part) } }
            }
            plan.policies.write.chunked(BATCH).forEach { part -> launch { money.saveAll(part.map(MoneyEntry::InsurancePolicyEntry)) } }
            plan.days.write.forEach { day ->
                launch { hours.write(HoursUpdate(newId(), day.date, HoursSource.CLAUDE, at, stored[day.date], day)) }
            }
            plan.settings?.let { launch { hours.saveSettings(it) } }
        }
    }

    companion object {
        private const val ACK_MILLIS = 5_000L
        /** One Firestore batch holds up to 500 documents. */
        private const val BATCH = 400

        fun factory(inbox: UpdateInbox, money: MoneyRepository, hours: HoursRepository, errorReporter: ErrorReporter, events: UiEvents): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = UpdateViewModel(inbox, money, hours, errorReporter, events) as T
            }
    }
}
