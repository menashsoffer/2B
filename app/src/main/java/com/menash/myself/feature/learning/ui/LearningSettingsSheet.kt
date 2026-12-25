package com.menash.myself.feature.learning.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.component.TextInput
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.learning.LearningSettingsDraft
import com.menash.myself.feature.learning.LearningSettingsEditor
import com.menash.myself.feature.learning.LearningViewModel
import com.menash.myself.feature.money.ui.SaveFailure

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LearningSettingsSheet(editor: LearningSettingsEditor, viewModel: LearningViewModel) {
    ModalBottomSheet(
        onDismissRequest = viewModel::dismissSettings,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.appColors.card,
    ) { LearningSettingsForm(editor, viewModel::updateSettings, viewModel::saveSettings) }
}

/** The goal, the minimum that counts as a learning day, and the "if, then" plan. Stateless for goldens. */
@Composable
fun LearningSettingsForm(
    editor: LearningSettingsEditor,
    onChange: ((LearningSettingsDraft) -> LearningSettingsDraft) -> Unit,
    onSave: () -> Unit,
) {
    val colors = MaterialTheme.appColors
    val draft = editor.draft
    val number = KeyboardOptions(keyboardType = KeyboardType.Number)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = Spacing.s16)
            .padding(bottom = Spacing.s24)
            .testTag("learning_settings_form"),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        Text(stringResource(R.string.learning_settings), style = AppType.title, color = colors.textPrimary)
        TextInput(draft.ifThen, { value -> onChange { it.copy(ifThen = value) } }, stringResource(R.string.learning_settings_if_then),
            Modifier.testTag("learning_settings_if_then"))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            TextInput(draft.goal, { value -> onChange { it.copy(goal = value) } }, stringResource(R.string.learning_settings_goal),
                Modifier.weight(1f), keyboardOptions = number)
            TextInput(draft.minimum, { value -> onChange { it.copy(minimum = value) } }, stringResource(R.string.learning_settings_minimum),
                Modifier.weight(1f), keyboardOptions = number)
        }
        if (editor.invalid) Text(stringResource(R.string.learning_settings_error), style = AppType.body, color = colors.danger)
        PrimaryButton(
            text = stringResource(R.string.learning_save), onClick = onSave, isLoading = editor.saving,
            modifier = Modifier.fillMaxWidth().testTag("learning_settings_save"),
        )
        SaveFailure(editor.saveError, onSave)
    }
}
