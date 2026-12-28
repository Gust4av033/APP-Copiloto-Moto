package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.TripMapSession
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.SettingsSection
import com.gust4av033.appcopilotomoto.presentation.components.SettingsMenuRow
import com.gust4av033.appcopilotomoto.presentation.components.NavigationCard
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.VoiceRouteUi
import com.gust4av033.appcopilotomoto.presentation.components.JourneyHero
import com.gust4av033.appcopilotomoto.presentation.components.QuickLink
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.components.ActionTone
import com.gust4av033.appcopilotomoto.presentation.components.ActivationSummary
import com.gust4av033.appcopilotomoto.presentation.components.AudioLevels
import com.gust4av033.appcopilotomoto.presentation.components.ConfirmActionDialog
import com.gust4av033.appcopilotomoto.presentation.components.EmptyStateCard
import com.gust4av033.appcopilotomoto.presentation.components.GlassIconButton
import com.gust4av033.appcopilotomoto.presentation.components.InlineNotice
import com.gust4av033.appcopilotomoto.presentation.components.LoadingBlock
import com.gust4av033.appcopilotomoto.presentation.components.NoticeTone
import com.gust4av033.appcopilotomoto.presentation.components.StatusPill
import com.gust4av033.appcopilotomoto.presentation.components.DiagnosticsReportCard
import com.gust4av033.appcopilotomoto.presentation.components.CommandInterpretation
import com.gust4av033.appcopilotomoto.presentation.components.PendingAppCard
import com.gust4av033.appcopilotomoto.presentation.components.MusicPlayerCard
import com.gust4av033.appcopilotomoto.presentation.components.HeadsetButtonProbeCard
import com.gust4av033.appcopilotomoto.presentation.components.AudioDevicesCard
import com.gust4av033.appcopilotomoto.presentation.components.ChoiceGroup
import com.gust4av033.appcopilotomoto.presentation.components.IntegrationsCard
import com.gust4av033.appcopilotomoto.presentation.components.ExpandableSectionCard
import com.gust4av033.appcopilotomoto.presentation.components.SectionCard
import com.gust4av033.appcopilotomoto.presentation.components.SessionStatus
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText
import com.gust4av033.appcopilotomoto.presentation.components.ToggleSettingRow
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel
import java.util.Locale

