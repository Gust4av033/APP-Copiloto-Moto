package com.gust4av033.appcopilotomoto

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.gust4av033.appcopilotomoto.presentation.*
import com.gust4av033.appcopilotomoto.presentation.components.LocalTripMapRenderer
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
import java.io.File

/** The same source is copied onto the baseline for honest before/after raster evidence.
 *  Only test fixtures, offline stub map, no real GPS, audio service or requests. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-night")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class MidnightCockpitCaptureTest {
    @get:Rule(order = 0) val composeHost = RobolectricComposeHostRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    private fun capture(screen: CopilotScreen, active: Boolean = false, day: Boolean = false,
        scale: Float = 1f, landscape: Boolean = false, showTripCommands: Boolean = false) {
        val size = if (landscape) "w800dp-h360dp" else "w360dp-h800dp"
        RuntimeEnvironment.setQualifiers("$size-${if (day) "notnight" else "night"}")
        var runtimeCalls = 0
        val actions = CopilotActions(onToggleTrip = { runtimeCalls++ },
            onToggleListening = { runtimeCalls++ }, onTripLocationChange = { runtimeCalls++ },
            onManualTripCommand = { runtimeCalls++ }, onPlaceSearch = { runtimeCalls++ })
        val moto = MotorcycleProfile("Prueba", "Moto", null, null, catalogId = "hero_ignitor_125",
            appearance = MotorcycleAppearance())
        val state = CopilotUiState(tripActive = active, motorcycle = MotorcycleUiState(
            loaded = true, data = MotorcycleData(moto)))
        compose.setContent {
            CompositionLocalProvider(
                LocalTripMapRenderer provides labeledTripMapRenderer(),
                LocalDensity provides Density(LocalDensity.current.density, scale)
            ) { CopilotApp(state, screen, {}, actions) }
        }
        if (screen == CopilotScreen.MAP) compose.onNodeWithTag("map_dock").assertExists()
        else compose.onNodeWithTag("settings_content").assertExists()
        if (screen == CopilotScreen.HOME) compose.onNodeWithTag("home_map_status").assertExists()
        if (screen == CopilotScreen.MAP && active) {
            compose.onNodeWithTag("map_speed").assertExists()
            compose.onNodeWithTag("map_stop").assertExists()
        }
        if (showTripCommands) {
            val resources = RuntimeEnvironment.getApplication().resources
            compose.onNodeWithText(resources.getString(R.string.command_group_trip))
                .performScrollTo().performClick()
            compose.onNodeWithText(resources.getString(R.string.commands_battery_follow_up))
                .performScrollTo().assertIsDisplayed()
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(0, runtimeCalls)
            val view = (compose as AndroidComposeTestRule<*, *>).activity.window.decorView
            assertTrue(view.width > 0 && view.height > 0)
            val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(image))
            val name = "${screen.name.lowercase()}-${if (active) "viaje" else "reposo"}-${if (day) "day" else "night"}-${(scale * 100).toInt()}-${if (landscape) "landscape" else "portrait"}.png"
            val file = File("build/reports/midnight-cockpit/$name")
            file.parentFile?.mkdirs()
            file.outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            image.recycle()
        }
    }
    @Test fun homeNight() = capture(CopilotScreen.HOME)
    @Test fun homeDayLarge() = capture(CopilotScreen.HOME, day = true, scale = 2f)
    @Test fun homeDuringTrip() = capture(CopilotScreen.HOME, active = true)
    @Test fun mapRest() = capture(CopilotScreen.MAP)
    @Test fun mapTripLandscape() = capture(CopilotScreen.MAP, active = true, landscape = true, day = true, scale = 2f)
    @Test fun motorcycleNight() = capture(CopilotScreen.MOTORCYCLE)
    @Test fun motorcycleLargeDay() = capture(CopilotScreen.MOTORCYCLE, day = true, scale = 2f)
    @Test fun tripNight() = capture(CopilotScreen.TRIP, active = true)
    @Test fun settingsDay() = capture(CopilotScreen.SETTINGS, day = true)
    @Test fun settingsLargeNight() = capture(CopilotScreen.SETTINGS, scale = 2f)
    @Test fun weatherRest() = capture(CopilotScreen.WEATHER)
    @Test fun commandsRest() = capture(CopilotScreen.COMMANDS, showTripCommands = true)
    @Test fun commandsLargeDay() = capture(CopilotScreen.COMMANDS, day = true, scale = 2f,
        showTripCommands = true)
}
