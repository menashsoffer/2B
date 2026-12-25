package com.menash.myself.feature.learning.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.DataCard
import com.menash.myself.core.designsystem.component.ListRow
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.learning.domain.DayProgress
import com.menash.myself.feature.learning.domain.Lesson
import com.menash.myself.feature.learning.domain.LessonSource
import java.time.format.DateTimeFormatter

private val dayFormat = DateTimeFormatter.ofPattern("d.M.yy")

/** One video: its title, and under it the topic, what was learned (or "צפיתי"), the source and the date. */
@Composable
internal fun LessonRow(lesson: Lesson, showDate: Boolean, actions: LearningActions) {
    val details = listOfNotNull(
        lesson.topic.takeIf { it.isNotBlank() },
        lesson.note.ifBlank { stringResource(R.string.learning_watched_only) },
        sourceLabel(lesson.source),
        lesson.watchedOn.format(dayFormat).takeIf { showDate },
    )
    ListRow(
        title = lesson.title.ifBlank { stringResource(R.string.learning_no_title) },
        subtitle = details.joinToString(" · "),
        onClick = { actions.onLesson(lesson) },
        trailingContent = {
            IconButton(onClick = { actions.onOpenVideo(lesson) }, modifier = Modifier.testTag("learning_open_${lesson.id}")) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = stringResource(R.string.learning_open_video), tint = MaterialTheme.appColors.accent)
            }
        },
        testTag = "learning_lesson_${lesson.id}",
    )
}

@Composable
internal fun sourceLabel(source: LessonSource): String = stringResource(
    when (source) {
        LessonSource.INSTINCT -> R.string.learning_source_instinct
        LessonSource.CLAUDE -> R.string.learning_source_claude
        LessonSource.SELF -> R.string.learning_source_self
    },
)

/** The last thirty days as squares, today last: full colour at the goal, half when the day counted, and empty. */
@Composable
internal fun WindowCard(window: List<Int>, learningDays: Int, progress: DayProgress) {
    if (window.isEmpty()) return
    val description = stringResource(R.string.learning_days_detail, learningDays)
    DataCard(Modifier.testTag("learning_window")) {
        Text(description, style = AppType.body, color = MaterialTheme.appColors.textPrimary)
        Column(Modifier.clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            window.chunked(10).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { count ->
                        val color = when {
                            count >= progress.goal && count > 0 -> AreaTone.Amber.color
                            count >= progress.minimum.coerceAtLeast(1) -> AreaTone.Amber.mid
                            count > 0 -> AreaTone.Amber.low
                            else -> MaterialTheme.appColors.cardBorder
                        }
                        Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(6.dp)).background(color))
                    }
                }
            }
        }
    }
}