fun LazyListScope.TripScreen(
    state: CopilotUiState,
    actions: CopilotActions,
    onOpenCommands: () -> Unit,
    onOpenTests: () -> Unit,
    onViewMap: () -> Unit
) {
    item(key = "TripScreen_0") {
        JourneyHero(state, tripScreen = true, onPrimary = actions.onToggleTrip,
            onCommand = actions.onManualTripCommand)
    }
    item(key = "trip_last_trip_summary") {
        LastTripSummary(state.tripMap, state.observedRouteAtElapsedMs, state.tripActive, onViewMap)
    }
    if (!state.tripActive) item(key = "trip_history") {
        TripHistoryCard(state, actions)
    }
    if (state.tripActive && state.buttonMode && !state.canRequestTripCommand) item(key = "waiting") {
        SupportingText(stringResource(R.string.trip_wait_ready))
    }
    if (state.tripActive && state.greetingWarning.isNotBlank()) item(key = "greeting_warning") {
        SectionCard(stringResource(R.string.trip_greeting_title)) { SupportingText(state.greetingWarning) }
    }
    if (state.tripActive) item(key = "trip_music_player") {
        SectionCard(stringResource(R.string.trip_music_player_title)) {
            val selected = state.currentTripMusicPlayer
            if (selected == null) SupportingText(state.currentTripMusicMessage.ifBlank {
                stringResource(R.string.trip_music_player_unknown) })
            else SupportingText(stringResource(R.string.trip_music_player_value, selected.player.label,
                stringResource(when (selected.origin) {
                    com.gust4av033.appcopilotomoto.MusicPlayerOrigin.EXPLICIT -> R.string.trip_music_origin_explicit
                    com.gust4av033.appcopilotomoto.MusicPlayerOrigin.TRIP -> R.string.trip_music_origin_trip
                    com.gust4av033.appcopilotomoto.MusicPlayerOrigin.PLAYING_SESSION -> R.string.trip_music_origin_playing
                    com.gust4av033.appcopilotomoto.MusicPlayerOrigin.SETTINGS -> R.string.trip_music_origin_settings
                    com.gust4av033.appcopilotomoto.MusicPlayerOrigin.AUTOMATIC -> R.string.trip_music_origin_auto
                })))
        }
    }
    if (state.pendingAppName != null) item(key = "TripScreen_2") {
        PendingAppCard(state, actions)
    }
    if (state.standaloneListening) item("standalone_command") {
        SectionCard(stringResource(R.string.settings_short_command)) {
            SupportingText(stringResource(R.string.settings_short_command_hint))
            ActionButton(stringResource(R.string.listen_cancel), destructive = true,
                iconRes = R.drawable.ic_stop, onClick = actions.onCancelStandaloneCommand)
        }
    }
    if (!state.tripActive && state.lastTestCommand != null) item("standalone_result") {
        SectionCard(stringResource(R.string.trip_last_result)) { CommandInterpretation(state.lastTestCommand) }
    }
    if (state.buttonMode && state.tripButtonBinding != "NONE" && !state.mediaAccessGranted) item("trip_button_permission") { MediaAccessCard(state, actions) }
    item(key = "TripScreen_3") {
        SectionCard(stringResource(R.string.trip_last_result)) {
            state.lastTripCommand?.let {
                SupportingText(stringResource(R.string.command_interpreted))
                CommandInterpretation(it)
            }
            SupportingText(state.lastCommandResult.ifBlank { stringResource(R.string.no_command_result) })
        }
    }
    item(key = "TripScreen_5") {
        QuickLink(stringResource(R.string.home_view_commands), stringResource(R.string.home_commands_short),
            R.drawable.ic_commands, onOpenCommands)
    }

    if (state.tripActive) item(key = "trip_navigation_context") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            com.gust4av033.appcopilotomoto.presentation.components.TripDestinationCard(state, actions)
            com.gust4av033.appcopilotomoto.presentation.components.TripNavigationCard(
                state.navigationContext, state.observedRoute, state.observedRouteAtElapsedMs,
                state.navigationNoticesReady)
        }
    }

}

@Composable
private fun LastTripSummary(session: TripMapSession, now: Long, tripActive: Boolean, onViewMap: () -> Unit) {
    SectionCard(stringResource(R.string.trip_last_trip_title)) {
        when {
            session.endedAtElapsedMs != null -> {
                val duration = session.durationMs(now)?.let { ms ->
                    val seconds = ms / 1000
                    String.format(Locale.getDefault(), "%02d:%02d:%02d",
                        seconds / 3600, seconds / 60 % 60, seconds % 60)
                } ?: stringResource(R.string.trip_map_no_value)
                val distance = session.distanceMeters?.takeIf { it.isFinite() && it >= 0.0 }?.let {
                    stringResource(R.string.trip_map_km, String.format(Locale.getDefault(), "%.2f", it / 1000))
                } ?: stringResource(R.string.trip_map_no_value)
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth >= 280.dp && LocalDensity.current.fontScale <= 1.2f) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TripMapMetric(stringResource(R.string.trip_map_duration), duration, Modifier.weight(1f))
                            TripMapMetric(stringResource(R.string.trip_map_distance), distance, Modifier.weight(1f))
                        }
                    } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TripMapMetric(stringResource(R.string.trip_map_duration), duration)
                        TripMapMetric(stringResource(R.string.trip_map_distance), distance)
                    }
                }
                SupportingText(stringResource(R.string.trip_map_summary_memory))
            }
            tripActive -> SupportingText(stringResource(R.string.trip_last_trip_active))
            else -> SupportingText(stringResource(R.string.trip_last_trip_empty))
        }
        ActionButton(
            stringResource(R.string.trip_map_view_button),
            iconRes = R.drawable.ic_map,
            onClick = onViewMap
        )
    }
}

