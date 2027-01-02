package com.gust4av033.appcopilotomoto

import org.junit.Assert.*
import org.junit.Test

class TripRouteCopilotTest {
    private val target = TargetDestination("Prueba", 13.7, -89.2)
    private val plan = RoadRoutePlan("test", target, LocalValhallaRoadRouteEngine.ENGINE_ID,
        "test", listOf(RoutePoint(13.69, -89.21), RoutePoint(13.7, -89.2)),
        2_000, 300, emptyList(), 1_000, 1_000, .9f, 300_000)
    private val ready = RoadRoutingState(RoadRouteStatus.READY, plan)

    @Test fun onlyTheExplicitPrefixAndAllowedModelResponsesAreAccepted() {
        assertEquals("¿cómo va mi ruta?", TripRouteCopilot.question("Copiloto, ¿cómo va mi ruta?"))
        assertNull(TripRouteCopilot.question("abre copiloto"))
        assertNull(TripRouteCopilot.question("copiloto " + "a".repeat(241)))
        assertEquals(RouteTopic.ETA, TripRouteCopilot.topic(" ETA\n"))
        assertNull(TripRouteCopilot.topic("ETA 25 minutos"))
        assertNull(TripRouteCopilot.topic("LLAMAR"))
    }

    @Test fun commonQuestionsHaveImmediateAnswersWithStateAndRoadEstimate() {
        assertEquals(RouteTopic.RESUMEN, TripRouteCopilot.deterministicTopic("¿Cómo va mi ruta?"))
        assertEquals(RouteTopic.DESVIO, TripRouteCopilot.deterministicTopic("¿Me desvié?"))
        assertEquals("¿Me desvié?", TripRouteCopilot.directRouteQuestion("¿Me desvié?"))
        assertNull(TripRouteCopilot.directRouteQuestion("¿Cuánta batería tengo?"))
        val brief = TripRouteBrief(RouteFact.ON_ROUTE, 700, 4, RoadTurn("Girá a la derecha", 130))
        assertTrue(brief.answer(RouteTopic.RESUMEN).contains("700 metros"))
        assertTrue(brief.answer(RouteTopic.RESUMEN).contains("4 minutos"))
        assertEquals("En 130 metros: Girá a la derecha.", brief.nextTurnAnswer())
    }

    @Test fun pendingDeviationAndRecalculationExcludeAnyOldEta() {
        val oldProgress = ContextValue(RoadProgress(RoadPosition.ON_ROUTE, 1500, 300, 301_000),
            ContextSource.APP_ROAD_ROUTE, 1_000, 1_000, .9f, 8_000)
        val snapshot = TripContextSnapshot(ownRoadProgress = oldProgress)
        assertEquals(5, TripRouteBrief.from(ready, snapshot, 1_000).minutes)
        assertEquals(RouteFact.WAITING_FOR_GPS, TripRouteBrief.from(ready, snapshot, 9_000).state)
        val recalculating = ready.copy(status = RoadRouteStatus.CALCULATING)
        val summary = TripRouteBrief.from(recalculating, snapshot, 1_000)
        assertEquals(RouteFact.RECALCULATING, summary.state)
        assertNull(summary.minutes)
        assertFalse(summary.answer(RouteTopic.RESUMEN).contains("5 minutos"))
        assertEquals(RouteFact.WAITING_FOR_GPS,
            TripRouteBrief.from(ready, snapshot.copy(ownRoadProgress = oldProgress.copy(isSimulated = true)), 1_000).state)
        val deviation = oldProgress.copy(value = RoadProgress(RoadPosition.OFF_ROUTE))
        assertEquals(RouteFact.OFF_ROUTE,
            TripRouteBrief.from(ready, snapshot.copy(ownRoadProgress = deviation), 1_000).state)
    }
}
