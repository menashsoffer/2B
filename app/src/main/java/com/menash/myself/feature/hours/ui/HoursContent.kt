package com.menash.myself.feature.hours.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.FloatingNavBarDefaults
import com.menash.myself.core.designsystem.component.LiquidTube
import com.menash.myself.core.designsystem.component.LiquidVessel
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.component.ScreenHeader
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.hours.ClaudeUpdate
import com.menash.myself.feature.hours.HoursUi
import com.menash.myself.feature.hours.data.HoursUpdate
import com.menash.myself.feature.hours.domain.DayHours
import com.menash.myself.feature.hours.domain.MonthHours
import com.menash.myself.feature.money.ui.AmountRow
import com.menash.myself.feature.money.ui.MoneySurface
import com.menash.myself.feature.money.ui.RowAction
import com.menash.myself.feature.money.ui.SectionTitle
import com.menash.myself.feature.money.ui.hebrewMonthYear
import java.time.LocalDate
import kotlin.math.roundToInt

data class HoursActions(
    val onMonth: (Long) -> Unit = {},
    val onClock: () -> Unit = {},
    val onDay: (LocalDate) -> Unit = {},
    val onUndo: (HoursUpdate) -> Unit = {},
    val onSettings: () -> Unit = {},
)

/** "שעות" full screen: the month in a vessel that fills up to its target, the clock, and every day. */
@Composable
fun HoursContent(ui: HoursUi, actions: HoursActions, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.appColors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = Spacing.s16)
            .testTag("hours_content"),
        contentPadding = FloatingNavBarDefaults.contentPadding(),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        item("header") { ScreenHeader(title = stringResource(R.string.hours_title), subtitle = stringResource(R.string.hours_subtitle)) }
        val month = ui.month
        if (month == null) {
            item("waiting") {
                Text(
                    stringResource(if (ui.signedIn) R.string.hours_loading else R.string.hours_signed_out),
                    style = AppType.body, color = MaterialTheme.appColors.textSecondary,
                )
            }
            return@LazyColumn
        }
        item("month") { MonthPicker(month, actions.onMonth) }
        item("vessel") { Vessel(month) }
        if (ui.isCurrentMonth) item("clock") { Clock(ui, actions.onClock) }
        item("numbers") { Numbers(month, ui.quotaMinutes) }
        if (!month.verified) {
            item("estimate") {
                Text(stringResource(R.string.hours_estimate, month.month.year), style = AppType.caption, color = MaterialTheme.appColors.textSecondary)
            }
        }
        item("chart") { Chart(month) }
        if (ui.claude.isNotEmpty()) item("claude") { ClaudeUpdates(ui.claude, actions.onUndo) }
        // Fridays, Saturdays and days before the start have nothing to show unless something was reported.
        val shown = month.days.filter { it.target > 0 || it.report != null || (it.calendar != null && it.date.dayOfWeek.value !in 5..6) }
        days(R.string.hours_until_today, shown.filter { it.date <= ui.today }.asReversed(), ui.today, actions.onDay)
        days(R.string.hours_later, shown.filter { it.date > ui.today }, ui.today, actions.onDay)
        item("settings") {
            MoneySurface {
                AmountRow(
                    title = stringResource(R.string.hours_settings), amount = null, detail = stringResource(R.string.hours_settings_detail),
                    action = RowAction.Open(actions.onSettings), testTag = "hours_settings",
                )
            }
        }
    }
}

private fun LazyListScope.days(title: Int, days: List<DayHours>, today: LocalDate, onDay: (LocalDate) -> Unit) {
    if (days.isEmpty()) return
    item("title_$title") { SectionTitle(stringResource(title)) }
    items(days, key = { it.date.toString() }) { day ->
        MoneySurface(modifier = Modifier.animateItem()) { DayRow(day, today, onClick = { onDay(day.date) }) }
    }
}

@Composable
private fun MonthPicker(month: MonthHours, onMonth: (Long) -> Unit) {
    val tint = MaterialTheme.appColors.textPrimary
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onMonth(-1) }, modifier = Modifier.testTag("hours_previous")) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = stringResource(R.string.hours_previous), tint = tint)
        }
        Text(
            hebrewMonthYear(month.month), style = AppType.title, color = tint, textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).testTag("hours_month"),
        )
        IconButton(onClick = { onMonth(1) }, modifier = Modifier.testTag("hours_next")) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = stringResource(R.string.hours_next), tint = tint)
        }
    }
}

@Composable
private fun Vessel(month: MonthHours) {
    val target = hoursText(month.target)
    val missing = month.missing.roundToInt()
    LiquidVessel(
        level = if (month.target > 0) (month.credited / month.target).toFloat() else 0f,
        label = stringResource(R.string.hours_vessel_label),
        value = hoursText(month.credited),
        detail = when {
            month.target <= 0 -> stringResource(R.string.hours_vessel_none)
            missing > 0 -> stringResource(R.string.hours_vessel_missing, target, hoursText(month.missing))
            missing == 0 -> stringResource(R.string.hours_vessel_done, target)
            else -> stringResource(R.string.hours_vessel_extra, target, hoursText(-month.missing))
        },
        splashKey = month.month to month.credited,
        modifier = Modifier.testTag("hours_vessel"),
    )
}

