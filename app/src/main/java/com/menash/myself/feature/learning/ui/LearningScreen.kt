package com.menash.myself.feature.learning.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.menash.myself.R
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.di.LocalAppContainer
import com.menash.myself.core.time.TodayProvider
import com.menash.myself.feature.learning.LearningUi
import com.menash.myself.feature.learning.LearningViewModel
import com.menash.myself.feature.learning.LessonEditor
import com.menash.myself.shell.TabRootBack
import java.io.File

@Composable
fun learningViewModel(): LearningViewModel {
    val container = LocalAppContainer.current
    return viewModel(
        factory = LearningViewModel.factory(
            container.learningRepository, container.videoTitles, TodayProvider::today,
            container.errorReporter, container.uiEvents, container.learningWidget,
        ),
    )
}

@Composable
fun LearningScreen() {
    TabRootBack()
    val viewModel = learningViewModel()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LearningContent(
        ui = ui,
        actions = LearningActions(
            onAdd = { viewModel.add() },
            onLesson = viewModel::edit,
            onOpenVideo = { openVideo(context, it.url) },
            onSearch = viewModel::search,
            onTopic = viewModel::filter,
            onSettings = viewModel::editSettings,
            onExport = { exportCsv(context, viewModel.csv()) },
        ),
    )
    LearningSheets(ui, viewModel)
}

/** The video sheet and the settings sheet; the share screen shows the same video sheet. */
@Composable
fun LearningSheets(ui: LearningUi, viewModel: LearningViewModel) {
    ui.editor?.let { LessonSheet(it, ui, viewModel) }
    ui.settings?.let { LearningSettingsSheet(it, viewModel) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LessonSheet(editor: LessonEditor, ui: LearningUi, viewModel: LearningViewModel) {
    ModalBottomSheet(
        onDismissRequest = viewModel::dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.appColors.card,
    ) {
        LessonForm(
            editor, ui.topics.map { it.topic }, ui.today,
            LessonFormActions(viewModel::update, viewModel::linkEntered, viewModel::save) { viewModel.requestDelete(true) },
        )
    }
    if (editor.confirmDelete) {
        AlertDialog(
            onDismissRequest = { viewModel.requestDelete(false) },
            title = { Text(stringResource(R.string.learning_delete_title), style = AppType.title) },
            confirmButton = {
                TextButton(onClick = viewModel::delete, modifier = Modifier.testTag("learning_delete_confirm")) {
                    Text(stringResource(R.string.learning_delete_confirm), style = AppType.body, color = MaterialTheme.appColors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.requestDelete(false) }) { Text(stringResource(R.string.learning_keep), style = AppType.body) }
            },
        )
    }
}

internal fun openVideo(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // No browser and no YouTube app: nothing can open it.
    }
}

/** Writes the CSV to the app's cache and offers it to any app (Drive, mail, WhatsApp, Claude). */
private fun exportCsv(context: Context, csv: String) {
    try {
        val file = File(context.cacheDir, EXPORT_NAME).apply { writeText(csv) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/csv")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, context.getString(R.string.learning_export_title)))
    } catch (e: Exception) {
        Toast.makeText(context, R.string.learning_export_failed, Toast.LENGTH_SHORT).show()
    }
}

private const val EXPORT_NAME = "learning.csv"
