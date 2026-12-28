package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.TripInteractionPhase
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.theme.Glass

/** Static instrument, not a level meter: the arcs indicate a discrete state, never fabricated audio amplitude. */
@Composable
internal fun CockpitSignal(state: CopilotUiState, modifier: Modifier = Modifier) {
    val busy = state.tripActive && (state.restoringAudio || state.switchingMode ||
        state.interactionPhase == TripInteractionPhase.PROCESSING ||
        state.interactionPhase == TripInteractionPhase.CONFIRMING)
    val listening = state.tripActive && state.interactionPhase == TripInteractionPhase.LISTENING
    val speaking = state.tripActive && state.interactionPhase == TripInteractionPhase.SPEAKING
    val accent = when {
        state.sessionProblem -> MaterialTheme.colorScheme.error
        state.restoringAudio || listening || speaking || busy -> MaterialTheme.colorScheme.tertiary
        state.tripActive -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val sweep = when {
        state.sessionProblem -> 72f
        busy -> 110f
        listening || speaking -> 240f
        state.tripActive -> 300f
        else -> 48f
    }
    Box(modifier.size(Glass.signalSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = Glass.signalStroke.toPx()
            val radius = size.minDimension / 2f - stroke * 2
            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = Glass.signalFillAlpha),
                accent.copy(alpha = 0f)), radius = size.minDimension / 2f))
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2, radius * 2)
            drawArc(accent.copy(alpha = Glass.signalTrackAlpha), 120f, 300f, false,
                topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(accent, 120f, sweep, false, topLeft, arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Icon(painterResource(if (state.sessionProblem) R.drawable.ic_warning
            else if (state.buttonMode) R.drawable.ic_button else R.drawable.ic_mic),
            contentDescription = null, modifier = Modifier.size(Glass.signalCoreSize), tint = accent)
    }
}
