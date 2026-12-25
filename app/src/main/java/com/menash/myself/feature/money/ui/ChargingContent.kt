package com.menash.myself.feature.money.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.CountColumn
import com.menash.myself.core.designsystem.component.CountColumns
import com.menash.myself.core.designsystem.component.DataCard
import com.menash.myself.core.designsystem.component.FloatingNavBarDefaults
import com.menash.myself.core.designsystem.component.GroupTitle
import com.menash.myself.core.designsystem.component.MoneyFigure
import com.menash.myself.core.designsystem.component.MoneyFormatter
import com.menash.myself.core.designsystem.component.PillTabs
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.component.SplitBar
import com.menash.myself.core.designsystem.component.quietCurrency
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.designsystem.theme.tabular
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.ChargingUi
import com.menash.myself.feature.money.domain.CHEAP_PER_KWH
import com.menash.myself.feature.money.domain.CarCharge
import com.menash.myself.feature.money.domain.ChargeMonth
import com.menash.myself.feature.money.domain.ChargeSource
import com.menash.myself.feature.money.domain.ChargeYear
import com.menash.myself.feature.money.domain.PriceGroup
import com.menash.myself.feature.money.domain.cheapCharges
import com.menash.myself.feature.money.domain.priceGroups
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.format.DateTimeFormatter

data class ChargingActions(
    val onAdd: () -> Unit = {},
    val onEdit: (CarCharge) -> Unit = {},
    val onYear: (Int) -> Unit = {},
    val onClose: () -> Unit = {},
)

private val rowDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d.M.yyyy")

/** Charges are small sums, so agorot are shown. */
internal fun exact(money: Money): String = MoneyFormatter.format(money, includeAgorot = true)

private fun BigDecimal.short(): String =
    setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().let { if (it.signum() == 0) "0" else it.toPlainString() }

/** "טעינות" full screen: what the year cost, how much one kWh costs, and the charges. */
@Composable
fun ChargingContent(ui: ChargingUi, actions: ChargingActions, modifier: Modifier = Modifier) {
    val year = ui.shown
    var all by rememberSaveable(year?.year) { mutableStateOf(false) }
    MoneyBack(actions.onClose)
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.appColors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = Spacing.s16)
            .testTag("charging_content"),
        contentPadding = FloatingNavBarDefaults.contentPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("header") { MoneySubScreen(title = stringResource(R.string.charging_title), onBack = actions.onClose) }
        if (!ui.ready) {
            item("loading") {
                Text(stringResource(R.string.charging_loading), style = AppType.body, color = MaterialTheme.appColors.textSecondary)
            }
            return@LazyColumn
        }
        if (ui.years.size > 1) {
            item("years") {
                PillTabs(
                    options = ui.years.map { it.year.toString() },
                    selectedIndex = ui.years.indexOfFirst { it.year == year?.year }.coerceAtLeast(0),
                    onSelect = { actions.onYear(ui.years[it].year) },
                )
            }
        }
        item("answer") { Answer(year) }
        item("add") {
            PrimaryButton(
                text = stringResource(R.string.charging_add), onClick = actions.onAdd, icon = Icons.Outlined.Bolt,
                modifier = Modifier.fillMaxWidth().testTag("charging_add"),
            )
        }
        if (year == null) return@LazyColumn
        item("prices") { Prices(year) }
        if (year.months.isNotEmpty()) item("months") { Months(year.months) }
        item("list") { GroupTitle(stringResource(if (all) R.string.charging_list else R.string.charging_latest)) }
        items(if (all) year.charges else year.charges.take(LATEST), key = { it.id }) { charge ->
            MoneySurface(modifier = Modifier.animateItem()) { ChargeRow(charge, onClick = { actions.onEdit(charge) }) }
        }
        if (!all && year.charges.size > LATEST) {
            item("all") {
                MoneySurface {
                    AmountRow(stringResource(R.string.charging_show_all, year.charges.size), null, action = RowAction.Expand(false) { all = true }, testTag = "charging_all")
                }
            }
        }
        if (year.undated > 0) item("undated") { Quiet(stringResource(R.string.charging_undated, year.undated)) }
    }
}

private const val LATEST = 4

/** The part of the year's cost that was electricity; the rest is parking. Null when everything was free. */
internal fun energyPercent(year: ChargeYear): Int? =
    if (year.total.isZero()) null
    else BigDecimal(year.energy.agorot).multiply(BigDecimal(100)).divide(BigDecimal(year.total.agorot), 0, RoundingMode.HALF_UP).toInt()

