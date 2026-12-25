package com.menash.myself.feature.hours.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.HowToVote
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Sick
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.DataCard
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.LiquidColors
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.hours.domain.DayHours
import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.MonthHours
import com.menash.myself.feature.hours.domain.calendarRows
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** The month as a calendar: the fuller the colour, the closer the day to its target. A tap opens the day. */
@Composable
internal fun HoursCalendar(month: MonthHours, today: LocalDate, onDay: (LocalDate) -> Unit) {
    val rows = calendarRows(month)
    if (rows.isEmpty()) return
    val sunday = LocalDate.of(2026, 1, 4)
    DataCard(Modifier.testTag("hours_calendar")) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(rows.first().size) { offset ->
                Text(
                    sunday.plusDays(offset.toLong()).dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.forLanguageTag("he")),
                    style = AppType.caption, color = MaterialTheme.appColors.textSecondary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
            }
        }
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { day -> if (day == null) Box(Modifier.weight(1f)) else DayCell(day, today, { onDay(day.date) }, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DayCell(day: DayHours, today: LocalDate, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.appColors
    val shape = RoundedCornerShape(12.dp)
    val missing = isMissing(day, today)
    val edge = when {
        day.date == today -> colors.accent
        missing -> colors.warning
        else -> Color.Transparent
    }
    val spoken = listOfNotNull(dayTitle(day.date), dayDetail(day, today)).joinToString(", ")
    Column(
        modifier = modifier
            .clip(shape).background(shadeOf(day)).border(1.5.dp, edge, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; onClick { onClick(); true } }
            .testTag("hours_day").heightIn(min = 56.dp).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Text(day.date.dayOfMonth.toString(), style = AppType.caption, color = if (day.credit != null) colors.textPrimary else colors.textSecondary)
        val icon = iconOf(day)
        val credit = day.credit
        when {
            icon != null -> Icon(icon, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
            credit != null -> Text(hoursText(credit), style = AppType.caption, color = colors.textPrimary, maxLines = 1, softWrap = false)
        }
    }
}

private fun iconOf(day: DayHours): ImageVector? = when (day.report?.type) {
    DayType.VACATION -> Icons.Outlined.BeachAccess
    DayType.SICK -> Icons.Outlined.Sick
    DayType.LEARNING -> Icons.Outlined.School
    DayType.CHOICE -> Icons.Outlined.HowToVote
    DayType.ABSENT -> Icons.Outlined.EventBusy
    DayType.WORK -> null
    null -> if (day.calendar != null && day.target <= 0) Icons.Outlined.Celebration else null
}

@Composable
private fun shadeOf(day: DayHours): Color {
    val credit = day.credit ?: return MaterialTheme.appColors.cardBorder.copy(alpha = if (day.target > 0) 0.6f else 0.25f)
    return when {
        credit >= day.target -> LiquidColors.dayFull
        credit * 2 >= day.target -> LiquidColors.dayPart
        else -> LiquidColors.dayLittle
    }
}

internal fun isMissing(day: DayHours, today: LocalDate) = day.credit == null && day.target > 0 && day.date < today

/** The holiday, what was reported and the target, for the screen reader. */
@Composable
private fun dayDetail(day: DayHours, today: LocalDate): String? = listOfNotNull(
    day.calendar?.name,
    day.report?.let { reportText(it) } ?: if (isMissing(day, today)) stringResource(R.string.hours_not_reported) else null,
    day.credit?.let(::hoursText),
    if (day.target > 0) stringResource(R.string.hours_target, hoursText(day.target)) else null,
    day.report?.note?.ifBlank { null },
).joinToString(" · ").ifEmpty { null }
