package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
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
import com.gust4av033.appcopilotomoto.distanceMeters
import com.gust4av033.appcopilotomoto.parseCoordinates
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotScreen
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.TripHistoryItemUi
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.components.ActionTone
import com.gust4av033.appcopilotomoto.presentation.components.CockpitListRow
import com.gust4av033.appcopilotomoto.presentation.components.CockpitSectionHeader
import com.gust4av033.appcopilotomoto.presentation.components.EmptyStateCard
import com.gust4av033.appcopilotomoto.presentation.components.FullScreenTripMap
import com.gust4av033.appcopilotomoto.presentation.components.GlassIconButton
import com.gust4av033.appcopilotomoto.presentation.components.HoldToStopButton
import com.gust4av033.appcopilotomoto.presentation.components.IconTile
import com.gust4av033.appcopilotomoto.presentation.components.MapSearchSheet
import com.gust4av033.appcopilotomoto.presentation.components.NoticeTone
import com.gust4av033.appcopilotomoto.presentation.components.QuickLink
import com.gust4av033.appcopilotomoto.presentation.components.StatusPill
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText
import com.gust4av033.appcopilotomoto.presentation.components.conditionLabel
import com.gust4av033.appcopilotomoto.presentation.components.weatherStatus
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
    val audioLabel = when {
        !state.tripActive -> stringResource(R.string.trip_stopped)
        state.listening -> stringResource(R.string.settings_voice_listening)
        state.interactionPhase.name == "SPEAKING" -> stringResource(R.string.settings_voice_speaking)
        else -> stringResource(R.string.settings_voice_ready)
    }
    val manualAllowed = com.gust4av033.appcopilotomoto.roadRouteManualAllowed(
        state.tripActive, state.observedRoute, state.observedRouteAtElapsedMs)

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Glass.dashboardGap)) {
        HomeHero(
            state = state,
            gpsChip = gpsChip,
            audioLabel = audioLabel,
            onStatus = { sheetOpen = true },
            onToggleTrip = actions.onToggleTrip,
            onOpenTrip = { onNavigate(CopilotScreen.TRIP) }
        )

        GlassPanel(modifier = Modifier.fillMaxWidth(), strong = true) {
            Column(Modifier.padding(Glass.panelPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconTile(R.drawable.ic_search)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.home_dashboard_search_title),
                            style = MaterialTheme.typography.titleLarge)
                        SupportingText(stringResource(R.string.home_dashboard_search_hint))
                    }
                }
                ActionButton(stringResource(R.string.home_dashboard_search_action),
                    tone = ActionTone.PRIMARY, iconRes = R.drawable.ic_search,
                    enabled = manualAllowed,
                    disabledReason = stringResource(R.string.map_search_moving),
                    modifier = Modifier.fillMaxWidth().testTag("home_search"),
                    onClick = { searchOpen = true })
            }
        }

        val destination = if (state.tripActive) state.navigationContext.ownDestination
            else state.nextTripTarget ?: state.nextTripDestination?.let { saved ->
                when (saved) {
                    NavigationDestination.HOME -> parseCoordinates(saved.label, state.navigationHomeCoordinates)
                    NavigationDestination.WORK -> parseCoordinates(saved.label, state.navigationWorkCoordinates)
                }
            }
        destination?.let { target ->
            DestinationPreview(target, liveFix, state, actions, manualAllowed,
                onOpenMap = { onNavigate(CopilotScreen.MAP) })
        }

        HomeMapCard(state, fix, gpsAllowed, now, onOpenMap = { onNavigate(CopilotScreen.MAP) })

        val stackedCards = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.5f
        if (stackedCards) {
            HomeWeatherCard(state, Modifier.fillMaxWidth()) { onNavigate(CopilotScreen.WEATHER) }
            HomeMotorcycleCard(state, Modifier.fillMaxWidth()) { onNavigate(CopilotScreen.MOTORCYCLE) }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Glass.dashboardGap)) {
                HomeWeatherCard(state, Modifier.weight(1f).heightIn(min = 196.dp)) {
                    onNavigate(CopilotScreen.WEATHER)
                }
                HomeMotorcycleCard(state, Modifier.weight(1f).heightIn(min = 196.dp)) {
                    onNavigate(CopilotScreen.MOTORCYCLE)
                }
            }
        }

        HomeHistoryCard(state, onOpen = { onNavigate(CopilotScreen.TRIP) })

        CockpitSectionHeader(stringResource(R.string.home_dashboard_quick))
        QuickLink(stringResource(R.string.nav_commands), stringResource(R.string.home_commands_short),
            R.drawable.ic_commands) { onNavigate(CopilotScreen.COMMANDS) }
        QuickLink(stringResource(R.string.nav_settings), stringResource(R.string.settings_subtitle),
            R.drawable.ic_settings) { onNavigate(CopilotScreen.SETTINGS) }
        QuickLink(stringResource(R.string.settings_basic_help), stringResource(R.string.settings_basic_help_hint),
            R.drawable.ic_help) { onNavigate(CopilotScreen.DIAGNOSTICS) }
    }

    if (searchOpen && manualAllowed) {
        MapSearchSheet(
            consented = state.placeSearchConsented,
            endpoint = state.placeSearchEndpoint,
            search = state.placeSearch,
            manualAllowed = manualAllowed,
            homeTarget = parseCoordinates(state.navigationHomeAddress.ifBlank { NavigationDestination.HOME.label },
                state.navigationHomeCoordinates),
            workTarget = parseCoordinates(state.navigationWorkAddress.ifBlank { NavigationDestination.WORK.label },
                state.navigationWorkCoordinates),
            recents = state.placeSearchRecents,
            reference = liveFix?.let { TargetDestination("", it.latitude, it.longitude) },
            onDismiss = { searchOpen = false },
            onSearch = actions.onPlaceSearch,
            onCancel = actions.onPlaceSearchCancel,
            onConfiguration = actions.onPlaceSearchConfiguration,
            onUseAsDestination = { target ->
                actions.onUseAsDestination(target)
                searchOpen = false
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
                Modifier.fillMaxWidth().padding(horizontal = Glass.screenPadding, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.home_map_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() })
                SupportingText(stringResource(R.string.home_map_sheet_hint))
                SupportingText(stringResource(gpsChip))
                SupportingText(stringResource(if (state.tripActive) R.string.home_map_chip_session_active
                    else R.string.home_map_chip_session_stopped))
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
private fun HomeHero(
    state: CopilotUiState,
    gpsChip: Int,
    audioLabel: String,
    onStatus: () -> Unit,
    onToggleTrip: () -> Unit,
    onOpenTrip: () -> Unit
) {
    GlassPanel(modifier = Modifier.fillMaxWidth().testTag("home_map_status"), strong = true) {
        Column(Modifier.padding(Glass.panelPadding), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(R.drawable.ic_motorcycle)
                Text(stringResource(R.string.home_copilot), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                GlassIconButton(R.drawable.ic_settings, stringResource(R.string.home_map_sheet_open),
                    onClick = onStatus)
            }
            Text(stringResource(if (state.tripActive) R.string.home_dashboard_active
                else R.string.home_dashboard_ready), style = MaterialTheme.typography.headlineSmall)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(stringResource(gpsChip), tone = when {
                    !state.tripLocationEnabled || !state.tripLocationAvailable -> NoticeTone.WARNING
                    state.tripMap.currentFix(state.observedRouteAtElapsedMs) != null -> NoticeTone.SUCCESS
                    else -> NoticeTone.INFO
                })
                StatusPill(stringResource(if (state.tripActive) R.string.home_map_chip_session_active
                    else R.string.home_map_chip_session_stopped),
                    tone = if (state.tripActive) NoticeTone.SUCCESS else NoticeTone.INFO)
            }
            Text(stringResource(R.string.home_map_chip_audio, audioLabel),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (state.tripActive) {
                ActionButton(stringResource(R.string.home_dashboard_trip_open),
                    tone = ActionTone.SECONDARY, iconRes = R.drawable.ic_trip,
                    modifier = Modifier.fillMaxWidth(), onClick = onOpenTrip)
                HoldToStopButton(onStop = onToggleTrip)
            } else {
                ActionButton(stringResource(R.string.trip_start), tone = ActionTone.PRIMARY,
                    iconRes = R.drawable.ic_play, enabled = state.canStartTrip,
                    disabledReason = stringResource(R.string.devices_selection_lost),
                    modifier = Modifier.fillMaxWidth(), onClick = onToggleTrip)
            }
        }
    }
}

@Composable
private fun DestinationPreview(
    target: TargetDestination,
    fix: LocationSample?,
    state: CopilotUiState,
    actions: CopilotActions,
    allowed: Boolean,
    onOpenMap: () -> Unit
) {
    val distance = fix?.let { distanceMeters(it.latitude, it.longitude, target.latitude, target.longitude) }
    GlassPanel(modifier = Modifier.fillMaxWidth(), strong = true) {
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
            SupportingText(stringResource(if (state.tripActive) R.string.trip_destination_scope
                else R.string.home_dashboard_destination_hint))
            SupportingText(if (distance != null && distance.isFinite())
                stringResource(R.string.home_dashboard_destination_linear, formatDistance(distance))
            else stringResource(R.string.map_search_distance_unknown))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(stringResource(R.string.home_dashboard_view_map), tone = ActionTone.SECONDARY,
                    iconRes = R.drawable.ic_map, modifier = Modifier.fillMaxWidth(), onClick = onOpenMap)
                if (!state.tripActive) ActionButton(stringResource(R.string.trip_start),
                    tone = ActionTone.PRIMARY, iconRes = R.drawable.ic_play,
                    enabled = allowed && state.canStartTrip,
                    modifier = Modifier.fillMaxWidth(), onClick = actions.onToggleTrip)
                ActionButton(stringResource(R.string.trip_destination_clear), tone = ActionTone.DESTRUCTIVE,
                    enabled = allowed, onClick = { actions.onTripDestinationChange(null) })
            }
        }
    }
}

