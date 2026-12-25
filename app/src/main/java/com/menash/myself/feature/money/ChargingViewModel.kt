package com.menash.myself.feature.money

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.menash.myself.core.data.session.ErrorReporter
import com.menash.myself.core.domain.model.Money
import com.menash.myself.core.ui.BaseViewModel
import com.menash.myself.core.ui.ErrorMapper
import com.menash.myself.core.ui.UiEvent
import com.menash.myself.core.ui.UiEvents
import com.menash.myself.feature.money.data.MoneyCollection
import com.menash.myself.feature.money.data.MoneyEntry
import com.menash.myself.feature.money.data.MoneyRepository
import com.menash.myself.feature.money.domain.CarCharge
import com.menash.myself.feature.money.domain.ChargeYear
import com.menash.myself.feature.money.domain.chargeYears
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.util.UUID

data class ChargeEditor(
    val draft: ChargeDraft,
    val isNew: Boolean,
    val opened: ChargeDraft = draft,
    val invalid: Boolean = false,
    val confirmDelete: Boolean = false,
    val saving: Boolean = false,
    val saveError: String? = null,
) {
    val preview: Money? get() = chargePreview(draft)
    val dirty: Boolean get() = draft != opened
}

data class ChargingUi(
    val open: Boolean = false,
    val ready: Boolean = false,
    val years: List<ChargeYear> = emptyList(),
    /** The year on screen; null before anything is loaded. */
    val shown: ChargeYear? = null,
    val places: List<ChargePlace> = emptyList(),
    val editor: ChargeEditor? = null,
)

/** "טעינות": every charge of the electric car, and what the year has cost so far. */
class ChargingViewModel(
    private val money: MoneyRepository,
    private val today: () -> LocalDate,
    errorReporter: ErrorReporter,
    private val events: UiEvents? = null,
    private val newId: () -> String = { "charge-" + UUID.randomUUID() },
    private val now: () -> Long = System::currentTimeMillis,
) : BaseViewModel(errorReporter) {

    private val open = MutableStateFlow(false)
    private val year = MutableStateFlow<Int?>(null)
    private val editor = MutableStateFlow<ChargeEditor?>(null)

    val ui: StateFlow<ChargingUi> = combine(open, money.observe(), year, editor) { isOpen, data, picked, current ->
        val years = chargeYears(data.charges)
        ChargingUi(
            open = isOpen,
            ready = data.householdReady,
            years = years,
            shown = years.firstOrNull { it.year == picked } ?: years.firstOrNull(),
            places = recentPlaces(data.charges),
            editor = current,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ChargingUi())

    fun open() {
        open.value = true
    }

    fun close() {
        if (editor.value?.saving == true) return
        open.value = false
        editor.value = null
        year.value = null
    }

    fun showYear(value: Int) {
        year.value = value
    }

    fun start() {
        editor.value = ChargeEditor(ChargeDraft(year = today().year, date = today()), isNew = true)
    }

    fun edit(charge: CarCharge) {
        editor.value = ChargeEditor(chargeDraftOf(charge), isNew = false)
    }

    fun update(transform: (ChargeDraft) -> ChargeDraft) {
        editor.update { it?.takeUnless { e -> e.saving }?.let { e -> e.copy(draft = transform(e.draft), invalid = false) } ?: it }
    }

    fun save() {
        val current = editor.value ?: return
        if (current.saving) return
        val charge = buildCharge(current.draft, newId, now)
        if (charge == null) {
            editor.value = current.copy(invalid = true)
            return
        }
        // The id and order stay on the draft, so a retry replaces the same charge.
        editor.value = current.copy(draft = current.draft.copy(id = charge.id, order = charge.order), saving = true, saveError = null)
        safeLaunch("saveCharge", onError = { error ->
            editor.update { it?.copy(saving = false, saveError = ErrorMapper.toFriendlyMessage(error)) }
        }, reportError = false) {
            val acknowledged = withTimeoutOrNull(3_000) { money.save(MoneyEntry.ChargeEntry(charge)); true } == true
            editor.value = null
            year.value = charge.year
            events?.send(if (acknowledged) UiEvent.MONEY_SAVED else UiEvent.SavedOffline)
        }
    }

    fun requestDelete(confirm: Boolean) {
        editor.update { if (it?.saving == true) it else it?.copy(confirmDelete = confirm) }
    }

    fun delete() {
        val current = editor.value ?: return
        val id = current.draft.id
        if (current.saving || current.isNew || id == null) return
        editor.value = null
        safeLaunch("deleteCharge") {
            money.delete(MoneyCollection.CHARGES, id)
            events?.send(UiEvent.DELETED)
        }
    }

    fun dismiss() {
        if (editor.value?.saving != true) editor.value = null
    }

    companion object {
        fun factory(
            money: MoneyRepository,
            today: () -> LocalDate,
            errorReporter: ErrorReporter,
            events: UiEvents? = null,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ChargingViewModel(money, today, errorReporter, events) as T
        }
    }
}
