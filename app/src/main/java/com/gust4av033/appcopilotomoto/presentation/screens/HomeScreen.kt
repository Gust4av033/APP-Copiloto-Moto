package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.LocationSample
import com.gust4av033.appcopilotomoto.NavigationDestination
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.TargetDestination
import com.gust4av033.appcopilotomoto.presentation.components.roadEstimateText
import com.gust4av033.appcopilotomoto.parseCoordinates
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotScreen
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.TripHistoryItemUi
import com.gust4av033.appcopilotomoto.presentation.components.CockpitSignal
import com.gust4av033.appcopilotomoto.presentation.components.sessionProgress
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.components.ActionTone
import com.gust4av033.appcopilotomoto.presentation.components.CockpitListRow
import com.gust4av033.appcopilotomoto.presentation.components.ExpandableSectionCard
import com.gust4av033.appcopilotomoto.presentation.components.FullScreenTripMap
import com.gust4av033.appcopilotomoto.presentation.components.GlassChip
import com.gust4av033.appcopilotomoto.presentation.components.GlassIconButton
import com.gust4av033.appcopilotomoto.presentation.components.HoldToStopButton
import com.gust4av033.appcopilotomoto.presentation.components.HomeVoiceControl
import com.gust4av033.appcopilotomoto.presentation.components.IconTile
import com.gust4av033.appcopilotomoto.presentation.components.MapSearchSheet
import com.gust4av033.appcopilotomoto.presentation.components.QuickLink
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText
import com.gust4av033.appcopilotomoto.presentation.components.conditionLabel
import com.gust4av033.appcopilotomoto.presentation.components.weatherStatus
import com.gust4av033.appcopilotomoto.presentation.preparedDestination
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Inicio como tablero real: estado compartido del servicio, destino preparado,
 * mapa, clima, moto e historial. Abrir la pantalla no activa GPS, micrófono ni ruta.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(state: CopilotUiState, actions: CopilotActions, onNavigate: (CopilotScreen) -> Unit) {
    var sheetOpen by remember { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val session = state.tripMap
    val now = state.observedRouteAtElapsedMs
    val fix = session.lastFix?.value
    val gpsAllowed = state.tripLocationEnabled && state.tripLocationAvailable
    val liveFix = session.currentFix(now).takeIf { gpsAllowed }
    val gpsChip = when {
        !state.tripLocationEnabled -> R.string.home_map_chip_gps_off
        !state.tripLocationAvailable -> R.string.home_map_chip_gps_unavailable
        fix == null -> R.string.home_map_chip_gps_wait
        liveFix != null -> R.string.home_map_chip_gps_live
        else -> R.string.home_map_chip_gps_last
    }
    val audioLabel = stringResource(if (state.tripActive) sessionProgress(state) else R.string.trip_stopped)
    val manualAllowed = com.gust4av033.appcopilotomoto.roadRouteManualAllowed(
        state.tripActive, state.observedRoute, state.observedRouteAtElapsedMs)
    LaunchedEffect(manualAllowed) {
        if (!manualAllowed) searchOpen = false
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Glass.dashboardGap)) {
        GlassPanel(modifier = Modifier.fillMaxWidth(), strong = true,
            shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxWidth().padding(Glass.sectionInset),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HomeSession(state, gpsChip, audioLabel,
                    onStatus = { sheetOpen = true }, onToggleTrip = actions.onToggleTrip,
                    onOpenTrip = { onNavigate(CopilotScreen.TRIP) })
                HomeVoiceControl(state, actions)
                androidx.compose.material3.HorizontalDivider(color = Glass.outline())
                Text(stringResource(R.string.home_dashboard_search_title),
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                ActionButton(stringResource(R.string.home_dashboard_search_action),
                    tone = ActionTone.SECONDARY,
                    iconRes = R.drawable.ic_search, enabled = manualAllowed,
                    disabledReason = stringResource(R.string.map_search_moving),
                    modifier = Modifier.fillMaxWidth().testTag("home_search"),
                    onClick = { searchOpen = true })
                SupportingText(stringResource(if (manualAllowed) R.string.home_dashboard_search_hint
                    else R.string.map_search_moving))
            }
        }

        state.preparedDestination()?.let { target ->
            DestinationPreview(target, state, actions, manualAllowed,
                onPrepare = { onNavigate(CopilotScreen.PREPARE_TRIP) },
                onOpenMap = { onNavigate(CopilotScreen.MAP) })
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassChip(
                stringResource(R.string.weather_title), iconRes = R.drawable.ic_weather,
                onClick = { onNavigate(CopilotScreen.WEATHER) })
            GlassChip(
                stringResource(R.string.nav_commands), iconRes = R.drawable.ic_commands,
                onClick = { onNavigate(CopilotScreen.COMMANDS) })
        }
        ExpandableSectionCard(stringResource(R.string.home_dashboard_overview)) {
            HomeMapPreview(state, fix, gpsAllowed, now) { onNavigate(CopilotScreen.MAP) }
            HomeWeatherRow(state) { onNavigate(CopilotScreen.WEATHER) }
            HomeMotorcycleRow(state) { onNavigate(CopilotScreen.MOTORCYCLE) }
            HomeHistoryRow(state) { onNavigate(CopilotScreen.TRIP) }
        }
    }

    if (searchOpen && manualAllowed) {
        MapSearchSheet(
            consented = state.placeSearchConsented,
            liveSuggestionsEnabled = state.placeSearchLiveSuggestionsEnabled,
            endpoint = state.placeSearchEndpoint,
            providerMode = state.placeSearchProviderMode,
            search = state.placeSearch,
            manualAllowed = manualAllowed,
            homeTarget = parseCoordinates(state.navigationHomeAddress.ifBlank { NavigationDestination.HOME.label },
                state.navigationHomeCoordinates),
            workTarget = parseCoordinates(state.navigationWorkAddress.ifBlank { NavigationDestination.WORK.label },
                state.navigationWorkCoordinates),
            recents = state.placeSearchRecents,
            favorites = state.placeSearchFavorites,
            reference = liveFix?.let { TargetDestination("", it.latitude, it.longitude) },
            onDismiss = { searchOpen = false },
            onSearch = actions.onPlaceSearch,
            onCancel = actions.onPlaceSearchCancel,
            onConfiguration = actions.onPlaceSearchConfiguration,
            onLiveSearch = actions.onLivePlaceSearch,
            onLiveSuggestionsChange = actions.onPlaceSearchLiveSuggestionsChange,
            onUseAsDestination = { target ->
                actions.onUseAsDestination(target)
                searchOpen = false
                onNavigate(CopilotScreen.PREPARE_TRIP)
            },
            onClearRecents = actions.onClearPlaceSearchRecents
        )
    }

    if (sheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { sheetOpen = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = Glass.screenPadding, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.home_map_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() })
                SupportingText(stringResource(R.string.home_map_sheet_hint))
                SupportingText(stringResource(gpsChip))
                SupportingText(stringResource(if (state.tripActive) R.string.home_map_chip_session_active
                    else R.string.home_map_chip_session_stopped))
                SupportingText(stringResource(R.string.home_map_chip_audio, audioLabel))
                QuickLink(stringResource(R.string.nav_settings), stringResource(R.string.settings_subtitle),
                    R.drawable.ic_settings) {
                    sheetOpen = false
                    onNavigate(CopilotScreen.SETTINGS)
                }
                QuickLink(stringResource(R.string.nav_commands), stringResource(R.string.home_commands_short),
                    R.drawable.ic_commands) {
                    sheetOpen = false
                    onNavigate(CopilotScreen.COMMANDS)
                }
                QuickLink(stringResource(R.string.settings_basic_help), stringResource(R.string.settings_basic_help_hint),
                    R.drawable.ic_help) {
                    sheetOpen = false
                    onNavigate(CopilotScreen.DIAGNOSTICS)
                }
                ActionButton(stringResource(R.string.settings_open_android_permissions),
                    iconRes = R.drawable.ic_settings, onClick = actions.onOpenAppPermissions)
            }
        }
    }
}