@Composable
private fun HomeMapCard(
    state: CopilotUiState,
    fix: LocationSample?,
    gpsAllowed: Boolean,
    now: Long,
    onOpenMap: () -> Unit
) {
    GlassPanel(modifier = Modifier.fillMaxWidth(), strong = true) {
        Column(Modifier.padding(Glass.panelPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(R.drawable.ic_map)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.nav_map), style = MaterialTheme.typography.titleMedium)
                    SupportingText(stringResource(R.string.trip_map_scope))
                }
            }
            Box(Modifier.fillMaxWidth().height(Glass.dashboardMapHeight)
                .testTag("home_map_preview")) {
                if (fix != null && gpsAllowed) {
                    FullScreenTripMap(state.tripMap, now, state.mapOnlineEnabled, Modifier.fillMaxWidth().height(Glass.dashboardMapHeight))
                } else {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(
                            if (!state.tripLocationEnabled) R.string.home_map_empty_gps_off
                            else if (!state.tripLocationAvailable) R.string.home_map_empty_unavailable
                            else R.string.home_map_empty_wait
                        ), style = MaterialTheme.typography.bodyLarge)
                        SupportingText(stringResource(R.string.trip_map_start_to_locate))
                    }
                }
            }
            ActionButton(stringResource(R.string.trip_map_view_button), tone = ActionTone.SECONDARY,
                iconRes = R.drawable.ic_map, modifier = Modifier.fillMaxWidth(), onClick = onOpenMap)
        }
    }
}

