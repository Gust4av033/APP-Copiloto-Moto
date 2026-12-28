@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.MotorcycleAppearance
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.dueMaintenancePlans
import java.time.LocalDate
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.components.MotorcycleIllustration
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.manualKilometers

/**
 * Mi Moto: pantalla y coordinación de navegación.
 * Una sola LazyListScope item; el estado de navegación (editor, módulo, alta de mantenimiento)
 * vive aquí, en el mismo nivel lógico, y no se reinicia al abrir un sheet ni al cambiar de catálogo.
 */
fun LazyListScope.MotorcycleScreen(state: CopilotUiState, actions: CopilotActions) {
    item("motorcycle_cockpit") { MotorcycleCockpit(state, actions) }
}

@Composable
private fun MotorcycleCockpit(state: CopilotUiState, actions: CopilotActions) {
    val moto = state.motorcycle
    val saved = moto.data.profile
    val editable = !state.busy && moto.loaded && !moto.working && !moto.error
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var destination by rememberSaveable { mutableStateOf<MotoModule?>(null) }
    var addMaintenance by rememberSaveable { mutableStateOf(false) }
    var garageOpen by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (moto.loaded) OutlinedButton(onClick = { garageOpen = true },
                modifier = Modifier.heightIn(min = Glass.iconButtonSize).testTag("moto_module_GARAGE"),
                shape = CircleShape) {
                Text(stringResource(R.string.motorcycle_garage))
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
                Text(stringResource(if (moto.data.garage.isEmpty()) R.string.motorcycle_empty_title
                    else R.string.motorcycle_garage_no_active), style = MaterialTheme.typography.titleLarge)
                SupportingText(stringResource(R.string.motorcycle_catalog_hint))
                ActionButton(stringResource(R.string.motorcycle_catalog_choose), primary = true, enabled = editable) { editor = "create" }
            } else {
                val duePlans = moto.data.dueMaintenancePlans(LocalDate.now())
                MotorcycleHero(state, editable) { editor = "appearance" }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MotoKpi(stringResource(R.string.motorcycle_odometer_short),
                        saved.odometerMeters?.let { stringResource(R.string.motorcycle_km_value, manualKilometers(it)) }
                            ?: stringResource(R.string.motorcycle_not_recorded), Modifier.weight(1f)) { destination = MotoModule.MILEAGE }
                    MotoKpi(stringResource(R.string.motorcycle_gps_short), when {
                        moto.associatedTripsReadFailed -> stringResource(R.string.motorcycle_gps_error)
                        moto.associatedTrips.isEmpty() -> stringResource(R.string.motorcycle_no_sessions)
                        else -> pluralStringResource(R.plurals.motorcycle_session_count, moto.associatedTrips.size, moto.associatedTrips.size)
                    }, Modifier.weight(1f)) { destination = MotoModule.MILEAGE }
                }
                if (duePlans.isNotEmpty()) MotoPanel(strong = true) {
                    Text(stringResource(R.string.maintenance_reminder_title), style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.maintenance_reminder_summary, duePlans.first().title),
                        color = MaterialTheme.colorScheme.error)
                    if (duePlans.size > 1)
                        SupportingText(stringResource(R.string.maintenance_reminder_more, duePlans.size - 1))
                }
                Text(stringResource(R.string.motorcycle_hub), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                val columns = if (LocalDensity.current.fontScale >= 1.3f) 1 else 2
                MotoModule.entries.chunked(columns).forEach { modules ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        modules.forEach { module ->
                            MotoPanel(Modifier.weight(1f).fillMaxHeight()) {
                                Column(Modifier.fillMaxWidth().clickable(role = Role.Button) {
                                    addMaintenance = false; destination = module
                                }.semantics(mergeDescendants = true) {}.testTag("moto_module_${module.name}"),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MotoModuleIcon(module)
                                    Text(stringResource(module.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(stringResource(module.subtitle), style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = if (LocalDensity.current.fontScale >= 1.3f) Int.MAX_VALUE else 2,
                                        overflow = TextOverflow.Ellipsis)
                                    if (module == MotoModule.MAINTENANCE && duePlans.isNotEmpty()) {
                                        Text(pluralStringResource(R.plurals.maintenance_tile_due, duePlans.size, duePlans.size),
                                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                                    }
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
    if (garageOpen && moto.loaded) MotorcycleGarageSheet(state, actions, editable,
        onAdd = { garageOpen = false; editor = "create" }, onDismiss = { garageOpen = false })
    if (editor != null && moto.loaded) MotorcycleProfileEditor(state, actions, editable,
        visualOnly = editor == "appearance", createNew = editor == "create", onDismiss = { editor = null })
    destination?.let { module ->
        key(saved?.id, module) {
            MotorcycleModuleSheet(module, state, actions, editable, addMaintenance,
                onEdit = { destination = null; editor = "profile" },
                onGarage = { destination = null; garageOpen = true }, onDismiss = { destination = null })
        }
    }
}