@Composable
private fun HomeSession(
    state: CopilotUiState,
    gpsChip: Int,
    audioLabel: String,
    onStatus: () -> Unit,
    onToggleTrip: () -> Unit,
    onOpenTrip: () -> Unit
) {
    Column(Modifier.fillMaxWidth().testTag("home_map_status"),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (LocalDensity.current.fontScale < 1.5f) CockpitSignal(state)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(if (state.tripActive) R.string.home_map_chip_session_active
                        else R.string.home_map_chip_session_stopped), style = MaterialTheme.typography.titleLarge)
                    SupportingText(if (state.tripActive) stringResource(R.string.home_map_chip_audio, audioLabel)
                        else stringResource(gpsChip))
                }
                GlassIconButton(R.drawable.ic_info, stringResource(R.string.home_map_sheet_open),
                    onClick = onStatus)
            }
            if (state.tripActive) {
                ActionButton(stringResource(R.string.home_dashboard_trip_open),
                    tone = ActionTone.SECONDARY, iconRes = R.drawable.ic_trip,
                    modifier = Modifier.fillMaxWidth(), onClick = onOpenTrip)
                HoldToStopButton(onStop = onToggleTrip)
            } else {
                ActionButton(stringResource(R.string.trip_start), tone = ActionTone.SECONDARY,
                    iconRes = R.drawable.ic_play, enabled = state.canStartTrip,
                    disabledReason = stringResource(R.string.devices_selection_lost),
                    modifier = Modifier.fillMaxWidth(), onClick = onToggleTrip)
            }
    }
}

