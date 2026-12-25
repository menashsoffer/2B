package com.menash.myself.feature.money.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.ColumnPair
import com.menash.myself.core.designsystem.component.DataCard
import com.menash.myself.core.designsystem.component.GroupTitle
import com.menash.myself.core.designsystem.component.PairColumns
import com.menash.myself.core.designsystem.component.RankedBar
import com.menash.myself.core.designsystem.component.charts.ChartTone
import com.menash.myself.core.designsystem.component.charts.PlanActualBars
import com.menash.myself.core.designsystem.component.charts.PlanActualItem
import com.menash.myself.core.designsystem.theme.AppShapes
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.CategoryTop
import com.menash.myself.feature.money.FlowState
import com.menash.myself.feature.money.MonthFlowPoint
import com.menash.myself.feature.money.MonthRowKind
import com.menash.myself.feature.money.MonthView
import com.menash.myself.feature.money.TopCategory
import com.menash.myself.feature.money.UsualGap
import com.menash.myself.feature.money.classBars
import com.menash.myself.feature.money.importer.LineFilter
import com.menash.myself.feature.money.usualGap
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private val formatAgorot: (Long) -> String = { formatMoney(Money(it)) }

private fun classTone(kind: MonthRowKind?): ChartTone = when (kind) {
    MonthRowKind.FIXED -> ChartTone.Strong
    MonthRowKind.CURRENT -> ChartTone.Accent
    MonthRowKind.PERIODIC -> ChartTone.Warning
    MonthRowKind.INSTALLMENTS -> ChartTone.Neutral
    else -> ChartTone.Neutral
}

/** The month's charts: plan vs actual per class, then the largest categories. Nothing before an import. */
@Composable
internal fun MonthCharts(view: MonthView.Planned, actions: MoneyActions, soFar: Boolean = false) {
    val bars = classBars(view)
    if (bars.isEmpty()) return
    val unassignedLabel = stringResource(R.string.chart_unassigned)
    val items = bars.map { bar ->
        PlanActualItem(
            label = bar.kind?.let { rowLabel(it) } ?: unassignedLabel,
            actual = bar.actual.agorot,
            plan = bar.plan?.agorot,
            tone = classTone(bar.kind),
            key = bar.kind?.name ?: "UNASSIGNED",
        )
    }
    SectionTitle(stringResource(R.string.chart_month_classes))
    MoneySurface(testTag = "money_chart_classes") {
        PlanActualBars(
            items = items,
            format = formatAgorot,
            modifier = Modifier.padding(horizontal = Spacing.s16, vertical = Spacing.s8),
            onClick = { item ->
                val kind = MonthRowKind.entries.firstOrNull { it.name == item.key }
                if (kind != null) actions.onToggleRow(kind) else actions.onTransactions(LineFilter.UNASSIGNED)
            },
            testTag = "chart_classes",
        )
    }
    CategoryRanking(view.top, view.unassigned, soFar, actions)
}

/**
 * Where the money went, largest first: each category with its amount, and whether that is as usual. Spending with no
 * category takes its own place in the order, in the colour of things that wait. [soFar] is a month still running:
 * it has spent less than usual in every category, so that is not said.
 */
@Composable
internal fun CategoryRanking(top: CategoryTop, unassigned: Money?, soFar: Boolean, actions: MoneyActions) {
    if (top.shown.isEmpty() && unassigned == null) return
    GroupTitle(
        stringResource(R.string.month_where), actionIcon = Icons.AutoMirrored.Outlined.ReceiptLong,
        actionLabel = stringResource(R.string.month_all_lines), actionTag = "money_transactions", onAction = { actions.onTransactions(LineFilter.ALL) },
    )
    val most = maxOf(top.shown.maxOfOrNull { it.actual.agorot } ?: 0L, unassigned?.agorot ?: 0L).coerceAtLeast(1L)
    val colors = MaterialTheme.appColors
    DataCard(Modifier.testTag("money_chart_top")) {
        val above = if (unassigned == null) top.shown else top.shown.filter { it.actual >= unassigned }
        above.forEach { CategoryBar(it, most, soFar, actions) }
        if (unassigned != null) {
            RankedBar(
                stringResource(R.string.chart_unassigned), formatMoney(unassigned), unassigned.agorot / most.toFloat(),
                modifier = Modifier.testTag("money_unassigned"), color = AreaTone.Amber.color, onClick = { actions.onTransactions(LineFilter.UNASSIGNED) },
            )
        }
        (top.shown - above.toSet()).forEach { CategoryBar(it, most, soFar, actions) }
        if (top.more > 0) {
            Text(
                stringResource(R.string.chart_more_categories, top.more), style = AppType.body, color = colors.accent,
                modifier = Modifier.fillMaxWidth().clip(AppShapes.control).clickable(role = Role.Button) { actions.onTransactions(LineFilter.ALL) }
                    .heightIn(min = 48.dp).wrapContentHeight(Alignment.CenterVertically).testTag("chart_top_more"),
            )
        }
    }
}

@Composable
private fun CategoryBar(category: TopCategory, most: Long, soFar: Boolean, actions: MoneyActions) {
    val gap = category.usual?.let { usualGap(category.actual, it) }
    val note = when {
        gap is UsualGap.More -> stringResource(R.string.month_usual_more, formatMoney(gap.by))
        gap is UsualGap.Less && !soFar -> stringResource(R.string.month_usual_less, formatMoney(gap.by))
        gap is UsualGap.Same -> stringResource(R.string.month_usual_same)
        else -> category.plan?.let { stringResource(R.string.month_of_plan, formatMoney(it)) }
    }
    val warn = gap is UsualGap.More || (gap == null && category.plan != null && category.actual > category.plan)
    RankedBar(
        category.name, formatMoney(category.actual), category.actual.agorot / most.toFloat(),
        modifier = Modifier.testTag("chart_top_${category.categoryId}"), note = note,
        noteColor = if (warn) MaterialTheme.appColors.warning else null, onClick = { actions.onCategory(category.categoryId) },
    )
}

/** Half a year, two columns a month. Tapping a month shows it. */
@Composable
internal fun MonthColumns(flows: List<MonthFlowPoint>, shown: YearMonth, onMonth: (YearMonth) -> Unit) {
    if (flows.all { it.state == FlowState.MISSING }) return
    DataCard(Modifier.testTag("money_chart_flows")) {
        PairColumns(
            pairs = flows.map { flow ->
                val name = hebrewMonthName(flow.month.month)
                val missing = flow.state == FlowState.MISSING
                ColumnPair(
                    key = flow.month.toString(),
                    label = flow.month.month.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.forLanguageTag("he")),
                    first = flow.income.agorot, second = flow.expenses.agorot, missing = missing,
                    description = if (missing) stringResource(R.string.month_pair_missing, name)
                    else stringResource(R.string.month_pair_description, name, formatMoney(flow.income), formatMoney(flow.expenses)),
                )
            },
            selectedKey = shown.toString(), onSelect = { onMonth(YearMonth.parse(it)) }, testTag = "chart_flows",
        )
    }
}
