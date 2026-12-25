package com.menash.myself.feature.hours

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
import com.menash.myself.feature.hours.data.UndoPlan
import com.menash.myself.feature.hours.data.planUndo
import com.menash.myself.feature.hours.domain.CalendarDay
import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.HoursCalculator
import com.menash.myself.feature.hours.domain.MonthHours
import com.menash.myself.feature.hours.domain.WorkCalendar
import com.menash.myself.feature.hours.domain.WorkDay
import com.menash.myself.feature.money.dayChanges
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

data class DayEditor(
    val draft: DayDraft,
    /** The saved day the draft started from; a newer one is never overwritten silently. */
    val opened: WorkDay?,
    val calendar: CalendarDay? = null,
    val error: DayError? = null,
    val confirmDelete: Boolean = false,
    val saving: Boolean = false,
    val saveError: String? = null,
)

/** A write by Claude, and whether it can still be undone without losing something newer. */
data class ClaudeUpdate(val update: HoursUpdate, val undoable: Boolean)

data class HoursUi(
    val signedIn: Boolean = true,
    val ready: Boolean = false,
    val today: LocalDate = LocalDate.EPOCH,
    /** Null until the days are read. */
    val month: MonthHours? = null,
    val quotaMinutes: Int = 0,
    /** When the open entry of today started; null when not at work. */
    val atWorkSince: LocalTime? = null,
    val clockBusy: Boolean = false,
    val claude: List<ClaudeUpdate> = emptyList(),
    val editor: DayEditor? = null,
    val settings: SettingsEditor? = null,
) {
    val isCurrentMonth: Boolean get() = month?.month == YearMonth.from(today)
}

