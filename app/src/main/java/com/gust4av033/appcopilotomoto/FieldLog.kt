package com.gust4av033.appcopilotomoto

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.ArrayDeque

internal enum class FieldLogEvent(val diagnosticKey: String) {
    SPEECH_MEDIA_PAUSE_FAILED("AndroidSpeechToTextProvider.media_pause_failed"),
    SPEECH_FOCUS_REQUEST_FAILED("AndroidSpeechToTextProvider.audio_focus_request_failed"),
    SPEECH_RECOGNIZER_CANCEL_FAILED("AndroidSpeechToTextProvider.recognizer_cancel_failed"),
    SPEECH_RECOGNIZER_DESTROY_FAILED("AndroidSpeechToTextProvider.recognizer_destroy_failed"),
    SPEECH_INPUT_QUERY_FAILED("AndroidSpeechToTextProvider.active_input_query_failed"),
    SPEECH_MEDIA_RESUME_FAILED("AndroidSpeechToTextProvider.media_resume_failed"),
    SPEECH_FOCUS_ABANDON_FAILED("AndroidSpeechToTextProvider.audio_focus_abandon_failed"),
    SPEECH_RESUME_POLICY_FAILED("AndroidSpeechToTextProvider.resume_policy_failed"),
    BUTTON_OUTPUT_STOP_FAILED("TripButtonCoordinator.output_stop_failed"),
    BUTTON_OUTPUT_RELEASE_FAILED("TripButtonCoordinator.output_release_failed"),
    BUTTON_LISTENER_REMOVE_FAILED("TripButtonCoordinator.listener_remove_failed"),
    MAP_POLYGON_PARSE_FAILED("MapVegetation.polygon_parse_failed"),
    MAP_POLYGON_GEOMETRY_MISSING("MapVegetation.polygon_geometry_missing"),
    MAP_PATH_PARSE_FAILED("MapVegetation.path_parse_failed"),
    MAP_PATH_GEOMETRY_MISSING("MapVegetation.path_geometry_missing")
}

internal data class FieldLogEntry(val elapsedMs: Long, val event: FieldLogEvent) {
    fun toDiagnosticLine(): String = "+${elapsedMs}ms ${event.diagnosticKey}"
}

internal class FieldLogRingBuffer(
    private val capacity: Int,
    private val elapsedRealtime: () -> Long
) {
    private val startedAtMs = elapsedRealtime()
    private val entries = ArrayDeque<FieldLogEntry>()

    init {
        require(capacity > 0)
    }

    @Synchronized
    fun record(event: FieldLogEvent): List<FieldLogEntry> {
        if (entries.size == capacity) entries.removeFirst()
        entries.addLast(FieldLogEntry((elapsedRealtime() - startedAtMs).coerceAtLeast(0L), event))
        return entries.toList()
    }

    @Synchronized
    fun snapshot(): List<FieldLogEntry> = entries.toList()
}

internal object FieldLog {
    const val MAX_EVENTS = 200

    private val ring = FieldLogRingBuffer(MAX_EVENTS, SystemClock::elapsedRealtime)
    private val mutableEvents = MutableStateFlow<List<FieldLogEntry>>(emptyList())
    val events: StateFlow<List<FieldLogEntry>> = mutableEvents.asStateFlow()

    @Synchronized
    fun record(event: FieldLogEvent) {
        mutableEvents.value = ring.record(event)
    }

    @Synchronized
    fun snapshot(): List<FieldLogEntry> = ring.snapshot()
}

internal inline fun <T> fieldLogFallback(
    fallback: T,
    event: FieldLogEvent,
    block: () -> T
): T = try {
    block()
} catch (_: Exception) {
    FieldLog.record(event)
    fallback
}

internal inline fun fieldLogIgnoring(event: FieldLogEvent, block: () -> Unit) {
    fieldLogFallback(Unit, event, block)
}
