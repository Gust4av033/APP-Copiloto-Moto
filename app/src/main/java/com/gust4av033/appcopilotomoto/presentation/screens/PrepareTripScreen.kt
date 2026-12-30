package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.FavoriteDestinations
import com.gust4av033.appcopilotomoto.LocalValhallaRoadRouteEngine
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.RoadRoutePlan
import com.gust4av033.appcopilotomoto.RoadRouteStatus
import com.gust4av033.appcopilotomoto.TargetDestination
import com.gust4av033.appcopilotomoto.WeatherArea
import com.gust4av033.appcopilotomoto.distanceMeters
import com.gust4av033.appcopilotomoto.messageResource
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotScreen
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.components.ActionTone
import com.gust4av033.appcopilotomoto.presentation.components.EmptyStateCard
import com.gust4av033.appcopilotomoto.presentation.components.FullScreenTripMap
import com.gust4av033.appcopilotomoto.presentation.components.IconTile
import com.gust4av033.appcopilotomoto.presentation.components.InlineNotice
import com.gust4av033.appcopilotomoto.presentation.components.LocalTripMapActive
import com.gust4av033.appcopilotomoto.presentation.components.LocalOwnRoadRoute
import com.gust4av033.appcopilotomoto.presentation.components.LocalTripMapBottomInset
import com.gust4av033.appcopilotomoto.presentation.components.LocalTripMapCameraInsets
import com.gust4av033.appcopilotomoto.presentation.components.LocalTripMapControls
import com.gust4av033.appcopilotomoto.presentation.components.LocalTripMapDestination
import com.gust4av033.appcopilotomoto.presentation.components.LocalTripMapFocusDestination
import com.gust4av033.appcopilotomoto.presentation.components.LocalTripMapTopInset
import com.gust4av033.appcopilotomoto.presentation.components.NoticeTone
import com.gust4av033.appcopilotomoto.presentation.components.SectionCard
import com.gust4av033.appcopilotomoto.presentation.components.StatusPill
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText
import com.gust4av033.appcopilotomoto.presentation.components.conditionLabel
import com.gust4av033.appcopilotomoto.presentation.components.canCalculateRoadRoute
import com.gust4av033.appcopilotomoto.presentation.components.roadEngineAvailable
import com.gust4av033.appcopilotomoto.presentation.components.weatherStatus
import com.gust4av033.appcopilotomoto.presentation.preparedDestination
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel
import java.util.Locale

/**
 * Revisión previa del destino real elegido. No inicia sesión, no pide GPS, no
 * calcula ruta y no inventa autonomía: solo reúne los datos disponibles.
 */
fun LazyListScope.PrepareTripScreen(
    state: CopilotUiState,
    actions: CopilotActions,
    onNavigate: (CopilotScreen) -> Unit
) {
    item(key = "prepare_trip") {
        PrepareTripBody(state, actions, onNavigate)
    }
}

