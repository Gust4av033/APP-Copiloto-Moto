package com.gust4av033.appcopilotomoto

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.gust4av033.appcopilotomoto.presentation.components.GemmaDownloadCard
import com.gust4av033.appcopilotomoto.presentation.theme.CopilotTheme
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class GemmaDownloadUiTest {
    @get:Rule(order = 0) val host = RobolectricComposeHostRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    @Test fun parkedDownloadAndDataSizeAreVisibleInDarkMode() {
        var requested = false
        render(GemmaDownloadPhase.MISSING, dark = true, scale = 1f, download = { requested = true })
        compose.onNodeWithText("2,48 GB", substring = true).assertIsDisplayed()
        capture("dark-100")
        compose.onNodeWithText("Descargar Gemma").performClick()
        assertTrue(requested)
    }

    @Test fun progressAndPauseFitLargeLightText() {
        var paused = false
        render(GemmaDownloadPhase.DOWNLOADING, dark = false, scale = 2f, pause = { paused = true })
        compose.onNodeWithText("42 %", substring = true).assertIsDisplayed()
        capture("light-200")
        compose.onNodeWithText("Pausar descarga").performClick()
        assertTrue(paused)
    }

    private fun render(phase: GemmaDownloadPhase, dark: Boolean, scale: Float,
        download: () -> Unit = {}, pause: () -> Unit = {}) {
        compose.setContent {
            CopilotTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                    Surface(Modifier.fillMaxWidth()) {
                        Column { GemmaDownloadCard(GemmaDownloadState(phase, 42), false, download, pause) }
                    }
                }
            }
        }
    }

    private fun capture(name: String) = compose.runOnIdle {
        val decor = (compose as AndroidComposeTestRule<*, *>).activity.window.decorView
        val bitmap = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(bitmap))
        val output = File("build/reports/gemma-download/$name.png")
        output.parentFile?.mkdirs()
        output.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
    }
}
