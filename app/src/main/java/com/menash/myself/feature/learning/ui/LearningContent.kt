package com.menash.myself.feature.learning.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.BigFigure
import com.menash.myself.core.designsystem.component.Chip
import com.menash.myself.core.designsystem.component.ChipVariant
import com.menash.myself.core.designsystem.component.DataCard
import com.menash.myself.core.designsystem.component.FloatingNavBarDefaults
import com.menash.myself.core.designsystem.component.GroupTitle
import com.menash.myself.core.designsystem.component.LevelBar
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.component.ScreenHeader
import com.menash.myself.core.designsystem.component.SearchField
import com.menash.myself.core.designsystem.component.waterRings
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.learning.LearningUi
import com.menash.myself.feature.learning.domain.DayProgress
import com.menash.myself.feature.learning.domain.Lesson
import com.menash.myself.feature.money.ui.HeaderIcon
import com.menash.myself.feature.money.ui.MoneySurface
import com.menash.myself.feature.money.ui.Quiet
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

/** "למידה": today against the goal, the last 30 days, and the library. */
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScreenHeader(title = stringResource(R.string.learning_title), subtitle = stringResource(R.string.learning_subtitle), modifier = Modifier.weight(1f))
                if (ui.signedIn && ui.progress != null) HeaderIcon(Icons.Outlined.Settings, R.string.learning_settings, "learning_settings", actions.onSettings)
            }
        }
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
    item("today") { TodayCard(progress, ui.ifThen, actions) }
    item("window") { WindowCard(ui.window, ui.learningDays, progress) }
    if (ui.todayLessons.isNotEmpty()) {
        item("today_title") { SectionTitle(stringResource(R.string.learning_today_list)) }
        items(ui.todayLessons, key = { "today_${it.id}" }) { lesson ->
            MoneySurface(modifier = Modifier.animateItem()) { LessonRow(lesson, showDate = false, actions) }
        }
    }
}

private fun LazyListScope.library(ui: LearningUi, actions: LearningActions) {
    item("library_title") {
        GroupTitle(
            stringResource(R.string.learning_library_title, ui.total),
            actionIcon = Icons.Outlined.FileDownload.takeIf { ui.total > 0 }, actionLabel = stringResource(R.string.learning_export),
            actionTag = "learning_export", onAction = actions.onExport,
        )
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
}

/** Today's count, the way to the goal, and the plan for when to watch. Reaching the goal sends rings through the card. */
@Composable
private fun TodayCard(progress: DayProgress, ifThen: String, actions: LearningActions) {
    DataCard(Modifier.waterRings(progress.reachedGoal, AreaTone.Amber.color).testTag("learning_vessel")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            BigFigure(progress.count.toLong(), { it.toString() })
            Quiet(stringResource(R.string.learning_today_of, progress.goal))
        }
        LevelBar(progress.level, color = AreaTone.Amber.color, splashKey = progress.count)
        Text(
            stringResource(
                when {
                    progress.reachedGoal -> R.string.learning_goal_reached
                    progress.met -> R.string.learning_minimum_met
                    else -> R.string.learning_not_yet
                },
            ),
            style = AppType.body, color = MaterialTheme.appColors.textPrimary,
        )
        PrimaryButton(stringResource(R.string.learning_add), actions.onAdd, Modifier.fillMaxWidth().testTag("learning_add"), icon = Icons.Outlined.Add)
        Quiet(stringResource(R.string.learning_add_hint))
        IfThenLine(ifThen, actions.onSettings)
    }
}

@Composable
private fun IfThenLine(ifThen: String, onSettings: () -> Unit) {
    val colors = MaterialTheme.appColors
    Row(
        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onSettings).heightIn(min = 48.dp).testTag("learning_if_then"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
    ) {
        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = AreaTone.Amber.color, modifier = Modifier.size(20.dp))
        Text(
            text = ifThen.ifBlank { stringResource(R.string.learning_if_then_empty) },
            style = AppType.caption, color = if (ifThen.isBlank()) colors.textSecondary else colors.textPrimary,
        )
    }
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
