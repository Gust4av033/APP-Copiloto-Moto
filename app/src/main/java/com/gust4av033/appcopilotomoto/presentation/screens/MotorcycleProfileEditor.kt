@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.MotorcycleAppearance
import com.gust4av033.appcopilotomoto.MotorcycleCatalog
import com.gust4av033.appcopilotomoto.MotorcycleDraft
import com.gust4av033.appcopilotomoto.MotorcyclePaint
import com.gust4av033.appcopilotomoto.MotorcycleSpec
import com.gust4av033.appcopilotomoto.MotorcycleStyle
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.isValid
import com.gust4av033.appcopilotomoto.manualKilometers
import com.gust4av033.appcopilotomoto.parseManualKilometers
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.components.MotorcycleIllustration
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText
import com.gust4av033.appcopilotomoto.presentation.components.color
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import java.math.BigDecimal
import org.json.JSONObject

/** Editor del perfil y apariencia. El estado del borrador vive aquí (rememberSaveable) y no se reinicia. */

@Composable
internal fun MotorcycleProfileEditor(state: CopilotUiState, actions: CopilotActions, editable: Boolean,
    visualOnly: Boolean, createNew: Boolean = false, onDismiss: () -> Unit) {
    val moto = state.motorcycle
    val saved = if (createNew) null else moto.data.profile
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
    var appearanceOpen by rememberSaveable { mutableStateOf(visualOnly) }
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
    val appearance = MotorcycleAppearance(style, body, accent, usePhoto, saved?.appearance?.modelPaints.orEmpty())
    val draft = MotorcycleDraft(name, model, km, catalogId, values, year, variant, realColor, plate,
        appearance, photoUri, createNew = createNew, targetId = saved?.id)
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
    if (appearanceOpen) {
        MotorcyclePaintEditor(appearance, catalogId, editable,
            canSave = draft.isValid() && (catalogId != null || model.isNotBlank() || saved != null),
            working = moto.working,
            error = if (moto.error) stringResource(moto.messageRes ?: R.string.motorcycle_save_error) else null,
            onRetry = actions.onRefreshMotorcycle,
            onCancel = { if (visualOnly) onDismiss() else appearanceOpen = false },
            onSave = { painted ->
                pendingRevision = moto.revision
                actions.onSaveMotorcycle(draft.copy(appearance = painted))
            })
        return
    }
    MotoSheet(stringResource(when {
        visualOnly -> R.string.motorcycle_customize_visual
        createNew -> R.string.motorcycle_garage_add
        else -> R.string.motorcycle_edit_profile
    }), onDismiss) {
        if (state.busy) SupportingText(stringResource(R.string.motorcycle_locked))
        if (moto.working) SupportingText(stringResource(R.string.motorcycle_loading))
        if (moto.error) {
            SupportingText(stringResource(moto.messageRes ?: R.string.motorcycle_save_error))
            ActionButton(stringResource(R.string.motorcycle_retry), enabled = !moto.working, onClick = actions.onRefreshMotorcycle)
        }
        MotorcycleIllustration(appearance, Modifier.fillMaxWidth(), catalogId)
        ActionButton(stringResource(R.string.moto_paint_title), enabled = editable,
            modifier = Modifier.fillMaxWidth().testTag("moto_open_appearance")) { appearanceOpen = true }
        if (!visualOnly) {
            Text(entry?.model ?: model.ifBlank { stringResource(R.string.motorcycle_catalog_unselected) },
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            ActionButton(stringResource(R.string.motorcycle_catalog_choose), enabled = editable) { catalogOpen = true }
            if (saved != null) SupportingText(stringResource(R.string.motorcycle_garage_edit_hint))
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
        if (!visualOnly) {
            Text(stringResource(R.string.motorcycle_photo_alternative), style = MaterialTheme.typography.titleMedium)
            if (saved != null && moto.photo != null) {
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

internal fun MotorcycleStyle.label() = when (this) {
    MotorcycleStyle.COMMUTER -> R.string.motorcycle_style_commuter
    MotorcycleStyle.SPORT -> R.string.motorcycle_style_sport
    MotorcycleStyle.NAKED -> R.string.motorcycle_style_naked
    MotorcycleStyle.SCOOTER -> R.string.motorcycle_style_scooter
    MotorcycleStyle.DUAL_SPORT -> R.string.motorcycle_style_dual
}

internal fun MotorcyclePaint.label() = when (this) {
    MotorcyclePaint.BLUE -> R.string.motorcycle_color_blue
    MotorcyclePaint.CYAN -> R.string.motorcycle_color_cyan
    MotorcyclePaint.RED -> R.string.motorcycle_color_red
    MotorcyclePaint.SILVER -> R.string.motorcycle_color_silver
    MotorcyclePaint.BLACK -> R.string.motorcycle_color_black
}

@Composable
internal fun PaintPicker(title: Int, selected: MotorcyclePaint, enabled: Boolean, onSelect: (MotorcyclePaint) -> Unit) {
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
internal fun SpecificationControl(field: MotorcycleSpec, value: String, enabled: Boolean, onChange: (String) -> Unit) {
    var exact by rememberSaveable { mutableStateOf(false) }
    val decrease = stringResource(R.string.motorcycle_decrease, stringResource(field.label))
    val increase = stringResource(R.string.motorcycle_increase, stringResource(field.label))
    MotoPanel(Modifier.testTag("moto_spec_${field.name}")) {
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

private fun formatSpec(value: Double) = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
