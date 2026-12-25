package com.menash.myself.feature.money.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.menash.myself.core.time.TodayProvider
import com.menash.myself.feature.money.MoneyScreenState
import com.menash.myself.feature.money.MoneyViewModel
import com.menash.myself.feature.money.draftPreview
import java.time.YearMonth

/** The item sheet of the money tab, shown while [MoneyViewModel.editor] holds a draft. */
@Composable
fun MoneyEditorHost(state: MoneyScreenState, viewModel: MoneyViewModel) {
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val current = editor ?: return
    val month = state.money?.month ?: YearMonth.from(TodayProvider.today())
    MoneyEditorSheet(
        editor = current,
        choices = EditorChoices(
            cards = state.data.cards,
            categories = state.data.categories,
            preview = draftPreview(current.draft, month),
            month = month,
        ),
        actions = EditorActions(
            onChange = viewModel::updateDraft,
            onSave = { viewModel.save() },
            onDelete = viewModel::requestDelete,
            onNewCard = viewModel::startNewCard,
        ),
        onScope = { scope -> viewModel.save(scope) },
        onDismissScope = viewModel::dismissScope,
        onConfirmDelete = { viewModel.editingEntry()?.let(viewModel::delete) },
        onCancelDelete = viewModel::cancelDelete,
        onDismiss = viewModel::dismissEditor,
    )
}
