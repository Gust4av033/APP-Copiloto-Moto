@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.*
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.upcomingMotorcycleModules
import com.gust4av033.appcopilotomoto.presentation.components.*
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel
import com.gust4av033.appcopilotomoto.presentation.theme.glassTextFieldColors
import java.time.LocalDate
import java.util.Locale
import org.json.JSONObject

fun LazyListScope.MotorcycleScreen(state: CopilotUiState, actions: CopilotActions) {
    item("motorcycle_cockpit") { MotorcycleCockpit(state, actions) }
}

private enum class MotoModule(val title: Int, val subtitle: Int) {
    MILEAGE(R.string.motorcycle_mileage, R.string.motorcycle_mileage_hint),
    FUEL(R.string.motorcycle_fuel, R.string.motorcycle_fuel_hint),
    MAINTENANCE(R.string.motorcycle_maintenance, R.string.motorcycle_maintenance_short),
    SPECS(R.string.motorcycle_specs, R.string.motorcycle_specs_hint),
    STATISTICS(R.string.motorcycle_statistics, R.string.motorcycle_statistics_hint),
    LOG(R.string.motorcycle_log, R.string.motorcycle_log_hint),
    CONDITION(R.string.motorcycle_condition, R.string.motorcycle_condition_hint),
    GARAGE(R.string.motorcycle_garage, R.string.motorcycle_garage_hint)
}