@Composable
private fun PrepareTripBody(
    state: CopilotUiState,
    actions: CopilotActions,
    onNavigate: (CopilotScreen) -> Unit
) {
    val target = state.preparedDestination()
    if (target == null) {
        EmptyStateCard(
            iconRes = R.drawable.ic_trip,
            title = stringResource(R.string.prepare_empty_title),
            body = stringResource(R.string.prepare_empty_body),
            actionLabel = stringResource(R.string.prepare_empty_action),
            onAction = { onNavigate(CopilotScreen.HOME) },
            modifier = Modifier.testTag("prepare_trip_empty")
        )
        return
    }

    val now = state.observedRouteAtElapsedMs
    val gpsAllowed = state.tripLocationEnabled && state.tripLocationAvailable
    val liveFix = state.tripMap.currentFix(now).takeIf { gpsAllowed }
    val distance = liveFix?.let {
        distanceMeters(it.latitude, it.longitude, target.latitude, target.longitude)
    }
    val activeDestination = state.tripActive &&
        state.navigationContext.ownDestination == target
    val favorite = FavoriteDestinations.contains(state.placeSearchFavorites, target)
    val routing = state.navigationContext.roadRouting
    val plan = routing.validPlan(now)?.takeIf { activeDestination && it.destination == target }
    val routeMessage = if (activeDestination && plan == null && routing.status != RoadRouteStatus.IDLE)
        routing.messageResource(now) else null

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Glass.dashboardGap)) {
        DestinationHero(
            target = target,
            active = state.tripActive,
            favorite = favorite,
            navigationAvailable = state.navigationAvailable,
            navigationProvider = state.navigationProvider.label,
            localRouteAvailable = state.roadEngineAvailable(),
            distance = distance,
            distanceAvailable = liveFix != null,
            gpsAllowed = gpsAllowed,
            actions = actions
        )
        RouteSection(
            planDistanceMeters = plan?.distanceMeters?.toDouble(),
            planDurationSeconds = plan?.durationSeconds?.toLong(),
            mapVersion = plan?.mapVersion,
            localPlan = plan?.engineId == LocalValhallaRoadRouteEngine.ENGINE_ID,
            routeMessageRes = routeMessage,
            active = activeDestination,
            canStartTrip = !state.tripActive && state.roadEngineAvailable(),
            onStartTrip = actions.onToggleTrip,
            canCalculate = state.canCalculateRoadRoute(),
            engineAvailable = activeDestination && state.roadEngineAvailable(),
            calculating = activeDestination && routing.status == RoadRouteStatus.CALCULATING,
            onCalculate = actions.onCalculateRoadRoute,
            onCancel = actions.onCancelRoadRoute,
            onOpenMap = { onNavigate(CopilotScreen.MAP) }
        )
        MapPreview(target = target, state = state, now = now, plan = plan)
        Box(Modifier.fillMaxWidth().testTag("prepare_trip_weather")) {
            WeatherSection(state = state, actions = actions, onOpenWeather = {
                onNavigate(CopilotScreen.WEATHER)
            })
        }
        val rainWarning = state.weather.let { weather ->
            weather.area == WeatherArea.DESTINATION && weather.usable?.hourly?.any { hour ->
                hour.epochMs in weather.nowEpochMs..(weather.nowEpochMs + 3_600_000) &&
                    (hour.rainProbability ?: 0) >= Glass.mapRainWarningPercent
            } == true
        }
        if (rainWarning) {
            InlineNotice(stringResource(R.string.map_rain_warning), NoticeTone.WARNING,
                Modifier.testTag("prepare_trip_warnings"))
        }
        ActionButton(
            label = stringResource(R.string.prepare_open_map),
            tone = ActionTone.SECONDARY,
            iconRes = R.drawable.ic_map,
            modifier = Modifier.fillMaxWidth().testTag("prepare_trip_open_map"),
            onClick = { onNavigate(CopilotScreen.MAP) }
        )
        SupportingText(stringResource(R.string.prepare_destination_scope))
    }
}

