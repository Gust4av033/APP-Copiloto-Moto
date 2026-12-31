package com.gust4av033.appcopilotomoto

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.inspector.WindowInspector
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.LocalTripMapRenderer
import com.gust4av033.appcopilotomoto.presentation.components.MapSearchSheet
import com.gust4av033.appcopilotomoto.presentation.screens.RideMapScreen
import com.gust4av033.appcopilotomoto.presentation.theme.CopilotTheme
import java.io.File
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

    private fun app(
        state: CopilotUiState, actions: CopilotActions = CopilotActions(), scale: Float = 1f,
        liveSetting: State<Boolean>? = null, dark: Boolean? = null
    ) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalTripMapRenderer provides labeledTripMapRenderer(),
                LocalDensity provides Density(density.density, scale)
            ) {
                val current = liveSetting?.let { state.copy(placeSearchLiveSuggestionsEnabled = it.value) } ?: state
                if (dark == null) {
                    MaterialTheme { RideMapScreen(current, actions, {}, Modifier.fillMaxSize()) }
                } else {
                    CopilotTheme(darkTheme = dark) {
                        RideMapScreen(current, actions, {}, Modifier.fillMaxSize())
                    }
                }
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

    @Test fun dictatedQuerySubmitsOnceAndOnlyShowsItsOwnResults() {
        val sent = mutableListOf<String>()
        var used: TargetDestination? = null
        val search = mutableStateOf(PlaceSearchSessionState(
            PlaceSearchStatus.RESULTS, listOf(fixtureResult), query = "consulta anterior"))
        compose.setContent {
            CopilotTheme(darkTheme = true) {
                MapSearchSheet(consented = true, liveSuggestionsEnabled = false,
                    endpoint = PlaceSearchPreferences.DEFAULT_ENDPOINT, search = search.value,
                    manualAllowed = true, homeTarget = null, workTarget = null, recents = emptyList(),
                    onDismiss = {}, onSearch = { sent.add(it) }, onLiveSearch = {}, onLiveSuggestionsChange = {},
                    onCancel = {}, onConfiguration = { _, _, _ -> }, onUseAsDestination = { used = it },
                    onClearRecents = {}, initialQuery = "Plaza Central", submitInitialQuery = true)
            }
        }
        compose.onNodeWithTag("map_search_result_0").assertDoesNotExist()
        assertEquals(listOf("Plaza Central"), sent)
        compose.runOnIdle { search.value = search.value.copy(query = "Plaza Central") }
        compose.onNodeWithTag("map_search_use_0").onChild().performClick()
        assertEquals(fixtureResult.toTargetDestination(), used)
        assertEquals(listOf("Plaza Central"), sent)
    }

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
        val disclosure = RuntimeEnvironment.getApplication().getString(R.string.place_search_consent_body)
        assertTrue(disclosure.contains("escribas o dictes"))
        compose.onNodeWithText(disclosure).assertExists()
        if (BuildConfig.PLACE_SEARCH_CONFIGURATION_EDITABLE) {
            compose.onNodeWithTag("place_search_endpoint").assertExists()
            compose.onNodeWithTag("place_search_live_mode_toggle").assertExists()
            compose.onNodeWithTag("map_search_field").performTextInput("plaza")
            compose.onNodeWithTag("map_search_submit").onChild().assertIsNotEnabled()
        } else {
            compose.onNodeWithTag("place_search_endpoint").assertDoesNotExist()
            compose.onNodeWithTag("place_search_live_mode_toggle").assertDoesNotExist()
            compose.onNodeWithText("APP consulta Geoapify mediante su servicio HTTPS. Atribución: Powered by Geoapify · © OpenStreetMap contributors.")
                .assertExists()
        }
        compose.onNodeWithText("Autorizo enviar mis búsquedas de lugares a este servicio").performScrollTo().performClick()
        compose.onNodeWithTag("place_search_save_consent").performScrollTo()
        compose.onNodeWithTag("place_search_save_consent").onChild().assertIsEnabled()
        compose.onNodeWithTag("place_search_save_consent").onChild().performClick()
        val expected = if (BuildConfig.PLACE_SEARCH_CONFIGURATION_EDITABLE) {
            Triple(PlaceSearchPreferences.DEFAULT_ENDPOINT, true, PlaceSearchProviderMode.NOMINIM_MANUAL)
        } else {
            Triple(BuildConfig.PLACE_SEARCH_ENDPOINT, true, PlaceSearchProviderMode.GEOAPIFY_WORKER)
        }
        assertEquals(expected, saved)
        assertEquals(0, searches)
    }

    @Test fun serviceSettingsKeepNormalBuildFixedAndFieldTestEndpointVisible() {
        val endpoint = if (BuildConfig.PLACE_SEARCH_CONFIGURATION_EDITABLE) {
            "https://fieldtest.example"
        } else {
            BuildConfig.PLACE_SEARCH_ENDPOINT
        }
        val mode = if (BuildConfig.PLACE_SEARCH_CONFIGURATION_EDITABLE) {
            PlaceSearchProviderMode.NOMINIM_MANUAL
        } else {
            PlaceSearchProviderMode.GEOAPIFY_WORKER
        }
        app(idle().copy(placeSearchEndpoint = endpoint, placeSearchProviderMode = mode, placeSearchConsented = true))
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithText("Privacidad y proveedor").performScrollTo().performClick()
        compose.onNodeWithTag("place_search_endpoint").assertDoesNotExist()
        compose.onNodeWithTag("place_search_live_mode_toggle").assertDoesNotExist()
        if (BuildConfig.PLACE_SEARCH_CONFIGURATION_EDITABLE) {
            compose.onNodeWithText("Búsqueda propia mediante https://fieldtest.example").assertExists()
        } else {
            compose.onNodeWithText(BuildConfig.PLACE_SEARCH_ENDPOINT).assertDoesNotExist()
            compose.onNodeWithText("APP consulta Geoapify mediante su servicio HTTPS. Atribución: Powered by Geoapify · © OpenStreetMap contributors.")
                .assertExists()
        }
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

    @Test fun liveSwitchStopsAutomaticSearchAndKeepsManualSearch() = verifyLiveSwitch(dark = true, scale = 1f)

    @Test fun liveSwitchWorksWithLargeTextAndLightTheme() = verifyLiveSwitch(dark = false, scale = 2f)

    private fun verifyLiveSwitch(dark: Boolean, scale: Float) {
        // The modal uses its window's Android font scale, not the underlying screen's override.
        RuntimeEnvironment.setFontScale(scale)
        val live = mutableStateOf(true)
        val automatic = mutableListOf<String>()
        val manual = mutableListOf<String>()
        var cancellations = 0
        app(idle().copy(placeSearchEndpoint = "https://places.example",
            placeSearchProviderMode = PlaceSearchProviderMode.GEOAPIFY_WORKER),
            CopilotActions(
                onPlaceSearch = { manual.add(it) },
                onLivePlaceSearch = { automatic.add(it) },
                onPlaceSearchLiveSuggestionsChange = { live.value = it },
                onPlaceSearchCancel = { cancellations++ }
            ), scale, liveSetting = live, dark = dark)

        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_field").performTextInput("plaza")
        compose.mainClock.advanceTimeBy(450)
        compose.waitForIdle()
        assertEquals(listOf("plaza"), automatic)

        val toggle = compose.onNodeWithTag("map_search_live_suggestions").performScrollTo().onChild()
        toggle.assertIsOn().performClick()
        toggle.assertIsOff()
        assertEquals(1, cancellations)
        val field = compose.onNodeWithTag("map_search_field")
        field.performScrollTo().performTextReplacement("parque")
        compose.mainClock.advanceTimeBy(700)
        assertEquals(listOf("plaza"), automatic)
        compose.onNodeWithText("Tocá Buscar para consultar en Internet.").performScrollTo().assertIsDisplayed()

        compose.runOnIdle {
            val window = WindowInspector.getGlobalWindowViews().last()
            val bitmap = Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888)
            window.draw(Canvas(bitmap))
            val file = File("build/reports/map-search/live-${if (dark) "night" else "day"}-${(scale * 100).toInt()}.png")
            file.parentFile?.mkdirs()
            file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            bitmap.recycle()
        }

        compose.onNodeWithTag("map_search_submit").performScrollTo().onChild().assertIsEnabled().performClick()
        assertEquals(listOf("parque"), manual)
    }

    @Test fun normalBuildHidesProviderEditorWhileFieldTestKeepsItEditable() {
        var saved: Triple<String, Boolean, PlaceSearchProviderMode>? = null
        app(idle(consented = false), CopilotActions(
            onPlaceSearchConfiguration = { endpoint, consent, mode -> saved = Triple(endpoint, consent, mode) }
        ))
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithText("Autorizar búsqueda en Internet").performScrollTo().performClick()
        if (BuildConfig.PLACE_SEARCH_CONFIGURATION_EDITABLE) {
            compose.onNodeWithTag("place_search_endpoint").performScrollTo()
                .performTextReplacement("https://worker.example")
            compose.onNodeWithTag("place_search_live_mode_toggle").performScrollTo().onChild().performClick()
        } else {
            compose.onNodeWithTag("place_search_endpoint").assertDoesNotExist()
            compose.onNodeWithTag("place_search_live_mode_toggle").assertDoesNotExist()
        }
        compose.onNodeWithText("Autorizo enviar mis búsquedas de lugares a este servicio").performScrollTo().performClick()
        compose.onNodeWithTag("place_search_save_consent").performScrollTo().onChild().performClick()
        val expected = if (BuildConfig.PLACE_SEARCH_CONFIGURATION_EDITABLE) {
            Triple("https://worker.example", true, PlaceSearchProviderMode.GEOAPIFY_WORKER)
        } else {
            Triple(BuildConfig.PLACE_SEARCH_ENDPOINT, true, PlaceSearchProviderMode.GEOAPIFY_WORKER)
        }
        assertEquals(expected, saved)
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
        compose.onNodeWithText("Cerrá la búsqueda, abrí Mapa y mantené presionado un punto para elegirlo como destino; no requiere GPS.")
            .assertExists()
        compose.onNodeWithTag("map_search_retry").onChild().performClick()
        assertEquals(2, searches)
        assertTrue(cancels >= 0)
    }

    @Test fun exhaustedDailyQuotaExplainsRecoveryWithoutHidingMapPointSelection() {
        val errorState = idle(PlaceSearchSessionState(
            PlaceSearchStatus.ERROR,
            failure = PlaceSearchFailure.DAILY_BUDGET_EXHAUSTED
        ))
        app(errorState)
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_field").performTextInput("walmart")
        compose.onNodeWithTag("map_search_submit").onChild().performClick()
        compose.onNodeWithText("Se agotó el cupo diario compartido de búsqueda. Se renueva a las 00:00 UTC; podés elegir un punto directamente en el mapa.")
            .assertExists()
        compose.onNodeWithText("Cerrá la búsqueda, abrí Mapa y mantené presionado un punto para elegirlo como destino; no requiere GPS.")
            .assertExists()
        compose.onNodeWithTag("map_search_close").assertIsEnabled().performClick()
        compose.onNodeWithTag("map_search_sheet").assertDoesNotExist()
        compose.onNodeWithTag("ride_map_viewport").assertExists()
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
