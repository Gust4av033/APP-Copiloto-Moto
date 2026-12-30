package com.gust4av033.appcopilotomoto

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class RoadRoutingUiTest {
    @get:Rule(order = 0) val composeHost = RobolectricComposeHostRule()
    @get:Rule(order = 1) val compose = createComposeRule()
    private fun render(state: CopilotUiState, actions: CopilotActions, scale: Float = 1f, dark: Boolean = false) {
        compose.setContent {
            CopilotTheme(darkTheme = dark) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            RoadRoutingCard(state, actions)
                        }
                    }
                }
            }
        }
    }

    @Test fun includedEngineCanCalculateWithoutRemoteConsent() = localEngineView(dark = true, scale = 1f)

    @Test fun includedEngineRemainsReachableInLightThemeAndLargeText() = localEngineView(dark = false, scale = 2f)

    private fun localEngineView(dark: Boolean, scale: Float) {
        var sent = 0
        val now = 2_000L
        val sample = LocationSample(1_700_000_000_000, now, 13.7, -89.2,
            null, 0f, .1f, null, null, 5f, "test fixture", false)
        val fix = ContextValue(sample, ContextSource.ANDROID_GPS, sample.epochMs, now, .9f, 10_000)
        render(CopilotUiState(tripActive = true, observedRoute = TripContextSnapshot(location = fix),
            observedRouteAtElapsedMs = now, roadRoutingLocalAvailable = true,
            navigationContext = TripNavigationContext(sessionId = "fixture",
                ownDestination = TargetDestination("Destino de prueba", 13.69, -89.19))),
            CopilotActions(onCalculateRoadRoute = { sent++ }), scale, dark)
        compose.onNodeWithText("Motor local · El Salvador. El cálculo vial funciona sin conexión. © OpenStreetMap contributors")
            .performScrollTo().assertIsDisplayed()
        val calculate = compose.onNodeWithText("Calcular ruta propia").performScrollTo().assertIsEnabled()
        compose.runOnIdle {
            assertEquals(0, sent)
            val view = (compose as AndroidComposeTestRule<*, *>).activity.window.decorView
            val file = File("build/reports/road-routing/local-${if (dark) "night" else "day"}-${(scale * 100).toInt()}.png")
            file.parentFile?.mkdirs()
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            bitmap.recycle()
        }
        calculate.performClick()
        assertEquals(1, sent)
    }
    @Test fun liveEtaInDarkTheme() = liveEtaView(dark = true, scale = 1f)
    @Test fun liveEtaInLightThemeWithLargeText() = liveEtaView(dark = false, scale = 2f)

    private fun liveEtaView(dark: Boolean, scale: Float) {
        val now = 10_000L
        val goal = TargetDestination("Destino de prueba", 13.69, -89.19)
        val plan = RoadRoutePlan("fixture", goal, LocalValhallaRoadRouteEngine.ENGINE_ID, "test",
            listOf(RoutePoint(13.7, -89.2), RoutePoint(goal.latitude, goal.longitude)),
            2_000, 300, emptyList(), 1_700_000_000_000L, now, .9f, 300_000L)
        val progress = ContextValue(RoadProgress(RoadPosition.ON_ROUTE, 1_500, 220, 1_700_000_220_000L),
            ContextSource.APP_ROAD_ROUTE, 1_700_000_000_000L, now, .9f, 8_000)
        val state = CopilotUiState(tripActive = true, observedRouteAtElapsedMs = now, roadRoutingLocalAvailable = true,
            navigationContext = TripNavigationContext(sessionId = "fixture", ownDestination = goal,
                roadRouting = RoadRoutingState(RoadRouteStatus.READY, plan, progress = progress)))
        render(state, CopilotActions(), scale, dark)
        compose.onNodeWithText("4 min estimados", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Plan inicial", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Ruta calculada").assertExists()
        compose.runOnIdle {
            val view = (compose as AndroidComposeTestRule<*, *>).activity.window.decorView
            val file = File("build/reports/road-routing/live-eta-${if (dark) "night" else "day"}-${(scale * 100).toInt()}.png")
            file.parentFile?.mkdirs()
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            bitmap.recycle()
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
