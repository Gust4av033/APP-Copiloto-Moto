package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.*
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.*
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import java.time.LocalDate
import java.util.Locale

fun LazyListScope.MotorcycleScreen(state: CopilotUiState, actions: CopilotActions) {
    val moto = state.motorcycle
    val editable = !state.busy && moto.loaded && !moto.working && !moto.error
    item("motorcycle_status") {
        Column(verticalArrangement = Arrangement.spacedBy(Glass.cardGap)) {
            CockpitNotice(stringResource(R.string.motorcycle_local), iconRes = R.drawable.ic_info)
            if (state.busy) CockpitNotice(stringResource(R.string.motorcycle_locked),
                tone = CockpitNoticeTone.WARNING, iconRes = R.drawable.ic_info)
            if (moto.working || !moto.loaded && !moto.error) CockpitNotice(
                stringResource(R.string.motorcycle_loading), tone = CockpitNoticeTone.INFO,
                iconRes = R.drawable.ic_history)
            moto.messageRes?.let {
                CockpitNotice(stringResource(it),
                    tone = if (moto.error) CockpitNoticeTone.ERROR else CockpitNoticeTone.INFO,
                    iconRes = R.drawable.ic_info)
            }
            if (moto.error) ActionButton(stringResource(R.string.motorcycle_retry),
                enabled = !moto.working, iconRes = R.drawable.ic_history,
                onClick = actions.onRefreshMotorcycle)
        }
    }
    if (!moto.loaded) return
    item("motorcycle_profile") { MotorcycleProfileCard(state, actions, editable) }
    item("motorcycle_gps") {
        SectionCard(stringResource(R.string.motorcycle_gps_title)) {
            SupportingText(stringResource(R.string.motorcycle_gps_separate))
            when {
                moto.gpsReadFailed -> {
                    CockpitNotice(stringResource(R.string.motorcycle_gps_error),
                        tone = CockpitNoticeTone.ERROR, iconRes = R.drawable.ic_info)
                    ActionButton(stringResource(R.string.motorcycle_retry),
                        enabled = !moto.working, iconRes = R.drawable.ic_history,
                        onClick = actions.onRefreshMotorcycle)
                }
                moto.gpsTripCount == 0 -> CockpitNotice(stringResource(R.string.motorcycle_gps_empty),
                    iconRes = R.drawable.ic_trip)
                else -> {
                    val distance = String.format(Locale.getDefault(), "%.2f",
                        (moto.gpsDistanceMeters ?: 0.0) / 1000)
                    CockpitMetricTile(value = distance, unit = stringResource(R.string.motorcycle_gps_km_unit),
                        label = stringResource(R.string.motorcycle_gps_distance_label),
                        iconRes = R.drawable.ic_trip, modifier = Modifier.fillMaxWidth())
                    CockpitKeyValueRow(label = stringResource(R.string.motorcycle_gps_sessions_label),
                        value = moto.gpsTripCount.toString())
                    SupportingText(pluralStringResource(R.plurals.motorcycle_gps_value,
                        moto.gpsTripCount, distance, moto.gpsTripCount))
                }
            }
            if (state.tripActive) SupportingText(stringResource(R.string.motorcycle_gps_completed_only))
        }
    }
    item("motorcycle_maintenance_editor") { MaintenanceEditor(state, actions, editable) }
    moto.data.maintenance.forEach { record ->
        item("maintenance_${record.id}") { MaintenanceCard(record, state, actions, editable) }
    }
}

