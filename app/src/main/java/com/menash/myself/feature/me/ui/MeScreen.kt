package com.menash.myself.feature.me.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.menash.myself.BuildConfig
import com.menash.myself.core.auth.AuthManager
import com.menash.myself.core.auth.AuthSession
import com.menash.myself.core.auth.SignOutConfirmDialog
import com.menash.myself.core.data.repository.ExchangeRateRepository
import com.menash.myself.core.di.LocalAppContainer
import com.menash.myself.core.time.TodayProvider
import com.menash.myself.feature.account.ui.AccountManagementRoute
import com.menash.myself.feature.export.ExportState
import com.menash.myself.feature.export.ExportViewModel
import com.menash.myself.feature.export.ui.openExportShare
import com.menash.myself.feature.export.ui.writeExportWorkbook
import com.menash.myself.feature.settings.ui.SettingsDialog
import com.menash.myself.shell.GalleryIndex
import com.menash.myself.shell.TabRootBack
import kotlinx.coroutines.flow.collect

/** Wires [MeContent]: sign in and out, household, preferences, account management, debug gallery. */
@Composable
fun MeScreen(
    session: AuthSession?,
    onRequestSignIn: () -> Unit,
    onSignedOut: () -> Unit,
    onOpenHousehold: () -> Unit,
    exchangeRateRepository: ExchangeRateRepository = LocalAppContainer.current.exchangeRateRepository,
    dialogsInWindow: Boolean = true,
    exportViewModel: ExportViewModel? = null,
    writeExport: (suspend (fileName: String, bytes: ByteArray) -> Boolean)? = null,
    openShare: ((fileName: String) -> Boolean)? = null,
) {
    TabRootBack()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showPreferences by rememberSaveable { mutableStateOf(false) }
    var showManagement by rememberSaveable { mutableStateOf(false) }
    var managementKey by rememberSaveable { mutableStateOf("") }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    var showGallery by remember { mutableStateOf(false) }
    val container = LocalAppContainer.current
    val exportVm: ExportViewModel = exportViewModel ?: viewModel(
        factory = ExportViewModel.factory(
            container.moneyRepository,
            container.transactionRepository,
            container.hoursRepository,
            container.learningRepository,
            TodayProvider::today,
            container.errorReporter,
            container.uiEvents,
        ),
    )
    val writeFile = writeExport ?: { fileName, bytes -> writeExportWorkbook(context, fileName, bytes) }
    val shareFile = openShare ?: { fileName -> openExportShare(context, fileName) }
    val exportState by exportVm.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(exportVm, lifecycleOwner) {
        exportVm.state.flowWithLifecycle(lifecycleOwner.lifecycle).collect { state ->
            val ready = state as? ExportState.Ready ?: return@collect
            val written = writeFile(ready.fileName, ready.bytes)
            if (!written) {
                exportVm.onShareFailed()
                return@collect
            }
            exportVm.onReadyHandled()
            if (!shareFile(ready.fileName)) exportVm.onShareFailed()
        }
    }

    MeContent(
        state = MeState(
            signedIn = session != null,
            displayName = session?.displayName,
            email = session?.email,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            exportWorking = exportState == ExportState.Working,
        ),
        actions = MeActions(
            onSignIn = onRequestSignIn,
            onHousehold = onOpenHousehold,
            onPreferences = { showPreferences = true },
            onManageAccount = {
                managementKey = java.util.UUID.randomUUID().toString()
                showManagement = true
            },
            onSignOut = { confirmSignOut = true },
            onExport = exportVm::export,
            onVersionLongPress = if (BuildConfig.DEBUG) ({ showGallery = true }) else null,
        ),
    )

    if (showPreferences) {
        val rate by exchangeRateRepository.currentRateFlow.collectAsStateWithLifecycle()
        SettingsDialog(
            currentRate = rate?.rate ?: 0.0,
            onDismiss = { showPreferences = false },
            exchangeRateRepository = exchangeRateRepository,
            inDialogWindow = dialogsInWindow,
        )
    }

    if (showManagement) {
        AccountManagementRoute(
            instanceKey = managementKey,
            onClose = { showManagement = false },
            onSignIn = { showManagement = false; onSignedOut(); onRequestSignIn() },
        )
    }

    if (confirmSignOut) {
        SignOutConfirmDialog(
            onDismiss = { confirmSignOut = false },
            onConfirm = {
                confirmSignOut = false
                AuthManager.signOut(
                    context = context,
                    credentialManager = CredentialManager.create(context),
                    scope = scope,
                    onSignOutComplete = onSignedOut,
                )
            },
        )
    }

    if (BuildConfig.DEBUG && showGallery) {
        Dialog(
            onDismissRequest = { showGallery = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            GalleryIndex(onClose = { showGallery = false })
        }
    }
}
