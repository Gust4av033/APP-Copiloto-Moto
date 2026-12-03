@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.MotorcycleCatalog
import com.gust4av033.appcopilotomoto.MotorcycleSpec
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.manualKilometers
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.upcomingMotorcycleModules
import java.util.Locale

/** Módulos y ficha técnica de Mi Moto. */

internal enum class MotoModule(val title: Int, val subtitle: Int) {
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
internal fun MotorcycleModuleSheet(module: MotoModule, state: CopilotUiState, actions: CopilotActions,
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

/** Ficha técnica: especificaciones del catálogo + overrides personales, en pares. */
@Composable
internal fun SpecGrid(values: Map<String, String>, overrides: Set<String> = emptySet()) {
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
internal fun MotoModuleIcon(module: MotoModule) {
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
