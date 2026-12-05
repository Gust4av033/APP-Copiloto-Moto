package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gust4av033.appcopilotomoto.*
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.presentation.*
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.glassTextFieldColors

@Composable
fun RoadRouteSummary(routing: RoadRoutingState, now: Long) {
    if (routing.status == RoadRouteStatus.IDLE) return
    SupportingText(stringResource(routing.messageResource(now)))
    routing.validPlan(now)?.let { plan ->
        SupportingText(stringResource(R.string.road_route_estimate, plan.distanceMeters / 1000.0,
            (plan.durationSeconds + 59) / 60))
        SupportingText(stringResource(R.string.road_route_source, plan.mapVersion))
    }
}

@Composable
fun RoadRoutingCard(state: CopilotUiState, actions: CopilotActions) {
    val contentDensity = LocalDensity.current
    var configure by remember { mutableStateOf(false) }
    val routing = state.navigationContext.roadRouting
    val allowed = roadRouteManualAllowed(state.tripActive, state.observedRoute, state.observedRouteAtElapsedMs)
    LaunchedEffect(allowed) { if (!allowed) configure = false }
    SectionCard(stringResource(R.string.road_route_title)) {
        RoadRouteSummary(routing, state.observedRouteAtElapsedMs)
        if (!allowed) SupportingText(stringResource(R.string.road_route_stop_required))
        if (!state.roadRoutingConsented) SupportingText(stringResource(R.string.road_route_consent_required))
        if (state.roadRoutingConfiguration.routeUrl() == null) SupportingText(stringResource(R.string.road_route_unconfigured))
        ActionButton(stringResource(R.string.road_route_calculate), primary = true,
            enabled = allowed && state.tripActive && state.navigationContext.ownDestination != null &&
                state.roadRoutingConsented && state.roadRoutingConfiguration.routeUrl() != null &&
                routing.status != RoadRouteStatus.CALCULATING,
            onClick = actions.onCalculateRoadRoute)
        if (routing.status != RoadRouteStatus.IDLE) ActionButton(stringResource(R.string.road_route_cancel),
            destructive = true, onClick = actions.onCancelRoadRoute)
        ActionButton(stringResource(R.string.road_route_configure), enabled = allowed, onClick = { configure = true })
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
                    Text(stringResource(R.string.road_route_configure), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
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
