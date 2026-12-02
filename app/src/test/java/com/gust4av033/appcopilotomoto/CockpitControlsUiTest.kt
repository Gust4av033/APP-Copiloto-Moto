package com.gust4av033.appcopilotomoto

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.presentation.components.CockpitActionGrid
import com.gust4av033.appcopilotomoto.presentation.components.CockpitActionItem
import com.gust4av033.appcopilotomoto.presentation.components.CockpitBottomSheet
import com.gust4av033.appcopilotomoto.presentation.components.CockpitChipSelector
import com.gust4av033.appcopilotomoto.presentation.components.CockpitOption
import com.gust4av033.appcopilotomoto.presentation.components.CockpitPillAction
import com.gust4av033.appcopilotomoto.presentation.components.CockpitSegmentedSelector
import com.gust4av033.appcopilotomoto.presentation.components.CockpitStepperField
import com.gust4av033.appcopilotomoto.presentation.theme.CopilotTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-night")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CockpitControlsUiTest {
    @get:Rule val compose = createComposeRule()

    private fun content(scale: Float = 1f, block: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                CopilotTheme { block() }
            }
        }
    }

    @Test fun chipSelectionEmitsIdAndKeepsFortyEightDpTarget() {
        var selected by mutableStateOf("a")
        content {
            CockpitChipSelector(
                options = listOf(CockpitOption("a", "Primero"), CockpitOption("b", "Segundo")),
                selectedId = selected,
                onSelect = { selected = it }
            )
        }
        compose.onNodeWithText("Primero").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Segundo").performClick()
        assertEquals("b", selected)
    }

    @Test fun segmentedSelectorStaysVisibleAtTwoHundredPercentText() {
        content(scale = 2f) {
            CockpitSegmentedSelector(
                options = listOf(CockpitOption("a", "Día"), CockpitOption("b", "Noche")),
                selectedId = "a",
                onSelect = {}
            )
        }
        compose.onNodeWithText("Día").assertIsDisplayed()
        compose.onNodeWithText("Noche").assertIsDisplayed()
    }

    @Test fun stepperClampsToRangeAndDisablesAtLimit() {
        var value by mutableIntStateOf(10)
        content {
            CockpitStepperField(label = "Kilómetros", value = value, onValueChange = { value = it },
                range = 0..10, unit = "km")
        }
        compose.onNodeWithContentDescription("Aumentar").assertIsNotEnabled().performClick()
        assertEquals(10, value)
        compose.onNodeWithContentDescription("Disminuir").performClick()
        assertEquals(9, value)
    }

    @Test fun actionGridKeepsEveryTileReachableAtLargeText() {
        val items = listOf(
            CockpitActionItem("a", R.drawable.ic_motorcycle, "Ficha", "Datos de la moto"),
            CockpitActionItem("b", R.drawable.ic_history, "Bitácora", "Revisiones"),
            CockpitActionItem("c", R.drawable.ic_trip, "Viajes", "Rutas guardadas")
        )
        content(scale = 2f) {
            CockpitActionGrid(items = items, onAction = {})
        }
        items.forEach { compose.onNodeWithText(it.title).assertIsDisplayed() }
    }

    @Test fun bottomSheetOpensAndClosesWithoutInvokingRuntimeActions() {
        var open by mutableStateOf(false)
        content {
            Column {
                CockpitPillAction("Abrir", primary = true, onClick = { open = true })
                if (open) CockpitBottomSheet(title = "Detalle", onDismiss = { open = false }) {
                    CockpitPillAction("Guardar", onClick = {})
                }
            }
        }
        compose.onNodeWithText("Abrir").performClick()
        compose.onNodeWithText("Detalle").assertExists()
        compose.onNodeWithContentDescription("Cerrar").performClick()
        compose.onNodeWithText("Detalle").assertDoesNotExist()
        assertEquals(false, open)
    }
}
