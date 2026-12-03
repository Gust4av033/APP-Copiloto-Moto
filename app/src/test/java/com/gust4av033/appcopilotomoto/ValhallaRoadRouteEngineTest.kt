package com.gust4av033.appcopilotomoto

import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.Protocol
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.gust4av033.appcopilotomoto.presentation.components.TripMapStyle

/** Synthetic response fixtures, never a verified road itinerary or physical GPS evidence. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ValhallaRoadRouteEngineTest {
    private val request = RoadRouteRequest("session", RoutePoint(13.7, -89.2), TargetDestination("Private label", 13.701, -89.199), 10_000, 1_000)
    private fun shape(): String {
        var lat = 0; var lon = 0
        fun encode(delta: Int): String {
            var value = if (delta < 0) (delta shl 1).inv() else delta shl 1
            return buildString {
                while (value >= 32) { append(((value and 31 or 32) + 63).toChar()); value = value shr 5 }
                append((value + 63).toChar())
            }
        }
        return listOf(13_700_000 to -89_200_000, 13_701_000 to -89_200_000, 13_701_000 to -89_199_000).joinToString("") { (a, b) ->
            (encode(a - lat) + encode(b - lon)).also { lat = a; lon = b }
        }
    }
    private fun fixture(): JSONObject {
        val summary = JSONObject().put("length", .219).put("time", 120)
        val steps = JSONArray().put(JSONObject().put("type", 1).put("instruction", "Fixture: avance")
            .put("travel_mode", "drive").put("travel_type", "motorcycle")
            .put("begin_shape_index", 0).put("end_shape_index", 2).put("length", .219).put("time", 120))
            .put(JSONObject().put("type", 4).put("instruction", "Fixture: destino")
                .put("travel_mode", "drive").put("travel_type", "motorcycle")
                .put("begin_shape_index", 2).put("end_shape_index", 2).put("length", 0).put("time", 0))
        return JSONObject().put("fixture", "SYNTHETIC_NOT_A_ROAD_ROUTE").put("trip", JSONObject().put("status", 0)
            .put("units", "kilometers").put("summary", summary).put("legs", JSONArray().put(JSONObject()
                .put("summary", JSONObject(summary.toString())).put("shape", shape()).put("maneuvers", steps))))
    }
    private fun parse(root: JSONObject = fixture()) = ValhallaRoadRouteEngine.parse(root.toString(), request, "osm-fixture", 11_000, 2_000)
    @Test fun parsesPolyline6AndPreservesProvenanceAndManeuvers() {
        val plan = parse()
        assertEquals(219, plan.distanceMeters); assertEquals(120, plan.durationSeconds)
        assertEquals(request.origin, plan.shape.first())
        assertEquals(2, plan.maneuvers.last().beginShapeIndex)
        assertEquals(219, plan.maneuvers.last().distanceFromStartMeters)
        assertEquals(ContextSource.APP_ROAD_ROUTE, plan.observation().source)
        assertEquals(Freshness.EXPIRED, plan.observation().freshness(302_000))
        // Standard polyline example interpreted at precision SIX, not five.
        assertEquals(RoutePoint(3.85, -12.02), ValhallaRoadRouteEngine.decodePolyline6("_p~iF~ps|U_ulLnnqC_mqNvxq`@").first())
    }
    @Test fun convertsMilesExplicitly() {
        val fixture = fixture(); val trip = fixture.getJSONObject("trip"); trip.put("units", "miles")
        trip.getJSONObject("summary").put("length", .219 / 1.609344)
        val leg = trip.getJSONArray("legs").getJSONObject(0)
        leg.getJSONObject("summary").put("length", .219 / 1.609344)
        leg.getJSONArray("maneuvers").getJSONObject(0).put("length", .219 / 1.609344)
        assertEquals(219, parse(fixture).distanceMeters)
    }
    @Test fun rejectsMalformedGeometryUnitsTimesIndicesAndInconsistentSummaries() {
        val mutations: List<(JSONObject) -> Unit> = listOf(
            { it.getJSONObject("trip").put("units", "meters") },
            { it.getJSONObject("trip").getJSONObject("summary").put("time", -1) },
            { it.getJSONObject("trip").getJSONObject("summary").put("length", 1e20) },
            { it.getJSONObject("trip").getJSONArray("legs").getJSONObject(0).put("shape", "????") },
            { it.getJSONObject("trip").getJSONArray("legs").getJSONObject(0).put("shape", "~~~~~~") },
            { it.getJSONObject("trip").getJSONArray("legs").getJSONObject(0).getJSONObject("summary").put("time", 1) },
            { it.getJSONObject("trip").getJSONArray("legs").getJSONObject(0).getJSONArray("maneuvers").getJSONObject(0).put("end_shape_index", 99) },
            { it.getJSONObject("trip").getJSONArray("legs").getJSONObject(0).getJSONArray("maneuvers").getJSONObject(0).put("end_shape_index", 1.5) },
            { it.getJSONObject("trip").getJSONArray("legs").getJSONObject(0).getJSONArray("maneuvers").getJSONObject(0).put("travel_type", "car") },
            { it.getJSONObject("trip").getJSONArray("legs").getJSONObject(0).getJSONArray("maneuvers").getJSONObject(0).put("length", 0) }
        )
        mutations.forEach { mutate -> assertTrue(runCatching { parse(fixture().also(mutate)) }.isFailure) }
        assertTrue(runCatching { ValhallaRoadRouteEngine.parse(fixture().toString(), request.copy(origin = RoutePoint(0.0, 0.0)), "v1", 11_000, 2_000) }.isFailure)
        val error = runCatching { parse(JSONObject().put("error_code", 442)) }.exceptionOrNull()
        assertEquals(RoadRouteFailure.COVERAGE, (error as RoadRouteException).reason)
    }
    @Test fun payloadMinimizesPersonalDataAndConfigurationFailsClosed() = runBlocking {
        val payload = ValhallaRoadRouteEngine.payload(request).toString()
        assertFalse(payload.contains("Private label")); assertFalse(payload.contains("session"))
        assertEquals("motorcycle", JSONObject(payload).getString("costing"))
        val valid = ValhallaConfiguration("https://routing.example.org", "osm-2026-12", true)
        assertEquals("https://routing.example.org/route", valid.routeUrl().toString())
        for (endpoint in listOf("http://routing.example.org", "https://a:b@example.org", "https://example.org/?key=secret", "https://valhalla1.openstreetmap.de", "https://example.org/path"))
            assertNull(valid.copy(endpoint = endpoint).routeUrl())
        assertNull(valid.copy(motorcycleBetaAccepted = false).routeUrl())
        assertNull(valid.copy(mapVersion = "").routeUrl())
        val result = ValhallaRoadRouteEngine(valid, { false }).plan(request)
        assertEquals(RoadRouteFailure.CONSENT, (result.exceptionOrNull() as RoadRouteException).reason)
    }
    @Test fun cancelledOrChangedSessionCannotPublishLateResult() = runBlocking {
        val states = mutableListOf<RoadRoutingState>()
        val coordinator = RoadRouteCoordinator(this, states::add)
        val pending = CompletableDeferred<RoadRoutePlan>()
        val engine = object : RoadRouteEngine {
            override val id = "fixture"
            override suspend fun plan(request: RoadRouteRequest) = withContext(NonCancellable) { Result.success(pending.await()) }
        }
        coordinator.calculate(request, engine, { true }, { 2_000 }); yield()
        coordinator.cancel(); pending.complete(parse()); yield(); yield()
        assertEquals(RoadRouteStatus.IDLE, states.last().status)
        assertFalse(states.any { it.status == RoadRouteStatus.READY })
        coordinator.calculate(request, engine, { false }, { 2_000 }); yield()
        assertFalse(states.any { it.status == RoadRouteStatus.READY })
        coordinator.cancel()
    }
    @Test fun transportUsesPostWithoutIdentifiersAndRejectsHttpErrorsAndRevokedConsent() = runBlocking {
        val config = ValhallaConfiguration("https://routing.example.org", "osm-fixture", true)
        var allowed = true
        var status = 200
        var body = fixture().toString()
        var revoke = false
        var calls = 0
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            calls++
            assertEquals("POST", chain.request().method)
            assertNull(chain.request().url.query)
            assertEquals("no-store", chain.request().header("Cache-Control"))
            if (revoke) allowed = false
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(status).message("fixture")
                .body(body.toResponseBody()).build()
        }.build()
        val engine = ValhallaRoadRouteEngine(config, { allowed }, { 11_000 }, { 2_000 }, client)
        assertTrue(engine.plan(request).isSuccess)
        status = 400
        assertEquals(RoadRouteFailure.INVALID_RESPONSE, (engine.plan(request).exceptionOrNull() as RoadRouteException).reason)
        body = "{\"error_code\":442}"
        assertEquals(RoadRouteFailure.COVERAGE, (engine.plan(request).exceptionOrNull() as RoadRouteException).reason)
        status = 302
        assertEquals(RoadRouteFailure.NETWORK, (engine.plan(request).exceptionOrNull() as RoadRouteException).reason)
        status = 200; body = fixture().toString(); revoke = true
        assertEquals(RoadRouteFailure.CONSENT, (engine.plan(request).exceptionOrNull() as RoadRouteException).reason)
        assertEquals(5, calls)
        client.dispatcher.executorService.shutdown()
    }
    @Test fun plannedLineIsSeparateFromRecordedTraceAndSimulationsAreNotShown() {
        val plan = parse()
        val json = JSONObject(TripMapStyle.ownRoute(plan))
        assertEquals("LineString", json.getJSONObject("geometry").getString("type"))
        val coordinates = json.getJSONObject("geometry").getJSONArray("coordinates").getJSONArray(0)
        assertEquals(-89.2, coordinates.getDouble(0), .000001)
        assertTrue(JSONObject(TripMapStyle.ownRoute(plan.copy(isSimulated = true))).getJSONArray("features").length() == 0)
        assertNotEquals(TripMapStyle.ROUTE, TripMapStyle.OWN_ROUTE)
    }
    @Test fun unknownStaleMovingAndSimulatedGpsDoNotUnlockManualChanges() {
        val fix = LocationSample(10_000, 1_000, 13.7, -89.2, null, 0f, .5f, null, null, 5f, "gps", false)
        fun snapshot(sample: LocationSample = fix) = TripContextSnapshot(location = ContextValue(sample, ContextSource.ANDROID_GPS, 10_000, 1_000, .9f, 10_000))
        assertTrue(roadRouteManualAllowed(true, snapshot(), 2_000))
        assertFalse(roadRouteManualAllowed(true, snapshot(), 12_000))
        assertFalse(roadRouteManualAllowed(true, snapshot(fix.copy(speedMetersPerSec = 3f)), 2_000))
        assertFalse(roadRouteManualAllowed(true, snapshot(fix.copy(speedMetersPerSec = null)), 2_000))
        assertFalse(roadRouteManualAllowed(true, snapshot(fix.copy(isSimulated = true)), 2_000))
        assertTrue(roadRouteManualAllowed(false, TripContextSnapshot(), 2_000))
    }
}