@Composable
private fun MotorcycleCockpit(state: CopilotUiState, actions: CopilotActions) {
    val moto = state.motorcycle
    val saved = moto.data.profile
    val editable = !state.busy && moto.loaded && !moto.working && !moto.error
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var destination by rememberSaveable { mutableStateOf<MotoModule?>(null) }
    var addMaintenance by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column {
                Text(stringResource(R.string.motorcycle_eyebrow), style = MaterialTheme.typography.labelMedium,
                    color = Glass.accent())
                Text(stringResource(R.string.motorcycle_cockpit_title), style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold)
            }
            if (saved != null) OutlinedButton(onClick = { editor = "profile" }, enabled = editable,
                modifier = Modifier.heightIn(min = Glass.iconButtonSize), shape = CircleShape) {
                Text(stringResource(R.string.motorcycle_edit_profile))
            }
        }
        if (state.busy) SupportingText(stringResource(R.string.motorcycle_locked))
        if (moto.working || !moto.loaded && !moto.error) SupportingText(stringResource(R.string.motorcycle_loading))
        moto.messageRes?.let {
            Text(stringResource(it), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = if (moto.error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        }
        if (moto.error) ActionButton(stringResource(R.string.motorcycle_retry), enabled = !moto.working,
            onClick = actions.onRefreshMotorcycle)
        if (moto.loaded) {
            if (saved == null) MotoPanel {
                MotorcycleIllustration(MotorcycleAppearance(), Modifier.fillMaxWidth())
                Text(stringResource(R.string.motorcycle_empty_title), style = MaterialTheme.typography.titleLarge)
                SupportingText(stringResource(R.string.motorcycle_catalog_hint))
                ActionButton(stringResource(R.string.motorcycle_catalog_choose), primary = true, enabled = editable) { editor = "profile" }
            } else {
                MotorcycleHero(state, editable) { editor = "appearance" }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MotoKpi(stringResource(R.string.motorcycle_odometer_short),
                        saved.odometerMeters?.let { stringResource(R.string.motorcycle_km_value, manualKilometers(it)) }
                            ?: stringResource(R.string.motorcycle_not_recorded), Modifier.weight(1f)) { destination = MotoModule.MILEAGE }
                    MotoKpi(stringResource(R.string.motorcycle_gps_short), when {
                        moto.gpsReadFailed -> stringResource(R.string.motorcycle_gps_error)
                        moto.gpsTripCount == 0 -> stringResource(R.string.motorcycle_no_sessions)
                        else -> pluralStringResource(R.plurals.motorcycle_session_count, moto.gpsTripCount, moto.gpsTripCount)
                    }, Modifier.weight(1f)) { destination = MotoModule.MILEAGE }
                }
                Text(stringResource(R.string.motorcycle_hub), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                MotoModule.entries.chunked(2).forEach { modules ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        modules.forEach { module ->
                            MotoPanel(Modifier.weight(1f).fillMaxHeight()) {
                                Column(Modifier.fillMaxWidth().clickable(role = Role.Button) {
                                    addMaintenance = false; destination = module
                                }.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MotoModuleIcon(module)
                                    Text(stringResource(module.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(stringResource(module.subtitle), style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = if (LocalDensity.current.fontScale > 1.3f) Int.MAX_VALUE else 1,
                                        overflow = TextOverflow.Ellipsis)
                                }
                                if (module == MotoModule.MAINTENANCE) TextButton(onClick = {
                                    addMaintenance = true; destination = module
                                }, enabled = editable, modifier = Modifier.heightIn(min = Glass.iconButtonSize)) {
                                    Text(stringResource(R.string.motorcycle_register_short))
                                }
                            }
                        }
                    }
                }
            }
            SupportingText(stringResource(R.string.motorcycle_local))
        }
    }
    if (editor != null && moto.loaded) MotorcycleProfileEditor(state, actions, editable,
        visualOnly = editor == "appearance", onDismiss = { editor = null })
    destination?.let { module ->
        MotorcycleModuleSheet(module, state, actions, editable, addMaintenance,
            onEdit = { destination = null; editor = "profile" }, onDismiss = { destination = null })
    }
}

@Composable
private fun MotoPanel(modifier: Modifier = Modifier, strong: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    GlassPanel(modifier.fillMaxWidth(), strong = strong, shape = RoundedCornerShape(Glass.cardRadius)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
private fun MotorcycleHero(state: CopilotUiState, editable: Boolean, customize: () -> Unit) {
    val profile = state.motorcycle.data.profile ?: return
    val entry = MotorcycleCatalog.find(profile.catalogId)
    MotoPanel(strong = true) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = CircleShape, color = Glass.iconTint()) {
                Text(if (entry == null) stringResource(R.string.motorcycle_manual_badge) else
                    stringResource(R.string.motorcycle_catalog_badge, listOfNotNull(
                        MotorcycleCatalog.brandForEntry(entry)?.name, entry.market, entry.sourceYear).joinToString(" · ")),
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.labelSmall)
            }
            entry?.sourceUrl?.let { SourceLink(it) }
        }
        GlassPanel(shape = RoundedCornerShape(Glass.controlRadius)) {
            Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (profile.appearance.usePhoto && state.motorcycle.photo != null) {
                    Image(state.motorcycle.photo, stringResource(R.string.motorcycle_photo_description),
                        Modifier.fillMaxWidth().heightIn(max = Glass.motorcyclePhotoHeight)
                            .clip(RoundedCornerShape(Glass.controlRadius)), contentScale = ContentScale.Fit)
                } else MotorcycleIllustration(profile.appearance, Modifier.fillMaxWidth(), profile.catalogId)
                Text(entry?.model ?: profile.model.ifBlank { profile.name }, style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.motorcycle_nickname, profile.name), color = Glass.accent(),
                    style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = customize, enabled = editable, modifier = Modifier.heightIn(min = Glass.iconButtonSize)) {
                    Text(stringResource(R.string.motorcycle_customize_visual))
                }
            }
        }
    }
}

@Composable
private fun MotoKpi(title: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    MotoPanel(modifier.clickable(role = Role.Button, onClick = onClick)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SourceLink(url: String) {
    val uri = LocalUriHandler.current
    var failed by rememberSaveable(url) { mutableStateOf(false) }
    Column {
        TextButton(onClick = { failed = runCatching { uri.openUri(url) }.isFailure },
            modifier = Modifier.heightIn(min = Glass.iconButtonSize)) { Text(stringResource(R.string.motorcycle_pdf)) }
        if (failed) SupportingText(stringResource(R.string.motorcycle_link_error))
    }
}

@Composable
private fun MotoSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(Glass.cardRadius),
        dragHandle = null) {
        GlassPanel(shape = RoundedCornerShape(Glass.cardRadius)) {
            Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassIconButton(R.drawable.ic_moto_back, stringResource(R.string.motorcycle_close), onClick = onDismiss)
                    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                content()
            }
        }
    }
}

