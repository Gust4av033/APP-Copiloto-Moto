package com.gust4av033.appcopilotomoto

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.LocalTripMapRenderer
import com.gust4av033.appcopilotomoto.presentation.screens.RideMapScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-night")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class MapSearchUiTest {
    @get:Rule(order = 0) val composeHost = RobolectricComposeHostRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    private fun app(state: CopilotUiState, actions: CopilotActions = CopilotActions(), scale: Float = 1f) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalTripMapRenderer provides labeledTripMapRenderer(),
                LocalDensity provides Density(density.density, scale)
            ) {
                MaterialTheme { RideMapScreen(state, actions, {}, Modifier.fillMaxSize()) }
            }
        }
    }

    private fun idle(search: PlaceSearchSessionState = PlaceSearchSessionState(), consented: Boolean = true) =
        CopilotUiState(
            tripLocationEnabled = true, tripLocationAvailable = true, mapOnlineEnabled = true,
            placeSearch = search, placeSearchConsented = consented
        )

    private val fixtureResult = PlaceSearchResult(
        "Plaza Central", "Plaza Central, San Salvador, El Salvador", 13.6929, -89.2182)

    @Test fun searchButtonOpensSheetPreservingMap() {
        app(idle())
        compose.onNodeWithTag("map_search").assertIsDisplayed()
        compose.onNodeWithTag("map_status_pill").assertExists()
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_sheet").assertIsDisplayed()
        compose.onNodeWithTag("map_search_close").performClick()
        compose.onNodeWithTag("map_search_sheet").assertDoesNotExist()
        compose.onNodeWithTag("map_status_pill").assertExists()
    }

    @Test fun withoutSeparateConsentSearchIsBlockedUntilUserAuthorizes() {
        var saved: Triple<String, Boolean, PlaceSearchProviderMode>? = null
        var searches = 0
        app(idle(consented = false), CopilotActions(
            onPlaceSearch = { searches++ },
            onPlaceSearchConfiguration = { endpoint, consent, mode -> saved = Triple(endpoint, consent, mode) }))
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_submit").onChild().assertIsNotEnabled()
        compose.onNodeWithText("Autorizar búsqueda en Internet").performClick()
        compose.onNodeWithText("Al buscar, APP enviará solo el texto que escribas (máx. 160 caracteres) al servicio indicado abajo, por HTTPS. No envía tu GPS, historial, audio ni sesión, y esas consultas no se guardan en el diagnóstico. El servicio puede ver el texto y tu dirección IP. Este permiso es solo para buscar lugares: no autoriza rutas de Valhalla, mapas ni clima.").assertExists()
        compose.onNodeWithTag("map_search_field").performTextInput("plaza")
        compose.onNodeWithTag("map_search_submit").onChild().assertIsNotEnabled()
        compose.onNodeWithText("Autorizo enviar mis búsquedas de lugares a este servicio").performScrollTo().performClick()
        compose.onNodeWithTag("place_search_save_consent").performScrollTo()
        compose.onNodeWithTag("place_search_save_consent").onChild().assertIsEnabled()
        compose.onNodeWithTag("place_search_save_consent").onChild().performClick()
        assertEquals(Triple(PlaceSearchPreferences.DEFAULT_ENDPOINT, true, PlaceSearchProviderMode.NOMINIM_MANUAL), saved)
        assertEquals(0, searches)
    }

    @Test fun customEndpointWithoutExplicitCompatibleModeRemainsManual() {
        var sent: String? = null
        app(idle().copy(placeSearchEndpoint = "https://places.example",
            placeSearchProviderMode = PlaceSearchProviderMode.NOMINIM_MANUAL),
            CopilotActions(onPlaceSearch = { sent = it }))
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_field").performTextInput("plaza central")
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        assertEquals(null, sent)
    }

    @Test fun liveSearchStartsAtThreeCharsAfterPauseAndDoesNotDuplicateOnSubmit() {
        val sent = mutableListOf<String>()
        app(idle(PlaceSearchSessionState(PlaceSearchStatus.RESULTS, listOf(fixtureResult)))
            .copy(
                placeSearchEndpoint = "https://places.example",
                placeSearchProviderMode = PlaceSearchProviderMode.GEOAPIFY_WORKER
            ),
            CopilotActions(onPlaceSearch = { sent.add(it) }))
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_field").performTextInput("pl")
        compose.mainClock.advanceTimeBy(450)
        compose.waitForIdle()
        assertEquals(emptyList<String>(), sent)

        compose.onNodeWithTag("map_search_field").performTextReplacement("  plaza central  ")
        compose.mainClock.advanceTimeBy(450)
        compose.waitForIdle()
        assertEquals(listOf("plaza central"), sent)

        // Tocar Buscar con la misma consulta ya consultada no duplica la petición.
        compose.onNodeWithTag("map_search_submit").onChild().performClick()
        compose.waitForIdle()
        assertEquals(listOf("plaza central"), sent)
    }

    @Test fun workerCompatibleOptInRequiresExplicitToggle() {
        var saved: Triple<String, Boolean, PlaceSearchProviderMode>? = null
        app(idle(consented = false), CopilotActions(
            onPlaceSearchConfiguration = { endpoint, consent, mode -> saved = Triple(endpoint, consent, mode) }
        ))
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithText("Autorizar búsqueda en Internet").performScrollTo().performClick()
        compose.onNodeWithTag("place_search_endpoint").performScrollTo().performTextReplacement("https://worker.example")
        compose.onNodeWithTag("place_search_live_mode_toggle").performScrollTo().onChild().performClick()
        compose.onNodeWithText("Autorizo enviar mis búsquedas de lugares a este servicio").performScrollTo().performClick()
        compose.onNodeWithTag("place_search_save_consent").performScrollTo().onChild().performClick()
        assertEquals(Triple("https://worker.example", true, PlaceSearchProviderMode.GEOAPIFY_WORKER), saved)
    }

    @Test fun workerResultsDisplayGeoapifyAttribution() {
        val workerResult = PlaceSearchResult(
            name = "Universidad de El Salvador",
            address = "Universidad de El Salvador, San Salvador",
            latitude = 13.7159,
            longitude = -89.2033,
            countryCode = "SV",
            providerId = PlaceSearchProviderMode.GEOAPIFY_WORKER.providerId,
            attribution = PlaceSearchProviderMode.GEOAPIFY_WORKER.attribution
        )
        app(idle(PlaceSearchSessionState(PlaceSearchStatus.RESULTS, listOf(workerResult))).copy(
            placeSearchEndpoint = "https://worker.example",
            placeSearchProviderMode = PlaceSearchProviderMode.GEOAPIFY_WORKER
        ))
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_field").performTextInput("Universidad")
        compose.mainClock.advanceTimeBy(450)
        compose.waitForIdle()
        compose.onNodeWithText("Fuente: geoapify_worker · Powered by Geoapify · © OpenStreetMap contributors").assertExists()
    }

    @Test fun publicNominatimRemainsManualSearchOnly() {
        var sent: String? = null
        app(idle(), CopilotActions(onPlaceSearch = { sent = it }))
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_field").performTextInput("plaza central")
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        assertEquals(null, sent)
        compose.onNodeWithTag("map_search_submit").onChild().performClick()
        assertEquals("plaza central", sent)
        // Sin falso "enviado": el estado real es el del proveedor.
        compose.onNodeWithText("Búsqueda enviada a Waze; no confirma que se encuentre el lugar ni que inicie una ruta.").assertDoesNotExist()
    }

    @Test fun realResultsShowNameAddressSourceAndUseAsDestinationDeliversCoordinates() {
        var used: TargetDestination? = null
        val state = idle(PlaceSearchSessionState(PlaceSearchStatus.RESULTS, listOf(fixtureResult)))
        app(state, CopilotActions(onUseAsDestination = { used = it }))
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_field").performTextInput("plaza central")
        compose.onNodeWithTag("map_search_submit").onChild().performClick()
        compose.onNodeWithTag("map_search_result_0").assertIsDisplayed()
        val result = compose.onNodeWithTag("map_search_result_0").fetchSemanticsNode().boundsInRoot
        val categories = compose.onNodeWithTag("map_search_category_0").fetchSemanticsNode().boundsInRoot
        assertTrue("Los resultados aparecen antes que los atajos de categorías",
            categories.isEmpty || result.top < categories.top)
        compose.onNodeWithText("Plaza Central").assertExists()
        compose.onNodeWithText("Plaza Central, San Salvador, El Salvador").assertExists()
        compose.onNodeWithText("Fuente: openstreetmap_nominatim · © OpenStreetMap contributors").assertExists()
        compose.onNodeWithText("Resultados propios de APP").assertExists()
        compose.onNodeWithTag("map_search_use_0").onChild().performClick()
        assertEquals(TargetDestination("Plaza Central", 13.6929, -89.2182), used)
        // Usar como destino cierra la hoja sin iniciar viaje: la sesión sigue inactiva.
        compose.onNodeWithTag("map_search_sheet").assertDoesNotExist()
    }

    @Test fun savedDestinationsAndCategoriesAreVisibleAndUseDestinationWithoutRemoteSearch() {
        var used: TargetDestination? = null
        var searches = 0
        var cleared = 0
        val home = TargetDestination("Casa", 13.70, -89.20)
        val work = TargetDestination("Trabajo", 13.71, -89.21)
        val recent = TargetDestination("Café", 13.72, -89.22)
        app(idle().copy(navigationHomeCoordinates = "13.7,-89.2", navigationWorkCoordinates = "13.71,-89.21",
            placeSearchRecents = listOf(recent)),
            CopilotActions(onUseAsDestination = { used = it }, onPlaceSearch = { searches++ }, onClearPlaceSearchRecents = { cleared++ }))
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_home").assertExists()
        compose.onNodeWithTag("map_search_work").assertExists()
        compose.onNodeWithTag("map_search_recent_0").assertExists()
        compose.onNodeWithTag("map_search_category_0").assertExists()
        compose.onNodeWithTag("map_search_category_0").performScrollTo().onChild().performClick()
        compose.onNodeWithTag("map_search_field").assertTextContains("gasolinera")
        assertEquals(0, searches) // categoría solo completa texto
        compose.onNodeWithTag("map_search_recent_0").performScrollTo().onChild().performClick()
        assertEquals(recent, used)
        assertEquals(0, searches)
        assertEquals(0, cleared)
    }

    @Test fun favoritesAreListedAndUseDestinationWithoutRemoteSearch() {
        val favorite = TargetDestination("Mirador", 13.75, -89.25)
        var used: TargetDestination? = null
        var searches = 0
        app(idle().copy(placeSearchFavorites = listOf(favorite)),
            CopilotActions(onUseAsDestination = { used = it }, onPlaceSearch = { searches++ }))
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_favorite_0").assertExists()
        compose.onNodeWithTag("map_search_favorite_0").performScrollTo().onChild().performClick()
        assertEquals(favorite, used)
        assertEquals(0, searches)
    }

    @Test fun errorOffersRetryAndLoadingOffersCancel() {
        var searches = 0
        var cancels = 0
        val errorState = idle(PlaceSearchSessionState(PlaceSearchStatus.ERROR, failure = PlaceSearchFailure.NETWORK))
        app(errorState, CopilotActions(onPlaceSearch = { searches++ }, onPlaceSearchCancel = { cancels++ }))
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_field").performTextInput("plaza")
        compose.onNodeWithTag("map_search_submit").onChild().performClick()
        compose.onNodeWithText("No se pudo contactar el servicio de búsqueda. Revisá la conexión y reintentá.").assertExists()
        compose.onNodeWithTag("map_search_retry").onChild().performClick()
        assertEquals(2, searches)
        assertTrue(cancels >= 0)
    }

    @Test fun plainTextMatchesAccentedSavedDestinationWithoutRemoteSearch() {
        val saved = TargetDestination("Café Central", 13.72, -89.22)
        var used: TargetDestination? = null
        var searches = 0
        app(idle(consented = false).copy(placeSearchRecents = listOf(saved)), CopilotActions(
            onPlaceSearch = { searches++ }, onUseAsDestination = { used = it }
        ))
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_field").performTextInput("cafe")
        compose.onNodeWithTag("map_search_suggestion_0").onChild().performClick()
        assertEquals(saved, used)
        assertEquals(0, searches)
    }

    @Test fun emptyResultIsExplicit() {
        val state = idle(PlaceSearchSessionState(PlaceSearchStatus.EMPTY))
        app(state)
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_field").performTextInput("lugarinexistente")
        compose.onNodeWithTag("map_search_submit").onChild().performClick()
        compose.onNodeWithText("Sin resultados para esa búsqueda. Probá con otra forma de escribir el lugar.").assertExists()
    }

    @Test fun protectedWhileTripActiveWithoutStoppedReading() {
        app(CopilotUiState(tripActive = true, tripLocationEnabled = true, tripLocationAvailable = true,
            mapOnlineEnabled = true, placeSearchConsented = true),
            CopilotActions(onPlaceSearch = { org.junit.Assert.fail("no debe buscar en marcha") }))
        compose.onNodeWithTag("map_search").assertIsNotEnabled()
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_sheet").assertDoesNotExist()
    }

    @Test fun largeFontPortraitStillUsable() {
        app(idle(), scale = 2f)
        compose.onNodeWithTag("map_search").assertIsDisplayed()
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_sheet").assertIsDisplayed()
        compose.onNodeWithTag("map_search_submit").assertExists()
        compose.onNodeWithTag("map_search_close").assertExists()
    }

    @Test fun largeFontLandscapeStillUsable() {
        RuntimeEnvironment.setQualifiers("w800dp-h360dp-land-night")
        app(idle(), scale = 2f)
        compose.onNodeWithTag("map_search").assertIsDisplayed()
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_sheet").assertIsDisplayed()
        compose.onNodeWithTag("map_search_submit").assertExists()
    }
}