/** "שעות": one month of work against its target, and the clock. */
class HoursViewModel(
    private val hours: HoursRepository,
    private val today: () -> LocalDate,
    errorReporter: ErrorReporter,
    private val events: UiEvents? = null,
    days: Flow<LocalDate> = dayChanges(today),
    private val now: () -> LocalTime = { LocalTime.now(ZoneId.of("Asia/Jerusalem")) },
    private val millis: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : BaseViewModel(errorReporter) {

    /** Null follows the calendar, so the screen moves on by itself when a month ends. */
    private val picked = MutableStateFlow<YearMonth?>(null)
    private val editor = MutableStateFlow<DayEditor?>(null)
    private val settings = MutableStateFlow<SettingsEditor?>(null)
    private val clockBusy = MutableStateFlow(false)
    private val data: StateFlow<HoursData> = hours.observe().stateIn(viewModelScope, SharingStarted.Eagerly, HoursData())

    val ui: StateFlow<HoursUi> = combine(data, picked, combine(editor, settings, ::Pair), days, clockBusy) { data, month, (editor, settings), day, busy ->
        HoursUi(
            signedIn = data.signedIn,
            ready = data.ready,
            today = day,
            month = if (data.ready) HoursCalculator(data.settings).month(month ?: YearMonth.from(day), data.days, day) else null,
            quotaMinutes = data.settings.overtimeQuotaMinutes,
            atWorkSince = data.days[day]?.takeIf { it.type == DayType.WORK }?.punches?.lastOrNull()?.takeIf { it.end == null }?.start,
            clockBusy = busy,
            claude = data.updates.filter { it.source == HoursSource.CLAUDE && !it.undone }.take(SHOWN_UPDATES)
                .map { ClaudeUpdate(it, planUndo(it, data.days[it.date]) is UndoPlan.Restore) },
            editor = editor,
            settings = settings,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HoursUi())

    fun moveMonth(by: Long) {
        val next = (picked.value ?: YearMonth.from(today())).plusMonths(by)
        picked.value = next.takeIf { it != YearMonth.from(today()) }
    }

    fun clock() {
        if (!data.value.ready || clockBusy.value) return
        val date = today()
        val report = data.value.days[date]
        when (val step = clockStep(date, now(), report)) {
            ClockStep.Ask -> edit(date)
            is ClockStep.Write -> {
                clockBusy.value = true
                safeLaunch("clockHours", onError = { clockBusy.value = false }) {
                    write(report, step.day, date)
                    clockBusy.value = false
                }
            }
        }
    }

    fun edit(date: LocalDate) {
        if (!data.value.ready) return
        val day = data.value.days[date]
        editor.value = DayEditor(dayDraftOf(date, day), day, WorkCalendar.Municipality[date])
    }

    fun update(transform: (DayDraft) -> DayDraft) {
        editor.update { if (it == null || it.saving) it else it.copy(draft = transform(it.draft), error = null) }
    }

    fun save() {
        val current = editor.value?.takeUnless { it.saving } ?: return
        when (val result = buildDay(current.draft, today())) {
            is DayResult.Invalid -> editor.value = current.copy(error = result.error)
            is DayResult.Valid -> submit(current, result.day)
        }
    }

    fun requestDelete(confirm: Boolean) {
        editor.update { if (it?.saving == true) it else it?.copy(confirmDelete = confirm) }
    }

    fun delete() {
        val current = editor.value?.takeUnless { it.saving || it.opened == null } ?: return
        submit(current.copy(confirmDelete = false), null)
    }

    fun dismiss() {
        if (editor.value?.saving != true) editor.value = null
    }

    fun editSettings() {
        val month = ui.value.month?.month ?: return
        settings.value = SettingsEditor(month, settingsDraftOf(data.value.settings, month))
    }

    fun updateSettings(transform: (SettingsDraft) -> SettingsDraft) {
        settings.update { if (it == null || it.saving) it else it.copy(draft = transform(it.draft), invalid = false) }
    }

    fun saveSettings() {
        val current = settings.value?.takeUnless { it.saving } ?: return
        val built = buildSettings(current.draft, data.value.settings, current.month)
        if (built == null) {
            settings.value = current.copy(invalid = true)
            return
        }
        settings.value = current.copy(saving = true, saveError = null)
        safeLaunch("saveHoursSettings", onError = { error ->
            settings.update { it?.copy(saving = false, saveError = ErrorMapper.toFriendlyMessage(error)) }
        }, reportError = false) {
            send { hours.saveSettings(built) }
            settings.value = null
        }
    }

    fun dismissSettings() {
        if (settings.value?.saving != true) settings.value = null
    }

    fun undo(update: HoursUpdate) {
        val plan = planUndo(update, data.value.days[update.date]) as? UndoPlan.Restore ?: return
        safeLaunch("undoHours") { send { hours.undo(plan) } }
    }

    private fun submit(current: DayEditor, day: WorkDay?) {
        val date = current.draft.date
        val saved = data.value.days[date]
        if (saved != current.opened) {
            // Someone wrote this day meanwhile. The next save is a decision, so it goes through.
            editor.value = current.copy(opened = saved, error = DayError.CHANGED)
            return
        }
        if (saved == day) {
            editor.value = null
            return
        }
        editor.value = current.copy(saving = true, saveError = null)
        safeLaunch("saveHours", onError = { error ->
            editor.update { it?.copy(saving = false, saveError = ErrorMapper.toFriendlyMessage(error)) }
        }, reportError = false) {
            write(saved, day, date)
            editor.value = null
        }
    }

    private suspend fun write(before: WorkDay?, after: WorkDay?, date: LocalDate) = send(deleted = after == null) {
        hours.write(HoursUpdate(newId(), date, HoursSource.APP, millis(), before, after))
    }

    /** Offline the write waits on the device, so the screen does not wait for the server. */
    private suspend fun send(deleted: Boolean = false, block: suspend () -> Unit) {
        val acknowledged = withTimeoutOrNull(3_000) { block(); true } == true
        events?.send(if (!acknowledged) UiEvent.SavedOffline else if (deleted) UiEvent.DELETED else UiEvent.MONEY_SAVED)
    }

    companion object {
        private const val SHOWN_UPDATES = 5

        fun factory(hours: HoursRepository, today: () -> LocalDate, errorReporter: ErrorReporter, events: UiEvents? = null): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = HoursViewModel(hours, today, errorReporter, events) as T
            }
    }
}