@Composable
private fun DestinationHero(
    target: TargetDestination,
    active: Boolean,
    favorite: Boolean,
    navigationAvailable: Boolean,
    navigationProvider: String,
    localRouteAvailable: Boolean,
    distance: Double?,
    distanceAvailable: Boolean,
    gpsAllowed: Boolean,
    actions: CopilotActions
) {
    GlassPanel(modifier = Modifier.fillMaxWidth().testTag("prepare_trip_destination"), strong = true) {
        Column(Modifier.padding(Glass.panelPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(R.drawable.ic_map_pin)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(if (active) R.string.prepare_destination_active
                        else R.string.prepare_destination_next),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary)
                    Text(target.label, style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics { heading() },
                        maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                if (active) StatusPill(stringResource(R.string.trip_active), NoticeTone.SUCCESS,
                    Modifier.testTag("prepare_trip_active"))
            }
            SupportingText(stringResource(R.string.prepare_destination_coordinates,
                String.format(Locale.US, "%.5f, %.5f", target.latitude, target.longitude)))
            HorizontalDivider()
            Text(stringResource(R.string.home_dashboard_destination_linear,
                distance?.takeIf { it.isFinite() }?.let(::formatDistance) ?: "—"),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("prepare_trip_distance"))
            SupportingText(when {
                !gpsAllowed -> stringResource(R.string.prepare_distance_gps_off)
                !distanceAvailable -> stringResource(R.string.prepare_distance_no_fix)
                else -> stringResource(R.string.prepare_distance_scope)
            })
            HorizontalDivider()
            ActionButton(
                label = stringResource(R.string.prepare_external_open, navigationProvider),
                tone = if (localRouteAvailable) ActionTone.SECONDARY else ActionTone.PRIMARY,
                iconRes = R.drawable.ic_link,
                enabled = navigationAvailable,
                disabledReason = stringResource(R.string.prepare_external_missing, navigationProvider),
                modifier = Modifier.fillMaxWidth().testTag("prepare_trip_external"),
                onClick = { actions.onOpenExternalDestination(target) }
            )
            if (!navigationAvailable) {
                SupportingText(stringResource(R.string.prepare_external_missing, navigationProvider))
            }
            ActionButton(
                label = stringResource(if (favorite) R.string.prepare_favorite_remove
                    else R.string.prepare_favorite_save),
                tone = ActionTone.SECONDARY,
                iconRes = R.drawable.ic_star,
                modifier = Modifier.fillMaxWidth().testTag("prepare_trip_favorite"),
                onClick = { actions.onToggleFavorite(target) }
            )
            if (favorite) SupportingText(stringResource(R.string.prepare_favorite_saved))
            ActionButton(
                label = stringResource(R.string.prepare_share),
                tone = ActionTone.SECONDARY,
                iconRes = R.drawable.ic_share,
                modifier = Modifier.fillMaxWidth().testTag("prepare_trip_share"),
                onClick = { actions.onShareDestination(target) }
            )
            SupportingText(stringResource(R.string.prepare_favorite_hint))
        }
    }
}

@Composable
private fun MapPreview(target: TargetDestination, state: CopilotUiState, now: Long, plan: RoadRoutePlan?) {
    GlassPanel(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(Glass.cardRadius)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val description = stringResource(R.string.prepare_map_description,
                target.label.ifBlank { stringResource(R.string.map_point_label) })
            Box(Modifier.fillMaxWidth().height(Glass.prepareMapHeight)
                .clip(RoundedCornerShape(Glass.cardRadius))
                .testTag("prepare_trip_map")
                .semantics { contentDescription = description }) {
                CompositionLocalProvider(
                    LocalTripMapDestination provides target,
                    LocalOwnRoadRoute provides plan,
                    LocalTripMapFocusDestination provides true,
                    LocalTripMapControls provides false,
                    com.gust4av033.appcopilotomoto.presentation.components.LocalTripMapCaptureGestures provides true,
                    LocalTripMapActive provides false,
                    LocalTripMapBottomInset provides 0.dp,
                    LocalTripMapTopInset provides 0.dp,
                    LocalTripMapCameraInsets provides PaddingValues(0.dp)
                ) {
                    FullScreenTripMap(state.tripMap, now, state.mapOnlineEnabled, Modifier.fillMaxSize())
                }
            }
            Column(Modifier.padding(horizontal = Glass.panelPadding, vertical = 8.dp)) {
                SupportingText(stringResource(R.string.prepare_map_scope))
            }
        }
    }
}

