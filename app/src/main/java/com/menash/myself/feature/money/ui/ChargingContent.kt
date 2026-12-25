package com.menash.myself.feature.money.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.FloatingNavBarDefaults
import com.menash.myself.core.designsystem.component.LiquidVessel
import com.menash.myself.core.designsystem.component.MoneyFormatter
import com.menash.myself.core.designsystem.component.PillTabs
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.theme.AppShapes
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.LiquidColors
import com.menash.myself.core.designsystem.theme.Motion
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.ChargingUi
import com.menash.myself.feature.money.domain.CarCharge
import com.menash.myself.feature.money.domain.ChargeMonth
import com.menash.myself.feature.money.domain.ChargeSource
import com.menash.myself.feature.money.domain.ChargeYear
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

/** "טעינות" full screen: the year in a vessel, its numbers, and every charge. */
@Composable
fun ChargingContent(ui: ChargingUi, actions: ChargingActions, modifier: Modifier = Modifier) {
    val year = ui.shown
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.appColors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = Spacing.s16)
            .testTag("charging_content"),
        contentPadding = FloatingNavBarDefaults.contentPadding(),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        item("header") {
            MoneySubScreen(title = stringResource(R.string.charging_title), subtitle = stringResource(R.string.charging_subtitle), onBack = actions.onClose)
        }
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
        item("vessel") { Vessel(year) }
        item("add") {
            PrimaryButton(
                text = stringResource(R.string.charging_add),
                onClick = actions.onAdd,
                modifier = Modifier.fillMaxWidth().testTag("charging_add"),
            )
        }
        if (year == null) return@LazyColumn
        item("numbers") { Numbers(year) }
        if (year.months.isNotEmpty()) item("months") { Months(year.months) }
        if (year.undated > 0) {
            item("undated") {
                Text(stringResource(R.string.charging_undated, year.undated), style = AppType.caption, color = MaterialTheme.appColors.textSecondary)
            }
        }
        item("list") { SectionTitle(stringResource(R.string.charging_list)) }
        items(year.charges, key = { it.id }) { charge ->
            MoneySurface(modifier = Modifier.animateItem()) { ChargeRow(charge, onClick = { actions.onEdit(charge) }) }
        }
    }
}

/** How full: the part of the year's cost that was electricity. The air above it is parking. */
internal fun energyPercent(year: ChargeYear): Int? =
    if (year.total.isZero()) null
    else BigDecimal(year.energy.agorot).multiply(BigDecimal(100)).divide(BigDecimal(year.total.agorot), 0, RoundingMode.HALF_UP).toInt()

@Composable
private fun Vessel(year: ChargeYear?) {
    if (year == null) {
        LiquidVessel(
            level = 0.08f,
            label = stringResource(R.string.charging_empty_label),
            value = exact(Money.ZERO),
            detail = stringResource(R.string.charging_empty_detail),
            modifier = Modifier.testTag("charging_vessel"),
        )
        return
    }
    val percent = energyPercent(year)
    LiquidVessel(
        level = percent?.let { it / 100f } ?: 0f,
        label = stringResource(R.string.charging_year_label, year.year),
        value = exact(year.total),
        detail = percent?.let { stringResource(R.string.charging_share, it, 100 - it) } ?: stringResource(R.string.charging_free_year),
        splashKey = year.year to year.total,
        modifier = Modifier.testTag("charging_vessel"),
    )
}

@Composable
private fun Numbers(year: ChargeYear) {
    MoneySurface(testTag = "charging_numbers") {
        AmountRow(title = stringResource(R.string.charging_count), amount = year.charges.size.toString())
        AmountRow(title = stringResource(R.string.charging_kwh), amount = stringResource(R.string.charging_kwh_value, year.kwh.short()))
        year.perKwh?.let { AmountRow(title = stringResource(R.string.charging_per_kwh), amount = exact(Money(it.movePointRight(2).toLong()))) }
        year.average?.let { AmountRow(title = stringResource(R.string.charging_average), amount = exact(it)) }
        AmountRow(title = stringResource(R.string.charging_parking), amount = exact(year.parking))
        if (year.freeKwh.signum() > 0) {
            AmountRow(title = stringResource(R.string.charging_free_kwh), amount = stringResource(R.string.charging_kwh_value, year.freeKwh.short()))
        }
    }
}

/** Twelve tubes; the fullest month sets the scale. */
@Composable
private fun Months(months: List<ChargeMonth>) {
    val colors = MaterialTheme.appColors
    val most = months.maxOf { it.total.agorot }.coerceAtLeast(1)
    val spoken = months.filter { it.count > 0 }
        .map { stringResource(R.string.charging_month_value, hebrewMonthYear(it.month), exact(it.total)) }
        .joinToString(", ")
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        SectionTitle(stringResource(R.string.charging_months))
        MoneySurface(testTag = "charging_months") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.s16, vertical = Spacing.s8)
                    .clearAndSetSemantics { contentDescription = spoken },
                horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
            ) {
                months.forEachIndexed { index, month ->
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Tube(month.total.agorot / most.toFloat(), index)
                        Text(month.month.monthValue.toString(), style = AppType.caption, color = colors.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun Tube(share: Float, index: Int) {
    var poured by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { poured = true }
    val duration = Motion.duration(Motion.medium)
    val level by animateFloatAsState(
        targetValue = if (poured) share else 0f,
        animationSpec = tween(duration * 3, delayMillis = if (duration == 0) 0 else index * 45, easing = Motion.easing),
        label = "charging_month",
    )
    Box(
        modifier = Modifier.fillMaxWidth().height(96.dp).clip(AppShapes.pill).background(LiquidColors.emptyBar),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(level.coerceIn(0f, 1f))
                .clip(AppShapes.pill)
                .background(Brush.verticalGradient(listOf(LiquidColors.top, LiquidColors.middle, LiquidColors.bottom))),
        )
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
