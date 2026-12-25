package com.menash.myself.feature.settings.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.menash.myself.BuildConfig
import com.menash.myself.R
import com.menash.myself.core.data.repository.ExchangeRateRepository
import com.menash.myself.shell.GalleryIndex
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.di.LocalAppContainer
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter

@Composable
fun SettingsDialog(
    currentRate: Double,
    onDismiss: () -> Unit,
    exchangeRateRepository: ExchangeRateRepository = LocalAppContainer.current.exchangeRateRepository,
    inDialogWindow: Boolean = true,
) {
    var rateInput by rememberSaveable { mutableStateOf(currentRate.toString()) }
    val scope = rememberCoroutineScope()

    var showDesignGallery by remember { mutableStateOf(false) }
    val boiRateState by exchangeRateRepository.currentRateFlow.collectAsStateWithLifecycle()
    var useManualRate by rememberSaveable(boiRateState?.isManualOverride) { mutableStateOf(boiRateState?.isManualOverride == true) }

    val title: @Composable () -> Unit = {
        Text(stringResource(R.string.ui_str_241), fontWeight = FontWeight.Bold, fontSize = 20.sp)
    }
    val body: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // BOI USD/ILS Rate Section
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("בנק ישראל, שער יציג:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                boiRateState?.let { r ->
                    val officialDateStr = r.officialRateDate?.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) ?: "טרם התקבל"
                    val officialStr = if (r.officialRate != null) "₪${r.officialRate} ($officialDateStr)" else "טרם התקבל"
                    if (r.isManualOverride && r.manualRate != null) {
                        Text("שער ידני: ₪${r.manualRate} · שער רשמי: $officialStr", fontSize = 12.sp)
                        Text("דריסה ידנית פעילה", fontSize = 11.sp, color = MaterialTheme.colorScheme.tertiary)
                    } else {
                        Text("שער רשמי: $officialStr", fontSize = 12.sp)
                    }
                    if (com.menash.myself.core.external.boi.BoiStalenessPolicy.isStale(r.officialRateDate, r.officialFetchedAt, java.time.Instant.now())) {
                        Text("לא עודכן לאחרונה", fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                    }
                } ?: Text("לא הוגדר שער", fontSize = 12.sp, color = Color.Gray)
            }

            OutlinedTextField(
                value = rateInput,
                onValueChange = { rateInput = it },
                label = { Text(stringResource(R.string.ui_usd_247)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("usd_rate_input"),
                supportingText = { Text(stringResource(R.string.ui_str_251)) }
            )

            val manualRate = stringResource(R.string.rate_manual_override)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Checkbox(
                    checked = useManualRate,
                    onCheckedChange = { useManualRate = it },
                    modifier = Modifier
                        .testTag("use_manual_rate_checkbox")
                        .semantics { contentDescription = manualRate }
                )
                Text(manualRate, fontSize = 13.sp)
            }

            if (boiRateState?.isManualOverride == true) {
                TextButton(
                    onClick = {
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            withContext(NonCancellable) { exchangeRateRepository.clearManualRate() }
                        }
                    },
                    modifier = Modifier.testTag("return_to_official_rate_button")
                ) {
                    Text("חזור לשער הרשמי של בנק ישראל")
                }
            }

            Text(
                text = "גרסה ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                style = AppType.caption,
                color = MaterialTheme.appColors.textSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_version_line")
                    .pointerInput(Unit) {
                        if (BuildConfig.DEBUG) detectTapGestures(onLongPress = { showDesignGallery = true })
                    },
            )
        }
    }
    val confirmButton: @Composable () -> Unit = {
        Button(
            onClick = {
                val rate = rateInput.toDoubleOrNull() ?: currentRate
                val manualWasOn = boiRateState?.isManualOverride == true
                val rateEdited = useManualRate != manualWasOn || (useManualRate && rateInput != currentRate.toString())
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    withContext(NonCancellable) {
                        if (rateEdited && useManualRate) exchangeRateRepository.setManualRate(rate)
                        else if (rateEdited) exchangeRateRepository.clearManualRate()
                    }
                }
                onDismiss()
            },
            modifier = Modifier.testTag("save_settings_button")
        ) {
            Text(stringResource(R.string.ui_str_242))
        }
    }
    val dismissButton: @Composable () -> Unit = {
        TextButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("cancel_settings_button")
        ) {
            Text(stringResource(R.string.ui_str_2))
        }
    }

    if (inDialogWindow) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = title,
            text = body,
            confirmButton = confirmButton,
            dismissButton = dismissButton,
        )
    } else {
        Surface {
            Column {
                title()
                body()
                Row {
                    dismissButton()
                    confirmButton()
                }
            }
        }
    }
    if (BuildConfig.DEBUG && showDesignGallery) {
        Dialog(
            onDismissRequest = { showDesignGallery = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            GalleryIndex(onClose = { showDesignGallery = false })
        }
    }
}
