package com.menash.myself.feature.money.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.DataCard
import com.menash.myself.core.designsystem.component.EmptyState
import com.menash.myself.core.designsystem.component.KnowCard
import com.menash.myself.core.designsystem.component.MoneyFigure
import com.menash.myself.core.designsystem.component.RankedBar
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.EditKind
import com.menash.myself.feature.money.MIN_HISTORY_MONTHS
import com.menash.myself.feature.money.MoneyMonth
import com.menash.myself.feature.money.MonthPickerCell
import com.menash.myself.feature.money.MonthRowKind
import com.menash.myself.feature.money.MonthStatus
import com.menash.myself.feature.money.MonthTask
import com.menash.myself.feature.money.MonthView
import com.menash.myself.feature.money.data.MoneyEntry
import com.menash.myself.feature.money.importer.LineFilter
import com.menash.myself.feature.money.newestMonth
import java.time.format.DateTimeFormatter

/** One month: half a year to pick from, what was left, where it went, and then the plan and the month's own actions. */
@Composable
internal fun MonthContent(
    money: MoneyMonth,
    months: List<MonthPickerCell>,
    expanded: Set<MonthRowKind>,
    actions: MoneyActions,
    tasks: List<MonthTask> = emptyList(),
    historyMonths: Int = 0,
) {
    val view = money.view
    val running = money.month == money.current
    val status = (view as? MonthView.Planned)?.status
    val closed = status is MonthStatus.Closed || (view as? MonthView.ActualOnly)?.closed == true
    MonthSwitcher(money, closed = closed, onPrevious = actions.onPreviousMonth, onNext = actions.onNextMonth, months = months, onShowMonth = actions.onShowMonth)
    MonthColumns(money.bigPicture.flows, money.month, actions.onShowMonth)
    actions.onResumeImport?.let {
        KnowCard(stringResource(R.string.import_pending), Modifier.testTag("money_import_pending"), icon = Icons.Outlined.FileUpload, onClick = it)
    }
    NoLinesYet(money, actions)
    if (running && view !is MonthView.Planned) NextStepCard(tasks, money.current, actions.onTask)
    when (view) {
        is MonthView.Empty -> EmptyMonth(money, view, actions)
        is MonthView.ActualOnly -> {
            ActualCard(money, view)
            UnassignedCard(view.unassigned, actions)
            CategoryRanking(view.top, view.unassigned, soFar = running, actions)
        }
        is MonthView.Planned -> PlannedMonth(money, view, expanded, tasks, actions)
    }
    MonthLinks(money, closed, actions, historyMonths)
}

/** A month without a single line says so, and points at the newest one that has some. */
@Composable
private fun NoLinesYet(money: MoneyMonth, actions: MoneyActions) {
    val newest = newestMonth(money.bigPicture.flows) ?: return
    val empty = when (val view = money.view) {
        is MonthView.Empty -> true
        is MonthView.Planned -> view.importedLines == 0 && view.status !is MonthStatus.Closed
        is MonthView.ActualOnly -> false
    }
    if (!empty || newest.month >= money.month) return
    KnowCard(
        stringResource(R.string.month_no_lines, hebrewMonthName(money.month.month)), Modifier.testTag("money_no_lines"),
        detail = stringResource(R.string.month_no_lines_detail, hebrewMonthName(newest.month.month)), icon = Icons.Outlined.EventBusy,
        onClick = { actions.onShowMonth(newest.month) },
    )
}

@Composable
private fun EmptyMonth(money: MoneyMonth, view: MonthView.Empty, actions: MoneyActions) {
    if (view.usdRateMissing) UsdMissingChip()
    if (newestMonth(money.bigPicture.flows) != null && money.month != money.current) return
    EmptyState(
        title = stringResource(R.string.money_empty_title),
        description = stringResource(R.string.money_empty_description),
        icon = Icons.Outlined.AccountBalanceWallet,
        actionLabel = stringResource(R.string.money_empty_action),
        onActionClick = actions.onStart,
        testTag = "money_empty",
    )
}

/** What was left of the month, and the two amounts it comes from. */
@Composable
private fun ActualCard(money: MoneyMonth, view: MonthView.ActualOnly) {
    val name = hebrewMonthName(money.month.month)
    val short = view.saving.isNegative()
    DataCard(Modifier.testTag("money_actual_only")) {
        Quiet(stringResource(if (short) R.string.month_missing_in else R.string.month_left_in, name))
        MoneyFigure(if (short) Money.ZERO - view.saving else view.saving, Modifier.testTag("money_actual_saving"),
            color = if (short) MaterialTheme.appColors.danger else MaterialTheme.appColors.textPrimary)
        InAndOut(view.income, view.spent)
    }
}

@Composable
internal fun InAndOut(income: Money, spent: Money) {
    val most = maxOf(income.agorot, spent.agorot).coerceAtLeast(1L).toFloat()
    RankedBar(stringResource(R.string.month_in), formatMoney(income), income.agorot / most)
    RankedBar(stringResource(R.string.month_out), formatMoney(spent), spent.agorot / most, color = AreaTone.Amber.color)
}

