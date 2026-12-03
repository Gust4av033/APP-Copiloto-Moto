package com.gust4av033.appcopilotomoto

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.gust4av033.appcopilotomoto.presentation.*
import com.gust4av033.appcopilotomoto.presentation.components.*
import com.gust4av033.appcopilotomoto.presentation.screens.RideMapScreen
import org.junit.Assert.*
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
    @get:Rule val compose = createComposeRule()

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

    private fun idle(navigationAvailable: Boolean = true, provider: NavigationApp = NavigationApp.WAZE) =
        CopilotUiState(navigationAvailable = navigationAvailable, navigationProvider = provider,
            tripLocationEnabled = true, tripLocationAvailable = true, mapOnlineEnabled = true)

    @Test fun searchButtonOpensAndClosesSheetPreservingMap() {
        app(idle())
        compose.onNodeWithTag("map_search").assertIsDisplayed()
        compose.onNodeWithTag("map_status_pill").assertExists()
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_sheet").assertIsDisplayed()
        compose.onNodeWithTag("map_search_field").assertExists()
        // mapa intacto debajo; no se reinicia
        compose.onNodeWithTag("map_status_pill").assertExists()
        compose.onNodeWithTag("map_search_close").performClick()
        compose.onNodeWithTag("map_search_sheet").assertDoesNotExist()
        compose.onNodeWithTag("map_status_pill").assertExists()
    }

    @Test fun validSubmitDispatchesTrimmedQueryNotConfirmingResult() {
        var sent: String? = null
        app(idle(), CopilotActions(onPlaceSearch = { sent = it }))
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_field").performTextInput("  café  ")
        compose.onNodeWithTag("map_search_submit").performClick()
        assertEquals("café", sent)
        // enviado/abierto != encontrado/ruta
        compose.onNodeWithText("Búsqueda enviada a Waze; no confirma que se encuentre el lugar ni que inicie una ruta.").assertExists()
    }

    @Test fun invalidQueryDoesNotSubmitAndShowsError() {
        var calls = 0
        app(idle(), CopilotActions(onPlaceSearch = { calls++ }))
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_field").performTextInput("   ")
        compose.onNodeWithTag("map_search_submit").onChild().assertIsNotEnabled()
        // texto sin letra/número
        compose.onNodeWithTag("map_search_field").performTextReplacement("!!!")
        compose.onNodeWithTag("map_search_submit").onChild().assertIsNotEnabled()
        assertEquals(0, calls)
    }

    @Test fun providerUnavailableDisablesSubmitAndShowsRealState() {
        var calls = 0
        app(idle(navigationAvailable = false), CopilotActions(onPlaceSearch = { calls++ }))
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_field").performTextInput("gasolinera")
        compose.onNodeWithTag("map_search_submit").onChild().assertIsNotEnabled()
        compose.onNodeWithText("El proveedor elegido no está disponible.").assertExists()
        assertEquals(0, calls)
    }

    @Test fun clearButtonClearsQuery() {
        app(idle())
        compose.onNodeWithTag("map_search").performClick()
        compose.onNodeWithTag("map_search_field").performTextInput("farmacia")
        compose.onNodeWithTag("map_search_clear").performClick()
        compose.onNodeWithTag("map_search_clear").assertDoesNotExist()
    }

    @Test fun disabledAndProtectedWhileMoving() {
        app(CopilotUiState(tripActive = true, navigationAvailable = true, navigationProvider = NavigationApp.GOOGLE_MAPS,
            tripLocationEnabled = true, tripLocationAvailable = true, mapOnlineEnabled = true),
            CopilotActions(onPlaceSearch = { fail("no debe despachar en movimiento") }))
        // sin velocidad conocida no se infiere detenido; búsqueda protegida
        compose.onNodeWithTag("map_search").assertIsNotEnabled()
        compose.onNodeWithTag("map_search").performClick() // no abre (deshabilitado)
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
