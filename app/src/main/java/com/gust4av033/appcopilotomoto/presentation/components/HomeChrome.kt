package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.TripInteractionPhase
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotScreen
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassMode
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun HomeShortcutBar(navigate: (CopilotScreen) -> Unit) {
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding()
            .padding(horizontal = Glass.homeDockInset, vertical = Glass.sectionGap),
        contentAlignment = Alignment.Center
    ) {
        GlassPanel(
            Modifier.widthIn(max = Glass.contentMaxWidth).fillMaxWidth(),
            strong = true, shape = MaterialTheme.shapes.large, mode = GlassMode.LITE
        ) {
            Row(
                Modifier.fillMaxWidth().padding(Glass.mapStatusIconGap).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(Glass.mapStatusIconGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CopilotScreen.entries.filter { it.inMainNavigation }.forEach { screen ->
                    val selected = screen == CopilotScreen.HOME
                    val title = stringResource(screen.titleRes)
                    val colors = MaterialTheme.colorScheme
                    Box(
                        Modifier.weight(if (selected) 1.5f else 1f)
                            .heightIn(min = Glass.homeDockHeight)
                            .clip(CircleShape)
                            .background(if (selected) colors.primary else Color.Transparent)
                            .selectable(selected, role = Role.Tab, onClick = { navigate(screen) })
                            .testTag("nav_${screen.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Text(title, color = colors.onPrimary, style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center)
                        } else {
                            Icon(painterResource(screen.iconRes), title, Modifier.size(Glass.iconSize),
                                tint = colors.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeVoiceControl(state: CopilotUiState, actions: CopilotActions) {
    var open by rememberSaveable { mutableStateOf(false) }
    var requested by rememberSaveable { mutableStateOf(false) }
    var requestedInTrip by rememberSaveable { mutableStateOf(false) }
    var previousTripResult by rememberSaveable { mutableStateOf("") }
    val close: () -> Unit = {
        if (requested && (state.standaloneListening || state.standaloneSpeaking)) actions.onCancelStandaloneCommand()
        requested = false
        requestedInTrip = false
        open = false
    }
    ActionButton(
        stringResource(R.string.copilot_voice_open), iconRes = R.drawable.ic_mic,
        tone = if (state.tripActive) ActionTone.SECONDARY else ActionTone.PRIMARY,
        modifier = Modifier.fillMaxWidth().testTag("home_voice_open"),
        onClick = { open = true }
    )

    if (open) Dialog(onDismissRequest = close) {
        val inTrip = state.tripActive
        val listening = if (inTrip) state.interactionPhase == TripInteractionPhase.LISTENING else state.standaloneVoiceReady
        val canSpeak = if (inTrip) state.canRequestTripCommand else !state.busy
        val status = when {
            inTrip && !canSpeak -> stringResource(sessionProgress(state))
            listening -> stringResource(R.string.settings_voice_listening)
            state.standaloneListening -> stringResource(R.string.copilot_voice_preparing)
            state.standaloneSpeaking -> stringResource(R.string.copilot_voice_speaking)
            !canSpeak -> stringResource(R.string.copilot_voice_busy)
            requested && !inTrip && state.voiceMessage.isNotBlank() -> state.voiceMessage
            !inTrip && !state.microphoneGranted -> stringResource(R.string.copilot_voice_microphone)
            else -> ""
        }
        val result = when {
            inTrip && requestedInTrip && state.lastCommandResult != previousTripResult -> state.lastCommandResult
            !inTrip && requested && state.standaloneSpeaking -> state.voiceMessage
            else -> ""
        }
        GlassPanel(Modifier.fillMaxWidth(), strong = true, shape = MaterialTheme.shapes.large, mode = GlassMode.LITE) {
            BoxWithConstraints {
                val haloSize = minOf(Glass.voiceHaloSize, maxHeight / 3, maxWidth / 2)
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Glass.sectionInset),
                    verticalArrangement = Arrangement.spacedBy(Glass.sectionGap),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        GlassIconButton(R.drawable.ic_arrow_back, stringResource(R.string.copilot_voice_close), onClick = close)
                        Text(stringResource(R.string.copilot_voice_title), Modifier.padding(start = Glass.sectionGap),
                            style = MaterialTheme.typography.titleLarge)
                    }
                    VoiceHalo(listening, Modifier.size(haloSize))
                    if (status.isNotBlank()) Text(
                        status, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    if (result.isNotBlank()) Text(result, style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center)
                    if (!inTrip && state.standaloneSpeaking) {
                        ActionButton(stringResource(R.string.copilot_voice_stop_reply), iconRes = R.drawable.ic_stop,
                            tone = ActionTone.DESTRUCTIVE, onClick = actions.onCancelStandaloneCommand)
                    } else if (!inTrip && state.standaloneListening) {
                        ActionButton(stringResource(R.string.listen_cancel), iconRes = R.drawable.ic_stop,
                            tone = ActionTone.DESTRUCTIVE, onClick = actions.onCancelStandaloneCommand)
                    } else {
                        ActionButton(stringResource(R.string.copilot_voice_start), iconRes = R.drawable.ic_mic,
                            enabled = canSpeak, disabledReason = status, tone = ActionTone.PRIMARY,
                            modifier = Modifier.fillMaxWidth().testTag("home_voice_start"),
                            onClick = {
                                requested = !inTrip
                                if (inTrip) {
                                    requestedInTrip = true
                                    previousTripResult = state.lastCommandResult
                                    actions.onManualTripCommand()
                                } else actions.onStartStandaloneCommand()
                            })
                    }
                }
            }
        }
    }
}

/** Static dotted halo. The highlight follows the capture state. */
@Composable
private fun VoiceHalo(listening: Boolean, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier.drawWithCache {
            val limit = size.minDimension / 2f
            val origin = Offset(size.width / 2f, size.height / 2f)
            val brightness = if (listening) Glass.selectedSurfaceAlpha else Glass.signalTrackAlpha
            val rings = listOf(Glass.voiceHaloInnerRadius, Glass.voiceHaloMiddleRadius, Glass.voiceHaloOuterRadius)
                .mapIndexed { ring, radius ->
                    List(Glass.voiceHaloDots) { index ->
                        val angle = (index + ring * .35) * 2 * PI / Glass.voiceHaloDots
                        val distance = limit * (radius + cos(angle * 5 + ring).toFloat() * .018f)
                        Offset(origin.x + cos(angle).toFloat() * distance, origin.y + sin(angle).toFloat() * distance)
                    }
                }
            val glow = Brush.radialGradient(listOf(accent.copy(alpha = Glass.signalFillAlpha), Color.Transparent),
                radius = limit.coerceAtLeast(1f))
            onDrawBehind {
                drawCircle(glow)
                rings.forEachIndexed { index, dots ->
                    val tint = accent.copy(alpha = brightness * (1f - index * .20f))
                    dots.forEach { point -> drawCircle(tint, radius = Glass.signalStroke.toPx() / 2f, center = point) }
                }
            }
        },
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(R.drawable.ic_mic), null, Modifier.size(Glass.voiceHaloCore), tint = accent)
    }
}