@Composable
private fun TripHistoryCard(state: CopilotUiState, actions: CopilotActions) {
    val history = state.tripHistory
    var pendingDelete by rememberSaveable { mutableStateOf<String?>(null) }
    var visibleCount by rememberSaveable { mutableStateOf(10) }
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Glass.panelPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.trip_history_title), style = MaterialTheme.typography.titleMedium)
                    if (history.loaded) SupportingText(pluralStringResource(R.plurals.trip_history_count,
                        history.items.size, history.items.size))
                }
                GlassIconButton(R.drawable.ic_history, stringResource(R.string.trip_history_refresh),
                    enabled = !state.busy && !history.loading, onClick = actions.onRefreshTripHistory)
            }
            SupportingText(stringResource(R.string.trip_history_retention))
            if (history.items.any { it.traceAvailable }) {
                SupportingText(stringResource(R.string.trip_history_export_hint))
            }
            if (history.failed) {
                InlineNotice(stringResource(R.string.trip_history_error), NoticeTone.ERROR)
                ActionButton(stringResource(R.string.common_retry), tone = ActionTone.SECONDARY,
                    enabled = !state.busy, onClick = actions.onRefreshTripHistory)
            }
            when {
                history.items.isEmpty() && history.failed -> Unit
                !history.loaded -> LoadingBlock(stringResource(R.string.trip_history_loading))
                history.items.isEmpty() -> EmptyStateCard(R.drawable.ic_history,
                    stringResource(R.string.trip_history_empty_title),
                    stringResource(R.string.trip_history_empty_body),
                    actionLabel = stringResource(R.string.trip_history_refresh),
                    actionEnabled = !state.busy && !history.loading,
                    onAction = actions.onRefreshTripHistory)
                else -> {
                    history.items.take(visibleCount).forEachIndexed { index, trip ->
                        androidx.compose.runtime.key(trip.id) {
                            if (index > 0) HorizontalDivider()
                            TripHistoryRow(trip, state.busy || history.loading, actions,
                                onDelete = { pendingDelete = trip.id })
                        }
                    }
                    if (history.items.size > visibleCount) {
                        ActionButton(stringResource(R.string.common_view_all), tone = ActionTone.TERTIARY,
                            onClick = { visibleCount = history.items.size })
                    }
                }
            }
            SupportingText(stringResource(R.string.trip_history_scope))
        }
    }
    pendingDelete?.let { id ->
        ConfirmActionDialog(
            title = stringResource(R.string.trip_history_delete_title),
            body = stringResource(R.string.trip_history_delete_body),
            confirmLabel = stringResource(R.string.trip_history_delete),
            onConfirm = { actions.onDeleteTrip(id); pendingDelete = null },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun TripHistoryRow(
    trip: com.gust4av033.appcopilotomoto.presentation.TripHistoryItemUi,
    busy: Boolean,
    actions: CopilotActions,
    onDelete: () -> Unit
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().testTag("trip_history_row"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(formatDate(trip.startedAtEpochMs), style = MaterialTheme.typography.titleSmall)
                Text("${formatDistance(trip.distanceMeters)} · ${formatDuration(trip.durationMs)}",
                    style = MaterialTheme.typography.titleMedium)
                SupportingText(pluralStringResource(R.plurals.trip_history_samples, trip.samples, trip.samples))
                StatusPill(if (trip.traceAvailable) stringResource(R.string.trip_history_trace_ready_short)
                    else stringResource(R.string.trip_history_trace_expired_short),
                    tone = if (trip.traceAvailable) NoticeTone.SUCCESS else NoticeTone.WARNING)
            }
            Box {
                GlassIconButton(R.drawable.ic_more_options,
                    stringResource(R.string.trip_history_actions), enabled = !busy,
                    onClick = { menuOpen = true })
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.trip_history_export_gpx)) },
                        enabled = trip.traceAvailable && !busy,
                        onClick = { menuOpen = false; actions.onExportTrip(trip.id, true) })
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.trip_history_export_json)) },
                        enabled = trip.traceAvailable && !busy,
                        onClick = { menuOpen = false; actions.onExportTrip(trip.id, false) })
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.trip_history_delete),
                            color = MaterialTheme.colorScheme.error) },
                        enabled = !busy,
                        onClick = { menuOpen = false; onDelete() })
                }
            }
        }
    }
}

