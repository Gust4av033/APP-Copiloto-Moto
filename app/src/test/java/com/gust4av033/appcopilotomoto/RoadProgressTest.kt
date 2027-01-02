package com.gust4av033.appcopilotomoto

import org.junit.Assert.*
import org.junit.Test

class RoadProgressTest {
    private val start = RoutePoint(13.7, -89.22)
    private val middle = RoutePoint(13.7, -89.215)
    private val end = RoutePoint(13.7, -89.21)
    private val plan = RoadRoutePlan(
        "trip", TargetDestination("Destino", end.latitude, end.longitude), LocalValhallaRoadRouteEngine.ENGINE_ID,
        "test", listOf(start, middle, end), 1_080, 300,
        listOf(RoadRouteManeuver("Inicio", start, 0, beginShapeIndex = 0, endShapeIndex = 1, durationSeconds = 60),
            RoadRouteManeuver("Seguís", middle, 540, beginShapeIndex = 1, endShapeIndex = 2, durationSeconds = 240)),
        100_000, 1_000, .9f, 300_000
    )

    @Test fun etaUsesRemainingManeuverTimeAndExpiresIndependentlyOfGeometry() {
        val sample = gps(middle.latitude, middle.longitude, 320_000)
        val progress = checkNotNull(RoadProgressTracker(plan).update(sample, 320_000))
        assertEquals(540, progress.value.remainingMeters)
        assertEquals(240, progress.value.remainingSeconds)
        assertEquals(sample.value.epochMs + 240_000, progress.value.arrivalEpochMs)
        assertEquals(ContextSource.APP_ROAD_ROUTE, progress.source)
        val routing = RoadRoutingState(RoadRouteStatus.READY, plan, progress = progress)
        assertSame(plan, routing.validPlan(328_000))
        assertNull(routing.liveProgress(328_000))
        val context = TripContextSnapshot(ownRoadProgress = progress)
        assertTrue(BriefTripContextTtsFormatter.remaining(context, 320_000).contains("4 minutos"))
        assertFalse(BriefTripContextTtsFormatter.remaining(context, 328_000).contains("4 minutos"))
    }

    @Test fun nextManeuverUsesProgressOnTheRoadGeometry() {
        val tracker = RoadProgressTracker(plan)
        val reading = gps(start.latitude, (start.longitude + middle.longitude) / 2, 2_000)
        val progress = tracker.update(reading, 2_000)
        assertEquals(RoadTurn("Seguís", 270), progress?.value?.nextTurn)
        val afterTurn = gps(middle.latitude, (middle.longitude + end.longitude) / 2, 3_000)
        assertNull(tracker.update(afterTurn, 3_000)?.value?.nextTurn)
    }

    @Test fun deviationsRequireDistinctAccurateFixesAndResetAfterGpsGap() {
        val tracker = RoadProgressTracker(plan)
        fun off(time: Long, accuracy: Float = 5f, simulated: Boolean = false) =
            gps(13.701, -89.215, time, accuracy, simulated)
        val first = off(2_000)
        assertEquals(RoadPosition.UNCERTAIN, tracker.update(first, 2_000)?.value?.position)
        assertNull(tracker.update(first, 3_000))
        assertNull(tracker.update(off(3_000, simulated = true), 3_000))
        assertEquals(RoadPosition.UNCERTAIN, tracker.update(off(8_000), 8_000)?.value?.position)
        assertEquals(RoadPosition.UNCERTAIN, tracker.update(off(11_000, 30f), 11_000)?.value?.position)
        assertEquals(RoadPosition.UNCERTAIN, tracker.update(off(12_000), 12_000)?.value?.position)
        assertEquals(RoadPosition.UNCERTAIN, tracker.update(off(14_000), 14_000)?.value?.position)
        val confirmed = tracker.update(off(17_000), 17_000)?.value
        assertEquals(RoadPosition.OFF_ROUTE, confirmed?.position)
        assertNull(confirmed?.arrivalEpochMs)
        assertEquals(RoadPosition.ON_ROUTE, tracker.update(gps(13.7, -89.215, 18_000), 18_000)?.value?.position)
    }

    @Test fun overlappingRouteSectionsDoNotProduceAnEtaOrTriggerDeviation() {
        val overlapping = plan.copy(shape = listOf(start, middle, start, end))
        val tracker = RoadProgressTracker(overlapping)
        for (time in listOf(2_000L, 5_000L, 8_000L)) {
            val result = tracker.update(gps(13.7, -89.217, time), time)?.value
            assertEquals(RoadPosition.UNCERTAIN, result?.position)
            assertNull(result?.remainingSeconds)
        }
    }

    @Test fun arrivalRequiresSeveralStoppedFixesAtTheSelectedPin() {
        val tracker = RoadArrivalTracker(plan.destination)
        fun at(time: Long, speed: Float = 0f, latitude: Double = end.latitude): ContextValue<LocationSample> {
            val reading = gps(latitude, end.longitude, time)
            return reading.copy(value = reading.value.copy(speedMetersPerSec = speed))
        }
        assertFalse(tracker.arrived(at(2_000, speed = 6f), 2_000))
        assertFalse(tracker.arrived(at(4_000), 4_000))
        assertFalse(tracker.arrived(at(6_000, latitude = end.latitude + .001), 6_000))
        assertFalse(tracker.arrived(at(8_000), 8_000))
        assertFalse(tracker.arrived(at(8_000), 9_000))
        assertFalse(tracker.arrived(at(10_000), 10_000))
        assertTrue(tracker.arrived(at(12_000), 12_000))
    }

    private fun gps(lat: Double, lon: Double, elapsed: Long, accuracy: Float = 5f, simulated: Boolean = false):
        ContextValue<LocationSample> {
        val fix = LocationSample(1_700_000_000_000 + elapsed, elapsed, lat, lon, null,
            10f, .5f, null, null, accuracy, "test GPS", simulated)
        return ContextValue(fix, ContextSource.ANDROID_GPS, fix.epochMs, elapsed, .95f, 10_000, simulated)
    }
}