@Composable
private fun Clock(ui: HoursUi, onClock: () -> Unit) {
    val since = ui.atWorkSince
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        PrimaryButton(
            text = stringResource(if (since == null) R.string.hours_clock_in else R.string.hours_clock_out),
            onClick = onClock,
            isLoading = ui.clockBusy,
            modifier = Modifier.fillMaxWidth().testTag("hours_clock"),
        )
        if (since != null) {
            Text(
                stringResource(R.string.hours_at_work, since.toString()), style = AppType.caption, color = MaterialTheme.appColors.textSecondary,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().testTag("hours_at_work"),
            )
        }
    }
}

@Composable
private fun Numbers(month: MonthHours, quotaMinutes: Int) {
    val colors = MaterialTheme.appColors
    val balance = month.balance.roundToInt()
    MoneySurface(testTag = "hours_numbers") {
        AmountRow(
            title = stringResource(R.string.hours_balance), amount = signedHours(month.balance),
            amountColor = if (balance < 0) colors.danger else if (balance > 0) colors.success else null,
        )
        month.neededPerDay?.let { needed ->
            AmountRow(title = stringResource(R.string.hours_needed), amount = hoursText(needed))
            AmountRow(title = stringResource(R.string.hours_days_left), amount = month.daysLeft.toString())
        }
        AmountRow(
            title = stringResource(R.string.hours_overtime), amount = hoursText(month.overtime),
            detail = if (quotaMinutes > 0) stringResource(R.string.hours_overtime_quota, hoursText(quotaMinutes.toDouble())) else null,
        )
        if (month.unreported.isNotEmpty()) {
            AmountRow(title = stringResource(R.string.hours_unreported), amount = month.unreported.size.toString(), amountColor = colors.warning)
        }
    }
}

/** A tube for every work day; the longest day sets the scale. */
@Composable
private fun Chart(month: MonthHours) {
    val days = month.days.filter { it.target > 0 || (it.credit ?: 0.0) > 0 }
    if (days.isEmpty()) return
    val most = days.maxOf { maxOf(it.target, it.credit ?: 0.0) }
    val spoken = stringResource(R.string.hours_chart_value, days.count { it.credit != null }, days.size)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        SectionTitle(stringResource(R.string.hours_chart))
        MoneySurface(testTag = "hours_chart") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.s16, vertical = Spacing.s8)
                    .clearAndSetSemantics { contentDescription = spoken },
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                days.forEachIndexed { index, day ->
                    LiquidTube(((day.credit ?: 0.0) / most).toFloat(), index, Modifier.weight(1f), height = 72.dp, stepMillis = 25)
                }
            }
        }
    }
}

@Composable
private fun ClaudeUpdates(updates: List<ClaudeUpdate>, onUndo: (HoursUpdate) -> Unit) {
    val colors = MaterialTheme.appColors
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        SectionTitle(stringResource(R.string.hours_claude))
        MoneySurface(testTag = "hours_claude") {
            updates.forEach { (update, undoable) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val after = update.after
                    val what = when {
                        after == null -> stringResource(R.string.hours_claude_removed)
                        update.before == null -> stringResource(R.string.hours_claude_added, reportText(after))
                        else -> stringResource(R.string.hours_claude_changed, reportText(after))
                    }
                    AmountRow(
                        title = dayTitle(update.date), amount = null, modifier = Modifier.weight(1f),
                        detail = if (undoable) what else what + "\n" + stringResource(R.string.hours_claude_newer),
                    )
                    if (undoable) {
                        TextButton(onClick = { onUndo(update) }, modifier = Modifier.testTag("hours_undo")) {
                            Text(stringResource(R.string.hours_undo), style = AppType.body, color = colors.accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayRow(day: DayHours, today: LocalDate, onClick: () -> Unit) {
    val colors = MaterialTheme.appColors
    val report = day.report
    val missing = day.credit == null && day.target > 0 && day.date < today
    val detail = listOfNotNull(
        day.calendar?.name,
        report?.let { reportText(it) } ?: if (missing) stringResource(R.string.hours_not_reported) else null,
        if (day.target > 0) stringResource(R.string.hours_target, hoursText(day.target)) else null,
        report?.note?.ifBlank { null },
    )
    AmountRow(
        title = dayTitle(day.date),
        detail = detail.joinToString(" · ").ifEmpty { null },
        amount = day.credit?.let(::hoursText) ?: "–",
        amountColor = if (missing) colors.warning else null,
        action = RowAction.Edit(onClick),
        testTag = "hours_day",
    )
}
