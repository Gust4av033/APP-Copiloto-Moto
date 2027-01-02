package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.RoadRoutingState
import com.gust4av033.appcopilotomoto.messageResource
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassMode
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel

@Composable
internal fun MapRoadStatusCard(routing: RoadRoutingState, now: Long, modifier: Modifier = Modifier, compact: Boolean = false) {
    val progress = routing.liveProgress(now)?.value
    val arrival = progress?.arrivalEpochMs
    val minutes = progress?.remainingMinutes
    val meters = progress?.remainingMeters
    GlassPanel(modifier.testTag("map_road_status"), mode = GlassMode.LITE) {
        Column(Modifier.padding(horizontal = Glass.mapStatusHorizontalPadding,
            vertical = Glass.mapStatusVerticalPadding), verticalArrangement = Arrangement.spacedBy(Glass.mapStatusIconGap)) {
            if (arrival != null && minutes != null && meters != null) {
                Text(stringResource(R.string.map_road_arrival, roadArrivalClock(arrival)),
                    style = (if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium)
                        .copy(fontFeatureSettings = "tnum"))
                val distance = if (meters < 1000) stringResource(R.string.map_road_distance_m, meters)
                    else stringResource(R.string.map_road_distance_km, meters / 1000.0)
                Text(stringResource(R.string.map_road_remaining, minutes, distance),
                    style = MaterialTheme.typography.bodySmall)
                progress.nextTurn?.let { turn ->
                    Text(stringResource(R.string.map_road_next_turn, turn.distanceMeters, turn.instruction),
                        style = MaterialTheme.typography.bodySmall, maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            } else {
                Text(stringResource(routing.messageResource(now)), style = MaterialTheme.typography.titleSmall)
                roadEstimateText(routing, now)?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                routing.remainingMs(now)?.let {
                    Text(stringResource(R.string.road_route_ttl_remaining, it / 60_000, it % 60_000 / 1_000),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
