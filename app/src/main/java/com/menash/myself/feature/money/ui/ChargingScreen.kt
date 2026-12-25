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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import com.menash.myself.feature.money.ChargeDraft
import com.menash.myself.feature.money.ChargeEditor
import com.menash.myself.feature.money.ChargePlace
import com.menash.myself.feature.money.ChargingUi
import com.menash.myself.feature.money.ChargingViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val dayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("d.M.yyyy")

@Composable
fun ChargingScreen(ui: ChargingUi, viewModel: ChargingViewModel, modifier: Modifier = Modifier) {
    ChargingContent(
        ui = ui,
        actions = ChargingActions(onAdd = viewModel::start, onEdit = viewModel::edit, onYear = viewModel::showYear, onClose = viewModel::close),
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChargingOverlays(ui: ChargingUi, viewModel: ChargingViewModel, today: LocalDate) {
    val editor = ui.editor ?: return
    var picking by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = viewModel::dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.appColors.card,
    ) {
        ChargeForm(
            editor = editor,
            places = ui.places,
            today = today,
            onChange = viewModel::update,
            onPickDate = { picking = true },
            onSave = viewModel::save,
            onDelete = { viewModel.requestDelete(true) },
        )
    }
    if (picking) {
        ChargeDatePicker(
            initial = editor.draft.date ?: today,
            today = today,
            onPick = { day -> picking = false; viewModel.update { it.copy(date = day) } },
            onDismiss = { picking = false },
        )
    }
    if (editor.confirmDelete) {
        AlertDialog(
            onDismissRequest = { viewModel.requestDelete(false) },
            title = { Text(stringResource(R.string.charging_delete_title), style = AppType.title) },
            confirmButton = {
                TextButton(onClick = viewModel::delete, modifier = Modifier.testTag("charging_delete_confirm")) {
                    Text(stringResource(R.string.charging_delete_confirm), style = AppType.body, color = MaterialTheme.appColors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.requestDelete(false) }) { Text(stringResource(R.string.charging_keep), style = AppType.body) }
            },
        )
    }
}

/** The date picker works in UTC days, so the conversion never moves the date. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChargeDatePicker(initial: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcDay(utcTimeMillis) <= today
            override fun isSelectableYear(year: Int): Boolean = year in 2000..today.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { state.selectedDateMillis?.let { onPick(utcDay(it)) } ?: onDismiss() }) {
                Text(stringResource(R.string.charging_pick_date), style = AppType.body)
            }
        },
    ) { DatePicker(state = state) }
}

private fun utcDay(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

/** The charge sheet body; stateless so goldens render it without a window. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChargeForm(
    editor: ChargeEditor,
    places: List<ChargePlace>,
    today: LocalDate,
    onChange: ((ChargeDraft) -> ChargeDraft) -> Unit,
    onPickDate: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.appColors
    val draft = editor.draft
    val number = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = Spacing.s16)
            .padding(bottom = Spacing.s24)
            .testTag("charging_form"),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        Text(
            text = stringResource(if (editor.isNew) R.string.charging_add else R.string.charging_edit),
            style = AppType.title,
            color = colors.textPrimary,
        )
        if (places.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s8), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                places.forEach { place ->
                    Chip(
                        text = place.name,
                        variant = if (draft.place == place.name) ChipVariant.Selected else ChipVariant.Default,
                        onClick = { onChange { it.copy(place = place.name, price = place.price) } },
                    )
                }
            }
        }
        TextInput(
            value = draft.kwh,
            onValueChange = { value -> onChange { it.copy(kwh = value) } },
            label = stringResource(R.string.charging_field_kwh),
            keyboardOptions = number,
            error = stringResource(R.string.charging_error).takeIf { editor.invalid },
            modifier = Modifier.testTag("charging_field_kwh"),
        )
        TextInput(
            value = draft.price,
            onValueChange = { value -> onChange { it.copy(price = value) } },
            label = stringResource(R.string.charging_field_price),
            keyboardOptions = number,
            modifier = Modifier.testTag("charging_field_price"),
        )
        TextInput(
            value = draft.parking,
            onValueChange = { value -> onChange { it.copy(parking = value) } },
            label = stringResource(R.string.charging_field_parking),
            keyboardOptions = number,
            modifier = Modifier.testTag("charging_field_parking"),
        )
        TextInput(
            value = draft.place,
            onValueChange = { value -> onChange { it.copy(place = value) } },
            label = stringResource(R.string.charging_field_place),
            modifier = Modifier.testTag("charging_field_place"),
        )
        FlowRow(
            itemVerticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
            verticalArrangement = Arrangement.spacedBy(Spacing.s8),
        ) {
            val date = draft.date
            Chip(text = date?.format(dayFormat) ?: stringResource(R.string.charging_no_date), variant = ChipVariant.Success)
            if (date != null) Chip(text = stringResource(R.string.tithe_day_back), onClick = { onChange { it.copy(date = date.minusDays(1)) } })
            if (date != null && date != today) Chip(text = stringResource(R.string.tithe_today), onClick = { onChange { it.copy(date = today) } })
            Chip(text = stringResource(R.string.charging_other_date), onClick = onPickDate, modifier = Modifier.testTag("charging_date"))
        }
        editor.preview?.let { total ->
            Text(
                text = stringResource(R.string.charging_total, exact(total)),
                style = AppType.numberCompact,
                color = colors.accent,
                modifier = Modifier.testTag("charging_total"),
            )
        }
        PrimaryButton(
            text = stringResource(R.string.charging_save),
            onClick = onSave,
            isLoading = editor.saving,
            modifier = Modifier.fillMaxWidth().testTag("charging_save"),
        )
        SaveFailure(editor.saveError, onSave)
        if (!editor.isNew) {
            TextButton(onClick = onDelete, modifier = Modifier.testTag("charging_delete")) {
                Text(stringResource(R.string.charging_delete), style = AppType.body, color = colors.danger)
            }
        }
    }
}
