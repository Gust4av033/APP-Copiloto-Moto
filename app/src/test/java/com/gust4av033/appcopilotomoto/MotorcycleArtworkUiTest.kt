package com.gust4av033.appcopilotomoto

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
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
    /** Robolectric's captureToImage waits on PixelCopy; draw the window instead and inspect the artwork region. */
    private fun assertArtworkRendered(tag: String) {
        val bounds = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInWindow
        assertTrue(bounds.width > 1f && bounds.height > 1f)
        compose.runOnIdle {
            val view = (compose as AndroidComposeTestRule<*, *>).activity.window.decorView
            val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(image))
            val left = bounds.left.toInt().coerceIn(0, image.width - 1)
            val top = bounds.top.toInt().coerceIn(0, image.height - 1)
            val right = bounds.right.toInt().coerceIn(left + 1, image.width)
            val bottom = bounds.bottom.toInt().coerceIn(top + 1, image.height)
            val colors = HashSet<Int>()
            var x = left
            while (x < right) {
                var y = top
                while (y < bottom) {
                    colors.add(image.getPixel(x, y))
                    y += 4
                }
                x += 4
            }
            assertTrue("el dibujo debe rasterizar más que un relleno plano", colors.size > 4)
        }
    }

    @Test fun heroAndEditorRenderSameModelDespiteSavedScooterStyle() {
        show("hero_ignitor_125")
        compose.onNodeWithTag("motorcycle_art_hero_ignitor125").assertExists()
        assertArtworkRendered("motorcycle_art_hero_ignitor125")
        compose.onNodeWithTag("motorcycle_art_fallback").assertDoesNotExist()
        compose.onNodeWithText("Editar Mi Moto").performClick()
        compose.onAllNodesWithTag("motorcycle_art_hero_ignitor125").assertCountEquals(2)
    }
    @Test fun unverifiedModelRemainsExplicitlyGenericInHeroAndEditor() {
        show("future_model")
        compose.onNodeWithTag("motorcycle_art_fallback").assertExists()
        compose.onNodeWithText("Dibujo genérico: silueta de este modelo pendiente de verificar.").assertExists()
        compose.onNodeWithText("Editar Mi Moto").performClick()
        compose.onAllNodesWithTag("motorcycle_art_fallback").assertCountEquals(2)
    }
}