/** The year's cost, what it is made of, and the three numbers people compare. */
@Composable
private fun Answer(year: ChargeYear?) {
    DataCard(Modifier.testTag("charging_vessel")) {
        if (year == null) {
            Text(stringResource(R.string.charging_empty_label), style = AppType.title, color = MaterialTheme.appColors.textPrimary)
            Quiet(stringResource(R.string.charging_empty_detail))
            return@DataCard
        }
        Quiet(stringResource(R.string.charging_year_label, year.year))
        MoneyFigure(year.total, includeAgorot = true, style = AppType.number)
        val percent = energyPercent(year)
        if (percent != null && year.parking.isPositive()) SplitBar(listOf(year.energy.agorot to AreaTone.Blue.color, year.parking.agorot to AreaTone.Blue.low), height = 10.dp)
        Quiet(
            when {
                percent == null -> stringResource(R.string.charging_free_year)
                year.parking.isPositive() -> stringResource(R.string.charging_share, percent, 100 - percent)
                else -> stringResource(R.string.charging_no_parking)
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat(year.charges.size.toString(), stringResource(R.string.charging_count), Modifier.weight(1f))
            Stat(year.kwh.whole(), stringResource(R.string.charging_kwh), Modifier.weight(1f))
            year.perKwh?.let { Stat(exact(Money(it.movePointRight(2).toLong())), stringResource(R.string.charging_per_kwh), Modifier.weight(1f)) }
        }
        if (year.freeKwh.signum() > 0) Quiet(stringResource(R.string.charging_free_kwh, year.freeKwh.short()))
    }
}

private fun BigDecimal.whole(): String = setScale(0, RoundingMode.HALF_UP).toPlainString()

@Composable
internal fun Stat(value: String, name: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.appColors
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(quietCurrency(value, colors.textSecondary), style = AppType.section.tabular(), color = colors.textPrimary, maxLines = 1)
        Quiet(name)
    }
}

/** How many charges fell in each price group; the cheap ones stand out. */
@Composable
private fun Prices(year: ChargeYear) {
    val paid = year.charges
    if (paid.size < 2) return
    val groups = priceGroups(paid)
    val cheap = stringResource(R.string.charging_cheap, cheapCharges(paid), paid.size)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
        GroupTitle(stringResource(R.string.charging_prices))
        DataCard(Modifier.testTag("charging_prices")) {
            Text(cheap, style = AppType.body, color = MaterialTheme.appColors.textPrimary)
            CountColumns(
                groups.map { group -> CountColumn(groupLabel(group), group.count.toLong(), group.count.toString(), strong = group.to != null && group.to <= CHEAP_PER_KWH) },
                AreaTone.Blue, description = cheap,
            )
            Quiet(stringResource(R.string.charging_prices_axis))
        }
    }
}

@Composable
private fun groupLabel(group: PriceGroup): String = when {
    group.from == null -> stringResource(R.string.charging_group_first, group.to!!.toPlainString())
    group.to == null -> stringResource(R.string.charging_group_last, group.from.toPlainString())
    else -> stringResource(R.string.charging_group_mid, group.to.toPlainString())
}

@Composable
private fun Months(months: List<ChargeMonth>) {
    val spoken = months.filter { it.count > 0 }
        .map { stringResource(R.string.charging_month_value, hebrewMonthYear(it.month), exact(it.total)) }
        .joinToString(", ")
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
        GroupTitle(stringResource(R.string.charging_months))
        DataCard(Modifier.testTag("charging_months")) {
            CountColumns(months.map { CountColumn(it.month.monthValue.toString(), it.total.agorot, null) }, AreaTone.Blue, spoken)
        }
    }
}

@Composable
private fun ChargeRow(charge: CarCharge, onClick: () -> Unit) {
    val lines = listOfNotNull(
        stringResource(R.string.charging_row_energy, charge.kwh.stripTrailingZeros().toPlainString(), charge.pricePerKwh.stripTrailingZeros().toPlainString()),
        listOfNotNull(
            charge.place.ifBlank { null },
            if (charge.parking.isZero()) null else stringResource(R.string.charging_row_parking, exact(charge.parking)),
            if (charge.source == ChargeSource.CLAUDE) stringResource(R.string.charging_by_claude) else null,
        ).joinToString(" · ").ifEmpty { null },
    )
    AmountRow(
        title = charge.date?.format(rowDate) ?: stringResource(R.string.charging_no_date),
        detail = lines.joinToString("\n"),
        amount = exact(charge.total),
        action = RowAction.Edit(onClick),
        testTag = "charging_row",
    )
}
