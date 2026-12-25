package com.menash.myself.feature.home.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.AreaLabel
import com.menash.myself.core.designsystem.component.BigFigure
import com.menash.myself.core.designsystem.component.DataCard
import com.menash.myself.core.designsystem.component.KnowCard
import com.menash.myself.core.designsystem.component.LevelBar
import com.menash.myself.core.designsystem.component.MoneyFigure
import com.menash.myself.core.designsystem.component.TileGrid
import com.menash.myself.core.designsystem.component.TileSpec
import com.menash.myself.core.designsystem.component.arriving
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.hours.domain.MonthHours
import com.menash.myself.feature.hours.domain.paceShare
import com.menash.myself.feature.hours.ui.PaceLine
import com.menash.myself.feature.hours.ui.hoursText
import com.menash.myself.feature.learning.domain.DayProgress
import com.menash.myself.feature.money.MoneyArea
import com.menash.myself.feature.money.MonthFlowPoint
import com.menash.myself.feature.money.newestMonth
import com.menash.myself.feature.money.ui.InAndOut
import com.menash.myself.feature.money.ui.LeftLine
import com.menash.myself.feature.money.ui.Quiet
import com.menash.myself.feature.money.ui.chargingTile
import com.menash.myself.feature.money.ui.formatMoney
import com.menash.myself.feature.money.ui.hebrewMonthName
import com.menash.myself.feature.money.ui.insuranceTile
import com.menash.myself.feature.money.ui.investmentsTile
import java.time.YearMonth
import kotlin.math.roundToInt

/** What the money card and the note above it show. The running budget leads; without one, the newest month with lines. */
@Composable
internal fun HomeMoneyCard(state: HomeUiState, onOpen: () -> Unit) {
    val left = state.moneyLeftForCurrent
    val newest = state.picture?.let { newestMonth(it.flows) }
    DataCard(Modifier.arriving(1).testTag("home_money"), onClick = onOpen) {
        when {
            left != null -> Budget(left, state.moneyCurrentBudget)
            newest != null -> {
                MoneyLabel(stringResource(R.string.home_money_in, hebrewMonthName(newest.month.month)))
                LeftLine(newest)
                InAndOut(newest.income, newest.expenses)
            }
            state.moneySurplus != null -> {
                MoneyLabel(stringResource(R.string.home_money_planned))
                MoneyFigure(state.moneySurplus, style = AppType.number)
            }
            else -> {
                MoneyLabel(stringResource(R.string.nav_money))
                Quiet(stringResource(R.string.home_money_message))
            }
        }
    }
}

@Composable
private fun MoneyLabel(text: String) = AreaLabel(Icons.Outlined.AccountBalanceWallet, text, AreaTone.Teal, open = true)

@Composable
private fun Budget(left: Money, budget: Money?) {
    MoneyLabel(stringResource(R.string.status_left_for_current))
    MoneyFigure(left, style = AppType.number)
    if (budget == null || !budget.isPositive()) return
    LevelBar((left.agorot.toDouble() / budget.agorot).toFloat(), splashKey = left)
    Quiet(stringResource(R.string.home_money_of_budget, formatMoney(budget)))
}

/** The new month has no lines yet: say so, and which month the numbers are from. */
@Composable
internal fun NoLinesNote(state: HomeUiState, today: YearMonth, onOpen: () -> Unit) {
    val newest: MonthFlowPoint = state.picture?.let { newestMonth(it.flows) } ?: return
    if (newest.month >= today || state.moneyLeftForCurrent != null) return
    KnowCard(
        stringResource(R.string.month_no_lines, hebrewMonthName(today.month)), Modifier.testTag("home_no_lines"),
        detail = stringResource(R.string.home_no_lines_detail, hebrewMonthName(newest.month.month)), icon = Icons.Outlined.EventBusy, onClick = onOpen,
    )
}

/** The hours so far, how far that is to the target, and whether it is on pace. */
@Composable
internal fun HomeHoursCard(month: MonthHours, onOpen: () -> Unit) {
    DataCard(Modifier.arriving(0).testTag("home_hours"), onClick = onOpen) {
        AreaLabel(Icons.Outlined.Schedule, stringResource(R.string.home_hours_in, hebrewMonthName(month.month.month)), AreaTone.Teal, open = true)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            BigFigure(month.credited.roundToInt().toLong(), { hoursText(it.toDouble()) }, style = AppType.number)
            if (month.target > 0) Quiet(stringResource(R.string.home_hours_of, hoursText(month.target)))
        }
        if (month.target > 0) LevelBar((month.credited / month.target).toFloat(), mark = paceShare(month), splashKey = month.credited)
        PaceLine(month)
    }
}

/** The areas that already have something to show, each opening its own screen. */
@Composable
internal fun HomeTiles(state: HomeUiState, onArea: (MoneyArea) -> Unit, onLearning: () -> Unit) {
    val picture = state.picture
    val tiles = listOfNotNull(
        picture?.investments?.let { investmentsTile(it) { onArea(MoneyArea.INVESTMENTS) } },
        picture?.charging?.let { chargingTile(it) { onArea(MoneyArea.CHARGING) } },
        picture?.insurance?.let { insuranceTile(it) { onArea(MoneyArea.INSURANCE) } },
        state.learning?.let { learningTile(it, onLearning) },
    )
    if (tiles.isNotEmpty()) TileGrid(tiles)
}

@Composable
private fun learningTile(day: DayProgress, onClick: () -> Unit) = TileSpec(
    Icons.Outlined.OndemandVideo, stringResource(R.string.nav_learning), AreaTone.Amber,
    { Text(stringResource(R.string.home_learning_count, day.count, day.goal), style = AppType.numberCompact, color = MaterialTheme.appColors.textPrimary) },
    stringResource(R.string.home_learning_note), "home_learning", onClick,
    { LevelBar(day.level, color = AreaTone.Amber.color, height = 10.dp, splashKey = day.count) },
)
