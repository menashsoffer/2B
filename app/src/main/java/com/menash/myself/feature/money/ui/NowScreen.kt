package com.menash.myself.feature.money.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.Chip
import com.menash.myself.core.designsystem.component.ChipVariant
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.component.TextInput
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.money.BankAccountDraft
import com.menash.myself.feature.money.BankAccountEditor
import com.menash.myself.feature.money.BankAccountField
import com.menash.myself.feature.money.NowUi
import com.menash.myself.feature.money.NowView
import com.menash.myself.feature.money.NowViewModel

@Composable
fun NowScreen(view: NowView, viewModel: NowViewModel, modifier: Modifier = Modifier) {
    NowContent(
        view = view,
        actions = NowActions(onAdd = viewModel::start, onEdit = viewModel::edit, onClose = viewModel::close),
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowOverlays(ui: NowUi, viewModel: NowViewModel) {
    val editor = ui.editor ?: return
    ModalBottomSheet(
        onDismissRequest = viewModel::dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.appColors.card,
    ) {
        BankAccountForm(editor, onChange = viewModel::update, onSave = viewModel::save, onDelete = { viewModel.requestDelete(true) })
    }
    if (editor.confirmDelete) {
        AlertDialog(
            onDismissRequest = { viewModel.requestDelete(false) },
            title = { Text(stringResource(R.string.now_delete_title), style = AppType.title) },
            confirmButton = {
                TextButton(onClick = viewModel::delete, modifier = Modifier.testTag("now_delete_confirm")) {
                    Text(stringResource(R.string.now_delete_confirm), style = AppType.body, color = MaterialTheme.appColors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.requestDelete(false) }) { Text(stringResource(R.string.now_keep), style = AppType.body) }
            },
        )
    }
}

/** The account sheet body; stateless so goldens render it without a window. Saving stamps today as the reading date. */
@Composable
fun BankAccountForm(
    editor: BankAccountEditor,
    onChange: ((BankAccountDraft) -> BankAccountDraft) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.appColors
    val draft = editor.draft
    val number = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    fun error(field: BankAccountField, text: String) = text.takeIf { editor.invalid == field }
    val amountError = stringResource(R.string.now_error_amount)
    val rateError = stringResource(R.string.now_error_rate)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = Spacing.s16)
            .padding(bottom = Spacing.s24)
            .testTag("now_form"),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        Text(stringResource(if (editor.isNew) R.string.now_add else R.string.now_edit), style = AppType.title, color = colors.textPrimary)
        TextInput(
            value = draft.name,
            onValueChange = { value -> onChange { it.copy(name = value) } },
            label = stringResource(R.string.now_field_name),
            error = error(BankAccountField.NAME, stringResource(R.string.now_error_name)),
            modifier = Modifier.testTag("now_field_name"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            Chip(
                text = stringResource(R.string.now_positive),
                variant = if (!draft.overdraft) ChipVariant.Selected else ChipVariant.Default,
                onClick = { onChange { it.copy(overdraft = false) } },
                modifier = Modifier.testTag("now_sign_positive"),
            )
            Chip(
                text = stringResource(R.string.now_negative),
                variant = if (draft.overdraft) ChipVariant.Selected else ChipVariant.Default,
                onClick = { onChange { it.copy(overdraft = true) } },
                modifier = Modifier.testTag("now_sign_negative"),
            )
        }
        TextInput(
            value = draft.balance,
            onValueChange = { value -> onChange { it.copy(balance = value) } },
            label = stringResource(R.string.now_field_balance),
            keyboardOptions = number,
            error = error(BankAccountField.BALANCE, amountError),
            modifier = Modifier.testTag("now_field_balance"),
        )
        TextInput(
            value = draft.creditLine,
            onValueChange = { value -> onChange { it.copy(creditLine = value) } },
            label = stringResource(R.string.now_field_line),
            keyboardOptions = number,
            error = error(BankAccountField.CREDIT_LINE, amountError),
            modifier = Modifier.testTag("now_field_line"),
        )
        TextInput(
            value = draft.overdraftRate,
            onValueChange = { value -> onChange { it.copy(overdraftRate = value) } },
            label = stringResource(R.string.now_field_overdraft_rate),
            keyboardOptions = number,
            error = error(BankAccountField.OVERDRAFT_RATE, rateError),
            modifier = Modifier.testTag("now_field_overdraft_rate"),
        )
        TextInput(
            value = draft.creditRate,
            onValueChange = { value -> onChange { it.copy(creditRate = value) } },
            label = stringResource(R.string.now_field_credit_rate),
            keyboardOptions = number,
            error = error(BankAccountField.CREDIT_RATE, rateError),
            modifier = Modifier.testTag("now_field_credit_rate"),
        )
        PrimaryButton(
            text = stringResource(R.string.now_save),
            onClick = onSave,
            isLoading = editor.saving,
            modifier = Modifier.fillMaxWidth().testTag("now_save"),
        )
        SaveFailure(editor.saveError, onSave)
        if (!editor.isNew) {
            TextButton(onClick = onDelete, modifier = Modifier.testTag("now_delete")) {
                Text(stringResource(R.string.now_delete), style = AppType.body, color = colors.danger)
            }
        }
    }
}
