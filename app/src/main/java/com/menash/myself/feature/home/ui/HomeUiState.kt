package com.menash.myself.feature.home.ui

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.hours.domain.MonthHours
import com.menash.myself.feature.learning.domain.DayProgress
import com.menash.myself.feature.money.BigPicture
import com.menash.myself.feature.money.MonthTask
import com.menash.myself.feature.money.SourceFreshness

/**
 * [moneySurplus] is the engine's expected surplus for this month; null while the month is not set up.
 * [moneyLeftForCurrent] is "נשאר לשוטפות" once this month has imported lines and a current budget: it leads,
 * as on the month tab. [moneyTasks] and [moneyFreshness] come from the same moneyOverview as the month tab.
 */
data class HomeUiState(
    val firstName: String? = null,
    val moneySurplus: Money? = null,
    val moneyLeftForCurrent: Money? = null,
    /** The budget [moneyLeftForCurrent] is left of; it sets how full the money vessel is. */
    val moneyCurrentBudget: Money? = null,
    /** This month of work; null until the person reported a day. */
    val hours: MonthHours? = null,
    val moneyTasks: List<MonthTask> = emptyList(),
    val moneyFreshness: SourceFreshness? = null,
    /** The money tab's own picture, for the newest month with lines and the tiles. Null until money is read. */
    val picture: BigPicture? = null,
    /** Today's videos; null until the person saved one. */
    val learning: DayProgress? = null,
)
