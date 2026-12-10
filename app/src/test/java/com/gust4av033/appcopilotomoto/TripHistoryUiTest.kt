package com.gust4av033.appcopilotomoto

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotApp
import com.gust4av033.appcopilotomoto.presentation.CopilotScreen
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.TripHistoryItemUi
import com.gust4av033.appcopilotomoto.presentation.TripHistoryUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-night")
class TripHistoryUiTest {
    @get:Rule(order = 0) val composeHost = RobolectricComposeHostRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    private val realTrip = TripHistoryItemUi(
        id = "trip_1",
        startedAtEpochMs = 1_700_000_000_000,
        distanceMeters = 12_400.0,
        durationMs = 600_000,
        samples = 120,
        traceAvailable = true
    )

    private fun app(history: TripHistoryUi, actions: CopilotActions) {
        compose.setContent {
            CopilotApp(CopilotUiState(tripHistory = history), CopilotScreen.TRIP, {}, actions)
        }
    }

    @Test fun realHistoryRowShowsSamplesAndExportsTheSelectedTrace() {
        var exported: Pair<String, Boolean>? = null
        app(TripHistoryUi(items = listOf(realTrip), loaded = true),
            CopilotActions(onExportTrip = { id, gpx -> exported = id to gpx }))
        compose.onNodeWithTag("settings_content").performScrollToNode(hasTestTag("trip_history_row"))
        compose.onNodeWithText(RuntimeEnvironment.getApplication().resources
            .getQuantityString(R.plurals.trip_history_samples, realTrip.samples, realTrip.samples)).assertExists()
        compose.onNodeWithText(RuntimeEnvironment.getApplication()
            .getString(R.string.trip_history_trace_ready_short)).assertExists()
        compose.onNodeWithContentDescription(RuntimeEnvironment.getApplication()
            .getString(R.string.trip_history_actions)).performClick()
        compose.onNodeWithText(RuntimeEnvironment.getApplication()
            .getString(R.string.trip_history_export_gpx)).performClick()
        assertEquals("trip_1" to true, exported)
    }

    @Test fun expiredTraceCannotExportAndDeleteRequiresConfirmation() {
        var deleted: String? = null
        app(TripHistoryUi(items = listOf(realTrip.copy(traceAvailable = false)), loaded = true),
            CopilotActions(onDeleteTrip = { deleted = it }))
        compose.onNodeWithTag("settings_content").performScrollToNode(hasTestTag("trip_history_row"))
        compose.onNodeWithText(RuntimeEnvironment.getApplication()
            .getString(R.string.trip_history_trace_expired_short)).assertExists()
        compose.onNodeWithContentDescription(RuntimeEnvironment.getApplication()
            .getString(R.string.trip_history_actions)).performClick()
        compose.onNodeWithText(RuntimeEnvironment.getApplication()
            .getString(R.string.trip_history_export_gpx)).assertIsNotEnabled()
        compose.onNodeWithText(RuntimeEnvironment.getApplication()
            .getString(R.string.trip_history_delete)).performClick()
        compose.onNodeWithText(RuntimeEnvironment.getApplication()
            .getString(R.string.trip_history_delete_title)).assertExists()
        assertNull(deleted)
        compose.onNodeWithText(RuntimeEnvironment.getApplication()
            .getString(R.string.trip_history_delete)).performClick()
        assertEquals("trip_1", deleted)
    }
}