@Composable
private fun MotorcycleModuleSheet(module: MotoModule, state: CopilotUiState, actions: CopilotActions,
    editable: Boolean, addMaintenance: Boolean, onEdit: () -> Unit, onDismiss: () -> Unit) {
    val moto = state.motorcycle
    val profile = moto.data.profile ?: return
    var adding by rememberSaveable(module) { mutableStateOf(addMaintenance) }
    MotoSheet(stringResource(module.title), onDismiss) {
        if (state.busy) SupportingText(stringResource(R.string.motorcycle_locked))
        if (moto.working) SupportingText(stringResource(R.string.motorcycle_loading))
        if (moto.error) {
            SupportingText(stringResource(moto.messageRes ?: R.string.motorcycle_save_error))
            ActionButton(stringResource(R.string.motorcycle_retry), enabled = !moto.working, onClick = actions.onRefreshMotorcycle)
        }
        when (module) {
            MotoModule.MILEAGE -> {
                Text(stringResource(R.string.motorcycle_odometer_short), style = MaterialTheme.typography.titleMedium)
                Text(profile.odometerMeters?.let { stringResource(R.string.motorcycle_km_value, manualKilometers(it)) }
                    ?: stringResource(R.string.motorcycle_not_recorded), style = MaterialTheme.typography.headlineMedium)
                SupportingText(stringResource(R.string.motorcycle_odometer_hint))
                ActionButton(stringResource(R.string.motorcycle_update_odometer), enabled = editable, onClick = onEdit)
                HorizontalDivider()
                Text(stringResource(R.string.motorcycle_gps_title), style = MaterialTheme.typography.titleMedium)
                SupportingText(stringResource(R.string.motorcycle_gps_separate))
                Text(when {
                    moto.gpsReadFailed -> stringResource(R.string.motorcycle_gps_error)
                    moto.gpsTripCount == 0 -> stringResource(R.string.motorcycle_gps_empty)
                    else -> pluralStringResource(R.plurals.motorcycle_gps_value, moto.gpsTripCount,
                        String.format(Locale.getDefault(), "%.2f", (moto.gpsDistanceMeters ?: 0.0) / 1000), moto.gpsTripCount)
                })
                if (state.tripActive) SupportingText(stringResource(R.string.motorcycle_gps_completed_only))
                if (moto.gpsReadFailed) ActionButton(stringResource(R.string.motorcycle_retry), enabled = !moto.working,
                    onClick = actions.onRefreshMotorcycle)
            }
            MotoModule.SPECS -> {
                val entry = MotorcycleCatalog.find(profile.catalogId)
                entry?.let { SupportingText(stringResource(R.string.moto_spec_variant, it.model)) }
                SpecGrid((entry?.specifications ?: emptyMap()) + profile.specificationOverrides, profile.specificationOverrides.keys)
                SupportingText(stringResource(R.string.moto_spec_limits))
                entry?.sourceUrl?.let { SourceLink(it) }
                ActionButton(stringResource(R.string.motorcycle_personalize_data), enabled = editable, onClick = onEdit)
            }
            MotoModule.MAINTENANCE, MotoModule.CONDITION -> {
                SupportingText(stringResource(R.string.motorcycle_maintenance_hint))
                if (moto.data.maintenance.isEmpty()) SupportingText(stringResource(R.string.motorcycle_maintenance_empty))
                if (module == MotoModule.MAINTENANCE && !adding) ActionButton(stringResource(R.string.motorcycle_add_maintenance),
                    enabled = editable, primary = true) { adding = true }
                if (adding) MotoPanel { MaintenanceForm(null, state, actions, editable) { adding = false } }
                moto.data.maintenance.forEach { record -> key(record.id) { MaintenanceCard(record, state, actions, editable) } }
            }
            else -> {
                val upcoming = upcomingMotorcycleModules.first { it.titleRes == module.title }
                MotoModuleIcon(module)
                Text(stringResource(R.string.motorcycle_upcoming), style = MaterialTheme.typography.titleLarge)
                SupportingText(stringResource(upcoming.descriptionRes))
                SupportingText(stringResource(R.string.motorcycle_upcoming_hint))
            }
        }
    }
}

@Composable
private fun SpecGrid(values: Map<String, String>, overrides: Set<String> = emptySet()) {
    MotorcycleSpec.entries.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { field ->
                MotoPanel(Modifier.weight(1f)) {
                    Text(stringResource(field.label), style = MaterialTheme.typography.labelMedium)
                    Text(specValue(values[field.name].orEmpty()), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (field.name in overrides) SupportingText(stringResource(R.string.moto_spec_custom))
                }
            }
        }
    }
}