@Composable
private fun UnassignedCard(amount: Money?, actions: MoneyActions) {
    if (amount == null) return
    KnowCard(
        stringResource(R.string.month_unassigned_know, formatMoney(amount)), Modifier.testTag("money_unassigned_know"),
        detail = stringResource(R.string.month_unassigned_know_detail), icon = Icons.Outlined.AutoAwesome,
        onClick = { actions.onTransactions(LineFilter.UNASSIGNED) },
    )
}

@Composable
private fun PlannedMonth(money: MoneyMonth, view: MonthView.Planned, expanded: Set<MonthRowKind>, tasks: List<MonthTask>, actions: MoneyActions) {
    val running = money.month == money.current
    DataCard(Modifier.testTag("money_surplus")) {
        val status = view.status
        if (status != null) MonthStatusHeadline(status, onAddCurrent = { actions.onAddKind(EditKind.VARIABLE) }, onTransactions = actions.onTransactions)
        else MoneyFigure(view.plan.expectedSurplus, Modifier.testTag("money_surplus_value"))
        if (view.importedLines == 0) {
            StackedBar(view.bar)
            BarLegend(view.bar)
        }
        if (view.usdRateMissing) UsdMissingChip()
    }
    if (running) NextStepCard(tasks, money.current, actions.onTask)
    MonthCharts(view, actions, soFar = running)
    SectionTitle(stringResource(R.string.month_plan))
    MoneySurface(testTag = "money_rows") { view.rows.forEach { row -> PlanRow(row, row.kind in expanded, actions) } }
    if (view.cardCharges.isNotEmpty()) {
        SectionTitle(stringResource(R.string.money_card_charges))
        MoneySurface(testTag = "money_card_charges") {
            val dayFormat = DateTimeFormatter.ofPattern("d.M")
            view.cardCharges.forEach { charge ->
                AmountRow(title = charge.card.name, detail = stringResource(R.string.money_card_charge_date, charge.date.format(dayFormat)),
                    amount = formatMoney(charge.amount), action = RowAction.Edit { actions.onEdit(MoneyEntry.CardEntry(charge.card)) })
            }
        }
    }
}

/** Where else this month leads. Each has an icon, so the list is scanned and not read. */
@Composable
private fun MonthLinks(money: MoneyMonth, closed: Boolean, actions: MoneyActions, historyMonths: Int) {
    val planned = money.view is MonthView.Planned
    val lines = when (val view = money.view) {
        is MonthView.ActualOnly -> view.importedLines
        is MonthView.Planned -> view.importedLines
        is MonthView.Empty -> 0
    }
    val pending = money.pendingClose.firstOrNull().takeIf { money.month == money.current }
    MoneySurface(testTag = "money_month_links") {
        if (lines > 0) AmountRow(stringResource(R.string.tx_entry), null, detail = stringResource(R.string.tx_entry_detail, lines),
            leadingIcon = Icons.AutoMirrored.Outlined.ReceiptLong, action = RowAction.Open { actions.onTransactions(LineFilter.ALL) }, testTag = "money_lines")
        if (money.month == money.current && !planned && historyMonths >= MIN_HISTORY_MONTHS) AmountRow(stringResource(R.string.plan_history_entry, historyMonths), null,
            detail = stringResource(R.string.plan_history_entry_detail), leadingIcon = Icons.Outlined.AutoAwesome,
            action = RowAction.Open(actions.onPlanFromHistory), testTag = "money_plan_from_history")
        if (closed) AmountRow(stringResource(R.string.summary_entry), null, detail = stringResource(R.string.summary_entry_detail),
            leadingIcon = Icons.Outlined.BarChart, action = RowAction.Open { actions.onMonthSummary(money.month) }, testTag = "money_month_summary")
        if (pending != null) AmountRow(
            if (money.pendingClose.size == 1) stringResource(R.string.history_close_pending, hebrewMonthYear(pending))
            else stringResource(R.string.history_close_pending_count, money.pendingClose.size), null,
            leadingIcon = Icons.Outlined.Lock, action = RowAction.Open(actions.onCloseMonth), testTag = "money_close_month")
        if (money.month < money.current) AmountRow(stringResource(R.string.close_entry), null, detail = stringResource(R.string.close_entry_detail).takeIf { planned },
            leadingIcon = Icons.Outlined.Lock, action = RowAction.Open(actions.onCloseMonth), testTag = "money_close_month")
        AmountRow(
            if (money.current.monthValue == 1) stringResource(R.string.period_year_entry, money.current.year - 1) else stringResource(R.string.period_entry), null,
            detail = stringResource(R.string.period_entry_detail), leadingIcon = Icons.Outlined.DateRange, action = RowAction.Open(actions.onPeriod), testTag = "money_period")
    }
}