@Composable
private fun MotorcycleProfileCard(state: CopilotUiState, actions: CopilotActions, editable: Boolean) {
    val moto = state.motorcycle
    val saved = moto.data.profile
    var name by rememberSaveable(saved?.name) { mutableStateOf(saved?.name.orEmpty()) }
    var model by rememberSaveable(saved?.model) { mutableStateOf(saved?.model.orEmpty()) }
    var km by rememberSaveable(saved?.odometerMeters) { mutableStateOf(manualKilometers(saved?.odometerMeters)) }
    val draft = MotorcycleDraft(name, model, km)
    val changed = saved == null || name != saved.name || model != saved.model ||
        km != manualKilometers(saved.odometerMeters)
    SectionCard(stringResource(R.string.motorcycle_profile)) {
        moto.photo?.let {
            Image(it, stringResource(R.string.motorcycle_photo_description),
                Modifier.fillMaxWidth().heightIn(max = Glass.motorcyclePhotoHeight)
                    .clip(MaterialTheme.shapes.medium),
                contentScale = ContentScale.Fit)
        }
        if (saved?.photoName != null && moto.photo == null) CockpitNotice(
            stringResource(R.string.motorcycle_photo_missing), tone = CockpitNoticeTone.WARNING,
            iconRes = R.drawable.ic_info)
        ActionButton(stringResource(R.string.motorcycle_choose_photo), enabled = editable && saved != null,
            iconRes = R.drawable.ic_motorcycle, onClick = actions.onChooseMotorcyclePhoto)
        SupportingText(stringResource(R.string.motorcycle_photo_hint))
        if (saved == null) SupportingText(stringResource(R.string.motorcycle_photo_save_first))
        if (saved?.photoName != null) ActionButton(stringResource(R.string.motorcycle_remove_photo),
            enabled = editable, destructive = true, iconRes = R.drawable.ic_remove,
            onClick = actions.onRemoveMotorcyclePhoto)
        MotoField(name, { name = it }, R.string.motorcycle_name, editable, max = 60)
        MotoField(model, { model = it }, R.string.motorcycle_model, editable, max = 100)
        MotoField(km, { km = it }, R.string.motorcycle_odometer, editable, decimal = true,
            error = km.isNotBlank() && parseManualKilometers(km) == null)
        SupportingText(stringResource(R.string.motorcycle_odometer_hint))
        ActionButton(stringResource(R.string.motorcycle_save), enabled = editable && changed && draft.isValid(),
            primary = true, iconRes = R.drawable.ic_check) {
            actions.onSaveMotorcycle(draft)
        }
        if (changed && saved != null) ActionButton(stringResource(R.string.motorcycle_discard), enabled = editable) {
            name = saved.name; model = saved.model; km = manualKilometers(saved.odometerMeters)
        }
    }
}

@Composable
private fun MaintenanceEditor(state: CopilotUiState, actions: CopilotActions, editable: Boolean) {
    var open by rememberSaveable { mutableStateOf(false) }
    SectionCard(stringResource(R.string.motorcycle_maintenance)) {
        SupportingText(stringResource(R.string.motorcycle_maintenance_hint))
        if (state.motorcycle.data.maintenance.isEmpty()) CockpitNotice(
            stringResource(R.string.motorcycle_maintenance_empty), iconRes = R.drawable.ic_history)
        ActionButton(stringResource(R.string.motorcycle_add_maintenance),
            enabled = editable && state.motorcycle.data.profile != null && !open,
            primary = true, iconRes = R.drawable.ic_add) { open = true }
        if (open) MaintenanceForm(null, state, actions, editable) { open = false }
    }
}

