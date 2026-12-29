package com.gust4av033.appcopilotomoto

import com.gust4av033.appcopilotomoto.TripConversationContext.FollowUp
import org.junit.Assert.assertEquals
import org.junit.Test

class TripConversationContextTest {
    private var time = 1_000L
    private val context = TripConversationContext { time }

    private fun turn(text: String, session: String? = "viaje") =
        context.followUp(session, text, MinimalIntentRouter.resolve(text))

    @Test fun followUpNeedsARecentBatteryQueryInTheSameTrip() {
        assertEquals(FollowUp.ASK_BATTERY, turn("¿Y ahora?"))
        turn("¿Cuánta batería me queda?")
        time += 29_999
        assertEquals(FollowUp.BATTERY, turn("¿Y ahora?"))
        time += 30_000
        assertEquals(FollowUp.ASK_BATTERY, turn("¿Y ahora?"))
        turn("¿Cuánta batería me queda?")
        assertEquals(FollowUp.ASK_BATTERY, turn("¿Y ahora?", session = "otro viaje"))
        assertEquals(FollowUp.NONE, turn("¿Y ahora?", session = null))
    }

    @Test fun aNewCommandOrCancellationClearsTheReference() {
        for (command in listOf("siguiente canción", "cancelar", "silencio")) {
            turn("¿Cuánta batería me queda?")
            assertEquals(FollowUp.NONE, turn(command))
            assertEquals(FollowUp.ASK_BATTERY, turn("¿Y ahora?"))
        }
    }
}
