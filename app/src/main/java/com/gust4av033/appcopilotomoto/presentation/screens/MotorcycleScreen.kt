package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.size
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SupportingText(stringResource(R.string.motorcycle_local))
            if (state.busy) SupportingText(stringResource(R.string.motorcycle_locked))
            if (moto.working || !moto.loaded && !moto.error) SupportingText(stringResource(R.string.motorcycle_loading))
            moto.messageRes?.let { Text(stringResource(it), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = if (moto.error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) }
            if (moto.error) ActionButton(stringResource(R.string.motorcycle_retry), enabled = !moto.working,
                onClick = actions.onRefreshMotorcycle)
        }
    }
    if (!moto.loaded) return
    item("motorcycle_profile") { MotorcycleProfileCard(state, actions, editable) }
    item("motorcycle_gps") {
        SectionCard(stringResource(R.string.motorcycle_gps_title)) {
            SupportingText(stringResource(R.string.motorcycle_gps_separate))
            Text(when {
                moto.gpsReadFailed -> stringResource(R.string.motorcycle_gps_error)
                moto.gpsTripCount == 0 -> stringResource(R.string.motorcycle_gps_empty)
                else -> pluralStringResource(R.plurals.motorcycle_gps_value, moto.gpsTripCount,
                    String.format(Locale.getDefault(), "%.2f", (moto.gpsDistanceMeters ?: 0.0) / 1000), moto.gpsTripCount)
            })
            if (state.tripActive) SupportingText(stringResource(R.string.motorcycle_gps_completed_only))
            if (moto.gpsReadFailed) ActionButton(stringResource(R.string.motorcycle_retry),
                enabled = !moto.working, onClick = actions.onRefreshMotorcycle)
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
    var catalogId by rememberSaveable(saved?.catalogId) { mutableStateOf(MotorcycleCatalog.canonicalId(saved?.catalogId)) }
    var catalogOpen by rememberSaveable { mutableStateOf(false) }
    var catalogSearch by rememberSaveable { mutableStateOf("") }
    var manualEntry by rememberSaveable(MotorcycleCatalog.canonicalId(saved?.catalogId)) {
        mutableStateOf(saved?.catalogId == null && saved != null)
    }
    var year by rememberSaveable(saved?.year) { mutableStateOf(saved?.year.orEmpty()) }
    var variant by rememberSaveable(saved?.variant) { mutableStateOf(saved?.variant.orEmpty()) }
    var realColor by rememberSaveable(saved?.realColor) { mutableStateOf(saved?.realColor.orEmpty()) }
    var plate by rememberSaveable(saved?.plate) { mutableStateOf(saved?.plate.orEmpty()) }
    var editing by rememberSaveable(moto.revision, saved != null) { mutableStateOf(saved == null) }
    var specEditing by rememberSaveable(moto.revision) { mutableStateOf(false) }
    var overridesJson by rememberSaveable(saved?.specificationOverrides) {
        mutableStateOf(org.json.JSONObject(saved?.specificationOverrides ?: emptyMap<String, String>()).toString())
    }
    val overridesObject = org.json.JSONObject(overridesJson)
    val overrides = overridesObject.keys().asSequence().associateWith { overridesObject.getString(it) }
    val profileEditable = editable && editing
    LaunchedEffect(profileEditable) { if (!profileEditable) { catalogOpen = false; catalogSearch = "" } }
    val selected = MotorcycleCatalog.find(catalogId)
    val draft = MotorcycleDraft(name = name, model = model, odometerKm = km,
        catalogId = if (manualEntry) null else catalogId, specificationOverrides = overrides,
        year = year, variant = variant, realColor = realColor, plate = plate)
    val changed = saved == null || name != saved.name || model != saved.model ||
        km != manualKilometers(saved.odometerMeters) || (if (manualEntry) null else catalogId) != saved.catalogId ||
        overrides != saved.specificationOverrides || year != saved.year.orEmpty() ||
        variant != saved.variant.orEmpty() || realColor != saved.realColor.orEmpty() || plate != saved.plate.orEmpty()
    SectionCard(stringResource(R.string.motorcycle_profile)) {
        Image(painterResource(selected?.artwork ?: R.drawable.ic_ignitor_vector),
            stringResource(R.string.motorcycle_catalog_art), Modifier.fillMaxWidth().heightIn(max = Glass.motorcyclePhotoHeight))
        Text(selected?.model ?: saved?.model?.takeIf { it.isNotBlank() } ?: stringResource(R.string.motorcycle_catalog_unselected),
            style = MaterialTheme.typography.titleLarge)
        if (!editing) ActionButton(stringResource(R.string.motorcycle_edit_profile), enabled = editable) { editing = true; specEditing = true }
        ActionButton(if (catalogOpen) stringResource(R.string.motorcycle_catalog_close)
            else stringResource(R.string.motorcycle_catalog_choose), enabled = profileEditable) {
            catalogOpen = !catalogOpen
            if (!catalogOpen) catalogSearch = ""
        }
        SupportingText(stringResource(R.string.motorcycle_catalog_hint))
        if (saved != null && saved.catalogId == null) SupportingText(stringResource(R.string.motorcycle_legacy_model))
        if (saved?.photoName != null) {
            SupportingText(stringResource(R.string.motorcycle_legacy_photo))
            ActionButton(stringResource(R.string.motorcycle_remove_photo), enabled = editable, destructive = true,
                onClick = actions.onRemoveMotorcyclePhoto)
        }
        if (catalogOpen) {
            Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                OutlinedTextField(catalogSearch, { catalogSearch = it },
                    label = { Text(stringResource(R.string.motorcycle_catalog_search)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                val normalized = catalogSearch.trim().lowercase(Locale.getDefault())
                val visibleEntries = MotorcycleCatalog.entries.filter { entry ->
                    val brand = MotorcycleCatalog.brandForEntry(entry)?.name.orEmpty()
                    normalized.isBlank() || "${brand} ${entry.model} ${entry.commercialCc} ${entry.category}"
                        .lowercase(Locale.getDefault()).contains(normalized)
                }.sortedWith(compareBy<MotorcycleCatalogEntry> { !it.featured }
                    .thenBy { MotorcycleCatalog.brandForEntry(it)?.name.orEmpty() }
                    .thenBy { it.model })
                visibleEntries.forEach { entry ->
                    val brand = MotorcycleCatalog.brandForEntry(entry)?.name.orEmpty()
                    Row(Modifier.fillMaxWidth().heightIn(min = Glass.iconButtonSize)
                        .selectable(selected = entry.id == catalogId, enabled = profileEditable, role = Role.RadioButton) {
                            if (catalogId != entry.id) overridesJson = "{}"
                            catalogId = entry.id; model = entry.model; manualEntry = false
                            if (name.isBlank()) name = entry.model
                            catalogOpen = false; catalogSearch = ""
                        }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = entry.id == catalogId, onClick = null, enabled = profileEditable)
                        Column {
                            Text(entry.model)
                            SupportingText(listOf(brand, entry.category).filter { it.isNotBlank() }.joinToString(" · "))
                        }
                    }
                }
                if (visibleEntries.isEmpty()) SupportingText(stringResource(R.string.motorcycle_catalog_empty))
                Row(Modifier.fillMaxWidth().heightIn(min = Glass.iconButtonSize)
                    .selectable(selected = manualEntry, enabled = profileEditable, role = Role.RadioButton) {
                        manualEntry = true; catalogId = null; catalogSearch = ""
                        catalogOpen = false
                    }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = manualEntry, onClick = null, enabled = profileEditable)
                    Text(stringResource(R.string.motorcycle_catalog_manual))
                }
            }
        }
        MotoField(name, { name = it }, R.string.motorcycle_name, profileEditable, max = 60)
        MotoField(km, { km = it }, R.string.motorcycle_odometer, profileEditable, decimal = true,
            error = km.isNotBlank() && parseManualKilometers(km) == null)
        SupportingText(stringResource(R.string.motorcycle_odometer_hint))
        if (manualEntry) {
            MotoField(model, { model = it }, R.string.motorcycle_model_manual, profileEditable, max = 100)
        }
        MotoField(year, { year = it }, R.string.motorcycle_year_optional, profileEditable, max = 4,
            error = year.isNotBlank() && (year.length != 4 || year.any { !it.isDigit() }))
        MotoField(variant, { variant = it }, R.string.motorcycle_variant_optional, profileEditable, max = 80)
        MotoField(realColor, { realColor = it }, R.string.motorcycle_real_color, profileEditable, max = 60)
        if (selected != null && selected.publishedColors.isNotEmpty()) {
            SupportingText(stringResource(R.string.motorcycle_published_colors, selected.publishedColors.joinToString(", ")))
        }
        MotoField(plate, { plate = it }, R.string.motorcycle_plate_optional, profileEditable, max = 20)
        if (km.isNotBlank() && parseManualKilometers(km) == null) SupportingText(stringResource(R.string.motorcycle_km_invalid))
        if (selected != null) {
            Text(stringResource(R.string.moto_spec_title), style = MaterialTheme.typography.titleMedium)
            SupportingText(stringResource(R.string.moto_spec_variant, selected.model))
            if (profileEditable && !specEditing) ActionButton(stringResource(R.string.moto_spec_edit)) { specEditing = true }
            for (field in MotorcycleSpec.entries) {
                val value = overrides[field.name] ?: selected.specifications[field.name].orEmpty()
                MotoField(value, { updated ->
                    val values = org.json.JSONObject(overridesJson)
                    if (updated == selected.specifications[field.name]) values.remove(field.name) else values.put(field.name, updated)
                    overridesJson = values.toString()
                }, field.label, profileEditable && specEditing, decimal = !field.integer, error = !field.valid(value), max = 7)
                if (overrides.containsKey(field.name)) SupportingText(stringResource(R.string.moto_spec_custom))
                if (!field.valid(value)) SupportingText(stringResource(R.string.moto_spec_invalid))
            }
            SupportingText(stringResource(R.string.moto_spec_limits))
            val uri = LocalUriHandler.current
            var linkFailed by rememberSaveable { mutableStateOf(false) }
            selected.sourceUrl?.let { url -> ActionButton(stringResource(R.string.moto_spec_source)) {
                linkFailed = runCatching { uri.openUri(url) }.isFailure
            } }
            if (linkFailed) SupportingText(stringResource(R.string.trip_map_link_error))
            if (profileEditable && overrides.isNotEmpty()) ActionButton(stringResource(R.string.moto_spec_reset)) { overridesJson = "{}" }
        }
        ActionButton(stringResource(R.string.motorcycle_save), enabled = profileEditable && changed && draft.isValid() &&
            (catalogId != null || (manualEntry && model.trim().isNotEmpty()) || (!manualEntry && saved != null)), primary = true) {
            actions.onSaveMotorcycle(draft)
        }
        if (editing && saved != null) ActionButton(stringResource(R.string.motorcycle_discard), enabled = editable) {
            name = saved.name; model = saved.model; km = manualKilometers(saved.odometerMeters)
            catalogId = MotorcycleCatalog.canonicalId(saved.catalogId)
            overridesJson = org.json.JSONObject(saved.specificationOverrides).toString()
            year = saved.year.orEmpty(); variant = saved.variant.orEmpty()
            realColor = saved.realColor.orEmpty(); plate = saved.plate.orEmpty()
            manualEntry = saved.catalogId == null
            catalogOpen = false; catalogSearch = ""
            editing = false
        }
    }
}

@Composable
private fun MaintenanceEditor(state: CopilotUiState, actions: CopilotActions, editable: Boolean) {
    var open by rememberSaveable { mutableStateOf(false) }
    SectionCard(stringResource(R.string.motorcycle_maintenance)) {
        SupportingText(stringResource(R.string.motorcycle_maintenance_hint))
        if (state.motorcycle.data.maintenance.isEmpty()) SupportingText(stringResource(R.string.motorcycle_maintenance_empty))
        ActionButton(stringResource(R.string.motorcycle_add_maintenance), enabled = editable && state.motorcycle.data.profile != null && !open) { open = true }
        if (open) MaintenanceForm(null, state, actions, editable) { open = false }
    }
}

@Composable
private fun MaintenanceCard(record: MaintenanceRecord, state: CopilotUiState, actions: CopilotActions, editable: Boolean) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    SectionCard(record.title) {
        Text(stringResource(R.string.motorcycle_service_date, record.date.toString()))
        record.odometerMeters?.let { Text(stringResource(R.string.motorcycle_service_km, manualKilometers(it))) }
        if (record.notes.isNotBlank()) SupportingText(record.notes)
        record.nextDate?.let { Text(stringResource(R.string.motorcycle_due_date, it.toString())) }
        record.nextOdometerMeters?.let { Text(stringResource(R.string.motorcycle_due_km, manualKilometers(it))) }
        if (record.isDue(LocalDate.now(), state.motorcycle.data.profile?.odometerMeters)) {
            Text(stringResource(R.string.motorcycle_due), style = MaterialTheme.typography.labelLarge)
        }
        if (record.nextOdometerMeters != null && state.motorcycle.data.profile?.odometerMeters == null) {
            SupportingText(stringResource(R.string.motorcycle_due_km_unknown))
        }
        if (!editing) ActionButton(stringResource(R.string.motorcycle_edit_maintenance), enabled = editable) { editing = true }
        if (editing) MaintenanceForm(record, state, actions, editable) { editing = false }
        ActionButton(stringResource(R.string.motorcycle_delete_maintenance), enabled = editable, destructive = true) { deleting = true }
        if (deleting) AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.motorcycle_delete_maintenance)) },
            text = { Text(stringResource(R.string.motorcycle_delete_question, record.title)) },
            confirmButton = { TextButton(enabled = editable, onClick = {
                deleting = false; actions.onDeleteMaintenance(record.id)
            }) { Text(stringResource(R.string.motorcycle_delete_maintenance), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.motorcycle_cancel)) } }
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
    ActionButton(stringResource(R.string.motorcycle_save_maintenance), enabled = editable && draft.isValid(LocalDate.now()), primary = true) {
        pendingRevision = state.motorcycle.revision
        actions.onSaveMaintenance(draft)
    }
    ActionButton(stringResource(R.string.motorcycle_cancel), enabled = !state.motorcycle.working, onClick = close)
}

@Composable
private fun MotoField(value: String, change: (String) -> Unit, label: Int, enabled: Boolean,
    max: Int = 16, decimal: Boolean = false, error: Boolean = false, multiline: Boolean = false) {
    if (!enabled) {
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { disabled() }.padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(label), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value.ifBlank { "—" }, style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface)
        }
        return
    }
    OutlinedTextField(value, { if (it.length <= max) change(it) }, label = { Text(stringResource(label)) },
        enabled = enabled, singleLine = !multiline, isError = error, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Text))
}
