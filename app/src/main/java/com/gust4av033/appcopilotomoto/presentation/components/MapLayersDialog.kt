package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.gust4av033.appcopilotomoto.*
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.presentation.theme.Glass

@Composable
internal fun MapLayersDialog(online: Boolean, vegetation: Boolean, result: MapCatalogResult?, updating: Boolean,
    cameraMode: TripMapCameraMode, onMode: (TripMapCameraMode) -> Unit, onVegetation: (Boolean) -> Unit,
    onRefresh: () -> Unit, onFitTrace: (() -> Unit)?, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.map_layers_title), maxLines = 2) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Glass.mapDetailsGap)) {
            for ((mode, label) in listOf(TripBasemap.NORMAL to R.string.road_style_normal,
                TripBasemap.SATELLITE to R.string.road_style_satellite, TripBasemap.HYBRID to R.string.road_style_hybrid)) {
                Row(Modifier.fillMaxWidth().heightIn(min = Glass.iconButtonSize), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(mode == TripBasemap.NORMAL, onClick = null, enabled = TripBasemapPreparation.available(mode))
                    Text(stringResource(label), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            MapHint(stringResource(R.string.road_style_pending))
            HorizontalDivider()
            ToggleSettingRow(stringResource(R.string.map_vegetation_title), vegetation, onCheckedChange = onVegetation)
            MapHint(stringResource(R.string.map_vegetation_hint))
            HorizontalDivider()
            for ((mode, label) in listOf(TripMapCameraMode.FOLLOW_HEADING to R.string.trip_map_camera_heading,
                TripMapCameraMode.NORTH_UP to R.string.trip_map_camera_north, TripMapCameraMode.FREE to R.string.trip_map_camera_free)) {
                Row(Modifier.fillMaxWidth().heightIn(min = Glass.iconButtonSize).selectable(cameraMode == mode,
                    role = Role.RadioButton, onClick = { onMode(mode) }), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(cameraMode == mode, onClick = null)
                    Text(stringResource(label))
                }
            }
            onFitTrace?.let { ActionButton(stringResource(R.string.trip_map_fit), onClick = it) }
            HorizontalDivider()
            result?.version?.let { MapHint(stringResource(R.string.map_update_version, it.version)) }
            val message = when {
                updating -> R.string.map_update_busy
                result?.status == MapCatalogStatus.UPDATED -> R.string.map_update_new
                result?.status == MapCatalogStatus.UNCHANGED -> R.string.map_update_same
                result?.status == MapCatalogStatus.PREVIOUS -> R.string.map_update_previous
                result?.status == MapCatalogStatus.FAILED -> R.string.map_update_failed
                result?.status == MapCatalogStatus.WAIT -> R.string.map_update_wait
                result?.version == null -> R.string.map_update_not_checked
                else -> R.string.map_update_saved
            }
            MapHint(stringResource(message))
            ActionButton(stringResource(R.string.map_update), enabled = online && !updating, onClick = onRefresh)
            if (!online) MapHint(stringResource(R.string.map_update_offline))
            MapHint(stringResource(R.string.map_update_explanation))
        }
    }, confirmButton = { GlassIconButton(R.drawable.ic_arrow_back, stringResource(R.string.ride_done), onClick = onDismiss) })
}
