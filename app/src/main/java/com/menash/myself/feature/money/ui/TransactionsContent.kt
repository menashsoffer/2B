package com.menash.myself.feature.money.ui

import com.menash.myself.core.designsystem.component.SearchField
import com.menash.myself.feature.money.search.LineSearchScope
import com.menash.myself.feature.money.search.SearchPeriod

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import com.menash.myself.core.designsystem.component.DataCard
import com.menash.myself.core.designsystem.component.KnowCard
import com.menash.myself.core.designsystem.component.MoneyFigure
import com.menash.myself.feature.money.importer.LineDay
import com.menash.myself.feature.money.importer.MonthLines
import com.menash.myself.feature.money.importer.linesByDay
import java.util.Locale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.EmptyState
import com.menash.myself.core.designsystem.component.LoadingState
import com.menash.myself.core.designsystem.component.ErrorState
import com.menash.myself.core.designsystem.component.FloatingNavBarDefaults
import com.menash.myself.core.designsystem.component.PillTabs
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.TransactionsUi
import com.menash.myself.feature.money.amountText
import com.menash.myself.feature.money.importer.LineFilter
import com.menash.myself.feature.money.importer.MonthLine
import com.menash.myself.feature.money.importer.RowStatus
import java.time.YearMonth
import java.time.format.DateTimeFormatter

data class TransactionsActions(
    val onMonth: (YearMonth) -> Unit = {},
    val onFilter: (LineFilter) -> Unit = {},
    val onLine: (MonthLine) -> Unit = {},
    val onClose: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onText: (String) -> Unit = {},
    val onPeriod: (SearchPeriod) -> Unit = {},
    val onScope: (LineSearchScope) -> Unit = {},
    val onOpenMonth: (YearMonth) -> Unit = {},
)

private val filters = listOf(LineFilter.ALL, LineFilter.UNASSIGNED, LineFilter.PENDING)

/** One month's imported lines, full screen inside the money tab. Every number comes from [TransactionsUi]. */
@Composable
fun TransactionsContent(ui: TransactionsUi, actions: TransactionsActions, modifier: Modifier = Modifier) {
    if (ui.searching) {
        LineSearchContent(ui, actions, modifier)
        return
    }
    val month = ui.query.month ?: return
    val lines = ui.lines
    val state = when { ui.loadError -> TxState.ERROR; lines == null -> TxState.LOADING; lines.lines.isEmpty() -> TxState.EMPTY; else -> TxState.LINES }
    val days = lines?.let { linesByDay(ui.shown ?: it.filtered(ui.query.filter)) }.orEmpty()
    MoneyBack(actions.onClose)
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.appColors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = Spacing.s16)
            .testTag("tx_content"),
        contentPadding = FloatingNavBarDefaults.contentPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("header") { MoneySubScreen(title = stringResource(R.string.tx_title), onBack = actions.onClose) }
        item("month") { MonthSteps(month, actions.onMonth) }
        when (state) {
            TxState.ERROR -> item("error") {
                ErrorState(message = stringResource(R.string.money_load_error), onRetry = actions.onRetry, retryLabel = stringResource(R.string.money_load_retry))
            }
            TxState.LOADING -> item("loading") { LoadingState(testTag = "tx_loading") }
            TxState.EMPTY -> item("empty") {
                EmptyState(
                    title = stringResource(R.string.tx_empty_title), description = stringResource(R.string.tx_empty_detail),
                    icon = Icons.AutoMirrored.Outlined.ReceiptLong, testTag = "tx_empty",
                )
            }
            TxState.LINES -> {
                item("summary") { lines?.let { Summary(it) } }
                item("find") { lines?.let { Find(ui, it, actions) } }
                if (days.isEmpty()) item("none") { Quiet(stringResource(R.string.tx_empty_filter), Modifier.padding(horizontal = Spacing.s4).testTag("tx_empty_filter")) }
                items(days, key = { it.date.toString() }) { day -> DayLines(day, ui, actions) }
            }
        }
    }
}

private enum class TxState { ERROR, LOADING, EMPTY, LINES }

@Composable
private fun MonthSteps(month: YearMonth, onMonth: (YearMonth) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        HeaderIcon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, R.string.tx_previous_month, "tx_previous") { onMonth(month.minusMonths(1)) }
        Text(
            hebrewMonthYear(month), style = AppType.body, color = MaterialTheme.appColors.textPrimary,
            textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
        )
        HeaderIcon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, R.string.tx_next_month, "tx_next") { onMonth(month.plusMonths(1)) }
    }
}

