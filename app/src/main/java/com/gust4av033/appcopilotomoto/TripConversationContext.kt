package com.gust4av033.appcopilotomoto

/** Remembers the last supported topic, never the transcript or a sensor reading. */
internal class TripConversationContext(private val elapsedMs: () -> Long) {
    enum class FollowUp { BATTERY, ROUTE, CLARIFY, NONE }

    private enum class Topic { BATTERY, ROUTE }
    private data class Reference(val sessionId: String, val topic: Topic, val atMs: Long)

    private var reference: Reference? = null

    fun followUp(sessionId: String?, transcript: String?, intent: TestIntent): FollowUp {
        val now = elapsedMs()
        val previous = reference?.takeIf {
            it.sessionId == sessionId && now - it.atMs in 0L until REFERENCE_TTL_MS
        }

        if (sessionId != null && intent == TestIntent.BATTERY_CONTEXT) {
            reference = Reference(sessionId, Topic.BATTERY, now)
            return FollowUp.NONE
        }

        if (sessionId != null && intent == TestIntent.UNKNOWN &&
            transcript?.let(MinimalIntentRouter::normalize) in followUps
        ) {
            reference = previous?.copy(atMs = now)
            return when (previous?.topic) {
                Topic.BATTERY -> FollowUp.BATTERY
                Topic.ROUTE -> FollowUp.ROUTE
                null -> FollowUp.CLARIFY
            }
        }

        clear()
        return FollowUp.NONE
    }

    fun rememberRoute(sessionId: String?) {
        reference = sessionId?.let { Reference(it, Topic.ROUTE, elapsedMs()) }
    }

    fun clear() {
        reference = null
    }

    private companion object {
        const val REFERENCE_TTL_MS = 30_000L
        val followUps = setOf("y ahora", "y ahora cuanto me queda", "y ahora cuanto falta")
    }
}
