package com.gust4av033.appcopilotomoto

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.gust4av033.appcopilotomoto.presentation.CopilotApp
import com.gust4av033.appcopilotomoto.presentation.CopilotScreen
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.AudioDevicesUi
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35], qualifiers="w360dp-h800dp-night")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeDashboardUiTest {
    @get:Rule(order = 0) val composeHost = RobolectricComposeHostRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    private fun app(
        state: CopilotUiState = CopilotUiState(),
        actions: CopilotActions = CopilotActions(),
        scale: Float = 1f,
        screen: CopilotScreen = CopilotScreen.HOME,
        navigate: (CopilotScreen) -> Unit = {}
    ) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                CopilotApp(state, screen, navigate, actions)
            }
        }
    }

    @Test fun activeHomeKeepsStopAndDisablesManualSearchWithUnknownMotion() {
        var stops = 0
        var searches = 0
        app(state = CopilotUiState(tripActive = true),
            actions = CopilotActions(onToggleTrip = { stops++ }, onPlaceSearch = { searches++ }))
        compose.onNodeWithTag("home_map_status").assertExists()
        compose.onNodeWithTag("home_search").assertIsNotEnabled()
        compose.onNodeWithTag("ride_stop_hold").assertExists()
        compose.onNodeWithTag("ride_stop_hold").performTouchInput { click() }
        compose.runOnIdle { org.junit.Assert.assertEquals(0, stops); org.junit.Assert.assertEquals(0, searches) }
    }

    @Test fun gpsOffShowsHonestEmptyStateAndNoRuntimeCallbacks() {
        var callbacks = 0
        app(actions = CopilotActions(
            onToggleTrip = { callbacks++ },
            onTripLocationChange = { callbacks++ },
            onManualTripCommand = { callbacks++ }
        ))
        compose.onNodeWithTag("home_map_status").assertExists()
        compose.onNodeWithText(RuntimeEnvironment.getApplication().getString(R.string.home_dashboard_overview))
            .performClick()
        compose.onNodeWithText(
            RuntimeEnvironment.getApplication().getString(R.string.home_map_empty_gps_off),
            substring = true
        ).assertExists()
        assert(callbacks == 0)
    }

    @Test fun homeDashboardExposesSearchWeatherHistoryAndAllFiveDestinations() {
        app()
        compose.onNodeWithTag("home_search").assertExists()
        compose.onNodeWithText(RuntimeEnvironment.getApplication().getString(R.string.home_dashboard_search_title))
            .assertExists()
        listOf("home", "map", "motorcycle", "trip", "settings").forEach {
            compose.onNodeWithTag("nav_$it").assertExists()
        }
        compose.onNodeWithTag("home_search").assertIsDisplayed()
        compose.onNodeWithText(RuntimeEnvironment.getApplication().getString(R.string.weather_title))
            .assertIsDisplayed()
        compose.onNodeWithText(RuntimeEnvironment.getApplication().getString(R.string.home_dashboard_history))
            .assertDoesNotExist()
        compose.onNodeWithText(RuntimeEnvironment.getApplication().getString(R.string.home_dashboard_overview))
            .performClick()
        compose.onNodeWithText(RuntimeEnvironment.getApplication().getString(R.string.home_dashboard_weather_open))
            .assertExists()
        compose.onNodeWithText(RuntimeEnvironment.getApplication().getString(R.string.home_dashboard_history))
            .assertExists()
    }

    @Test fun homeSearchOpensRealSearchSheetWithoutSubmitting() {
        var searches = 0
        app(actions = CopilotActions(onPlaceSearch = { searches++ }))
        compose.onNodeWithTag("home_search").performClick()
        compose.onNodeWithTag("map_search_sheet").assertExists()
        compose.onNodeWithTag("map_search_field").performTextInput("plaza")
        assert(searches == 0)
        compose.onNodeWithTag("map_search_close").performClick()
        compose.onNodeWithTag("map_search_sheet").assertDoesNotExist()
    }

    @Test fun explicitMainMapDockStartStartsTripWithoutNavigating() {
        var starts = 0
        var screen: CopilotScreen? = null
        app(actions = CopilotActions(onToggleTrip = { starts++ }), screen = CopilotScreen.MAP, navigate = { screen = it })
        compose.onNodeWithTag("map_start").performClick()
        assert(starts == 1)
        assert(screen == null)
    }

    @Test fun activeDockRequiresSustainedPressAndStopsWithoutNavigating() {
        var stops = 0
        var screen: CopilotScreen? = null
        app(
            state = CopilotUiState(tripActive = true, tripLocationEnabled = true),
            actions = CopilotActions(onToggleTrip = { stops++ }),
            screen = CopilotScreen.MAP,
            navigate = { screen = it }
        )
        compose.onNodeWithTag("map_stop").performTouchInput { click() }
        compose.runOnIdle { assert(stops == 0) }
        compose.onNodeWithTag("map_stop").performTouchInput { longClick(durationMillis = 800) }
        compose.runOnIdle { assert(stops == 1) }
        assert(screen == null)
    }

    @Test fun dockCannotStartWhileSavedHeadsetSelectionIsMissing() {
        var starts = 0
        app(
            state = CopilotUiState(audioDevices = AudioDevicesUi(selectionMissing = true)),
            screen = CopilotScreen.MAP,
            actions = CopilotActions(onToggleTrip = { starts++ })
        )
        compose.onNodeWithTag("map_start").assertIsNotEnabled()
        compose.onNodeWithTag("map_motorcycle").assertIsEnabled()
        compose.onNodeWithTag("map_settings").assertIsEnabled()
        assert(starts == 0)
    }

    @Test fun motorcycleAndSettingsDockNavigateWithoutTripCallbacks() {
        var callbacks = 0
        var screens = mutableListOf<CopilotScreen>()
        app(actions = CopilotActions(onToggleTrip = { callbacks++ }), screen = CopilotScreen.MAP,
            navigate = { screens += it })
        compose.onNodeWithTag("map_motorcycle").performClick()
        compose.onNodeWithTag("map_settings").performClick()
        assert(callbacks == 0)
        assert(screens == listOf(CopilotScreen.MOTORCYCLE, CopilotScreen.SETTINGS))
    }

    @Test fun statusSheetOpensWithoutStartingGpsMicrophoneOrTrip() {
        var callbacks = 0
        app(actions = CopilotActions(
            onToggleTrip = { callbacks++ },
            onToggleListening = { callbacks++ },
            onTripLocationChange = { callbacks++ }
        ))
        compose.onNodeWithText(
            RuntimeEnvironment.getApplication().getString(R.string.home_map_sheet_open)
        ).assertDoesNotExist()
        compose.onNodeWithContentDescription(
            RuntimeEnvironment.getApplication().getString(R.string.home_map_sheet_open)
        ).performClick()
        compose.onNodeWithText(
            RuntimeEnvironment.getApplication().getString(R.string.home_map_sheet_title)
        ).assertExists()
        assert(callbacks == 0)
    }

    @Test fun dockRemainsTouchableAtTwoHundredPercentText() {
        RuntimeEnvironment.setQualifiers("w320dp-h800dp-night")
        app(scale = 2f, screen = CopilotScreen.MAP)
        listOf("motorcycle", "start", "settings").forEach { dock ->
            val node = compose.onNodeWithTag("map_$dock")
            node.assertExists()
            node.assertIsEnabled()
        }
    }
}