/** What went out, and what came in when something did. */
@Composable
private fun Summary(lines: MonthLines) {
    DataCard(Modifier.testTag("tx_summary")) {
        Quiet(stringResource(R.string.tx_spent))
        MoneyFigure(lines.spent, style = AppType.number)
        if (!lines.income.isZero()) InAndOut(lines.income, lines.spent)
    }
}

/** Search, the three ways to look at the list with how many are in each, and one offer to sort what has no category. */
@Composable
private fun Find(ui: TransactionsUi, lines: MonthLines, actions: TransactionsActions) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SearchField(ui.query.text, actions.onText, placeholder = stringResource(R.string.search_in_month_placeholder), testTag = "tx_search")
        PillTabs(
            options = listOf(
                stringResource(R.string.tx_filter_all),
                counted(R.string.tx_filter_unassigned, lines.unassignedCount),
                counted(R.string.tx_filter_pending, lines.pendingCount),
            ),
            selectedIndex = filters.indexOf(ui.query.filter),
            onSelect = { actions.onFilter(filters[it]) },
            modifier = Modifier.testTag("tx_filters"),
        )
        if (lines.unassignedCount > 0 && ui.query.filter != LineFilter.UNASSIGNED) {
            KnowCard(
                stringResource(R.string.tx_sort, lines.unassignedCount), Modifier.testTag("tx_unassigned_count"),
                detail = stringResource(R.string.month_unassigned_know_detail), onClick = { actions.onFilter(LineFilter.UNASSIGNED) },
            )
        }
    }
}

@Composable
private fun counted(label: Int, count: Int): String =
    if (count > 0) stringResource(R.string.tx_filter_counted, stringResource(label), count) else stringResource(label)

/** A day, what it cost, and its lines. */
@Composable
private fun DayLines(day: LineDay, ui: TransactionsUi, actions: TransactionsActions) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.s4).semantics(mergeDescendants = true) { heading() }) {
            Quiet(day.date.format(dayTitle), Modifier.weight(1f))
            if (day.spent.isPositive()) Quiet(formatMoney(day.spent))
        }
        MoneySurface(testTag = "tx_lines") { day.lines.forEach { line -> LineRow(line, ui, actions, dated = false) } }
    }
}

private val dayTitle: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d.M", Locale.forLanguageTag("he"))
private val dayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("d.M")

@Composable
internal fun LineRow(line: MonthLine, ui: TransactionsUi, actions: TransactionsActions, dated: Boolean = true) {
    val colors = MaterialTheme.appColors
    val row = line.row
    val state = when {
        line.pending -> stringResource(R.string.tx_pending)
        row.status == RowStatus.WAITING_FX -> stringResource(R.string.tx_waiting_fx)
        line.income -> ui.incomes.firstOrNull { it.id == line.incomeId }?.name ?: stringResource(R.string.tx_income_line)
        line.unassigned -> stringResource(R.string.tx_unassigned)
        line.counted -> ui.categories.firstOrNull { it.id == line.categoryId }?.name ?: stringResource(R.string.tx_unassigned)
        else -> stringResource(R.string.tx_not_counted)
    }
    val charge = row.charge
    val original = row.originalAmount
    val amount = when {
        charge != null && line.income -> formatMoney(Money(-charge.agorot))
        charge != null -> formatMoney(charge)
        original != null -> "${amountText(original)} ${row.originalCurrency}"
        else -> null
    }
    AmountRow(
        title = ui.memory.displayName(row.description),
        amount = amount,
        detail = if (dated) stringResource(R.string.tx_line_detail, row.date.format(dayFormat), sourceLabel(row.source), state)
        else stringResource(R.string.tx_line_detail_short, state, sourceLabel(row.source)),
        detailColor = if (line.unassigned) colors.warning else null,
        amountColor = when {
            line.income -> colors.success
            line.unassigned || line.counted -> null
            else -> colors.textSecondary
        },
        action = if (line.canCategorise || line.removable || line.income) RowAction.Edit { actions.onLine(line) } else null,
        testTag = "tx_line_${line.id}",
    )
}
