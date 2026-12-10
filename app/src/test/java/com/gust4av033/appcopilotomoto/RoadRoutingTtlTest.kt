package com.gust4av033.appcopilotomoto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadRoutingTtlTest {
    private val plan = RoadRoutePlan(
        sessionId = "session-ttl",
        destination = TargetDestination("Destino", 13.7, -89.2),
        engineId = "fixture-engine",
        mapVersion = "2026.12",
        shape = listOf(RoutePoint(13.69, -89.21), RoutePoint(13.70, -89.20)),
        distanceMeters = 1_200,
        durationSeconds = 240,
        maneuvers = emptyList(),
        calculatedAtEpochMs = 1_000,
        calculatedAtElapsedMs = 10_000,
        confidence = 0.9f,
        ttlMs = 300_000
    )

    @Test fun countdownUsesPlanTtlAndNeverGoesNegative() {
        val state = RoadRoutingState(RoadRouteStatus.READY, plan)
        assertEquals(300_000L, state.remainingMs(10_000))
        assertEquals(240_000L, state.remainingMs(70_000))
        assertEquals(0L, state.remainingMs(310_000))
    }

    @Test fun expiredIsDistinctFromIdleAndCalculating() {
        val ready = RoadRoutingState(RoadRouteStatus.READY, plan)
        assertFalse(ready.expired(10_000))
        assertTrue(ready.expired(310_000))
        assertNull(ready.validPlan(310_000))
        assertEquals(R.string.road_route_ready, ready.messageResource(10_000))
        assertEquals(R.string.road_route_expired, ready.messageResource(310_000))

        assertNull(RoadRoutingState().remainingMs(10_000))
        assertFalse(RoadRoutingState().expired(10_000))
        assertNull(RoadRoutingState(RoadRouteStatus.CALCULATING).remainingMs(10_000))
        assertFalse(RoadRoutingState(RoadRouteStatus.CALCULATING).expired(10_000))
    }

    @Test fun simulatedPlanNeverCountsAsValidRoute() {
        val simulated = plan.copy(isSimulated = true)
        val state = RoadRoutingState(RoadRouteStatus.READY, simulated)
        assertNull(state.validPlan(10_000))
        assertNull(state.remainingMs(10_000))
        assertFalse(state.expired(10_000))
    }
}
