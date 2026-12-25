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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.MoreTime
import androidx.compose.material.icons.outlined.Settings
import com.menash.myself.core.designsystem.component.AreaLabel
import com.menash.myself.core.designsystem.component.BigFigure
import com.menash.myself.core.designsystem.component.DataCard
import com.menash.myself.core.designsystem.component.GroupTitle
import com.menash.myself.core.designsystem.component.KnowCard
import com.menash.myself.core.designsystem.component.LevelBar
import com.menash.myself.core.designsystem.component.RankedBar
import com.menash.myself.core.designsystem.component.waterRings
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.feature.hours.domain.hoursByWeek
import com.menash.myself.feature.hours.domain.paceShare
import com.menash.myself.feature.money.ui.HeaderIcon
import com.menash.myself.feature.money.ui.Quiet
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.FloatingNavBarDefaults
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.component.ScreenHeader
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.hours.ClaudeUpdate
import com.menash.myself.feature.hours.HoursUi
import com.menash.myself.feature.hours.data.HoursUpdate
import com.menash.myself.feature.hours.domain.MonthHours
import com.menash.myself.feature.money.ui.AmountRow
import com.menash.myself.feature.money.ui.MoneySurface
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

/** "שעות" full screen: how much is done and what is left, the clock, the month as a calendar, and its weeks. */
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val month = ui.month
        item("header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScreenHeader(title = stringResource(R.string.hours_title), subtitle = stringResource(R.string.hours_subtitle), modifier = Modifier.weight(1f))
                if (month != null) HeaderIcon(Icons.Outlined.Settings, R.string.hours_settings, "hours_settings", actions.onSettings)
            }
        }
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
        item("answer") { Answer(ui, month, actions.onClock) }
        month.unreported.firstOrNull()?.let { first ->
            item("unreported") {
                KnowCard(
                    pluralStringResource(R.plurals.hours_unreported_days, month.unreported.size, month.unreported.size), Modifier.testTag("hours_unreported"),
                    detail = stringResource(R.string.hours_unreported_first, dayTitle(first)), icon = Icons.Outlined.EventBusy, onClick = { actions.onDay(first) },
                )
            }
        }
        item("calendar") { HoursCalendar(month, ui.today, actions.onDay) }
        if (!month.verified) item("estimate") { Quiet(stringResource(R.string.hours_estimate, month.month.year)) }
        if (month.overtime > 0) item("overtime") { Overtime(month, ui.quotaMinutes) }
        item("weeks") { Weeks(month) }
        if (ui.claude.isNotEmpty()) item("claude") { ClaudeUpdates(ui.claude, actions.onUndo) }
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

/** The credited hours, how full the month is, and what is still needed a day. The clock is here because it changes them. */
@Composable
private fun Answer(ui: HoursUi, month: MonthHours, onClock: () -> Unit) {
    DataCard(Modifier.waterRings(ui.atWorkSince).testTag("hours_vessel")) {
        Quiet(stringResource(R.string.hours_vessel_label))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            BigFigure(month.credited.roundToInt().toLong(), { hoursText(it.toDouble()) })
            Quiet(if (month.target > 0) stringResource(R.string.home_hours_of, hoursText(month.target)) else stringResource(R.string.hours_vessel_none))
        }
        if (month.target > 0) {
            LevelBar((month.credited / month.target).toFloat(), mark = if (ui.isCurrentMonth) paceShare(month) else null, splashKey = month.month to month.credited)
            Text(leftText(month), style = AppType.body, color = MaterialTheme.appColors.textPrimary)
            if (ui.isCurrentMonth) PaceLine(month)
        }
        if (ui.isCurrentMonth) Clock(ui, onClock)
    }
}

/** Where the month stands against its pace; the mark on the bar shows the same thing. */
@Composable
internal fun PaceLine(month: MonthHours) {
    val gap = month.balance.roundToInt()
    val colors = MaterialTheme.appColors
    Text(
        when {
            gap > 0 -> stringResource(R.string.home_hours_ahead, hoursText(month.balance))
            gap < 0 -> stringResource(R.string.home_hours_behind, hoursText(-month.balance))
            else -> stringResource(R.string.home_hours_on_pace)
        },
        style = AppType.caption, color = if (gap < 0) colors.warning else colors.textSecondary,
    )
}

@Composable
private fun leftText(month: MonthHours): String {
    val missing = month.missing.roundToInt()
    val perDay = month.neededPerDay
    return when {
        missing < 0 -> stringResource(R.string.hours_left_extra, hoursText(-month.missing))
        missing == 0 -> stringResource(R.string.hours_left_done)
        perDay != null -> pluralStringResource(R.plurals.hours_left_days, month.daysLeft, hoursText(month.missing), month.daysLeft, hoursText(perDay))
        else -> stringResource(R.string.hours_left_missing, hoursText(month.missing))
    }
}

@Composable
private fun Clock(ui: HoursUi, onClock: () -> Unit) {
    val since = ui.atWorkSince
    PrimaryButton(
        text = stringResource(if (since == null) R.string.hours_clock_in else R.string.hours_clock_out),
        onClick = onClock,
        isLoading = ui.clockBusy,
        icon = if (since == null) Icons.AutoMirrored.Outlined.Login else Icons.AutoMirrored.Outlined.Logout,
        modifier = Modifier.fillMaxWidth().testTag("hours_clock"),
    )
    if (since != null) Quiet(stringResource(R.string.hours_at_work, since.toString()), Modifier.testTag("hours_at_work"))
}

@Composable
private fun Overtime(month: MonthHours, quotaMinutes: Int) {
    DataCard(Modifier.testTag("hours_overtime")) {
        AreaLabel(Icons.Outlined.MoreTime, stringResource(R.string.hours_overtime), AreaTone.Amber)
        BigFigure(month.overtime.roundToInt().toLong(), { hoursText(it.toDouble()) }, style = AppType.numberCompact)
        if (quotaMinutes > 0) {
            LevelBar((month.overtime / quotaMinutes).toFloat(), color = AreaTone.Amber.color, height = 10.dp)
            Quiet(stringResource(R.string.hours_overtime_quota, hoursText(quotaMinutes.toDouble())))
        }
    }
}

@Composable
private fun Weeks(month: MonthHours) {
    val weeks = hoursByWeek(month)
    if (weeks.isEmpty()) return
    val most = weeks.maxOf { it.credited }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        GroupTitle(stringResource(R.string.hours_weeks))
        DataCard(Modifier.testTag("hours_weeks")) {
            weeks.forEach { week ->
                RankedBar(stringResource(R.string.hours_week_range, week.from.dayOfMonth, week.to.dayOfMonth), hoursText(week.credited), (week.credited / most).toFloat())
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
