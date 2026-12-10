package com.gust4av033.appcopilotomoto

import android.content.Context
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlaceSearchDestinationTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val custom = TargetDestination("Plaza Central, San Salvador", 13.6929, -89.2182)

    @Before fun prepare() = clean()
    @After fun clean() {
        NavigationPreferences.planNextTripDestination(context, null)
        NavigationPreferences.saveCoordinates(context, NavigationDestination.HOME, "")
        NavigationPreferences.saveCoordinates(context, NavigationDestination.WORK, "")
        context.getSharedPreferences("place_search", Context.MODE_PRIVATE).edit().clear().commit()
        TripNavigationState.endSession()
    }

    @Test fun arbitraryDestinationIsPreparedPeekedAndConsumedOnceAtTripStart() {
        assertNull(NavigationPreferences.nextTripTarget(context))
        NavigationPreferences.planNextCustomDestination(context, custom)
        // Peek (UI) no consume; start consume lo transfiere una sola vez.
        assertEquals(custom, NavigationPreferences.nextTripTarget(context))
        assertEquals(custom, NavigationPreferences.consumeNextTripDestination(context))
        assertNull(NavigationPreferences.consumeNextTripDestination(context))
        assertNull(NavigationPreferences.nextTripTarget(context))
    }

    @Test fun favoritesArePreservedAndCustomAndFavoriteAreExclusive() {
        NavigationPreferences.saveCoordinates(context, NavigationDestination.HOME, "13.7,-89.2")
        NavigationPreferences.planNextTripDestination(context, NavigationDestination.HOME)
        assertEquals(NavigationDestination.HOME, NavigationPreferences.nextTripDestination(context))

        NavigationPreferences.planNextCustomDestination(context, custom)
        assertNull(NavigationPreferences.nextTripDestination(context)) // favorito deja de ser el próximo…
        assertEquals(TargetDestination("Casa", 13.7, -89.2),
            NavigationPreferences.coordinates(context, NavigationDestination.HOME)) // …pero sus datos se conservan
        assertEquals(custom, NavigationPreferences.nextTripTarget(context))

        NavigationPreferences.planNextTripDestination(context, NavigationDestination.HOME)
        assertNull(NavigationPreferences.nextCustomDestination(context))
        assertEquals(TargetDestination("Casa", 13.7, -89.2), NavigationPreferences.nextTripTarget(context))

        NavigationPreferences.planNextCustomDestination(context, custom)
        NavigationPreferences.planNextCustomDestination(context, null) // cancelar limpia solo lo preparado
        assertNull(NavigationPreferences.nextTripTarget(context))
        assertEquals(TargetDestination("Casa", 13.7, -89.2),
            NavigationPreferences.coordinates(context, NavigationDestination.HOME))
    }

    @Test fun choosingDestinationInSessionReplacesOwnAndStaleSessionIsIgnored() {
        TripNavigationState.beginSession(custom)
        assertEquals(custom, TripNavigationState.context.ownDestination)
        val other = TargetDestination("Otro lugar", 14.0, -89.5)
        TripNavigationState.chooseOwnDestination("sesion-anterior", other)
        assertEquals(custom, TripNavigationState.context.ownDestination)
        val session = TripNavigationState.context.sessionId
        TripNavigationState.chooseOwnDestination(session, other)
        assertEquals(other, TripNavigationState.context.ownDestination)
        TripNavigationState.chooseOwnDestination(session, null)
        assertNull(TripNavigationState.context.ownDestination)
        assertEquals(RoadRoutingState(), TripNavigationState.context.roadRouting)
    }

    @Test fun placeSearchConsentIsSeparateOffByDefaultAndEndpointMustBeHttps() {
        val prefs = PlaceSearchPreferences(context)
        assertFalse(prefs.consented())
        if (BuildConfig.PLACE_SEARCH_CONFIGURATION_EDITABLE) {
            assertEquals(PlaceSearchPreferences.DEFAULT_ENDPOINT, prefs.endpoint())
            assertEquals(PlaceSearchProviderMode.NOMINIM_MANUAL, prefs.mode())
            assertFalse(PlaceSearchPreferences.supportsLiveAutocomplete(prefs.endpoint(), prefs.mode()))

            // Una URL distinta por sí sola no habilita autocompletado sin modo compatible explícito.
            prefs.save("https://nominatim.example.org/", true)
            assertTrue(prefs.consented())
            assertEquals("https://nominatim.example.org", prefs.endpoint())
            assertEquals(PlaceSearchProviderMode.NOMINIM_MANUAL, prefs.mode())
            assertFalse(PlaceSearchPreferences.supportsLiveAutocomplete(prefs.endpoint(), prefs.mode()))

            // Nominatim público sigue en modo manual aunque se pase GEOAPIFY_WORKER.
            prefs.save(PlaceSearchPreferences.DEFAULT_ENDPOINT, true, PlaceSearchProviderMode.GEOAPIFY_WORKER)
            assertEquals(PlaceSearchProviderMode.NOMINIM_MANUAL, prefs.mode())
            assertFalse(PlaceSearchPreferences.supportsLiveAutocomplete(prefs.endpoint(), prefs.mode()))

            // Solo un endpoint HTTPS elegido explícitamente como Worker habilita sugerencias en vivo.
            prefs.save("https://places-worker.example/", true, PlaceSearchProviderMode.GEOAPIFY_WORKER)
            assertEquals(PlaceSearchProviderMode.GEOAPIFY_WORKER, prefs.mode())
            assertTrue(PlaceSearchPreferences.supportsLiveAutocomplete(prefs.endpoint(), prefs.mode()))
        } else {
            assertEquals(BuildConfig.PLACE_SEARCH_ENDPOINT, prefs.endpoint())
            assertEquals(PlaceSearchProviderMode.GEOAPIFY_WORKER, prefs.mode())
            assertTrue(PlaceSearchPreferences.supportsLiveAutocomplete(prefs.endpoint(), prefs.mode()))
            prefs.save("https://legacy.example", true, PlaceSearchProviderMode.NOMINIM_MANUAL)
            assertEquals(BuildConfig.PLACE_SEARCH_ENDPOINT, prefs.endpoint())
            assertEquals(PlaceSearchProviderMode.GEOAPIFY_WORKER, prefs.mode())
            assertTrue(prefs.consented())
        }

        // No autoriza Valhalla: consentimientos independientes.
        assertFalse(RoadRoutingPreferences(context).consented())
        if (BuildConfig.PLACE_SEARCH_CONFIGURATION_EDITABLE) {
            assertThrows(IllegalArgumentException::class.java) { prefs.save("http://example.org", true) }
            assertThrows(IllegalArgumentException::class.java) { prefs.save("https://user@example.org", true) }
        }
        prefs.save("https://ignored.example", false, PlaceSearchProviderMode.NOMINIM_MANUAL)
        assertFalse(prefs.consented())
    }

    @Test fun oldEndpointAndBooleanConsentAreNotMigratedToTheNewProvider() {
        context.getSharedPreferences("place_search", Context.MODE_PRIVATE).edit()
            .putString("endpoint", "https://nominatim.openstreetmap.org")
            .putString("place_search_provider_mode_v1", PlaceSearchProviderMode.NOMINIM_MANUAL.id)
            .putBoolean("place_search_consent_v1", true)
            .commit()

        val prefs = PlaceSearchPreferences(context)
        assertFalse(prefs.consented())
        if (BuildConfig.PLACE_SEARCH_CONFIGURATION_EDITABLE) {
            assertEquals(PlaceSearchPreferences.DEFAULT_ENDPOINT, prefs.endpoint())
        } else {
            assertEquals(BuildConfig.PLACE_SEARCH_ENDPOINT, prefs.endpoint())
            assertEquals(PlaceSearchProviderMode.GEOAPIFY_WORKER, prefs.mode())
        }
    }
}
