@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.ObdConnector
import com.gust4av033.appcopilotomoto.ObdDtcReport
import com.gust4av033.appcopilotomoto.ObdFailure
import com.gust4av033.appcopilotomoto.ObdPid
import com.gust4av033.appcopilotomoto.ObdSettingsDraft
import com.gust4av033.appcopilotomoto.ObdSnapshot
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.formatObdPidHex
import com.gust4av033.appcopilotomoto.formatObdValue
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun obdFailureMessage(failure: ObdFailure): Int = when (failure) {
    ObdFailure.BLUETOOTH_UNAVAILABLE -> R.string.obd_failure_bluetooth_unavailable
    ObdFailure.BLUETOOTH_ERROR -> R.string.obd_failure_bluetooth_error
    ObdFailure.PERMISSION_DENIED -> R.string.obd_failure_permission_denied
    ObdFailure.ADAPTER_NOT_FOUND -> R.string.obd_failure_adapter_not_found
    ObdFailure.CONNECT_FAILED -> R.string.obd_failure_connect_failed
    ObdFailure.CONNECT_TIMEOUT -> R.string.obd_failure_connect_timeout
    ObdFailure.READ_TIMEOUT -> R.string.obd_failure_read_timeout
    ObdFailure.ADAPTER_NO_RESPONSE -> R.string.obd_failure_adapter_no_response
    ObdFailure.NO_OBD_RESPONSE -> R.string.obd_failure_no_obd_response
    ObdFailure.UNSUPPORTED_PROTOCOL -> R.string.obd_failure_unsupported_protocol
    ObdFailure.READ_ERROR -> R.string.obd_failure_read_error
    ObdFailure.NOT_CONFIGURED -> R.string.obd_failure_not_configured
    ObdFailure.NOT_AT_REST -> R.string.obd_failure_not_at_rest
    ObdFailure.CANCELLED -> R.string.obd_failure_cancelled
}

private fun formatObdTimestamp(epochMs: Long): String = runCatching {
    Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.getDefault()))
}.getOrDefault("")

@Composable
private fun DtcSection(titleRes: Int, report: ObdDtcReport) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(titleRes), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        when {
            !report.available -> SupportingText(stringResource(R.string.obd_dtc_unavailable))
            report.codes.isEmpty() -> SupportingText(stringResource(R.string.obd_dtc_none))
            else -> report.codes.forEach { code ->
                Text(code, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics(mergeDescendants = true) {})
            }
        }
    }
}

/** Detalle completo de una instantánea guardada; nunca se presenta como lectura en vivo. */
@Composable
private fun SnapshotDetails(snapshot: ObdSnapshot) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (snapshot.simulated) {
            Text(stringResource(R.string.obd_snapshot_simulated), style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        } else {
            SupportingText(stringResource(R.string.obd_snapshot_source, snapshot.adapterName, snapshot.adapterAddress))
        }
        SupportingText(stringResource(R.string.obd_snapshot_captured, formatObdTimestamp(snapshot.capturedAtMs)))
        val protocolCode = snapshot.protocolCode
        if (protocolCode == null) SupportingText(stringResource(R.string.obd_snapshot_protocol_unknown))
        else SupportingText(stringResource(R.string.obd_snapshot_protocol, snapshot.protocolLabel, protocolCode))

        val targets = snapshot.supportedTargetPids()
        if (targets.isEmpty()) {
            SupportingText(stringResource(R.string.obd_snapshot_supported_none))
        } else {
            val labels = targets.map { stringResource(it.labelRes) }
            SupportingText(stringResource(R.string.obd_snapshot_supported, labels.joinToString(", ")))
        }
        val other = snapshot.otherSupportedPidCount()
        if (other > 0) SupportingText(stringResource(R.string.obd_snapshot_other_supported, other))

        if (snapshot.readings.isNotEmpty()) {
            Text(stringResource(R.string.obd_readings_title), style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold)
            val byPid = snapshot.readings.associateBy { it.pid }
            ObdPid.entries.forEach { pid ->
                val reading = byPid[pid.pid] ?: return@forEach
                Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(pid.labelRes), style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f))
                        Text(formatObdValue(reading.value, pid.decimals) + " " + pid.unit,
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    SupportingText(stringResource(R.string.obd_reading_source, formatObdPidHex(pid.pid)))
                }
            }
        }
        val missing = snapshot.missingTargetPids()
        if (missing.isNotEmpty()) {
            Text(stringResource(R.string.obd_reading_missing_title), style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold)
            missing.forEach { pid ->
                SupportingText(stringResource(R.string.obd_reading_missing_item,
                    stringResource(pid.labelRes), formatObdPidHex(pid.pid)))
            }
        }
        snapshot.adapterVoltage?.let { voltage ->
            SupportingText(stringResource(R.string.obd_adapter_voltage, formatObdValue(voltage, 1)))
        }
        DtcSection(R.string.obd_dtc_stored, snapshot.storedDtcs)
        DtcSection(R.string.obd_dtc_pending, snapshot.pendingDtcs)
        DtcSection(R.string.obd_dtc_permanent, snapshot.permanentDtcs)
        SupportingText(stringResource(R.string.obd_dtc_readonly_note))
        SupportingText(stringResource(R.string.obd_snapshot_stale_note,
            (snapshot.ttlMs / 60_000L).coerceAtLeast(1L)))
    }
}

