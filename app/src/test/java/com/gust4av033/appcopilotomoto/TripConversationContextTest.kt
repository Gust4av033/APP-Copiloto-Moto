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
        assertEquals(FollowUp.CLARIFY, turn("¿Y ahora?"))
        turn("¿Cuánta batería me queda?")
        time += 29_999
        assertEquals(FollowUp.BATTERY, turn("¿Y ahora?"))
        time += 30_000
        assertEquals(FollowUp.CLARIFY, turn("¿Y ahora?"))
        turn("¿Cuánta batería me queda?")
        assertEquals(FollowUp.CLARIFY, turn("¿Y ahora?", session = "otro viaje"))
        assertEquals(FollowUp.NONE, turn("¿Y ahora?", session = null))
    }

    @Test fun routeFollowUpStaysInTheSameSessionAndDoesNotReplaceBatteryQueries() {
        context.rememberRoute("viaje")
        time += 10_000
        assertEquals(FollowUp.ROUTE, turn("¿Y ahora?"))
        assertEquals(FollowUp.ROUTE, turn("Y ahora cuánto falta"))
        turn("¿Cuánta batería me queda?")
        assertEquals(FollowUp.BATTERY, turn("¿Y ahora?"))
        context.rememberRoute("viaje")
        assertEquals(FollowUp.CLARIFY, turn("¿Y ahora?", "nuevo"))
        context.rememberRoute("viaje")
        time += 30_000
        assertEquals(FollowUp.CLARIFY, turn("¿Y ahora?"))
        context.rememberRoute("viaje")
        turn("cancelar")
        assertEquals(FollowUp.CLARIFY, turn("¿Y ahora?"))
    }

    @Test fun aNewCommandOrCancellationClearsTheReference() {
        for (command in listOf("siguiente canción", "cancelar", "silencio")) {
            turn("¿Cuánta batería me queda?")
            assertEquals(FollowUp.NONE, turn(command))
            assertEquals(FollowUp.CLARIFY, turn("¿Y ahora?"))
        }
    }
}