@Composable
private fun RouteSection(
    planDistanceMeters: Double?,
    planDurationSeconds: Long?,
    mapVersion: String?,
    localPlan: Boolean,
    routeMessageRes: Int?,
    active: Boolean,
    canStartTrip: Boolean,
    onStartTrip: () -> Unit,
    canCalculate: Boolean,
    engineAvailable: Boolean,
    calculating: Boolean,
    onCalculate: () -> Unit,
    onCancel: () -> Unit,
    onOpenMap: () -> Unit
) {
    SectionCard(stringResource(R.string.prepare_route_title)) {
        if (planDistanceMeters != null && planDurationSeconds != null) {
            SupportingText(stringResource(R.string.road_route_estimate,
                planDistanceMeters / 1000.0, (planDurationSeconds + 59) / 60))
            mapVersion?.takeIf { it.isNotBlank() }?.let {
                SupportingText(stringResource(if (localPlan) R.string.road_route_local_source
                    else R.string.road_route_source, it))
            }
            ActionButton(stringResource(R.string.prepare_route_open_map),
                tone = ActionTone.SECONDARY, iconRes = R.drawable.ic_map,
                onClick = onOpenMap)
        } else {
            SupportingText(stringResource(R.string.prepare_route_none))
            when {
                routeMessageRes != null -> SupportingText(stringResource(routeMessageRes))
                !active -> SupportingText(stringResource(R.string.prepare_route_session_required))
                else -> SupportingText(stringResource(R.string.prepare_route_pending))
            }
        }
        if (calculating) {
            ActionButton(stringResource(R.string.road_route_cancel_calculation), destructive = true,
                onClick = onCancel)
        } else if (engineAvailable && planDistanceMeters == null) {
            ActionButton(stringResource(R.string.road_route_calculate), primary = true,
                enabled = canCalculate, onClick = onCalculate)
            if (!canCalculate) SupportingText(stringResource(R.string.road_route_stop_required))
        } else if (canStartTrip) {
            ActionButton(stringResource(R.string.prepare_route_start_trip), primary = true,
                onClick = onStartTrip)
        }
        SupportingText(stringResource(R.string.prepare_route_scope))
        SupportingText(stringResource(R.string.prepare_autonomy_note))
    }
}

@Composable
private fun WeatherSection(
    state: CopilotUiState,
    actions: CopilotActions,
    onOpenWeather: () -> Unit
) {
    val weather = state.weather
    val observation = weather.usable
    SectionCard(stringResource(R.string.prepare_weather_title)) {
        if (!weather.enabled) {
            SupportingText(stringResource(R.string.weather_off_status))
            SupportingText(stringResource(R.string.weather_off_hint))
        } else if (weather.area != WeatherArea.DESTINATION) {
            SupportingText(stringResource(R.string.prepare_weather_here))
            ActionButton(stringResource(R.string.prepare_weather_destination_action),
                tone = ActionTone.SECONDARY, iconRes = R.drawable.ic_weather,
                onClick = { actions.onWeatherArea(WeatherArea.DESTINATION) })
        } else if (observation != null) {
            Text(formatTemperature(observation.temperatureCelsius),
                style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(conditionLabel(observation.weatherCode)))
            observation.windKmh?.let {
                SupportingText(stringResource(R.string.weather_wind,
                    String.format(Locale.getDefault(), "%.0f", it)))
            }
            if (weather.old) SupportingText(stringResource(R.string.weather_previous))
            if (weather.failed) SupportingText(stringResource(R.string.weather_update_failed))
            ActionButton(stringResource(R.string.prepare_weather_refresh),
                enabled = weather.hasTarget && !weather.loading && weather.refreshAvailable,
                onClick = actions.onRefreshWeather)
        } else {
            SupportingText(stringResource(weatherStatus(state)))
            ActionButton(stringResource(R.string.prepare_weather_refresh),
                enabled = weather.hasTarget && !weather.loading && weather.refreshAvailable,
                onClick = actions.onRefreshWeather)
        }
        SupportingText(stringResource(R.string.prepare_weather_scope))
        ActionButton(stringResource(R.string.prepare_weather_open),
            tone = ActionTone.SECONDARY, iconRes = R.drawable.ic_weather,
            onClick = onOpenWeather)
    }
}

private fun formatTemperature(celsius: Double?): String =
    if (celsius == null) "—" else String.format(Locale.getDefault(), "%.0f °C", celsius)