@Composable
private fun TripMapMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"))
    }
}

@Composable
private fun Metric(value: Int, label: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(value.toString(), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        SupportingText(label)
    }
}


private fun LazyListScope.DeveloperTripDetails(state: CopilotUiState, onOpenTests: () -> Unit) {
    if (!state.developerEnabled) return
    item(key = "TripScreen_4") {
        ExpandableSectionCard(stringResource(R.string.trip_audio_check)) {
            SupportingText(stringResource(R.string.trip_audio_check_hint))
            AudioLevels(state)
            if (state.audioDevices.musicVolume.isNotBlank()) {
                SupportingText(stringResource(R.string.devices_communication_route,
                    state.audioDevices.communicationRoute.ifBlank { stringResource(R.string.devices_no_communication) }))
            }
            if (state.tripActive && state.audioDevices.voiceRoute == VoiceRouteUi.SCO) {
                SupportingText(stringResource(R.string.trip_sco_observed))
            } else if (state.tripActive && state.audioDevices.voiceRoute == VoiceRouteUi.LE) {
                SupportingText(stringResource(R.string.trip_le_observed))
            }
            if (state.inputId == "PHONE_WAKE") {
                SupportingText(stringResource(R.string.trip_phone_wake_trial))
            }
            var comparisonVisible by rememberSaveable { mutableStateOf(false) }
            TextButton(onClick = { comparisonVisible = !comparisonVisible }) {
                Text(stringResource(if (comparisonVisible) R.string.audio_comparison_hide else R.string.audio_comparison_show))
            }
            if (comparisonVisible) AudioComparison(state)
            ActionButton(stringResource(R.string.open_tests), iconRes = R.drawable.ic_tests, onClick = onOpenTests)
        }
    }
    item(key = "TripScreen_6") {
        ExpandableSectionCard(stringResource(R.string.trip_results)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Metric(state.metrics.detections, stringResource(R.string.metric_wake), Modifier.weight(1f))
                Metric(state.metrics.manualCommands, stringResource(R.string.metric_button), Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Metric(state.metrics.actions, stringResource(R.string.metric_actions), Modifier.weight(1f))
                Metric(state.metrics.failures, stringResource(R.string.metric_failures), Modifier.weight(1f))
            }
            var detailsVisible by rememberSaveable { mutableStateOf(false) }
            TextButton(onClick = { detailsVisible = !detailsVisible }) {
                Text(stringResource(if (detailsVisible) R.string.details_hide else R.string.details_show))
            }
            if (detailsVisible) {
                SupportingText(stringResource(R.string.metric_transcripts, state.metrics.recognized))
                SupportingText(stringResource(R.string.metric_ready_latency, state.metrics.readyLatencyMs))
                SupportingText(stringResource(R.string.metric_total_latency, state.metrics.totalLatencyMs))
                SupportingText(stringResource(R.string.metrics_hint))
            }
        }
    }
}

