package com.menash.myself.feature.learning.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.Chip
import com.menash.myself.core.designsystem.component.ChipVariant
import com.menash.myself.core.designsystem.component.FloatingNavBarDefaults
import com.menash.myself.core.designsystem.component.LiquidVessel
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.component.ScreenHeader
import com.menash.myself.core.designsystem.component.SearchField
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.learning.LearningUi
import com.menash.myself.feature.learning.domain.DayProgress
import com.menash.myself.feature.learning.domain.Lesson
import com.menash.myself.feature.money.ui.AmountRow
import com.menash.myself.feature.money.ui.MoneySurface
import com.menash.myself.feature.money.ui.RowAction
import com.menash.myself.feature.money.ui.SectionTitle

data class LearningActions(
    val onAdd: () -> Unit = {},
    val onLesson: (Lesson) -> Unit = {},
    val onOpenVideo: (Lesson) -> Unit = {},
    val onSearch: (String) -> Unit = {},
    val onTopic: (String) -> Unit = {},
    val onSettings: () -> Unit = {},
    val onExport: () -> Unit = {},
)

/** "למידה": today in a vessel that fills up to the goal, the last 30 days, and the library. */
@Composable
fun LearningContent(ui: LearningUi, actions: LearningActions, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.appColors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = Spacing.s16)
            .testTag("learning_content"),
        contentPadding = FloatingNavBarDefaults.contentPadding(),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        item("header") { ScreenHeader(title = stringResource(R.string.learning_title), subtitle = stringResource(R.string.learning_subtitle)) }
        val progress = ui.progress
        when {
            !ui.signedIn -> item("signed_out") { Note(stringResource(R.string.learning_signed_out)) }
            progress == null -> item("waiting") { Note(stringResource(R.string.learning_waiting)) }
            else -> {
                today(ui, progress, actions)
                library(ui, actions)
            }
        }
    }
}

private fun LazyListScope.today(ui: LearningUi, progress: DayProgress, actions: LearningActions) {
    item("vessel") { TodayVessel(progress, ui.learningDays, actions.onAdd) }
    item("window") { WindowBars(ui.window, progress.minimum) }
    item("if_then") { IfThenLine(ui.ifThen, actions.onSettings) }
    item("add") {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            PrimaryButton(stringResource(R.string.learning_add), actions.onAdd, Modifier.fillMaxWidth().testTag("learning_add"))
            Text(stringResource(R.string.learning_add_hint), style = AppType.caption, color = MaterialTheme.appColors.textSecondary)
        }
    }
    if (ui.todayLessons.isNotEmpty()) {
        item("today_title") { SectionTitle(stringResource(R.string.learning_today_list)) }
        items(ui.todayLessons, key = { "today_${it.id}" }) { lesson ->
            MoneySurface(modifier = Modifier.animateItem()) { LessonRow(lesson, showDate = false, actions) }
        }
    }
}

private fun LazyListScope.library(ui: LearningUi, actions: LearningActions) {
    item("library_title") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(stringResource(R.string.learning_library), Modifier.weight(1f))
            Text(
                stringResource(R.string.learning_library_count, ui.total),
                style = AppType.caption, color = MaterialTheme.appColors.textSecondary,
            )
        }
    }
    if (ui.total == 0) {
        item("library_empty") { Note(stringResource(R.string.learning_library_empty)) }
        return
    }
    item("search") { SearchField(ui.query, actions.onSearch, stringResource(R.string.learning_search), testTag = "learning_search") }
    if (ui.topics.isNotEmpty()) item("topics") { TopicChips(ui, actions.onTopic) }
    if (ui.results.isEmpty()) item("no_match") { Note(stringResource(R.string.learning_library_no_match)) }
    items(ui.results, key = { "lib_${it.id}" }) { lesson ->
        MoneySurface(modifier = Modifier.animateItem()) { LessonRow(lesson, showDate = true, actions) }
    }
    item("export") {
        MoneySurface {
            AmountRow(
                title = stringResource(R.string.learning_export), amount = null,
                action = RowAction.Open(actions.onExport), testTag = "learning_export",
            )
        }
    }
}

@Composable
private fun TodayVessel(progress: DayProgress, learningDays: Int, onAdd: () -> Unit) {
    LiquidVessel(
        level = progress.level,
        label = stringResource(R.string.learning_today_label),
        value = stringResource(R.string.learning_today_value, progress.count, progress.goal),
        detail = stringResource(R.string.learning_days_detail, learningDays) + " · " + stringResource(
            when {
                progress.reachedGoal -> R.string.learning_goal_reached
                progress.met -> R.string.learning_minimum_met
                else -> R.string.learning_not_yet
            },
        ),
        splashKey = progress.count,
        height = 200.dp,
        onClick = onAdd,
        modifier = Modifier.testTag("learning_vessel"),
    )
}

@Composable
private fun IfThenLine(ifThen: String, onSettings: () -> Unit) {
    val colors = MaterialTheme.appColors
    Text(
        text = ifThen.ifBlank { stringResource(R.string.learning_if_then_empty) },
        style = if (ifThen.isBlank()) AppType.caption else AppType.body,
        color = if (ifThen.isBlank()) colors.textSecondary else colors.accent,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSettings)
            .padding(vertical = Spacing.s8)
            .testTag("learning_if_then"),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicChips(ui: LearningUi, onTopic: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s8), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        ui.topics.forEach { topic ->
            Chip(
                text = "${topic.topic} · ${topic.count}",
                variant = if (topic.topic == ui.topic) ChipVariant.Selected else ChipVariant.Default,
                onClick = { onTopic(topic.topic) },
                modifier = Modifier.testTag("learning_topic_${topic.topic}"),
            )
        }
    }
}

@Composable
internal fun Note(text: String) {
    Text(text, style = AppType.body, color = MaterialTheme.appColors.textSecondary, modifier = Modifier.padding(vertical = Spacing.s8))
}
