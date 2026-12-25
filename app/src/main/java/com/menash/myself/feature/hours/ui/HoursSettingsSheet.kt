package com.menash.myself.feature.hours.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.component.TextInput
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.hours.HoursViewModel
import com.menash.myself.feature.hours.SettingsDraft
import com.menash.myself.feature.hours.SettingsEditor
import com.menash.myself.feature.money.ui.SaveFailure
import com.menash.myself.feature.money.ui.hebrewMonthYear

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSheet(editor: SettingsEditor, viewModel: HoursViewModel) {
    ModalBottomSheet(
        onDismissRequest = viewModel::dismissSettings,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.appColors.card,
    ) { SettingsForm(editor, viewModel::updateSettings, viewModel::saveSettings) }
}

/** The settings sheet body; stateless so goldens render it without a window. */
@Composable
fun SettingsForm(editor: SettingsEditor, onChange: ((SettingsDraft) -> SettingsDraft) -> Unit, onSave: () -> Unit) {
    val colors = MaterialTheme.appColors
    val draft = editor.draft
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = Spacing.s16)
            .padding(bottom = Spacing.s24)
            .testTag("hours_settings_form"),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        Text(stringResource(R.string.hours_settings), style = AppType.title, color = colors.textPrimary)
        TextInput(draft.monthTarget, { value -> onChange { it.copy(monthTarget = value) } },
            stringResource(R.string.hours_settings_month, hebrewMonthYear(editor.month)))
        TextInput(draft.annual, { value -> onChange { it.copy(annual = value) } }, stringResource(R.string.hours_settings_annual))
        TextInput(draft.daily, { value -> onChange { it.copy(daily = value) } }, stringResource(R.string.hours_settings_daily))
        TextInput(draft.breakMinutes, { value -> onChange { it.copy(breakMinutes = value) } }, stringResource(R.string.hours_settings_break))
        TextInput(draft.quota, { value -> onChange { it.copy(quota = value) } }, stringResource(R.string.hours_settings_quota))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            TextInput(draft.from, { value -> onChange { it.copy(from = value) } }, stringResource(R.string.hours_settings_from), Modifier.weight(1f))
            TextInput(draft.to, { value -> onChange { it.copy(to = value) } }, stringResource(R.string.hours_settings_to), Modifier.weight(1f))
        }
        if (editor.invalid) Text(stringResource(R.string.hours_settings_error), style = AppType.body, color = colors.danger)
        PrimaryButton(
            text = stringResource(R.string.hours_save), onClick = onSave, isLoading = editor.saving,
            modifier = Modifier.fillMaxWidth().testTag("hours_settings_save"),
        )
        SaveFailure(editor.saveError, onSave)
    }
}
