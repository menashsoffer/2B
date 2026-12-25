package com.menash.myself.feature.money

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.menash.myself.core.data.session.ErrorReporter
import com.menash.myself.core.ui.BaseViewModel
import com.menash.myself.core.ui.ErrorMapper
import com.menash.myself.core.ui.UiEvent
import com.menash.myself.core.ui.UiEvents
import com.menash.myself.feature.money.data.MoneyCollection
import com.menash.myself.feature.money.data.MoneyEntry
import com.menash.myself.feature.money.data.MoneyRepository
import com.menash.myself.feature.money.domain.BankAccount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.util.UUID

data class BankAccountEditor(
    val draft: BankAccountDraft,
    val isNew: Boolean,
    val opened: BankAccountDraft = draft,
    val invalid: BankAccountField? = null,
    val confirmDelete: Boolean = false,
    val saving: Boolean = false,
    val saveError: String? = null,
) {
    val dirty: Boolean get() = draft != opened
}

/** The figures come from the month screen's big picture; this holds only whether the screen is open and the account sheet. */
data class NowUi(val open: Boolean = false, val editor: BankAccountEditor? = null)

/** "עכשיו": the current accounts, the overdraft and what the interest costs. */
class NowViewModel(
    private val money: MoneyRepository,
    private val today: () -> LocalDate,
    errorReporter: ErrorReporter,
    private val events: UiEvents? = null,
    private val newId: () -> String = { "account-" + UUID.randomUUID() },
) : BaseViewModel(errorReporter) {

    private val open = MutableStateFlow(false)
    private val editor = MutableStateFlow<BankAccountEditor?>(null)

    val ui: StateFlow<NowUi> = combine(open, editor) { isOpen, current -> NowUi(isOpen, current) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, NowUi())

    fun open() {
        open.value = true
    }

    fun close() {
        if (editor.value?.saving == true) return
        open.value = false
        editor.value = null
    }

    fun start() {
        editor.value = BankAccountEditor(BankAccountDraft(asOf = today()), isNew = true)
    }

    /** Editing starts from today's date: a new balance is a new reading. */
    fun edit(account: BankAccount) {
        val draft = bankAccountDraftOf(account)
        editor.value = BankAccountEditor(draft.copy(asOf = today()), isNew = false, opened = draft)
    }

    fun update(transform: (BankAccountDraft) -> BankAccountDraft) {
        editor.update { it?.takeUnless { e -> e.saving }?.let { e -> e.copy(draft = transform(e.draft), invalid = null) } ?: it }
    }

    fun save() {
        val current = editor.value ?: return
        if (current.saving) return
        val account = buildBankAccount(current.draft, newId)
        if (account == null) {
            editor.value = current.copy(invalid = invalidField(current.draft))
            return
        }
        // The id stays on the draft, so a retry replaces the same account.
        editor.value = current.copy(draft = current.draft.copy(id = account.id), saving = true, saveError = null)
        safeLaunch("saveBankAccount", onError = { error ->
            editor.update { it?.copy(saving = false, saveError = ErrorMapper.toFriendlyMessage(error)) }
        }, reportError = false) {
            val acknowledged = withTimeoutOrNull(3_000) { money.save(MoneyEntry.BankAccountEntry(account)); true } == true
            editor.value = null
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
        safeLaunch("deleteBankAccount") {
            money.delete(MoneyCollection.BANK_ACCOUNTS, id)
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
            override fun <T : ViewModel> create(modelClass: Class<T>): T = NowViewModel(money, today, errorReporter, events) as T
        }
    }
}
