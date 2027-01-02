package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gust4av033.appcopilotomoto.*
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.presentation.*
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.glassTextFieldColors

internal fun CopilotUiState.roadEngineAvailable(): Boolean =
    if (roadRoutingConsented) roadRoutingConfiguration.routeUrl() != null else roadRoutingLocalAvailable

internal fun CopilotUiState.canCalculateRoadRoute(): Boolean =
    tripActive && navigationContext.ownDestination != null && roadEngineAvailable() &&
        navigationContext.roadRouting.status != RoadRouteStatus.CALCULATING &&
        roadRouteManualAllowed(tripActive, observedRoute, observedRouteAtElapsedMs)

@Composable
fun RoadRouteSummary(routing: RoadRoutingState, now: Long) {
    if (routing.status == RoadRouteStatus.IDLE) return
    SupportingText(stringResource(routing.messageResource(now)))
    val plan = routing.validPlan(now)
    plan?.let {
        roadEstimateText(routing, now)?.let { estimate -> SupportingText(estimate) }
        SupportingText(stringResource(
            if (it.engineId == LocalValhallaRoadRouteEngine.ENGINE_ID) R.string.road_route_local_source
            else R.string.road_route_source, it.mapVersion
        ))
    }
    routing.liveProgress(now)?.value?.nextTurn?.let { turn ->
        SupportingText(stringResource(R.string.map_road_next_turn, turn.distanceMeters, turn.instruction))
    }
    val remaining = routing.remainingMs(now)
    if (plan != null && remaining != null) {
        val minutes = remaining / 60_000
        val seconds = (remaining % 60_000) / 1_000
        SupportingText(stringResource(R.string.road_route_ttl_remaining, minutes, seconds))
    }
}

@Composable
internal fun roadArrivalClock(epochMs: Long): String =
    android.text.format.DateFormat.getTimeFormat(LocalContext.current).format(java.util.Date(epochMs))

@Composable
internal fun roadEstimateText(routing: RoadRoutingState, now: Long): String? {
    val plan = routing.validPlan(now) ?: return null
    val live = routing.liveProgress(now)?.value
    val clock = live?.arrivalEpochMs
    val distance = live?.remainingMeters
    val minutes = live?.remainingMinutes
    if (clock != null && distance != null && minutes != null) {
        val time = roadArrivalClock(clock)
        return stringResource(R.string.road_route_live_eta, distance / 1000.0, minutes, time)
    }
    if (routing.local && (routing.progress != null || routing.status != RoadRouteStatus.READY ||
            plan.observation().freshness(now) == Freshness.EXPIRED)) return null
    return stringResource(if (routing.local) R.string.road_route_initial_estimate else R.string.road_route_estimate,
        plan.distanceMeters / 1000.0, (plan.durationSeconds + 59) / 60)
}

@Composable
fun RoadRoutingCard(state: CopilotUiState, actions: CopilotActions) {
    val contentDensity = LocalDensity.current
    var configure by remember { mutableStateOf(false) }
    val routing = state.navigationContext.roadRouting
    val now = state.observedRouteAtElapsedMs
    val plan = routing.validPlan(now)
    val expired = routing.expired(now)
    val allowed = roadRouteManualAllowed(state.tripActive, state.observedRoute, now)
    val engineAvailable = state.roadEngineAvailable()
    LaunchedEffect(allowed) { if (!allowed) configure = false }
    SectionCard(stringResource(R.string.road_route_title)) {
        RoadRouteSummary(routing, now)
        if (!allowed) SupportingText(stringResource(R.string.road_route_stop_required))
        SupportingText(stringResource(when {
            !engineAvailable -> R.string.road_route_unconfigured
            state.roadRoutingConsented -> R.string.road_route_remote_enabled
            else -> R.string.road_route_local_available
        }))
        if (!state.tripActive || state.navigationContext.ownDestination == null)
            SupportingText(stringResource(R.string.road_route_requirements))
        ActionButton(
            label = stringResource(if (plan != null || expired) R.string.road_route_recalculate
                else R.string.road_route_calculate),
            primary = true,
            enabled = state.canCalculateRoadRoute(),
            onClick = actions.onCalculateRoadRoute
        )
        when {
            routing.status == RoadRouteStatus.CALCULATING -> ActionButton(
                stringResource(R.string.road_route_cancel_calculation), destructive = true,
                onClick = actions.onCancelRoadRoute)
            plan != null || expired -> ActionButton(
                stringResource(R.string.road_route_delete), destructive = true,
                onClick = actions.onCancelRoadRoute)
            routing.status == RoadRouteStatus.ERROR -> ActionButton(
                stringResource(R.string.road_route_dismiss), destructive = true,
                onClick = actions.onCancelRoadRoute)
        }
        ActionButton(stringResource(if (state.roadRoutingLocalAvailable) R.string.road_route_configure_remote
            else R.string.road_route_configure), enabled = allowed, onClick = { configure = true })
        SupportingText(stringResource(R.string.road_route_scope))
    }
    if (configure && allowed) {
        var endpoint by remember { mutableStateOf(state.roadRoutingConfiguration.endpoint) }
        var graph by remember { mutableStateOf(state.roadRoutingConfiguration.mapVersion) }
        var beta by remember { mutableStateOf(state.roadRoutingConfiguration.motorcycleBetaAccepted) }
        var consent by remember { mutableStateOf(state.roadRoutingConsented) }
        val config = ValhallaConfiguration(endpoint.trim(), graph.trim(), beta)
        Dialog(onDismissRequest = { configure = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            CompositionLocalProvider(LocalDensity provides contentDensity) {
            Surface(Modifier.widthIn(max = Glass.roadDialogMaxWidth).fillMaxWidth()
                .padding(Glass.mapScreenInset).fillMaxHeight(Glass.roadDialogHeightFraction),
                shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(Glass.mapScreenInset), verticalArrangement = Arrangement.spacedBy(Glass.mapDetailsGap)) {
                Row(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.road_route_configure_remote), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    GlassIconButton(R.drawable.ic_arrow_back, stringResource(R.string.ride_done), onClick = { configure = false })
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).testTag("road_route_configuration"),
                    verticalArrangement = Arrangement.spacedBy(Glass.mapDetailsGap)) {
                    SupportingText(stringResource(R.string.road_route_disclosure))
                    OutlinedTextField(endpoint, { endpoint = it; consent = false }, singleLine = true,
                        label = { Text(stringResource(R.string.road_route_endpoint)) }, colors = glassTextFieldColors())
                    OutlinedTextField(graph, { graph = it; consent = false }, singleLine = true,
                        label = { Text(stringResource(R.string.road_route_graph)) }, colors = glassTextFieldColors())
                    ToggleSettingRow(stringResource(R.string.road_route_beta), beta, onCheckedChange = { beta = it })
                    ToggleSettingRow(stringResource(R.string.road_route_consent), consent, onCheckedChange = { consent = it })
                    if (consent && config.routeUrl() == null) SupportingText(stringResource(R.string.road_route_config_invalid))
                }
                ActionButton(stringResource(R.string.road_route_save), enabled = !consent || config.routeUrl() != null,
                    primary = true, onClick = { actions.onRoadRoutingConfiguration(config, consent); configure = false })
            }
            }
            }
        }
    }
}
