package com.gust4av033.appcopilotomoto

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotApp
import com.gust4av033.appcopilotomoto.presentation.CopilotScreen
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.LocalTripMapRenderer
import org.junit.Assert.assertEquals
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
class PrepareTripUiTest {
    @get:Rule(order = 0) val composeHost = RobolectricComposeHostRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    private val destination = TargetDestination("Plaza Central", 13.6929, -89.2182)
    private val now = 50_000L

    private fun app(
        state: CopilotUiState,
        actions: CopilotActions = CopilotActions(),
        screen: CopilotScreen = CopilotScreen.PREPARE_TRIP,
        scale: Float = 1f,
        navigate: (CopilotScreen) -> Unit = {}
    ) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalTripMapRenderer provides labeledTripMapRenderer(),
                LocalDensity provides Density(density.density, scale)
            ) {
                CopilotApp(state, screen, navigate, actions)
            }
        }
    }

    private fun prepared(now: Long = this.now) = CopilotUiState(
        nextTripTarget = destination,
        tripLocationEnabled = true,
        tripLocationAvailable = true,
        observedRouteAtElapsedMs = now,
        tripMap = TripMapSession(lastFix = ContextValue(
            LocationSample(1_000, now, 13.7010, -89.2070, null, 0f, 0f, null, null, 4f, "gps", false),
            ContextSource.ANDROID_GPS, 1_000, now, 1f, 30_000))
    )

    @Test fun previewShowsDestinationLinearDistanceAndNoInventedRoute() {
        var callbacks = 0
        app(prepared(), CopilotActions(
            onToggleTrip = { callbacks++ },
            onTripLocationChange = { callbacks++ },
            onPlaceSearch = { callbacks++ }
        ))

        compose.onNodeWithTag("prepare_trip_destination").assertExists()
        compose.onNodeWithText("Plaza Central").assertExists()
        compose.onNodeWithText("Distancia en línea recta", substring = true).assertExists()
        compose.onNodeWithText("Es una distancia en línea recta, no una ruta vial.").assertExists()
        compose.onNodeWithText("Sin ruta vial calculada.").assertExists()
        compose.onNodeWithText("Estimación inicial", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("prepare_trip_map").assertExists()
        assertEquals(0, callbacks)
    }

    @Test fun favoriteShareAndExternalActionsUseChosenDestination() {
        var favorite: TargetDestination? = null
        var shared: TargetDestination? = null
        var external: TargetDestination? = null
        app(prepared().copy(navigationAvailable = true), CopilotActions(
            onToggleFavorite = { favorite = it },
            onShareDestination = { shared = it },
            onOpenExternalDestination = { external = it }
        ))

        compose.onNodeWithTag("prepare_trip_favorite").performScrollTo().performClick()
        compose.onNodeWithTag("prepare_trip_share").performScrollTo().performClick()
        compose.onNodeWithTag("prepare_trip_external").performScrollTo().performClick()

        assertEquals(destination, favorite)
        assertEquals(destination, shared)
        assertEquals(destination, external)
    }

    @Test fun ownRouterOffersExplicitTripStartFromPreparedDestination() {
        var starts = 0
        var calculations = 0
        app(prepared().copy(roadRoutingLocalAvailable = true), CopilotActions(
            onToggleTrip = { starts++ }, onCalculateRoadRoute = { calculations++ }
        ), scale = 2f)
        val start = compose.onNodeWithText("Iniciar viaje para calcular la ruta").performScrollTo()
        assertEquals(0, starts)
        start.assertIsEnabled().performClick()
        assertEquals(1, starts)
        assertEquals(0, calculations)
    }

    @Test fun activeSessionShowsOwnDestinationWithoutFabricatingEta() {
        val active = destination.copy(label = "Destino de la sesión")
        app(CopilotUiState(
            tripActive = true,
            nextTripTarget = TargetDestination("Otro destino", 13.0, -89.0),
            navigationContext = TripNavigationContext(ownDestination = active)
        ))

        compose.onNodeWithText("Destino de la sesión").assertExists()
        compose.onNodeWithText("Destino de la sesión activa").assertExists()
        compose.onNodeWithTag("prepare_trip_active").assertExists()
        compose.onNodeWithText("Sin ruta vial calculada.").assertExists()
        compose.onNodeWithText(RuntimeEnvironment.getApplication()
            .getString(R.string.prepare_route_pending)).assertExists()
        compose.onNodeWithText("Estimación inicial", substring = true).assertDoesNotExist()
    }

    @Test fun activeSessionShowsRealRouteOnlyWhenPlanIsFreshAndMatchesDestination() {
        val plan = RoadRoutePlan(
            sessionId = "session-1", destination = destination, engineId = "valhalla",
            mapVersion = "2026.12",
            shape = listOf(RoutePoint(13.7010, -89.2070), RoutePoint(destination.latitude, destination.longitude)),
            distanceMeters = 12_000, durationSeconds = 900, maneuvers = emptyList(),
            calculatedAtEpochMs = 40_000, calculatedAtElapsedMs = 40_000,
            confidence = .9f, ttlMs = 900_000
        )
        app(CopilotUiState(
            tripActive = true,
            observedRouteAtElapsedMs = now,
            navigationContext = TripNavigationContext(
                sessionId = "session-1", ownDestination = destination,
                roadRouting = RoadRoutingState(RoadRouteStatus.READY, plan)
            )
        ))

        val context = RuntimeEnvironment.getApplication()
        compose.onNodeWithText(context.getString(R.string.road_route_estimate, 12.0, 15L)).assertExists()
        compose.onNodeWithText(context.getString(R.string.road_route_source, "2026.12")).assertExists()
    }

    @Test fun emptyDestinationIsExplicitAndReturnsToHome() {
        var screen: CopilotScreen? = null
        app(CopilotUiState(), screen = CopilotScreen.PREPARE_TRIP, navigate = { screen = it })

        compose.onNodeWithTag("prepare_trip_empty").assertExists()
        compose.onNodeWithText(RuntimeEnvironment.getApplication()
            .getString(R.string.prepare_empty_title)).assertExists()
        compose.onNodeWithText(RuntimeEnvironment.getApplication()
            .getString(R.string.prepare_empty_action)).performClick()
        assertEquals(CopilotScreen.HOME, screen)
    }

    @Test fun homeDestinationCardOpensPreviewWithoutStartingTrip() {
        var screen: CopilotScreen? = null
        var starts = 0
        app(prepared(), CopilotActions(onToggleTrip = { starts++ }),
            screen = CopilotScreen.HOME, navigate = { screen = it })

        compose.onNodeWithTag("home_destination_prepare").performScrollTo().performClick()

        assertEquals(CopilotScreen.PREPARE_TRIP, screen)
        assertEquals(0, starts)
    }

    @Test fun destinationWeatherAndRainWarningUseOnlyRealObservation() {
        val observation = WeatherObservation(
            temperatureCelsius = 24.0,
            condition = "rain",
            weatherCode = 61,
            windKmh = 12.0,
            currentEpochMs = 40_000,
            timeZoneId = "UTC",
            hourly = listOf(WeatherHour(60_000, 24.0, 80, 61))
        )
        app(prepared().copy(weather = WeatherUiState(
            enabled = true,
            area = WeatherArea.DESTINATION,
            destinationLabel = destination.label,
            hasTarget = true,
            refreshAvailable = true,
            data = ContextValue(observation, ContextSource.OPEN_METEO, 40_000, 40_000, .9f, 900_000),
            nowElapsedMs = now,
            nowEpochMs = 40_000
        )))

        compose.onNodeWithTag("prepare_trip_weather").assertExists()
        compose.onNodeWithText("24 °C").assertExists()
        compose.onNodeWithText("Lluvia").assertExists()
        compose.onNodeWithTag("prepare_trip_warnings").assertExists()
        compose.onNodeWithText(RuntimeEnvironment.getApplication()
            .getString(R.string.map_rain_warning)).assertExists()
    }

    @Test fun choosingSearchResultOpensPreviewWithoutStartingTrip() {
        val result = PlaceSearchResult("Plaza Central", "Plaza Central, San Salvador", 13.6929, -89.2182)
        var used: TargetDestination? = null
        var starts = 0
        var screen: CopilotScreen? = null
        app(
            CopilotUiState(
                placeSearchConsented = true,
                placeSearch = PlaceSearchSessionState(PlaceSearchStatus.RESULTS, listOf(result))
            ),
            CopilotActions(onUseAsDestination = { used = it }, onToggleTrip = { starts++ }),
            screen = CopilotScreen.HOME,
            navigate = { screen = it }
        )

        compose.onNodeWithTag("home_search").performClick()
        compose.onNodeWithTag("map_search_field").performTextInput("plaza")
        compose.onNodeWithTag("map_search_submit").onChild().performClick()
        compose.onNodeWithTag("map_search_use_0").onChild().performClick()

        assertEquals(TargetDestination("Plaza Central", 13.6929, -89.2182), used)
        assertEquals(CopilotScreen.PREPARE_TRIP, screen)
        assertEquals(0, starts)
    }

    @Test fun twoHundredPercentKeepsPreviewActionsReachable() {
        app(prepared(), scale = 2f)

        compose.onNodeWithTag("prepare_trip_destination").assertIsDisplayed()
        compose.onNodeWithTag("prepare_trip_favorite").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("prepare_trip_share").performScrollTo().assertIsDisplayed()
    }
}
