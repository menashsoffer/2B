package com.menash.myself.feature.learning.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.ListRow
import com.menash.myself.core.designsystem.theme.appColors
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

/** Thirty thin bars, today at the reading end: full height at the goal, accent when the day counted. */
@Composable
internal fun WindowBars(window: List<Int>, minimum: Int) {
    val colors = MaterialTheme.appColors
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val top = (window.maxOrNull() ?: 0).coerceAtLeast(2)
    val description = stringResource(R.string.learning_days_detail, window.count { it >= minimum.coerceAtLeast(1) })
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .semantics { contentDescription = description }
            .testTag("learning_window"),
    ) {
        if (window.isEmpty()) return@Canvas
        val slot = size.width / window.size
        val bar = slot * 0.6f
        window.forEachIndexed { index, count ->
            val position = if (rtl) window.size - 1 - index else index
            val height = if (count == 0) 3.dp.toPx() else size.height * count / top
            drawRoundRect(
                color = if (count >= minimum.coerceAtLeast(1)) colors.accent else colors.textSecondary.copy(alpha = 0.3f),
                topLeft = Offset(position * slot + (slot - bar) / 2, size.height - height),
                size = Size(bar, height),
                cornerRadius = CornerRadius(bar / 2),
            )
        }
    }
}