@Composable
private fun SnapshotHistoryRow(snapshot: ObdSnapshot) {
    var expanded by rememberSaveable(snapshot.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                if (snapshot.simulated) stringResource(R.string.obd_snapshot_simulated) else snapshot.adapterName,
                style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f)
            )
            Text(formatObdTimestamp(snapshot.capturedAtMs), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ActionButton(
            stringResource(if (expanded) R.string.obd_detail_hide else R.string.obd_detail_show)
        ) { expanded = !expanded }
        if (expanded) SnapshotDetails(snapshot)
    }
}

@Composable
internal fun MotorcycleObdContent(state: CopilotUiState, actions: CopilotActions, editable: Boolean) {
    val moto = state.motorcycle
    val bike = moto.data.profile ?: return
    val obd = state.obd
    val saved = moto.data.obdSettings
    val latest = moto.data.obdSessions.firstOrNull()
    val older = moto.data.obdSessions.drop(1)
    val configEditable = editable && !obd.reading
    var enabled by rememberSaveable(bike.id) { mutableStateOf(saved?.enabled ?: false) }
    var connector by rememberSaveable(bike.id) { mutableStateOf(saved?.connector ?: ObdConnector.OBD2_16_PIN) }
    var declared by rememberSaveable(bike.id) { mutableStateOf(saved?.compatibilityDeclared ?: false) }
    var adapterAddress by rememberSaveable(bike.id) { mutableStateOf(saved?.adapterAddress.orEmpty()) }
    var adapterName by rememberSaveable(bike.id) { mutableStateOf(saved?.adapterName.orEmpty()) }
    var historyLimit by rememberSaveable(bike.id) { mutableStateOf(3) }
    var savedNotice by rememberSaveable(bike.id) { mutableStateOf(false) }
    var pendingRevision by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(state.motorcycle.revision, state.motorcycle.error) {
        if (state.motorcycle.error) pendingRevision = null
        else if (pendingRevision?.let { state.motorcycle.revision > it } == true) {
            pendingRevision = null
            savedNotice = true
        }
    }
    val draft = ObdSettingsDraft(
        enabled = enabled,
        adapterAddress = adapterAddress.trim().takeIf { it.isNotEmpty() },
        adapterName = adapterName.trim().takeIf { it.isNotEmpty() },
        connector = connector,
        compatibilityDeclared = declared,
        motorcycleId = bike.id
    )
    val configured = saved?.canRead() == true

    SupportingText(stringResource(R.string.obd_intro))
    SupportingText(stringResource(R.string.obd_simulator_status))
    if (state.busy) MotoPanel(strong = true) {
        Text(stringResource(R.string.obd_paused_title), style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold)
        SupportingText(stringResource(R.string.obd_paused_hint))
    }

    MotoPanel(strong = latest == null) {
        Text(stringResource(R.string.obd_read_title), style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.obd_experimental), style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary)
        SupportingText(stringResource(R.string.obd_read_hint))
        SupportingText(stringResource(R.string.obd_read_whitelist))
        if (!configured) SupportingText(stringResource(R.string.obd_read_not_configured))
        else if (state.busy) SupportingText(stringResource(R.string.obd_read_rest_required))
        if (obd.reading) {
            Text(stringResource(R.string.obd_read_reading), style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        obd.error?.let { failure ->
            Text(stringResource(R.string.obd_read_error_title), style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
            Text(stringResource(obdFailureMessage(failure)),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error)
        }
        val disabledReason = when {
            !configured -> stringResource(R.string.obd_read_not_configured)
            state.busy -> stringResource(R.string.obd_read_rest_required)
            else -> null
        }
        ActionButton(
            label = stringResource(if (obd.error != null) R.string.obd_read_retry else R.string.obd_read_run),
            enabled = editable && configured && !obd.reading,
            primary = true,
            loading = obd.reading,
            disabledReason = disabledReason,
            onClick = actions.onRunObdRead
        )
        if (obd.reading) {
            ActionButton(
                label = stringResource(R.string.obd_read_cancel),
                enabled = true,
                destructive = true,
                onClick = actions.onCancelObdRead
            )
        }
    }

    MotoPanel(strong = latest != null) {
        Text(stringResource(R.string.obd_latest_title), style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold)
        if (latest == null) SupportingText(stringResource(R.string.obd_history_empty))
        else SnapshotDetails(latest)
    }

    MotoPanel {
        Text(stringResource(R.string.obd_config_title), style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold)
        FilterChip(
            selected = enabled,
            enabled = configEditable,
            onClick = { enabled = !enabled },
            label = { Text(stringResource(if (enabled) R.string.obd_opt_in_on else R.string.obd_opt_in_off)) }
        )
        SupportingText(stringResource(R.string.obd_opt_in_hint))
        Text(stringResource(R.string.obd_connector_label), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(
                selected = connector == ObdConnector.OBD2_16_PIN,
                enabled = configEditable,
                onClick = { connector = ObdConnector.OBD2_16_PIN },
                label = { Text(stringResource(R.string.obd_connector_obd2)) }
            )
            FilterChip(
                selected = connector == ObdConnector.OTHER,
                enabled = configEditable,
                onClick = { connector = ObdConnector.OTHER },
                label = { Text(stringResource(R.string.obd_connector_other)) }
            )
        }
        val connectorName = stringResource(if (connector == ObdConnector.OBD2_16_PIN)
            R.string.obd_connector_obd2 else R.string.obd_connector_other)
        SupportingText(stringResource(R.string.obd_connector_selected, connectorName))
        if (connector != ObdConnector.OBD2_16_PIN) {
            SupportingText(stringResource(R.string.obd_connector_unsupported))
        }
        FilterChip(
            selected = declared,
            enabled = configEditable,
            onClick = { declared = !declared },
            label = { Text(stringResource(if (declared) R.string.obd_compatibility_declared
                else R.string.obd_compatibility_label)) }
        )
        SupportingText(stringResource(R.string.obd_compatibility_hint))

        Text(stringResource(R.string.obd_adapter_label), style = MaterialTheme.typography.labelLarge)
        val adapterDisplayName = if (adapterName.isNotBlank()) adapterName
            else stringResource(R.string.obd_adapter_none)
        Text(
            if (adapterAddress.isNotBlank()) stringResource(R.string.obd_adapter_selected,
                adapterDisplayName, adapterAddress)
            else stringResource(R.string.obd_adapter_none),
            style = MaterialTheme.typography.bodyMedium
        )
        SupportingText(stringResource(R.string.obd_adapter_permission_hint))
        ActionButton(
            label = stringResource(R.string.obd_adapter_list),
            enabled = configEditable && !obd.listingAdapters,
            loading = obd.listingAdapters,
            onClick = actions.onListObdAdapters
        )
        if (obd.listingAdapters) SupportingText(stringResource(R.string.obd_adapter_listing))
        obd.adapterError?.let { failure ->
            Text(stringResource(obdFailureMessage(failure)),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        if (obd.adaptersLoaded && obd.adapters.isEmpty()) {
            SupportingText(stringResource(R.string.obd_adapter_empty))
        }
        if (obd.adapters.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                obd.adapters.forEach { option ->
                    val label = stringResource(R.string.obd_adapter_choice, option.name, option.address)
                    FilterChip(
                        selected = adapterAddress == option.address,
                        enabled = configEditable,
                        onClick = {
                            adapterAddress = option.address
                            adapterName = option.name
                        },
                        label = { Text(label) }
                    )
                }
            }
        }
        if (adapterAddress.isNotBlank()) {
            ActionButton(
                label = stringResource(R.string.obd_adapter_clear),
                enabled = configEditable,
                onClick = {
                    adapterAddress = ""
                    adapterName = ""
                }
            )
        }
        if (!draft.isValid()) SupportingText(stringResource(R.string.obd_settings_validation))
        if (savedNotice) {
            Text(stringResource(R.string.obd_settings_saved), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        ActionButton(
            label = stringResource(R.string.obd_save),
            enabled = configEditable && draft.isValid(),
            primary = true
        ) {
            savedNotice = false
            pendingRevision = state.motorcycle.revision
            actions.onSaveObdSettings(draft)
        }
    }

    if (older.isNotEmpty()) MotoPanel {
        Text(stringResource(R.string.obd_history_title), style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold)
        older.take(historyLimit).forEachIndexed { index, snapshot ->
            key(snapshot.id) {
                if (index > 0) HorizontalDivider(color = Glass.outline())
                SnapshotHistoryRow(snapshot)
            }
        }
        if (older.size > historyLimit) {
            ActionButton(label = stringResource(R.string.obd_history_show_more)) {
                historyLimit += 3
            }
        }
    }
}
