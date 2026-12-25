package com.menash.myself.feature.hours.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.Chip
import com.menash.myself.core.designsystem.component.ChipVariant
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.component.TextInput
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.di.LocalAppContainer
import com.menash.myself.core.time.TodayProvider
import com.menash.myself.feature.hours.DayDraft
import com.menash.myself.feature.hours.DayEditor
import com.menash.myself.feature.hours.HoursViewModel
import com.menash.myself.feature.hours.PunchDraft
import com.menash.myself.feature.hours.domain.CalendarKind
import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.money.ui.SaveFailure
import com.menash.myself.shell.TabRootBack

@Composable
fun HoursScreen() {
    TabRootBack()
    val container = LocalAppContainer.current
    val viewModel: HoursViewModel = viewModel(
        factory = HoursViewModel.factory(container.hoursRepository, TodayProvider::today, container.errorReporter, container.uiEvents),
    )
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    HoursContent(
        ui = ui,
        actions = HoursActions(onMonth = viewModel::moveMonth, onClock = viewModel::clock, onDay = viewModel::edit, onUndo = viewModel::undo, onSettings = viewModel::editSettings),
    )
    ui.editor?.let { DaySheet(it, viewModel) }
    ui.settings?.let { SettingsSheet(it, viewModel) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DaySheet(editor: DayEditor, viewModel: HoursViewModel) {
    ModalBottomSheet(
        onDismissRequest = viewModel::dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.appColors.card,
    ) {
        DayForm(editor, onChange = viewModel::update, onSave = viewModel::save, onDelete = { viewModel.requestDelete(true) })
    }
    if (editor.confirmDelete) {
        AlertDialog(
            onDismissRequest = { viewModel.requestDelete(false) },
            title = { Text(stringResource(R.string.hours_delete_title), style = AppType.title) },
            confirmButton = {
                TextButton(onClick = viewModel::delete, modifier = Modifier.testTag("hours_delete_confirm")) {
                    Text(stringResource(R.string.hours_delete_confirm), style = AppType.body, color = MaterialTheme.appColors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.requestDelete(false) }) { Text(stringResource(R.string.hours_keep), style = AppType.body) }
            },
        )
    }
}

/** The day sheet body; stateless so goldens render it without a window. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayForm(editor: DayEditor, onChange: ((DayDraft) -> DayDraft) -> Unit, onSave: () -> Unit, onDelete: () -> Unit) {
    val colors = MaterialTheme.appColors
    val draft = editor.draft
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = Spacing.s16)
            .padding(bottom = Spacing.s24)
            .testTag("hours_form"),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        Text(dayTitle(draft.date), style = AppType.title, color = colors.textPrimary)
        editor.calendar?.let { Text(it.name, style = AppType.caption, color = colors.textSecondary) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s8), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            DayType.entries.forEach { type ->
                Chip(
                    text = stringResource(typeLabel(type)),
                    variant = if (draft.type == type) ChipVariant.Selected else ChipVariant.Default,
                    onClick = { onChange { it.copy(type = type) } },
                    modifier = Modifier.testTag("hours_type_${type.name}"),
                )
            }
        }
        if (draft.type == DayType.WORK) WorkFields(draft, onChange, fast = draft.shortFast || editor.calendar?.kind == CalendarKind.FAST)
        TextInput(
            value = draft.required,
            onValueChange = { value -> onChange { it.copy(required = value) } },
            label = stringResource(R.string.hours_field_required),
            keyboardOptions = times,
        )
        TextInput(
            value = draft.note,
            onValueChange = { value -> onChange { it.copy(note = value) } },
            label = stringResource(R.string.hours_field_note),
        )
        editor.error?.let {
            Text(stringResource(errorText(it)), style = AppType.body, color = colors.danger, modifier = Modifier.testTag("hours_error"))
        }
        PrimaryButton(
            text = stringResource(R.string.hours_save),
            onClick = onSave,
            isLoading = editor.saving,
            modifier = Modifier.fillMaxWidth().testTag("hours_save"),
        )
        SaveFailure(editor.saveError, onSave)
        if (editor.opened != null) {
            TextButton(onClick = onDelete, modifier = Modifier.testTag("hours_delete")) {
                Text(stringResource(R.string.hours_delete), style = AppType.body, color = colors.danger)
            }
        }
    }
}

private val times = KeyboardOptions(keyboardType = KeyboardType.Number)

@Composable
private fun WorkFields(draft: DayDraft, onChange: ((DayDraft) -> DayDraft) -> Unit, fast: Boolean) {
    fun change(index: Int, transform: (PunchDraft) -> PunchDraft) =
        onChange { it.copy(punches = it.punches.mapIndexed { i, punch -> if (i == index) transform(punch) else punch }) }
    draft.punches.forEachIndexed { index, punch ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            TextInput(
                value = punch.start, onValueChange = { value -> change(index) { it.copy(start = value) } },
                label = stringResource(R.string.hours_field_start), keyboardOptions = times,
                modifier = Modifier.weight(1f).testTag("hours_start_$index"),
            )
            TextInput(
                value = punch.end, onValueChange = { value -> change(index) { it.copy(end = value) } },
                label = stringResource(R.string.hours_field_end), keyboardOptions = times,
                modifier = Modifier.weight(1f).testTag("hours_end_$index"),
            )
        }
    }
    Chip(
        text = stringResource(R.string.hours_add_punch),
        onClick = { onChange { it.copy(punches = it.punches + PunchDraft()) } },
        modifier = Modifier.testTag("hours_add_punch"),
    )
    TextInput(
        value = draft.total, onValueChange = { value -> onChange { it.copy(total = value) } },
        label = stringResource(R.string.hours_field_total), keyboardOptions = times,
        modifier = Modifier.testTag("hours_total"),
    )
    if (fast) {
        Chip(
            text = stringResource(R.string.hours_short_fast),
            variant = if (draft.shortFast) ChipVariant.Selected else ChipVariant.Default,
            onClick = { onChange { it.copy(shortFast = !it.shortFast) } },
            modifier = Modifier.testTag("hours_short_fast"),
        )
    }
}
