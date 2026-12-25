package com.menash.myself.feature.money.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.menash.myself.feature.money.MoneyPlace
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Depth preserves the existing nested flows: close → import, maaser → transactions and close → month summary. */
sealed class MoneyDestination(val depth: Int) {
    data object Root : MoneyDestination(0)
    data object Goals : MoneyDestination(1)
    data object Tithe : MoneyDestination(1)
    data object Car : MoneyDestination(1)
    data object Charging : MoneyDestination(1)
    data object Now : MoneyDestination(1)
    data object Investments : MoneyDestination(1)
    data object Pension : MoneyDestination(1)
    data object Insurance : MoneyDestination(1)
    data object Close : MoneyDestination(1)
    data object Subscriptions : MoneyDestination(1)
    data object Period : MoneyDestination(1)
    data object Transactions : MoneyDestination(2)
    data object Summary : MoneyDestination(2)
    data object Import : MoneyDestination(3)
    data object Trend : MoneyDestination(3)
}

val LocalMoneyBackActive = staticCompositionLocalOf { true }

data class MoneyOpenFlags(
    val importing: Boolean = false,
    val transactions: Boolean = false,
    val goals: Boolean = false,
    val tithe: Boolean = false,
    val car: Boolean = false,
    val pension: Boolean = false,
    val close: Boolean = false,
    val subscriptions: Boolean = false,
    val period: Boolean = false,
    val summary: Boolean = false,
    val trend: Boolean = false,
    val charging: Boolean = false,
    val now: Boolean = false,
    val insurance: Boolean = false,
)

fun moneyDestination(flags: MoneyOpenFlags): MoneyDestination = when {
    flags.importing -> MoneyDestination.Import
    flags.transactions -> MoneyDestination.Transactions
    flags.trend -> MoneyDestination.Trend
    flags.summary -> MoneyDestination.Summary
    flags.goals -> MoneyDestination.Goals
    flags.tithe -> MoneyDestination.Tithe
    flags.car -> MoneyDestination.Car
    flags.charging -> MoneyDestination.Charging
    flags.now -> MoneyDestination.Now
    flags.pension -> MoneyDestination.Pension
    flags.insurance -> MoneyDestination.Insurance
    flags.close -> MoneyDestination.Close
    flags.subscriptions -> MoneyDestination.Subscriptions
    flags.period -> MoneyDestination.Period
    else -> MoneyDestination.Root
}

/** Second tap on כסף. [AppShell] sends it; the money screen closes its stack and scrolls up. */
class MoneyReselectBus {
    private val events = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val ticks: SharedFlow<Unit> = events.asSharedFlow()
    fun send() { events.tryEmit(Unit) }
}

val LocalMoneyReselect = staticCompositionLocalOf { MoneyReselectBus() }

internal fun MoneyPlace?.toMoneyDestination(): MoneyDestination = when (this) {
    null -> MoneyDestination.Root
    MoneyPlace.Goals -> MoneyDestination.Goals
    MoneyPlace.Tithe -> MoneyDestination.Tithe
    MoneyPlace.Car -> MoneyDestination.Car
    MoneyPlace.Charging -> MoneyDestination.Charging
    MoneyPlace.Now -> MoneyDestination.Now
    MoneyPlace.Investments -> MoneyDestination.Investments
    MoneyPlace.Pension -> MoneyDestination.Pension
    MoneyPlace.Insurance -> MoneyDestination.Insurance
    MoneyPlace.Subscriptions -> MoneyDestination.Subscriptions
    MoneyPlace.Period -> MoneyDestination.Period
    MoneyPlace.Close -> MoneyDestination.Close
    MoneyPlace.Summary -> MoneyDestination.Summary
    MoneyPlace.Transactions -> MoneyDestination.Transactions
    MoneyPlace.Trend -> MoneyDestination.Trend
    MoneyPlace.Import -> MoneyDestination.Import
}