fun LazyListScope.TestsScreen(state: CopilotUiState, actions: CopilotActions) {
    if (!state.developerEnabled) { BasicDiagnosticsScreen(state, actions); return }
    DeveloperTripDetails(state, actions.onOpenBasicDiagnostics)
    item("trip_context_layers") { SectionCard(stringResource(R.string.trip_context_layers)) {
        SupportingText(state.tripContextReport.ifBlank { stringResource(R.string.trip_context_waiting) })
        ActionButton(stringResource(R.string.trip_export_gpx), enabled = !state.busy,
            onClick = { actions.onExportLastTrip(true) })
        ActionButton(stringResource(R.string.trip_export_json), enabled = !state.busy,
            onClick = { actions.onExportLastTrip(false) })
    } }
    if (!state.developerToolsAvailable) {
        item("release_diagnostics") { SupportingText(stringResource(R.string.settings_developer_read_only)) }
        item("release_devices") { AudioDevicesCard(state, actions) }
        item("release_report") { DiagnosticsReportCard(state, actions) }
        return
    }
    item(key = "TestsScreen_0") {
        SupportingText(stringResource(R.string.tests_intro))
    }
    if (state.tripActive) item(key = "TestsScreen_1") {
        SupportingText(stringResource(R.string.tests_trip_active))
    }
    item(key = "TestsScreen_2") {
        HeadsetButtonProbeCard(state, actions)
    }
    item(key = "TestsScreen_3") {
        AudioDevicesCard(state, actions)
    }
    item(key = "TestsScreen_4") {
        DiagnosticsReportCard(state, actions)
    }
    item(key = "TestsScreen_5") {
        SectionCard(stringResource(R.string.tests_volume_title)) {
            SupportingText(if (state.buttonMode) stringResource(R.string.tests_volume_button_protocol)
                else stringResource(R.string.tests_volume_voice_protocol, state.phraseLabel))
            SupportingText(stringResource(R.string.tests_volume_result_hint))
        }
    }
    item(key = "TestsScreen_6") {
        SectionCard(stringResource(R.string.tests_audio)) {
            AudioComparison(state)
            SupportingText(stringResource(R.string.tests_audio_profile_hint))
            SupportingText(state.audioDiagnostic)
            ActionButton(stringResource(R.string.audio_refresh), onClick = actions.onRefreshAudio)
        }
    }
    item(key = "TestsScreen_7") {
        SectionCard(stringResource(R.string.tests_short_command)) {
            SupportingText(stringResource(R.string.tests_short_hint))
            SupportingText(stringResource(R.string.devices_short_command_scope))
            ActionButton(
                stringResource(if (state.listening) R.string.listen_cancel else R.string.listen_start),
                enabled = state.canListen,
                primary = true,
                iconRes = R.drawable.ic_mic,
                onClick = actions.onToggleListening
            )
            state.lastTestCommand?.let {
                SupportingText(stringResource(R.string.command_interpreted))
                CommandInterpretation(it)
            }
            SupportingText(state.voiceMessage)
        }
    }
    item(key = "TestsScreen_8") {
        SectionCard(stringResource(R.string.tests_microphone)) {
            ActionButton(
                stringResource(if (state.measuring) R.string.probe_running else R.string.probe_start),
                enabled = !state.busy,
                onClick = actions.onMeasure
            )
            SupportingText(state.probeMessage)
            state.probe?.let { probe ->
                SupportingText(stringResource(R.string.probe_requested, probe.requestedInput))
                SupportingText(stringResource(R.string.probe_actual, probe.actualInput))
                SupportingText(stringResource(R.string.probe_output, probe.selectedOutput))
                SupportingText(stringResource(R.string.probe_samples, probe.durationMs, probe.sampleCount))
                SupportingText(stringResource(R.string.probe_levels, probe.rmsDbfs, probe.peakDbfs))
                probe.warning?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    item(key = "TestsScreen_9") {
        if (state.buttonMode) SectionCard(stringResource(R.string.tests_wake)) {
            SupportingText(stringResource(R.string.tests_wake_button_mode))
        } else SectionCard(stringResource(R.string.tests_wake)) {
            SupportingText(stringResource(R.string.tests_wake_hint, state.phraseLabel))
            ActionButton(
                stringResource(if (state.wakeEnabled) R.string.wake_stop else R.string.wake_start),
                enabled = state.canToggleWake,
                onClick = actions.onToggleWake
            )
            SupportingText(state.wakeMessage)
            SupportingText(stringResource(R.string.wake_detections, state.wakeDetections))
        }
    }
    item(key = "TestsScreen_10") {
        SectionCard(stringResource(R.string.tests_y12)) {
            SupportingText(stringResource(R.string.tests_y12_hint))
            ActionButton(
                stringResource(if (state.assistantSelected) R.string.assistant_selected else R.string.assistant_select),
                enabled = !state.busy,
                onClick = actions.onSelectAssistant
            )
            SupportingText(state.assistantMessage)
        }
    }
}

@Composable
private fun AudioComparison(state: CopilotUiState) {
    SupportingText(stringResource(R.string.audio_snapshot_hint))
    SupportingText(stringResource(R.string.audio_before, state.audioBefore))
    SupportingText(stringResource(R.string.audio_during, state.audioDuring))
    SupportingText(stringResource(R.string.audio_after, state.audioAfter))
}
