package com.menash.myself.feature.money

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.menash.myself.core.data.session.ErrorReporter
import com.menash.myself.core.ui.BaseViewModel
import com.menash.myself.core.ui.UiEvent
import com.menash.myself.core.ui.UiEvents
import com.menash.myself.feature.money.data.MoneyCollection
import com.menash.myself.feature.money.data.MoneyEntry
import com.menash.myself.feature.money.data.MoneyRepository
import com.menash.myself.feature.money.domain.InsurancePolicy
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.util.UUID

data class InsuranceEditor(
    val draft: InsuranceDraft,
    val isNew: Boolean,
    val invalid: InsuranceField? = null,
    val confirmDelete: Boolean = false,
    val saving: Boolean = false,
    val saveError: String? = null,
    val opened: InsuranceDraft = draft,
)

data class InsuranceUi(
    val open: Boolean = false,
    val view: InsuranceView = InsuranceView(emptyList(), null),
    val editor: InsuranceEditor? = null,
)

/** "ביטוחים": every policy of the household, with cost, renewals and duplicate cover. */
class InsuranceViewModel(
    private val money: MoneyRepository,
    private val today: () -> LocalDate,
    errorReporter: ErrorReporter,
    private val events: UiEvents? = null,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : BaseViewModel(errorReporter) {

    private val open = MutableStateFlow(false)
    private val editor = MutableStateFlow<InsuranceEditor?>(null)

    val ui: StateFlow<InsuranceUi> = combine(open, money.observe(), editor) { isOpen, data, current ->
        InsuranceUi(isOpen, insuranceView(data.insurancePolicies, today()), current)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, InsuranceUi())

    fun open() {
        open.value = true
    }

    fun close() {
        if (editor.value?.saving == true) return
        open.value = false
        editor.value = null
    }

    fun startAdding() {
        editor.value = InsuranceEditor(InsuranceDraft(), isNew = true)
    }

    fun edit(policy: InsurancePolicy) {
        editor.value = InsuranceEditor(insuranceDraftOf(policy), isNew = false)
    }

    fun update(transform: (InsuranceDraft) -> InsuranceDraft) {
        editor.update { if (it == null || it.saving) it else it.copy(draft = transform(it.draft), invalid = null) }
    }

    fun save() {
        val current = editor.value ?: return
        if (current.saving) return
        when (val result = buildPolicy(current.draft, today(), newId)) {
            is InsuranceResult.Invalid -> editor.value = current.copy(invalid = result.field)
            is InsuranceResult.Ok -> {
                editor.value = current.copy(draft = current.draft.copy(id = result.policy.id), saving = true, saveError = null)
                safeLaunch("saveInsurancePolicy", onError = { error -> val message = com.menash.myself.core.ui.ErrorMapper.toFriendlyMessage(error); editor.update { it?.copy(saving = false, saveError = message) } }, reportError = false) {
                    val acknowledged = withTimeoutOrNull(3_000) { money.save(MoneyEntry.InsurancePolicyEntry(result.policy)); true } == true
                    editor.value = null
                    events?.send(if (acknowledged) UiEvent.MONEY_SAVED else UiEvent.SavedOffline)
                }
            }
        }
    }

    fun requestDelete(confirm: Boolean) {
        if (editor.value?.saving == true) return
        editor.update { it?.copy(confirmDelete = confirm) }
    }

    fun delete() {
        if (editor.value?.saving == true) return
        val id = editor.value?.draft?.id ?: return
        editor.value = null
        safeLaunch("deleteInsurancePolicy") { money.delete(MoneyCollection.INSURANCE_POLICIES, id); events?.send(UiEvent.DELETED) }
    }

    fun dismiss() {
        if (editor.value?.saving != true) editor.value = null
    }

    companion object {
        fun factory(money: MoneyRepository, today: () -> LocalDate, errorReporter: ErrorReporter, events: UiEvents? = null): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = InsuranceViewModel(money, today, errorReporter, events) as T
            }
    }
}
