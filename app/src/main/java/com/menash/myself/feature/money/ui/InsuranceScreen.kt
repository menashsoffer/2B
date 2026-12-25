package com.menash.myself.feature.money.ui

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
import com.menash.myself.core.designsystem.component.PillTabs
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.component.TextInput
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.money.InsuranceDraft
import com.menash.myself.feature.money.InsuranceEditor
import com.menash.myself.feature.money.InsuranceField
import com.menash.myself.feature.money.InsuranceUi
import com.menash.myself.feature.money.InsuranceViewModel
import com.menash.myself.feature.money.domain.Coverage
import com.menash.myself.feature.money.domain.InsuranceKind

/** "ביטוחים" with its policy sheet and the delete confirmation. */
@Composable
fun InsuranceScreen(ui: InsuranceUi, viewModel: InsuranceViewModel, modifier: Modifier = Modifier) {
    InsuranceContent(
        ui = ui,
        actions = InsuranceActions(onAdd = viewModel::startAdding, onPolicy = viewModel::edit, onClose = viewModel::close),
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsuranceOverlays(ui: InsuranceUi, viewModel: InsuranceViewModel) {
    val editor = ui.editor ?: return
    ModalBottomSheet(
        onDismissRequest = viewModel::dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.appColors.card,
    ) {
        InsuranceForm(editor, viewModel::update, viewModel::save) { viewModel.requestDelete(true) }
    }
    if (editor.confirmDelete) {
        AlertDialog(
            onDismissRequest = { viewModel.requestDelete(false) },
            title = { Text(stringResource(R.string.insurance_delete_title, editor.draft.insurer), style = AppType.title) },
            confirmButton = {
                TextButton(onClick = viewModel::delete, modifier = Modifier.testTag("insurance_delete_confirm")) {
                    Text(stringResource(R.string.insurance_delete_confirm), style = AppType.body, color = MaterialTheme.appColors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.requestDelete(false) }) { Text(stringResource(R.string.insurance_keep), style = AppType.body) }
            },
        )
    }
}

/** The policy sheet body; stateless so goldens render it without a window. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InsuranceForm(
    editor: InsuranceEditor,
    onChange: ((InsuranceDraft) -> InsuranceDraft) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.appColors
    val draft = editor.draft
    @Composable
    fun Field(field: InsuranceField?, value: String, label: Int, error: Int?, tag: String, change: (InsuranceDraft, String) -> InsuranceDraft, number: Boolean = false) {
        TextInput(
            value = value,
            onValueChange = { text -> onChange { change(it, text) } },
            label = stringResource(label),
            keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
            error = error?.let { stringResource(it) }?.takeIf { field != null && editor.invalid == field },
            modifier = Modifier.testTag("insurance_field_$tag"),
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = Spacing.s16)
            .padding(bottom = Spacing.s24)
            .testTag("insurance_form"),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        Text(stringResource(if (editor.isNew) R.string.insurance_form_new else R.string.insurance_form_edit), style = AppType.title, color = colors.textPrimary)
        Text(stringResource(R.string.insurance_kind), style = AppType.caption, color = colors.textSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s8), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            InsuranceKind.entries.forEach { kind ->
                Chip(
                    text = insuranceKindLabel(kind),
                    variant = if (draft.kind == kind) ChipVariant.Selected else ChipVariant.Default,
                    onClick = { onChange { it.copy(kind = kind) } },
                    modifier = Modifier.testTag("insurance_kind_${kind.name.lowercase()}"),
                )
            }
        }
        Field(InsuranceField.INSURER, draft.insurer, R.string.insurance_field_insurer, R.string.insurance_error_insurer, "insurer", { d, t -> d.copy(insurer = t) })
        Field(null, draft.name, R.string.insurance_field_name, null, "name", { d, t -> d.copy(name = t) })
        Field(InsuranceField.INSURED, draft.insured, R.string.insurance_field_insured, R.string.insurance_error_insured, "insured", { d, t -> d.copy(insured = t) })
        PillTabs(
            options = listOf(stringResource(R.string.insurance_premium_monthly), stringResource(R.string.insurance_premium_yearly)),
            selectedIndex = if (draft.yearly) 1 else 0,
            onSelect = { index -> onChange { it.copy(yearly = index == 1) } },
        )
        Field(
            InsuranceField.PREMIUM, draft.premium,
            if (draft.yearly) R.string.insurance_field_premium_yearly else R.string.insurance_field_premium_monthly,
            R.string.insurance_error_premium, "premium", { d, t -> d.copy(premium = t) }, number = true,
        )
        Text(stringResource(R.string.insurance_coverages), style = AppType.caption, color = colors.textSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s8), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            Coverage.entries.forEach { coverage ->
                val on = coverage in draft.coverages
                Chip(
                    text = coverageLabel(coverage),
                    variant = if (on) ChipVariant.Selected else ChipVariant.Default,
                    onClick = { onChange { it.copy(coverages = if (on) it.coverages - coverage else it.coverages + coverage) } },
                    modifier = Modifier.testTag("insurance_cov_${coverage.name.lowercase()}"),
                )
            }
        }
        Field(InsuranceField.RENEWS_ON, draft.renewsOn, R.string.insurance_field_renews, R.string.insurance_error_date, "renews", { d, t -> d.copy(renewsOn = t) })
        Field(null, draft.note, R.string.insurance_field_note, null, "note", { d, t -> d.copy(note = t) })
        PrimaryButton(text = stringResource(R.string.insurance_save), onClick = onSave, isLoading = editor.saving, modifier = Modifier.fillMaxWidth().testTag("insurance_save"))
        SaveFailure(editor.saveError, onSave)
        if (!editor.isNew) {
            TextButton(onClick = onDelete, modifier = Modifier.testTag("insurance_delete")) {
                Text(stringResource(R.string.insurance_delete), style = AppType.body, color = colors.danger)
            }
        }
    }
}
