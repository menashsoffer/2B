package com.menash.myself.feature.learning.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.Chip
import com.menash.myself.core.designsystem.component.ChipVariant
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.component.TextInput
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.learning.LessonDraft
import com.menash.myself.feature.learning.LessonEditor
import com.menash.myself.feature.learning.LessonError
import com.menash.myself.feature.learning.domain.LessonSource
import com.menash.myself.feature.money.ui.SaveFailure
import java.time.LocalDate

data class LessonFormActions(
    val onChange: ((LessonDraft) -> LessonDraft) -> Unit = {},
    val onLinkDone: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onDelete: () -> Unit = {},
)

/** The video sheet body: link, title, what was learned, topic, source, day. Stateless so goldens render it. */
@Composable
fun LessonForm(editor: LessonEditor, topics: List<String>, today: LocalDate, actions: LessonFormActions) {
    val colors = MaterialTheme.appColors
    val draft = editor.draft
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = Spacing.s16)
            .padding(bottom = Spacing.s24)
            .testTag("learning_form"),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        Text(
            stringResource(if (editor.existing) R.string.learning_sheet_edit else R.string.learning_sheet_new),
            style = AppType.title, color = colors.textPrimary,
        )
        TextInput(
            draft.url, { value -> actions.onChange { it.copy(url = value) } }, stringResource(R.string.learning_link),
            Modifier.onFocusChanged { if (!it.isFocused) actions.onLinkDone() }.testTag("learning_link"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
            error = stringResource(R.string.learning_error_no_link).takeIf { editor.error == LessonError.NO_LINK },
        )
        TextInput(
            draft.title, { value -> actions.onChange { it.copy(title = value) } },
            stringResource(if (editor.loadingTitle) R.string.learning_title_loading else R.string.learning_video_title),
            Modifier.testTag("learning_video_title"),
        )
        TextInput(
            draft.note, { value -> actions.onChange { it.copy(note = value) } }, stringResource(R.string.learning_note),
            Modifier.testTag("learning_note"),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            error = stringResource(R.string.learning_error_too_long).takeIf { editor.error == LessonError.TOO_LONG },
        )
        Text(stringResource(R.string.learning_note_hint), style = AppType.caption, color = colors.textSecondary)
        TopicField(draft.topic, topics) { value -> actions.onChange { it.copy(topic = value) } }
        SourcePicker(draft.source) { value -> actions.onChange { it.copy(source = value) } }
        DayPicker(draft.watchedOn, today) { value -> actions.onChange { it.copy(watchedOn = value) } }
        if (editor.error == LessonError.FUTURE) Text(stringResource(R.string.learning_error_future), style = AppType.body, color = colors.danger)
        if (editor.duplicateWarned) Text(stringResource(R.string.learning_duplicate), style = AppType.body, color = colors.warning)
        PrimaryButton(
            text = stringResource(if (draft.note.isBlank()) R.string.learning_save_watched else R.string.learning_save),
            onClick = actions.onSave, isLoading = editor.saving,
            modifier = Modifier.fillMaxWidth().testTag("learning_save"),
        )
        SaveFailure(editor.saveError, actions.onSave)
        if (editor.existing) {
            TextButton(onClick = actions.onDelete, enabled = !editor.saving, modifier = Modifier.testTag("learning_delete")) {
                Text(stringResource(R.string.learning_delete), style = AppType.body, color = colors.danger)
            }
        }
    }
}

/** A free topic, with the topics already used one tap away so the library stays tidy. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicField(topic: String, topics: List<String>, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        TextInput(topic, onChange, stringResource(R.string.learning_topic), Modifier.testTag("learning_topic"))
        val suggestions = topics.filter { it != topic.trim() && (topic.isBlank() || it.contains(topic.trim(), ignoreCase = true)) }.take(MAX_SUGGESTIONS)
        if (suggestions.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s8), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                suggestions.forEach { name -> Chip(text = name, onClick = { onChange(name) }) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourcePicker(source: LessonSource, onPick: (LessonSource) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        Text(stringResource(R.string.learning_source), style = AppType.caption, color = MaterialTheme.appColors.textSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            LessonSource.entries.forEach { option ->
                Chip(
                    text = sourceLabel(option),
                    variant = if (option == source) ChipVariant.Selected else ChipVariant.Default,
                    onClick = { onPick(option) },
                    modifier = Modifier.testTag("learning_source_${option.name.lowercase()}"),
                )
            }
        }
    }
}

/** Today or yesterday: a video watched late at night is often logged the next morning. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayPicker(day: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        Text(stringResource(R.string.learning_watched_on), style = AppType.caption, color = MaterialTheme.appColors.textSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            listOf(today to R.string.learning_today_label, today.minusDays(1) to R.string.learning_yesterday).forEach { (date, label) ->
                Chip(
                    text = stringResource(label),
                    variant = if (date == day) ChipVariant.Selected else ChipVariant.Default,
                    onClick = { onPick(date) },
                )
            }
            if (day != today && day != today.minusDays(1)) Chip(text = day.toString(), variant = ChipVariant.Selected)
        }
    }
}

private const val MAX_SUGGESTIONS = 6
