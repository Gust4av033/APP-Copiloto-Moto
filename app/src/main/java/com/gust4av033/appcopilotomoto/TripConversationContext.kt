package com.gust4av033.appcopilotomoto

/** Remembers the last supported topic, never the transcript or a sensor reading. */
internal class TripConversationContext(private val elapsedMs: () -> Long) {
    enum class FollowUp { BATTERY, ASK_BATTERY, NONE }

    private data class Reference(val sessionId: String, val topic: TestIntent, val atMs: Long)

    private var reference: Reference? = null

    fun followUp(sessionId: String?, transcript: String?, intent: TestIntent): FollowUp {
        val now = elapsedMs()
        val previous = reference?.takeIf {
            it.sessionId == sessionId && now - it.atMs in 0L until REFERENCE_TTL_MS
        }

        if (sessionId != null && intent == TestIntent.BATTERY_CONTEXT) {
            reference = Reference(sessionId, intent, now)
            return FollowUp.NONE
        }

        if (sessionId != null && intent == TestIntent.UNKNOWN &&
            transcript?.let(MinimalIntentRouter::normalize) in batteryFollowUps
        ) {
            if (previous?.topic == TestIntent.BATTERY_CONTEXT) {
                reference = previous.copy(atMs = now)
                return FollowUp.BATTERY
            }
            clear()
            return FollowUp.ASK_BATTERY
        }

        clear()
        return FollowUp.NONE
    }

    fun clear() {
        reference = null
    }

    private companion object {
        const val REFERENCE_TTL_MS = 30_000L
        val batteryFollowUps = setOf("y ahora", "y ahora cuanto me queda")
    }
}