@Composable
private fun HomeWeatherCard(state: CopilotUiState, modifier: Modifier, onOpen: () -> Unit) {
    val observation = state.weather.usable
    GlassPanel(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(Glass.panelPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconTile(R.drawable.ic_weather)
                Text(stringResource(R.string.weather_title), style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f))
            }
            if (observation != null) {
                Text(formatTemperature(observation.temperatureCelsius),
                    style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(conditionLabel(observation.weatherCode)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                if (state.weather.old) SupportingText(stringResource(R.string.weather_previous))
            } else {
                Text(stringResource(if (!state.weather.enabled) R.string.weather_off_status
                    else weatherStatus(state)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ActionButton(stringResource(R.string.home_dashboard_weather_open),
                tone = ActionTone.TERTIARY, modifier = Modifier.fillMaxWidth(), onClick = onOpen)
        }
    }
}

@Composable
private fun HomeMotorcycleCard(state: CopilotUiState, modifier: Modifier, onOpen: () -> Unit) {
    val profile = state.motorcycle.data.profile
    GlassPanel(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(Glass.panelPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconTile(R.drawable.ic_motorcycle)
                Text(stringResource(R.string.home_dashboard_moto), style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f))
            }
            if (profile == null) {
                Text(stringResource(when {
                    state.motorcycle.error -> R.string.motorcycle_load_error
                    !state.motorcycle.loaded -> R.string.common_loading
                    else -> R.string.home_dashboard_moto_empty
                }),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(profile.name, style = MaterialTheme.typography.titleSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                profile.model.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                profile.odometerMeters?.let {
                    Text(formatDistance(it.toDouble()), style = MaterialTheme.typography.titleMedium)
                }
                val due = state.motorcycle.data.maintenance.count {
                    it.isDue(java.time.LocalDate.now(), profile.odometerMeters)
                }
                if (due > 0) Text(pluralStringResource(R.plurals.home_dashboard_moto_due, due, due),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary)
            }
            ActionButton(stringResource(R.string.home_dashboard_moto_open),
                tone = ActionTone.TERTIARY, modifier = Modifier.fillMaxWidth(), onClick = onOpen)
        }
    }
}

@Composable
private fun HomeHistoryCard(state: CopilotUiState, onOpen: () -> Unit) {
    val latest: TripHistoryItemUi? = state.tripHistory.items.firstOrNull()
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Glass.panelPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(R.drawable.ic_history)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.home_dashboard_history),
                        style = MaterialTheme.typography.titleMedium)
                    SupportingText(when {
                        !state.tripHistory.loaded && !state.tripHistory.failed ->
                            stringResource(R.string.trip_history_loading)
                        state.tripHistory.failed -> stringResource(R.string.trip_history_error)
                        latest != null -> pluralStringResource(R.plurals.trip_history_count,
                            state.tripHistory.items.size, state.tripHistory.items.size)
                        else -> stringResource(R.string.home_dashboard_history_empty)
                    })
                }
            }
            if (latest != null) {
                Text(formatDate(latest.startedAtEpochMs), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${formatDistance(latest.distanceMeters)} · ${formatDuration(latest.durationMs)}",
                    style = MaterialTheme.typography.titleLarge)
            }
            ActionButton(stringResource(R.string.home_dashboard_history_open),
                tone = ActionTone.SECONDARY, iconRes = R.drawable.ic_history,
                modifier = Modifier.fillMaxWidth(), onClick = onOpen)
        }
    }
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

private fun formatTemperature(celsius: Double?): String =
    if (celsius == null) "—" else String.format(Locale.getDefault(), "%.0f °C", celsius)