@Composable
private fun MaintenanceCard(record: MaintenanceRecord, state: CopilotUiState, actions: CopilotActions, editable: Boolean) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    SectionCard(record.title) {
        CockpitKeyValueRow(label = stringResource(R.string.motorcycle_service_date, record.date.toString()),
            value = record.odometerMeters?.let { stringResource(R.string.motorcycle_service_km, manualKilometers(it)) }.orEmpty())
        if (record.notes.isNotBlank()) SupportingText(record.notes)
        record.nextDate?.let { CockpitKeyValueRow(label = stringResource(R.string.motorcycle_due_date, it.toString()), value = "") }
        record.nextOdometerMeters?.let {
            CockpitKeyValueRow(label = stringResource(R.string.motorcycle_due_km, manualKilometers(it)), value = "")
        }
        if (record.isDue(LocalDate.now(), state.motorcycle.data.profile?.odometerMeters)) {
            CockpitNotice(stringResource(R.string.motorcycle_due), tone = CockpitNoticeTone.WARNING,
                iconRes = R.drawable.ic_info)
        }
        if (record.nextOdometerMeters != null && state.motorcycle.data.profile?.odometerMeters == null) {
            CockpitNotice(stringResource(R.string.motorcycle_due_km_unknown), iconRes = R.drawable.ic_info)
        }
        if (!editing) ActionButton(stringResource(R.string.motorcycle_edit_maintenance), enabled = editable,
            iconRes = R.drawable.ic_history) { editing = true }
        if (editing) MaintenanceForm(record, state, actions, editable) { editing = false }
        ActionButton(stringResource(R.string.motorcycle_delete_maintenance), enabled = editable,
            destructive = true, iconRes = R.drawable.ic_remove) { deleting = true }
        if (deleting) AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.motorcycle_delete_maintenance)) },
            text = { Text(stringResource(R.string.motorcycle_delete_question, record.title)) },
            confirmButton = {
                TextButton(enabled = editable, onClick = {
                    deleting = false; actions.onDeleteMaintenance(record.id)
                }) { Text(stringResource(R.string.motorcycle_delete_maintenance), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.motorcycle_cancel)) }
            }
        )
    }
}

@Composable
private fun MaintenanceForm(record: MaintenanceRecord?, state: CopilotUiState, actions: CopilotActions, editable: Boolean, close: () -> Unit) {
    var title by rememberSaveable(record?.id) { mutableStateOf(record?.title.orEmpty()) }
    var date by rememberSaveable(record?.id) { mutableStateOf(record?.date?.toString() ?: LocalDate.now().toString()) }
    var km by rememberSaveable(record?.id) { mutableStateOf(manualKilometers(record?.odometerMeters)) }
    var notes by rememberSaveable(record?.id) { mutableStateOf(record?.notes.orEmpty()) }
    var nextDate by rememberSaveable(record?.id) { mutableStateOf(record?.nextDate?.toString().orEmpty()) }
    var nextKm by rememberSaveable(record?.id) { mutableStateOf(manualKilometers(record?.nextOdometerMeters)) }
    var pendingRevision by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(state.motorcycle.revision, state.motorcycle.error) {
        if (state.motorcycle.error) pendingRevision = null
        else if (pendingRevision?.let { state.motorcycle.revision > it } == true) close()
    }
    val draft = MaintenanceDraft(record?.id, title, date, km, notes, nextDate, nextKm)
    MotoField(title, { title = it }, R.string.motorcycle_service_title, editable, max = 80)
    MotoField(date, { date = it }, R.string.motorcycle_service_date_input, editable, max = 10)
    MotoField(km, { km = it }, R.string.motorcycle_service_km_input, editable, decimal = true)
    MotoField(notes, { notes = it }, R.string.motorcycle_service_notes, editable, max = 600, multiline = true)
    MotoField(nextDate, { nextDate = it }, R.string.motorcycle_due_date_input, editable, max = 10)
    MotoField(nextKm, { nextKm = it }, R.string.motorcycle_due_km_input, editable, decimal = true)
    SupportingText(stringResource(R.string.motorcycle_maintenance_validation))
    ActionButton(stringResource(R.string.motorcycle_save_maintenance),
        enabled = editable && draft.isValid(LocalDate.now()), primary = true,
        iconRes = R.drawable.ic_check) {
        pendingRevision = state.motorcycle.revision
        actions.onSaveMaintenance(draft)
    }
    ActionButton(stringResource(R.string.motorcycle_cancel), enabled = !state.motorcycle.working,
        onClick = close)
}

@Composable
private fun MotoField(value: String, change: (String) -> Unit, label: Int, enabled: Boolean,
    max: Int = 16, decimal: Boolean = false, error: Boolean = false, multiline: Boolean = false) {
    CockpitTextField(
        label = stringResource(label),
        value = value,
        onValueChange = change,
        enabled = enabled,
        maxLength = max,
        singleLine = !multiline,
        keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Text,
        isError = error,
        supportingText = if (error) stringResource(R.string.motorcycle_km_invalid) else null
    )
}
