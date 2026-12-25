package com.menash.myself.feature.update

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.hours.domain.WorkDay
import com.menash.myself.feature.money.domain.CarCharge
import java.time.LocalDate

/** The rows that differ from what is stored. [replaced] of them already exist and will change. */
data class Changes<T>(val write: List<T> = emptyList(), val replaced: Int = 0) {
    val added: Int get() = write.size - replaced
}

data class UpdatePlan(
    val charges: Changes<CarCharge> = Changes(),
    val days: Changes<WorkDay> = Changes(),
    /** Null when the settings stay as they are. */
    val settings: HoursSettings? = null,
) {
    val isEmpty: Boolean get() = charges.write.isEmpty() && days.write.isEmpty() && settings == null
    val chargesTotal: Money get() = charges.write.fold(Money.ZERO) { sum, charge -> sum + charge.total }
}

/** Opening the same file twice plans nothing the second time. */
fun planUpdate(
    file: UpdateFile,
    charges: List<CarCharge>,
    days: Map<LocalDate, WorkDay>,
    settings: HoursSettings,
): UpdatePlan = UpdatePlan(
    charges = changes(file.charges, charges.associateBy { it.id }) { it.id },
    days = changes(file.days, days) { it.date },
    settings = file.settings?.takeIf { it != settings },
)

private fun <K, T> changes(incoming: List<T>, stored: Map<K, T>, key: (T) -> K): Changes<T> {
    val write = incoming.filter { stored[key(it)] != it }
    return Changes(write, write.count { key(it) in stored })
}
