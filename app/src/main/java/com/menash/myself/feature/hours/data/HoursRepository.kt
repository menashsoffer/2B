package com.menash.myself.feature.hours.data

import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.hours.domain.WorkDay
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class HoursData(
    val signedIn: Boolean = true,
    /** False until the signed-in user's days were read. */
    val ready: Boolean = false,
    val days: Map<LocalDate, WorkDay> = emptyMap(),
    val settings: HoursSettings = HoursSettings(),
    /** Newest first. */
    val updates: List<HoursUpdate> = emptyList(),
)

/** The work hours of one person. They are private: the household never sees them. */
interface HoursRepository {
    fun observe(): Flow<HoursData>

    /** Writes the update's day and the update itself together, so the log can never miss a write. */
    suspend fun write(update: HoursUpdate)

    suspend fun saveSettings(settings: HoursSettings)

    /** Puts the day back and marks the update undone, in one write. */
    suspend fun undo(plan: UndoPlan.Restore)
}

sealed interface UndoPlan {
    /** [restore] puts the day back; [original] is marked undone in the same write. */
    data class Restore(val original: HoursUpdate, val restore: WorkDay?) : UndoPlan

    /** The day changed since that update, so undoing would throw away the newer change. */
    data object Conflict : UndoPlan
}

fun planUndo(update: HoursUpdate, current: WorkDay?): UndoPlan =
    if (update.undone || current != update.after) UndoPlan.Conflict
    else UndoPlan.Restore(update.copy(undone = true), update.before)
