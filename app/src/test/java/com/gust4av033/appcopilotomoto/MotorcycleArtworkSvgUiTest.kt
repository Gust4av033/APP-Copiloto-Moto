package com.gust4av033.appcopilotomoto

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.gust4av033.appcopilotomoto.presentation.*
import com.gust4av033.appcopilotomoto.presentation.screens.MotorcycleScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-night")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class MotorcycleArtworkSvgUiTest {
    @get:Rule(order = 0) val composeHost = RobolectricComposeHostRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    private fun show(id: String) {
        val profile = MotorcycleProfile("Prueba", "Moto", null, null, catalogId = id,
            appearance = MotorcycleAppearance(style = MotorcycleStyle.SCOOTER))
        compose.setContent {
            MaterialTheme {
                LazyColumn { MotorcycleScreen(CopilotUiState(motorcycle = MotorcycleUiState(
                    loaded = true, data = MotorcycleData(profile))), CopilotActions()) }
            }
        }
    }

    @Test fun heroAndEditorRenderApprovedSvgNotFallbackDespiteSavedScooterStyle() {
        show("hero_ignitor_125") // alias legado -> canonico hero_ignitor125
        // SVG aprobado en ficha; no fallback; estilo guardado no deforma la moto identificada
        compose.onNodeWithTag("motorcycle_art_hero_ignitor125").assertExists()
        compose.onNodeWithTag("motorcycle_art_fallback").assertDoesNotExist()
        // misma resolucion por ID y mismo recurso en el editor
        compose.onNodeWithText("Editar Mi Moto").performClick()
        compose.onAllNodesWithTag("motorcycle_art_hero_ignitor125").assertCountEquals(2)
        compose.onAllNodesWithTag("motorcycle_art_fallback").assertCountEquals(0)
    }

    @Test fun r3RendersItsOwnApprovedIllustrationNotFallback() {
        show("yamaha_yzf_r3")
        compose.onNodeWithTag("motorcycle_art_yamaha_yzf_r3").assertExists()
        compose.onNodeWithTag("motorcycle_art_fallback").assertDoesNotExist()
    }

    @Test fun unknownModelStaysGenericFallback() {
        show("future_model")
        compose.onNodeWithTag("motorcycle_art_fallback").assertExists()
        compose.onNodeWithTag("motorcycle_art_hero_ignitor125").assertDoesNotExist()
    }
}