@Composable
private fun specValue(value: String): String = when (value) {
    "AUTO" -> stringResource(R.string.motorcycle_automatic)
    "" -> stringResource(R.string.motorcycle_unknown)
    else -> value
}

@Composable
private fun MotorcycleProfileEditor(state: CopilotUiState, actions: CopilotActions, editable: Boolean,
    visualOnly: Boolean, onDismiss: () -> Unit) {
    val moto = state.motorcycle
    val saved = moto.data.profile
    var name by rememberSaveable { mutableStateOf(saved?.name.orEmpty()) }
    var model by rememberSaveable { mutableStateOf(saved?.model.orEmpty()) }
    var km by rememberSaveable { mutableStateOf(manualKilometers(saved?.odometerMeters)) }
    var catalogId by rememberSaveable { mutableStateOf(MotorcycleCatalog.canonicalId(saved?.catalogId)) }
    var year by rememberSaveable { mutableStateOf(saved?.year.orEmpty()) }
    var variant by rememberSaveable { mutableStateOf(saved?.variant.orEmpty()) }
    var realColor by rememberSaveable { mutableStateOf(saved?.realColor.orEmpty()) }
    var plate by rememberSaveable { mutableStateOf(saved?.plate.orEmpty()) }
    var style by rememberSaveable { mutableStateOf(saved?.appearance?.style ?: MotorcycleStyle.COMMUTER) }
    var body by rememberSaveable { mutableStateOf(saved?.appearance?.body ?: MotorcyclePaint.BLUE) }
    var accent by rememberSaveable { mutableStateOf(saved?.appearance?.accent ?: MotorcyclePaint.CYAN) }
    var usePhoto by rememberSaveable { mutableStateOf(saved?.appearance?.usePhoto ?: false) }
    var photoUri by rememberSaveable { mutableStateOf<String?>(null) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && editable) { photoUri = uri.toString(); usePhoto = true }
    }
    var overridesJson by rememberSaveable { mutableStateOf(JSONObject(saved?.specificationOverrides ?: emptyMap<String, String>()).toString()) }
    var catalogOpen by rememberSaveable { mutableStateOf(saved == null) }
    var details by rememberSaveable { mutableStateOf(false) }
    var customizeSpecs by rememberSaveable { mutableStateOf(saved?.catalogId == null) }
    var pendingRevision by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(moto.revision, moto.error) {
        if (moto.error) pendingRevision = null
        else if (pendingRevision?.let { moto.revision > it } == true) onDismiss()
    }
    LaunchedEffect(editable) { if (!editable) catalogOpen = false }
    val values = remember(overridesJson) {
        val json = JSONObject(overridesJson)
        json.keys().asSequence().associateWith { json.getString(it) }
    }
    val entry = MotorcycleCatalog.find(catalogId)
    val appearance = MotorcycleAppearance(style, body, accent, usePhoto)
    val draft = MotorcycleDraft(name, model, km, catalogId, values, year, variant, realColor, plate, appearance, photoUri)
    if (catalogOpen && editable) {
        MotorcycleCatalogSheet(catalogId, onDismiss = { catalogOpen = false }, onManual = {
            values.let { overridesJson = JSONObject((entry?.specifications ?: emptyMap()) + it).toString() }
            catalogId = null; catalogOpen = false; customizeSpecs = true
        }, onSelect = { selected ->
            if (catalogId != selected.id) {
                overridesJson = "{}"
                year = selected.year.orEmpty(); variant = selected.variant.orEmpty()
                style = when {
                    selected.category.contains("Scooter", true) -> MotorcycleStyle.SCOOTER
                    selected.category.contains("Doble", true) -> MotorcycleStyle.DUAL_SPORT
                    selected.category.contains("Naked", true) -> MotorcycleStyle.NAKED
                    selected.category.contains("Deportiva", true) -> MotorcycleStyle.SPORT
                    else -> MotorcycleStyle.COMMUTER
                }
            }
            catalogId = selected.id; model = selected.model
            if (name.isBlank()) name = selected.model
            catalogOpen = false
        })
        return
    }
    MotoSheet(stringResource(if (visualOnly) R.string.motorcycle_customize_visual else R.string.motorcycle_edit_profile), onDismiss) {
        if (state.busy) SupportingText(stringResource(R.string.motorcycle_locked))
        if (moto.working) SupportingText(stringResource(R.string.motorcycle_loading))
        if (moto.error) {
            SupportingText(stringResource(moto.messageRes ?: R.string.motorcycle_save_error))
            ActionButton(stringResource(R.string.motorcycle_retry), enabled = !moto.working, onClick = actions.onRefreshMotorcycle)
        }
        MotorcycleIllustration(appearance, Modifier.fillMaxWidth(), catalogId)
        if (!visualOnly) {
            Text(entry?.model ?: model.ifBlank { stringResource(R.string.motorcycle_catalog_unselected) },
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            ActionButton(stringResource(R.string.motorcycle_catalog_choose), enabled = editable) { catalogOpen = true }
            MotoField(name, { name = it }, R.string.motorcycle_name, editable, max = 60)
            MotoField(km, { km = it }, R.string.motorcycle_odometer, editable, decimal = true,
                error = km.isNotBlank() && parseManualKilometers(km) == null)
            if (km.isNotBlank() && parseManualKilometers(km) == null) SupportingText(stringResource(R.string.motorcycle_km_invalid))
            SupportingText(stringResource(R.string.motorcycle_odometer_hint))
            if (catalogId == null) MotoField(model, { model = it }, R.string.motorcycle_model_manual, editable, max = 100)
            TextButton(onClick = { customizeSpecs = !customizeSpecs }, enabled = editable) {
                Text(stringResource(R.string.motorcycle_personalize_data))
            }
            if (customizeSpecs) {
                MotorcycleSpec.entries.forEach { field ->
                    val value = values[field.name] ?: entry?.specifications?.get(field.name).orEmpty()
                    SpecificationControl(field, value, editable) { updated ->
                        val json = JSONObject(overridesJson)
                        if (updated == entry?.specifications?.get(field.name)) json.remove(field.name) else json.put(field.name, updated)
                        overridesJson = json.toString()
                    }
                }
                if (entry != null && values.isNotEmpty()) ActionButton(stringResource(R.string.moto_spec_reset), enabled = editable) { overridesJson = "{}" }
                SupportingText(stringResource(R.string.moto_spec_limits))
            } else SpecGrid((entry?.specifications ?: emptyMap()) + values, values.keys)
            entry?.sourceUrl?.let { SourceLink(it) }
            TextButton(onClick = { details = !details }, enabled = editable) { Text(stringResource(R.string.motorcycle_more_details)) }
            if (details) {
                MotoField(year, { year = it }, R.string.motorcycle_year_optional, editable, max = 4,
                    error = year.isNotBlank() && (year.length != 4 || year.any { !it.isDigit() }))
                MotoField(variant, { variant = it }, R.string.motorcycle_variant_optional, editable, max = 80)
                MotoField(realColor, { realColor = it }, R.string.motorcycle_real_color, editable, max = 60)
                MotoField(plate, { plate = it }, R.string.motorcycle_plate_optional, editable, max = 20)
            }
        }
        if (catalogId != null) SupportingText(stringResource(R.string.motorcycle_art_locked))
        Text(stringResource(R.string.motorcycle_visual_style), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MotorcycleStyle.entries.forEach { option ->
                FilterChip(selected = style == option, enabled = editable && catalogId == null, onClick = { style = option; usePhoto = false },
                    label = { Text(stringResource(option.label())) }, modifier = Modifier.heightIn(min = Glass.iconButtonSize))
            }
        }
        PaintPicker(R.string.motorcycle_body_color, body, editable) { body = it; usePhoto = false }
        PaintPicker(R.string.motorcycle_accent_color, accent, editable) { accent = it; usePhoto = false }
        if (!visualOnly) {
            Text(stringResource(R.string.motorcycle_photo_alternative), style = MaterialTheme.typography.titleMedium)
            if (moto.photo != null) {
                Image(moto.photo, stringResource(R.string.motorcycle_photo_description),
                    Modifier.fillMaxWidth().heightIn(max = Glass.motorcyclePhotoHeight).clip(RoundedCornerShape(Glass.controlRadius)),
                    contentScale = ContentScale.Fit)
                Row(Modifier.fillMaxWidth().heightIn(min = Glass.iconButtonSize)
                    .toggleable(value = usePhoto, enabled = editable, role = Role.Switch, onValueChange = { usePhoto = it })
                    .semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = usePhoto, onCheckedChange = null, enabled = editable)
                    Text(stringResource(R.string.motorcycle_use_photo), Modifier.weight(1f).padding(start = 8.dp))
                }
            } else if (saved?.photoName != null) SupportingText(stringResource(R.string.motorcycle_photo_missing))
            if (photoUri != null) SupportingText(stringResource(R.string.motorcycle_photo_pending))
            ActionButton(stringResource(R.string.motorcycle_choose_photo), enabled = editable && saved != null) {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            if (saved == null) SupportingText(stringResource(R.string.motorcycle_photo_save_first))
            if (saved?.photoName != null) ActionButton(stringResource(R.string.motorcycle_remove_photo), enabled = editable,
                destructive = true) { photoUri = null; usePhoto = false; actions.onRemoveMotorcyclePhoto() }
            SupportingText(stringResource(R.string.motorcycle_photo_hint))
        }
        ActionButton(stringResource(R.string.motorcycle_save), primary = true,
            enabled = editable && draft.isValid() && (catalogId != null || model.isNotBlank() || saved != null)) {
            pendingRevision = moto.revision
            actions.onSaveMotorcycle(draft)
        }
        ActionButton(stringResource(R.string.motorcycle_discard), enabled = !moto.working, onClick = onDismiss)
    }
}

