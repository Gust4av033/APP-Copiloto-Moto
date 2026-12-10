package com.gust4av033.appcopilotomoto

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.gust4av033.appcopilotomoto.presentation.*
import com.gust4av033.appcopilotomoto.presentation.components.*
import com.gust4av033.appcopilotomoto.presentation.theme.CopilotTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class RoadRoutingUiTest {
    @get:Rule(order = 0) val composeHost = RobolectricComposeHostRule()
    @get:Rule(order = 1) val compose = createComposeRule()
    private fun render(state: CopilotUiState, actions: CopilotActions, scale: Float = 1f) {
        compose.setContent {
            CopilotTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { RoadRoutingCard(state, actions) }
                }
            }
        }
    }
    @Test fun renderNeverDispatchesAndUnconfiguredCalculateIsDisabled() {
        var dispatched = 0
        render(CopilotUiState(), CopilotActions(onCalculateRoadRoute = { dispatched++ }), 2f)
        compose.onNodeWithText("Calcular ruta propia").assertIsNotEnabled()
        compose.onNodeWithText("Configurar motor propio").performScrollTo().performClick()
        compose.onNodeWithText("Permitir envío de origen y destino a este servidor").performScrollTo().assertExists()
        assertEquals(0, dispatched)
    }
    @Test fun activeUnknownSpeedCannotConfigureOrCalculateButCanCancelAtLargeFont() {
        var cancelled = 0
        render(CopilotUiState(tripActive = true, navigationContext = TripNavigationContext(sessionId = "fixture",
            roadRouting = RoadRoutingState(RoadRouteStatus.CALCULATING))),
            CopilotActions(onCancelRoadRoute = { cancelled++ }), 2f)
        compose.onNodeWithText("Calcular ruta propia").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Configurar motor propio").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Cancelar cálculo").performScrollTo().performClick()
        assertEquals(1, cancelled)
    }
}
