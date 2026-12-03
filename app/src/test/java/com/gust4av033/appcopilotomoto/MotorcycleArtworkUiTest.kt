package com.gust4av033.appcopilotomoto

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.gust4av033.appcopilotomoto.presentation.*
import com.gust4av033.appcopilotomoto.presentation.screens.MotorcycleScreen
import org.junit.Assert.assertTrue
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
class MotorcycleArtworkUiTest {
    @get:Rule val compose = createComposeRule()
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
    @Test fun heroAndEditorRenderSameModelDespiteSavedScooterStyle() {
        show("hero_ignitor_125")
        compose.onNodeWithTag("motorcycle_art_hero_ignitor125").assertExists()
        assertTrue(compose.onNodeWithTag("motorcycle_art_hero_ignitor125").captureToImage().width > 0)
        compose.onNodeWithTag("motorcycle_art_fallback").assertDoesNotExist()
        compose.onNodeWithText("Editar Mi Moto").performClick()
        compose.onAllNodesWithTag("motorcycle_art_hero_ignitor125").assertCountEquals(2)
    }
    @Test fun unverifiedModelRemainsExplicitlyGenericInHeroAndEditor() {
        show("serpento_krait150")
        compose.onNodeWithTag("motorcycle_art_fallback").assertExists()
        compose.onNodeWithText("Dibujo genérico: silueta de este modelo pendiente de verificar.").assertExists()
        compose.onNodeWithText("Editar Mi Moto").performClick()
        compose.onAllNodesWithTag("motorcycle_art_fallback").assertCountEquals(2)
    }
}