@Composable
private fun MotorcycleCatalogSheet(selected: String?, onDismiss: () -> Unit, onManual: () -> Unit,
    onSelect: (MotorcycleCatalogEntry) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var brand by rememberSaveable { mutableStateOf<String?>(null) }
    val entries = remember(search, brand) { MotorcycleCatalog.search(search, brand) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(Glass.cardRadius), dragHandle = null) {
        GlassPanel(shape = RoundedCornerShape(Glass.cardRadius)) {
            LazyColumn(Modifier.fillMaxWidth().imePadding(), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassIconButton(R.drawable.ic_moto_back, stringResource(R.string.motorcycle_catalog_close), onClick = onDismiss)
                        Text(stringResource(R.string.motorcycle_catalog_choose), Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                }
                item {
                    OutlinedTextField(search, { search = it }, label = { Text(stringResource(R.string.motorcycle_catalog_search)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth(), colors = glassTextFieldColors(),
                        shape = RoundedCornerShape(Glass.controlRadius))
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { FilterChip(brand == null, { brand = null }, label = { Text(stringResource(R.string.motorcycle_all_brands)) },
                            modifier = Modifier.heightIn(min = Glass.iconButtonSize)) }
                        items(MotorcycleCatalog.brands.filter { b -> MotorcycleCatalog.entries.any { it.brandId == b.id } }, key = { it.id }) { item ->
                            FilterChip(brand == item.id, { brand = item.id }, label = { Text(item.name) },
                                modifier = Modifier.heightIn(min = Glass.iconButtonSize))
                        }
                    }
                }
                item { SupportingText(stringResource(R.string.motorcycle_catalog_hint)) }
                item { TextButton(onClick = onManual, modifier = Modifier.heightIn(min = Glass.iconButtonSize)) {
                    Text(stringResource(R.string.motorcycle_catalog_manual))
                } }
                if (entries.isEmpty()) item { SupportingText(stringResource(R.string.motorcycle_catalog_empty)) }
                items(entries, key = { it.id }) { entry ->
                    val chosen = selected == entry.id
                    GlassPanel(Modifier.fillMaxWidth().selectable(chosen, role = Role.RadioButton, onClick = { onSelect(entry) }),
                        strong = chosen, shape = RoundedCornerShape(Glass.controlRadius)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(entry.model, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(listOfNotNull(MotorcycleCatalog.brandForEntry(entry)?.name, entry.year ?: stringResource(R.string.motorcycle_year_unknown),
                                entry.variant ?: entry.category).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                            Text(stringResource(R.string.motorcycle_model_summary,
                                specValue(entry.specifications[MotorcycleSpec.DISPLACEMENT.name].orEmpty()),
                                specValue(entry.specifications[MotorcycleSpec.FUEL.name].orEmpty()),
                                specValue(entry.specifications[MotorcycleSpec.GEARS.name].orEmpty())), color = Glass.accent(),
                                style = MaterialTheme.typography.bodyMedium)
                            if (chosen) Text(stringResource(R.string.motorcycle_selected), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecificationControl(field: MotorcycleSpec, value: String, enabled: Boolean, onChange: (String) -> Unit) {
    var exact by rememberSaveable { mutableStateOf(false) }
    val decrease = stringResource(R.string.motorcycle_decrease, stringResource(field.label))
    val increase = stringResource(R.string.motorcycle_increase, stringResource(field.label))
    MotoPanel {
        Text(stringResource(field.label), style = MaterialTheme.typography.titleMedium)
        if (field == MotorcycleSpec.GEARS) {
            Text(specValue(value), style = MaterialTheme.typography.headlineSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("4", "5", "6", "AUTO").forEach { option ->
                    FilterChip(value == option, { onChange(option) }, enabled = enabled, label = { Text(specValue(option)) },
                        modifier = Modifier.heightIn(min = Glass.iconButtonSize))
                }
            }
        } else {
            val step = if (field == MotorcycleSpec.FUEL) 0.5 else if (field == MotorcycleSpec.WEIGHT) 5.0 else 25.0
            val number = value.replace(',', '.').toDoubleOrNull()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { number?.let { onChange(formatSpec((it - step).coerceAtLeast(step))) } },
                    enabled = enabled && number != null && number > step,
                    modifier = Modifier.semantics { contentDescription = decrease }.heightIn(min = Glass.iconButtonSize)) {
                    Text(stringResource(R.string.motorcycle_step_down))
                }
                Text(specValue(value), Modifier.align(Alignment.CenterVertically), style = MaterialTheme.typography.headlineSmall)
                OutlinedButton(onClick = { onChange(formatSpec(((number ?: 0.0) + step).coerceAtMost(field.maximum))) },
                    enabled = enabled && (number == null || number < field.maximum), modifier = Modifier.semantics { contentDescription = increase }.heightIn(min = Glass.iconButtonSize)) {
                    Text(stringResource(R.string.motorcycle_step_up))
                }
            }
            val presets = when (field) {
                MotorcycleSpec.DISPLACEMENT -> listOf("125", "150", "200", "250")
                MotorcycleSpec.FUEL -> listOf("5", "10", "12", "15")
                else -> listOf("100", "125", "150", "200")
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { preset -> FilterChip(value == preset, { onChange(preset) }, enabled = enabled,
                    label = { Text(preset) }, modifier = Modifier.heightIn(min = Glass.iconButtonSize)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { exact = !exact }, enabled = enabled, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.motorcycle_exact_value)) }
            TextButton(onClick = { onChange("") }, enabled = enabled, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.motorcycle_clear_value)) }
        }
        if (exact) MotoField(value.takeUnless { it == "AUTO" }.orEmpty(), onChange, field.label, enabled,
            max = 7, decimal = true, error = !field.valid(value))
        if (!field.valid(value)) SupportingText(stringResource(R.string.moto_spec_invalid))
    }
}

private fun formatSpec(value: Double) = java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

private fun MotorcycleStyle.label() = when (this) {
    MotorcycleStyle.COMMUTER -> R.string.motorcycle_style_commuter
    MotorcycleStyle.SPORT -> R.string.motorcycle_style_sport
    MotorcycleStyle.NAKED -> R.string.motorcycle_style_naked
    MotorcycleStyle.SCOOTER -> R.string.motorcycle_style_scooter
    MotorcycleStyle.DUAL_SPORT -> R.string.motorcycle_style_dual
}

private fun MotorcyclePaint.label() = when (this) {
    MotorcyclePaint.BLUE -> R.string.motorcycle_color_blue
    MotorcyclePaint.CYAN -> R.string.motorcycle_color_cyan
    MotorcyclePaint.RED -> R.string.motorcycle_color_red
    MotorcyclePaint.SILVER -> R.string.motorcycle_color_silver
    MotorcyclePaint.BLACK -> R.string.motorcycle_color_black
}

@Composable
private fun PaintPicker(title: Int, selected: MotorcyclePaint, enabled: Boolean, onSelect: (MotorcyclePaint) -> Unit) {
    Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MotorcyclePaint.entries.forEach { paint ->
            val label = stringResource(paint.label())
            Column(Modifier.widthIn(min = Glass.iconButtonSize).selectable(selected == paint, enabled = enabled,
                role = Role.RadioButton, onClick = { onSelect(paint) }).padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(Glass.iconButtonSize).border(
                    if (selected == paint) Glass.motorcycleSelectionWidth else Glass.rimWidth,
                    if (selected == paint) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline, CircleShape),
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.size(Glass.motorcycleSwatchSize).clip(CircleShape).background(paint.color()))
                }
                Text(label, style = MaterialTheme.typography.labelSmall)
                if (selected == paint) Text(stringResource(R.string.motorcycle_selected_mark), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun MotoModuleIcon(module: MotoModule) {
    val ink = Glass.accent()
    Box(Modifier.size(Glass.iconTileSize).clip(CircleShape).background(Glass.iconTint()), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(Glass.iconSize)) {
            withTransform({ scale(size.width / 24f, size.height / 24f, Offset.Zero) }) {
                fun line(x: Float, y: Float, x2: Float, y2: Float) = drawLine(ink, Offset(x,y), Offset(x2,y2), 1.6f, StrokeCap.Round)
                val path = Path().apply {
                    when (module) {
                        MotoModule.MILEAGE -> { moveTo(3f,18f); cubicTo(-1f,1f,25f,1f,21f,18f); close() }
                        MotoModule.FUEL -> { moveTo(5f,21f); lineTo(5f,3f); lineTo(15f,3f); lineTo(15f,21f); close()
                            moveTo(17f,6f); lineTo(21f,9f); lineTo(21f,18f); lineTo(15f,15f) }
                        MotoModule.MAINTENANCE -> { moveTo(4f,21f); lineTo(13f,12f); cubicTo(7f,4f,15f,1f,18f,3f)
                            lineTo(15f,7f); lineTo(18f,10f); lineTo(22f,7f); cubicTo(23f,13f,20f,17f,15f,14f)
                            lineTo(7f,23f); close() }
                        MotoModule.SPECS -> { moveTo(5f,2f); lineTo(16f,2f); lineTo(20f,6f); lineTo(20f,22f); lineTo(5f,22f); close() }
                        MotoModule.STATISTICS -> { moveTo(3f,3f); lineTo(3f,21f); lineTo(22f,21f)
                            moveTo(7f,16f); lineTo(11f,11f); lineTo(15f,13f); lineTo(21f,5f) }
                        MotoModule.LOG -> { moveTo(3f,4f); quadraticTo(8f,2f,12f,5f); quadraticTo(17f,2f,22f,4f)
                            lineTo(22f,20f); quadraticTo(17f,18f,12f,21f); quadraticTo(8f,18f,3f,20f); close() }
                        MotoModule.CONDITION -> { moveTo(12f,2f); lineTo(21f,6f); lineTo(20f,15f)
                            quadraticTo(18f,20f,12f,23f); quadraticTo(6f,20f,4f,15f); lineTo(3f,6f); close() }
                        MotoModule.GARAGE -> { moveTo(2f,9f); lineTo(12f,2f); lineTo(22f,9f); lineTo(22f,22f)
                            lineTo(2f,22f); close(); moveTo(6f,22f); lineTo(6f,11f); lineTo(18f,11f); lineTo(18f,22f) }
                    }
                }
                drawPath(path, ink, style = Stroke(1.6f))
                when (module) {
                    MotoModule.MILEAGE -> { line(12f,15f,17f,9f); drawCircle(ink, 1.8f, Offset(12f,15f)) }
                    MotoModule.FUEL -> { line(8f,7f,12f,7f); line(3f,21f,17f,21f) }
                    MotoModule.SPECS -> { line(8f,10f,16f,10f); line(8f,14f,16f,14f); line(8f,18f,14f,18f) }
                    MotoModule.LOG -> line(12f,5f,12f,21f)
                    MotoModule.CONDITION -> { line(7f,12f,11f,16f); line(11f,16f,17f,9f) }
                    MotoModule.GARAGE -> { line(6f,15f,18f,15f); line(6f,18f,18f,18f) }
                    else -> Unit
                }
            }
        }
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
            Text(value.ifBlank { stringResource(R.string.motorcycle_unknown) }, style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface)
        }
        return
    }
    OutlinedTextField(value, { if (it.length <= max) change(it) }, label = { Text(stringResource(label)) },
        enabled = enabled, singleLine = !multiline, isError = error, modifier = Modifier.fillMaxWidth(),
        colors = glassTextFieldColors(), shape = RoundedCornerShape(Glass.controlRadius),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Text))
}
