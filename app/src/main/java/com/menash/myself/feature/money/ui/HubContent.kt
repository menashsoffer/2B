package com.menash.myself.feature.money.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.AreaLabel
import com.menash.myself.core.designsystem.component.ColorKey
import com.menash.myself.core.designsystem.component.DataCard
import com.menash.myself.core.designsystem.component.MiniColumns
import com.menash.myself.core.designsystem.component.MoneyFigure
import com.menash.myself.core.designsystem.component.SplitBar
import com.menash.myself.core.designsystem.component.charts.LineChart
import com.menash.myself.core.designsystem.component.charts.LinePoint
import com.menash.myself.core.designsystem.component.arriving
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.BigPicture
import com.menash.myself.feature.money.FlowState
import com.menash.myself.feature.money.MonthFlowPoint
import com.menash.myself.feature.money.WorthKind
import com.menash.myself.feature.money.left
import com.menash.myself.feature.money.newestMonth
import com.menash.myself.feature.money.worthParts

/** The money tab: what there is, how the newest month went, and one tile for every area. */
@Composable
fun HubContent(picture: BigPicture, actions: MoneyActions) {
    WorthCard(picture, actions)
    NewestMonthCard(picture, actions)
    HubTiles(picture, actions)
    WorthHistory(picture)
    HubDetails(picture, actions)
}

@Composable
private fun WorthCard(picture: BigPicture, actions: MoneyActions) {
    val colors = MaterialTheme.appColors
    DataCard(Modifier.arriving(0).testTag("money_net_worth")) {
        val worth = picture.totalWorth
        if (worth == null) {
            Text(stringResource(R.string.money_net_worth_empty), style = AppType.body, color = colors.textPrimary)
            return@DataCard
        }
        Text(stringResource(R.string.hub_worth_caption), style = AppType.caption, color = colors.textSecondary)
        MoneyFigure(worth)
        val parts = worthParts(picture)
        // A share of the whole is honest only while nothing is negative.
        if (parts.size > 1 && parts.none { it.amount.isNegative() }) SplitBar(parts.map { it.amount.agorot to worthTone(it.kind).color })
        if (parts.size > 1) Column {
            parts.forEach { part ->
                WorthRow(part.kind, part.amount, onClick = when (part.kind) {
                    WorthKind.PORTFOLIO -> actions.onInvestments
                    WorthKind.PENSION -> actions.onPension
                    WorthKind.ACCOUNTS -> actions.onNow
                })
            }
        }
    }
}

private fun worthTone(kind: WorthKind): AreaTone = when (kind) {
    WorthKind.PORTFOLIO -> AreaTone.Violet
    WorthKind.PENSION -> AreaTone.Blue
    WorthKind.ACCOUNTS -> AreaTone.Teal
}

@Composable
private fun WorthRow(kind: WorthKind, amount: Money, onClick: () -> Unit) {
    val name = stringResource(
        when (kind) {
            WorthKind.PORTFOLIO -> R.string.hub_worth_portfolio
            WorthKind.PENSION -> R.string.hub_worth_pension
            WorthKind.ACCOUNTS -> R.string.hub_worth_accounts
        },
    )
    DotRow(name, formatMoney(amount), worthTone(kind).color, onClick = onClick, danger = amount.isNegative(), testTag = "money_worth_${kind.name.lowercase()}")
}

@Composable
private fun NewestMonthCard(picture: BigPicture, actions: MoneyActions) {
    val colors = MaterialTheme.appColors
    val newest = newestMonth(picture.flows)
    val open = {
        newest?.let { actions.onShowMonth(it.month) }
        actions.onSelectTab(MoneyTabMonth)
    }
    DataCard(Modifier.arriving(1).testTag("money_hub_month"), onClick = open) {
        if (newest == null) {
            AreaLabel(Icons.Outlined.CalendarMonth, stringResource(R.string.hub_month_start), AreaTone.Teal, open = true)
            Text(stringResource(R.string.hub_month_start_detail), style = AppType.caption, color = colors.textSecondary)
            return@DataCard
        }
        AreaLabel(Icons.Outlined.CalendarMonth, hebrewMonthName(newest.month.month), AreaTone.Teal, open = true)
        LeftLine(newest)
        val known = picture.flows.filter { it.state != FlowState.MISSING }
        if (known.size > 1) {
            MiniColumns(known.map { it.left.agorot }, AreaTone.Teal, highlight = known.lastIndex)
            Text(stringResource(R.string.hub_six_months), style = AppType.caption, color = colors.textSecondary)
        }
    }
}

/** "₪3,250 נשארו מתוך 26,400", or how much more went out than came in. */
@Composable
internal fun LeftLine(flow: MonthFlowPoint) {
    val colors = MaterialTheme.appColors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        MoneyFigure(flow.left, style = AppType.number)
        Text(
            if (flow.left.isNegative()) stringResource(R.string.hub_over) else stringResource(R.string.hub_left_of, formatMoney(flow.income)),
            style = AppType.caption, color = colors.textSecondary,
        )
    }
}

/** The worth over time, once two month ends are known. Before that there is nothing to draw, so nothing is shown. */
@Composable
private fun WorthHistory(picture: BigPicture) {
    val points = picture.worth.map { LinePoint(hebrewMonthYear(it.month), it.worth?.agorot) }
    if (picture.netWorth == null || points.count { it.value != null } < 2) return
    SectionTitle(stringResource(R.string.chart_worth))
    DataCard(Modifier.testTag("money_chart_worth")) { LineChart(points, { formatMoney(Money(it)) }, testTag = "chart_worth") }
}

/** Income and spending as keys under a pair of columns. */
@Composable
internal fun FlowKeys(flow: MonthFlowPoint) {
    Row(Modifier.padding(top = Spacing.s4), horizontalArrangement = Arrangement.spacedBy(Spacing.s24)) {
        ColorKey(stringResource(R.string.month_in), AreaTone.Teal.color, value = formatMoney(flow.income))
        ColorKey(stringResource(R.string.month_out), AreaTone.Amber.color, value = formatMoney(flow.expenses))
    }
}