@Composable
private fun DestinationPreview(
    target: TargetDestination,
    state: CopilotUiState,
    actions: CopilotActions,
    allowed: Boolean,
    onPrepare: () -> Unit,
    onOpenMap: () -> Unit
) {
    val route = state.navigationContext.roadRouting
    val estimate = roadEstimateText(route, state.observedRouteAtElapsedMs)
        .takeIf { state.tripActive && route.plan?.destination == target }
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Glass.panelPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(R.drawable.ic_map_pin)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.home_dashboard_destination_title),
                        style = MaterialTheme.typography.titleMedium)
                    Text(target.label, style = MaterialTheme.typography.titleLarge,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            estimate?.let { SupportingText(it) }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(stringResource(R.string.module_prepare_trip), tone = ActionTone.PRIMARY,
                    iconRes = R.drawable.ic_trip,
                    modifier = Modifier.fillMaxWidth().testTag("home_destination_prepare"),
                    onClick = onPrepare)
                ActionButton(stringResource(R.string.home_dashboard_view_map), tone = ActionTone.SECONDARY,
                    iconRes = R.drawable.ic_map, modifier = Modifier.fillMaxWidth(), onClick = onOpenMap)
                ActionButton(stringResource(R.string.trip_destination_clear), tone = ActionTone.DESTRUCTIVE,
                    enabled = allowed, onClick = { actions.onTripDestinationChange(null) })
            }
        }
    }
}

@Composable
private fun HomeMapPreview(
    state: CopilotUiState,
    fix: LocationSample?,
    gpsAllowed: Boolean,
    now: Long,
    onOpenMap: () -> Unit
) {
    val description = stringResource(when {
        !state.tripLocationEnabled -> R.string.home_map_empty_gps_off
        !state.tripLocationAvailable -> R.string.home_map_empty_unavailable
        fix == null -> R.string.home_map_empty_wait
        else -> R.string.trip_map_scope
    })
    CockpitListRow(R.drawable.ic_map, stringResource(R.string.trip_map_view_button),
        subtitle = description, onClick = onOpenMap)
    if (fix != null && gpsAllowed) {
        FullScreenTripMap(state.tripMap, now, state.mapOnlineEnabled,
            Modifier.fillMaxWidth().height(Glass.dashboardMapHeight).testTag("home_map_preview"))
    }
}

@Composable
private fun HomeWeatherRow(state: CopilotUiState, onOpen: () -> Unit) {
    val observation = state.weather.usable
    val status = stringResource(when {
        !state.weather.enabled -> R.string.weather_off_status
        observation != null -> conditionLabel(observation.weatherCode)
        else -> weatherStatus(state)
    })
    CockpitListRow(R.drawable.ic_weather, stringResource(R.string.home_dashboard_weather_open),
        subtitle = listOfNotNull(observation?.temperatureCelsius?.let(::formatTemperature), status)
            .joinToString(" · "),
        meta = if (state.weather.old) stringResource(R.string.weather_previous) else null,
        onClick = onOpen)
}

@Composable
private fun HomeMotorcycleRow(state: CopilotUiState, onOpen: () -> Unit) {
    val profile = state.motorcycle.data.profile
    val status = profile?.let {
        listOfNotNull(it.name, it.model.takeIf(String::isNotBlank),
            it.odometerMeters?.let { meters -> formatDistance(meters.toDouble()) }).joinToString(" · ")
    } ?: stringResource(when {
        state.motorcycle.error -> R.string.motorcycle_load_error
        !state.motorcycle.loaded -> R.string.common_loading
        else -> R.string.home_dashboard_moto_empty
    })
    val due = profile?.let {
        state.motorcycle.data.maintenance.count { service ->
            service.isDue(java.time.LocalDate.now(), it.odometerMeters)
        }
    } ?: 0
    CockpitListRow(R.drawable.ic_motorcycle, stringResource(R.string.home_dashboard_moto),
        subtitle = status, meta = if (due > 0) pluralStringResource(R.plurals.home_dashboard_moto_due, due, due)
            else null, onClick = onOpen)
}

@Composable
private fun HomeHistoryRow(state: CopilotUiState, onOpen: () -> Unit) {
    val latest: TripHistoryItemUi? = state.tripHistory.items.firstOrNull()
    val status = when {
        state.tripHistory.failed -> stringResource(R.string.trip_history_error)
        !state.tripHistory.loaded -> stringResource(R.string.trip_history_loading)
        latest == null -> stringResource(R.string.home_dashboard_history_empty)
        else -> "${formatDate(latest.startedAtEpochMs)} · ${formatDistance(latest.distanceMeters)} · ${formatDuration(latest.durationMs)}"
    }
    CockpitListRow(R.drawable.ic_history, stringResource(R.string.home_dashboard_history),
        subtitle = status, onClick = onOpen)
}

internal fun formatDistance(meters: Double): String {
    if (!meters.isFinite() || meters < 0) return "—"
    return if (meters < 1000) "${meters.roundToInt()} m"
    else String.format(Locale.getDefault(), "%.1f km", meters / 1000)
}

internal fun formatDuration(milliseconds: Long): String {
    val totalMinutes = milliseconds.coerceAtLeast(0) / 60_000
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) String.format(Locale.getDefault(), "%d h %02d min", hours, minutes)
    else String.format(Locale.getDefault(), "%d min", minutes)
}

internal fun formatDate(epochMs: Long): String =
    DateTimeFormatter.ofPattern("d MMM · HH:mm", Locale.getDefault())
        .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(epochMs))

private fun formatTemperature(celsius: Double): String = String.format(Locale.getDefault(), "%.0f °C", celsius)
