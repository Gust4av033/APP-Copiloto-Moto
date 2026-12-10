package com.gust4av033.appcopilotomoto

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TripBasemapPreparationTest {
    private val normal = """{"version":8,"sources":{"app-planned-road-route":{"type":"geojson","data":{"type":"FeatureCollection","features":[]}}},"layers":[{"id":"background","type":"background"},{"id":"highway-name-primary","type":"symbol","source":"openmaptiles"},{"id":"app-planned-road-route","type":"line","source":"app-planned-road-route"},{"id":"trip-motorcycle-3d","type":"fill-extrusion","source":"trip-motorcycle-3d"}]}"""
    private val imagery = AuthorizedImagery("https://imagery.example.org/{z}/{x}/{y}.jpg", "TEST ATTRIBUTION", "test-license", "fixture-coverage", "fixture-date", 18, 1.0)
    @Test fun normalRemainsIndependentAndUnconfiguredPhotographyIsDisabled() {
        assertTrue(TripBasemapPreparation.available(TripBasemap.NORMAL))
        assertFalse(TripBasemapPreparation.available(TripBasemap.SATELLITE))
        assertFalse(TripBasemapPreparation.available(TripBasemap.HYBRID))
        assertEquals(normal, TripBasemapPreparation.preparedStyle(normal, TripBasemap.HYBRID, null))
        assertEquals(normal, TripBasemapPreparation.preparedStyle(normal, TripBasemap.SATELLITE, imagery.copy(licenseReference = "")))
    }
    @Test fun preparedHybridRetainsLabelsRouteAndMotorcycleWithoutMutatingSources() {
        for (mode in listOf(TripBasemap.SATELLITE, TripBasemap.HYBRID)) {
            val style = JSONObject(TripBasemapPreparation.preparedStyle(normal, mode, imagery))
            assertEquals(JSONObject(normal).getJSONObject("sources").getJSONObject("app-planned-road-route").toString(),
                style.getJSONObject("sources").getJSONObject("app-planned-road-route").toString())
            val layers = style.getJSONArray("layers")
            val ids = (0 until layers.length()).map { layers.getJSONObject(it).getString("id") }
            assertTrue(ids.containsAll(listOf("authorized-imagery", "app-planned-road-route", "trip-motorcycle-3d")))
            assertEquals(mode == TripBasemap.HYBRID, ids.contains("highway-name-primary"))
        }
    }
}
