package com.gust4av033.appcopilotomoto

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.gust4av033.appcopilotomoto.presentation.*
import com.gust4av033.appcopilotomoto.presentation.components.color
import com.gust4av033.appcopilotomoto.presentation.screens.MotorcyclePaintEditorContent
import com.gust4av033.appcopilotomoto.presentation.screens.MotorcycleScreen
import com.gust4av033.appcopilotomoto.presentation.theme.CopilotTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-night")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class MotorcyclePaintEditorUiTest {
    @get:Rule(order = 0) val host = RobolectricComposeHostRule()
    @get:Rule(order = 1) val compose = createComposeRule()
    private val hero = "hero_ignitor125"
    private val scooter = "honda_dio110"
    private fun argb(paint: MotorcyclePaint) = paint.color().toArgb().toLong() and 0xFFFFFFFFL

    private fun control(tag: String): SemanticsNodeInteraction {
        compose.onNodeWithTag("moto_paint_controls").performScrollToNode(hasTestTag(tag))
        return compose.onNodeWithTag(tag).assertIsDisplayed()
    }

    private fun screenshot(name: String) = compose.runOnIdle {
        val view = (compose as AndroidComposeTestRule<*, *>).activity.window.decorView
        val bitmap = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        val file = File("build/reports/moto-paint/$name.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(file.length() > 1000)
    }

    @Test fun visualHitNamedSelectionUndoRestoreAndSaveAreIndependent() {
        var saved: MotorcycleAppearance? = null
        compose.setContent { CopilotTheme { MotorcyclePaintEditorContent(MotorcycleAppearance(), hero,
            onCancel = {}, onSave = { saved = it }) } }
        control("moto_paint_RED").performClick()
        // Tap the actual fender silhouette through the same centered viewBox transform as rendering.
        compose.onNodeWithTag("motorcycle_art_$hero").performTouchInput {
            val unit = minOf(width / 360f, height / 210f)
            click(Offset((width - 360f * unit) / 2 + 290f * unit, (height - 210f * unit) / 2 + 94f * unit))
        }
        control("moto_part_front_fender").assertIsSelected()
        compose.onNodeWithTag("moto_paint_selection").assertContentDescriptionEquals("Pieza seleccionada: Guardabarros delantero")
        control("moto_paint_BLACK").performClick()
        compose.onNodeWithTag("moto_paint_undo").performClick()
        compose.onNodeWithTag("moto_paint_save").performClick()
        assertEquals(argb(MotorcyclePaint.RED), saved!!.partColor(hero, "tank"))
        assertNull(saved!!.partColor(hero, "front_fender"))
        control("moto_paint_BLACK").performClick()
        control("moto_part_tank").performClick()
        compose.onNodeWithTag("moto_paint_restore").performClick()
        compose.onNodeWithTag("moto_paint_save").performClick()
        assertNull(saved!!.partColor(hero, "tank"))
        assertEquals(argb(MotorcyclePaint.BLACK), saved!!.partColor(hero, "front_fender"))
    }

    @Test fun scooterOnlyOffersItsOwnPiecesAndCancelNeverCallsSave() {
        var saves = 0; var cancels = 0
        compose.setContent { CopilotTheme { MotorcyclePaintEditorContent(MotorcycleAppearance(), scooter,
            onCancel = { cancels++ }, onSave = { saves++ }) } }
        compose.onNodeWithTag("moto_part_tank").assertDoesNotExist()
        compose.onNodeWithTag("moto_part_front_fender").assertDoesNotExist()
        control("moto_part_front_shield").performClick().assertIsSelected()
        control("moto_paint_RED").performClick()
        compose.onNodeWithContentDescription("Cancelar cambios de apariencia y volver").performClick()
        assertEquals(1, cancels); assertEquals(0, saves)
    }

    @Test fun unadaptedModelStillEditsBodyAndAccentWithoutInventedPieces() {
        var saved: MotorcycleAppearance? = null
        compose.setContent { CopilotTheme { MotorcyclePaintEditorContent(MotorcycleAppearance(), "bajaj_boxer150",
            onCancel = {}, onSave = { saved = it }) } }
        compose.onNodeWithTag("moto_part_tank").assertDoesNotExist()
        val red = hasText("Rojo") and hasClickAction()
        compose.onNodeWithTag("moto_paint_controls").performScrollToNode(red)
        compose.onAllNodes(red).onFirst().performClick()
        compose.onNodeWithTag("moto_paint_save").performClick()
        assertEquals(MotorcyclePaint.RED, saved!!.body)
        assertEquals(MotorcyclePaint.CYAN, saved!!.accent)
        assertTrue(saved!!.modelPaints.isEmpty())
    }

    @Test fun draftSelectionAndUndoSurviveRecreationAndCustomColorCanBeRestored() {
        var saved: MotorcycleAppearance? = null
        val restore = StateRestorationTester(compose)
        restore.setContent { CopilotTheme { MotorcyclePaintEditorContent(MotorcycleAppearance(), hero,
            onCancel = {}, onSave = { saved = it }) } }
        control("moto_part_front_fender").performClick()
        control("moto_paint_RED").performClick()
        restore.emulateSavedInstanceStateRestore()
        control("moto_part_front_fender").assertIsSelected()
        compose.onNodeWithTag("moto_paint_undo").assertIsEnabled().performClick()
        compose.onNodeWithTag("moto_paint_controls").performScrollToNode(hasText("Color personalizado"))
        compose.onNodeWithText("Color personalizado").performClick()
        control("moto_paint_plane").performTouchInput { click(center) }
        compose.onNodeWithTag("moto_paint_save").performClick()
        assertNotNull(saved!!.partColor(hero, "front_fender"))
        compose.onNodeWithTag("moto_paint_undo").performClick()
        compose.onNodeWithTag("moto_paint_save").performClick()
        assertNull(saved!!.partColor(hero, "front_fender"))
    }

    @Test fun customPaletteKeepsPreviewVisibleAndExposesAccessibleSliders() {
        compose.setContent { CopilotTheme { MotorcyclePaintEditorContent(MotorcycleAppearance(), hero,
            onCancel = {}, onSave = {}) } }
        compose.onNodeWithTag("moto_paint_controls").performScrollToNode(hasText("Color personalizado"))
        compose.onNodeWithText("Color personalizado").performClick()
        compose.onNodeWithTag("moto_paint_controls").performScrollToNode(hasContentDescription("Tono"))
        compose.onNodeWithContentDescription("Tono").performSemanticsAction(SemanticsActions.SetProgress) { it(180f) }
        compose.onNodeWithTag("motorcycle_art_$hero").assertIsDisplayed()
        screenshot("custom-picker-night-100")
        compose.onNodeWithTag("moto_paint_controls").performScrollToNode(hasContentDescription("Luminosidad"))
        compose.onNodeWithContentDescription("Luminosidad").assertIsDisplayed()
    }

    @Test fun editAppearanceSavesThenClosesAndReopensFromRepository() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase("motorcycles.db")
        try {
            MotorcycleRepository(context).use { it.saveProfile(MotorcycleDraft("Mi Hero", "", "42", catalogId = hero)) }
            val state = mutableStateOf(MotorcycleUiState(loaded = true,
                data = MotorcycleRepository(context).use { it.load() }))
            var audio = 0
            compose.setContent { CopilotTheme {
                LazyColumn { MotorcycleScreen(CopilotUiState(motorcycle = state.value), CopilotActions(
                    onSaveMotorcycle = { draft ->
                        MotorcycleRepository(context).use { repository ->
                            repository.saveProfile(draft)
                            state.value = state.value.copy(data = repository.load(), revision = state.value.revision + 1)
                        }
                    }, onToggleTrip = { audio++ }, onToggleListening = { audio++ })) }
            } }
            fun open() {
                compose.onNodeWithText("Editar Mi Moto").performClick()
                compose.onNodeWithTag("moto_sheet_content").performScrollToNode(hasTestTag("moto_open_appearance"))
                compose.onNodeWithTag("moto_open_appearance").performClick()
            }
            open()
            control("moto_paint_RED").performClick()
            control("moto_part_front_fender").performClick()
            control("moto_paint_BLACK").performClick()
            compose.onNodeWithTag("moto_paint_save").performClick()
            compose.onNodeWithTag("moto_paint_editor").assertDoesNotExist()
            open()
            control("moto_paint_RED").assertIsSelected()
            control("moto_part_front_fender").performClick()
            control("moto_paint_BLACK").assertIsSelected()
            control("moto_paint_CYAN").performClick()
            compose.onNodeWithContentDescription("Cancelar cambios de apariencia y volver").performClick()
            compose.onNodeWithTag("moto_open_appearance").performClick()
            control("moto_part_front_fender").performClick()
            control("moto_paint_BLACK").assertIsSelected()
            assertEquals(0, audio)
            assertEquals(42000L, MotorcycleRepository(context).use { it.load().profile!!.odometerMeters })
        } finally { context.deleteDatabase("motorcycles.db") }
    }

    @Test fun r3FrontTouchDoesNotPaintSidePanels() {
        var saved: MotorcycleAppearance? = null
        compose.setContent { CopilotTheme {
            MotorcyclePaintEditorContent(MotorcycleAppearance(), "yamaha_yzf_r3", onCancel = {}, onSave = { saved = it })
        } }
        compose.onNodeWithTag("motorcycle_art_yamaha_yzf_r3").performTouchInput {
            val unit = minOf(width / 360f, height / 210f)
            click(Offset((width - 360f * unit) / 2f + 290f * unit, (height - 210f * unit) / 2f + 86f * unit))
        }
        control("moto_part_front_cowl").assertIsSelected()
        control("moto_paint_RED").performClick()
        compose.onNodeWithTag("moto_paint_save").performClick()
        assertEquals(argb(MotorcyclePaint.RED), saved!!.partColor("yamaha_yzf_r3", "front_cowl"))
        assertNull(saved!!.partColor("yamaha_yzf_r3", "side_panels"))
    }

    @Test fun r3OffersOnlyItsFourOwnPartsAndSavesWithoutTouchingHero() {
        var saved: MotorcycleAppearance? = null
        val heroTank = argb(MotorcyclePaint.CYAN)
        val initial = MotorcycleAppearance().withPartColor(hero, "tank", heroTank)
        compose.setContent { CopilotTheme {
            MotorcyclePaintEditorContent(initial, "yamaha_yzf_r3", onCancel = {}, onSave = { saved = it })
        } }
        compose.onNodeWithTag("moto_part_front_fender").assertDoesNotExist()
        compose.onNodeWithTag("moto_part_front_shield").assertDoesNotExist()
        for (part in listOf("moto_part_front_cowl", "moto_part_side_panels", "moto_part_tank", "moto_part_tail")) {
            control(part).assertExists()
        }
        control("moto_part_side_panels").performClick()
        control("moto_paint_RED").performClick()
        control("moto_part_tank").performClick()
        control("moto_paint_SILVER").performClick()
        control("moto_part_tail").performClick()
        control("moto_paint_BLACK").performClick()
        compose.onNodeWithTag("moto_paint_save").performClick()
        assertEquals(argb(MotorcyclePaint.RED), saved!!.partColor("yamaha_yzf_r3", "side_panels"))
        assertEquals(argb(MotorcyclePaint.SILVER), saved!!.partColor("yamaha_yzf_r3", "tank"))
        assertEquals(argb(MotorcyclePaint.BLACK), saved!!.partColor("yamaha_yzf_r3", "tail"))
        assertNull(saved!!.partColor("yamaha_yzf_r3", "front_cowl"))
        assertEquals(heroTank, saved!!.partColor(hero, "tank"))
    }

    @Test fun r3BeforeAfterEvidencePaintsSideRedTankWhiteAndTailBlack() {
        var saved: MotorcycleAppearance? = null
        val r3 = "yamaha_yzf_r3"
        compose.setContent { CopilotTheme {
            MotorcyclePaintEditorContent(MotorcycleAppearance(), r3, onCancel = {}, onSave = { saved = it })
        } }
        control("moto_part_front_cowl").performClick()
        screenshot("yamaha_yzf_r3-before-blue")
        control("moto_part_side_panels").performClick()
        control("moto_paint_RED").performClick()
        control("moto_part_tank").performClick()
        compose.onNodeWithTag("moto_paint_controls").performScrollToNode(hasText("Color personalizado"))
        compose.onNodeWithText("Color personalizado").performClick()
        compose.onNodeWithTag("moto_paint_controls").performScrollToNode(hasContentDescription("Saturación"))
        compose.onNodeWithContentDescription("Saturación").performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        compose.onNodeWithTag("moto_paint_controls").performScrollToNode(hasContentDescription("Luminosidad"))
        compose.onNodeWithContentDescription("Luminosidad").performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        control("moto_part_tail").performClick()
        control("moto_paint_BLACK").performClick()
        control("moto_part_front_cowl").performClick()
        screenshot("yamaha_yzf_r3-after-red-white-black")
        compose.onNodeWithTag("moto_paint_save").performClick()
        assertEquals(0xFFFFFFFFL, saved!!.partColor(r3, "tank"))
        assertEquals(argb(MotorcyclePaint.RED), saved!!.partColor(r3, "side_panels"))
        assertEquals(argb(MotorcyclePaint.BLACK), saved!!.partColor(r3, "tail"))
        assertNull(saved!!.partColor(r3, "front_cowl"))
    }

    private fun capture(dark: Boolean, scale: Float, landscape: Boolean = false) {
        RuntimeEnvironment.setQualifiers("${if (landscape) "w800dp-h360dp" else "w360dp-h800dp"}-${if (dark) "night" else "notnight"}")
        val model = mutableStateOf(hero)
        compose.setContent { CopilotTheme(darkTheme = dark) {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                key(model.value) { MotorcyclePaintEditorContent(MotorcycleAppearance(), model.value,
                    onCancel = {}, onSave = {}) }
            }
        } }
        for (id in listOf(hero, scooter)) {
            compose.runOnIdle { model.value = id }
            control("moto_paint_RED").performClick()
            control(if (id == hero) "moto_part_front_fender" else "moto_part_front_shield").performClick()
            control("moto_paint_BLACK").performClick()
            compose.onNodeWithTag("moto_paint_controls").performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -10000f) }
            compose.onNodeWithTag("moto_paint_save").assertIsDisplayed()
            compose.onNodeWithTag("moto_paint_undo").assertIsDisplayed()
            compose.onNodeWithTag("moto_paint_restore").assertIsDisplayed()
            compose.onNodeWithTag("motorcycle_art_$id").assertIsDisplayed()
            screenshot("$id-${if (dark) "night" else "day"}-${(scale * 100).toInt()}${if (landscape) "-landscape" else ""}")
            for (label in listOf("Deshacer", "Restaurar este color", "Guardar cambios")) {
                compose.onNodeWithText(label).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { get ->
                    val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                    assertTrue(get(layouts))
                    assertTrue("Ellipsized action: $label", layouts.none { result ->
                        (0 until result.lineCount).any(result::isLineEllipsized)
                    })
                }
            }
            val selection = compose.onNodeWithTag("moto_paint_selection").getUnclippedBoundsInRoot()
            val root = compose.onNodeWithTag("moto_paint_editor").getUnclippedBoundsInRoot()
            assertTrue("Selection clipped at screen edge", selection.bottom <= root.bottom)
        }
    }

    @Test fun night100() = capture(true, 1f)
    @Test fun day100() = capture(false, 1f)
    @Test fun night200() = capture(true, 2f)
    @Test fun day200() = capture(false, 2f)
    @Test fun landscape200() = capture(true, 2f, true)
}
