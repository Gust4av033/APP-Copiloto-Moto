package com.gust4av033.appcopilotomoto

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.gust4av033.appcopilotomoto.presentation.components.drawSvgVector
import com.gust4av033.appcopilotomoto.presentation.components.parsePaths
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class R3ContourTest {
    @Test fun renderComparableGeometryAndPaintEvidence() {
        val art = MotorcycleSvgArtworks.find("yamaha_yzf_r3")!!
        fun render(name: String, vector: SvgVector, colors: Map<String, Long>, flat: Boolean = false) {
            val shown = if (!flat) vector else vector.copy(groups = vector.groups.map { group ->
                group.copy(elements = group.elements.filterIndexed { index, element ->
                    element.id in art.bodyPieces ||
                        (element is SvgPathElement && listOf("M 231,100", "M 221,138", "M 207,145").any { element.d.startsWith(it) }) ||
                        (group.id in setOf("seat", "windscreen", "engine") && index == 0) ||
                        (group.id in setOf("front-wheel", "rear-wheel") && element is SvgCircleElement && element.r == 40.5f)
                }.map { element ->
                    val style = element.style.copy(fill = if (element.id in art.bodyPieces) 0xFF92979CL else 0xFF343A40L, opacity = 1f)
                    when (element) {
                        is SvgPathElement -> element.copy(style = style)
                        else -> element
                    }
                })
            })
            val bitmap = Bitmap.createBitmap(720, 420, Bitmap.Config.ARGB_8888)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap.asImageBitmap()), Size(720f, 420f)) {
                drawRect(Color(0xFFE8EBEF))
                drawSvgVector(shown, shown.parsePaths(), SvgRecolor(
                    body = if (flat) 0xFF92979CL else 0xFF2F6BFFL, bodyPieces = art.bodyPieces, layerColors = colors))
            }
            val out = File("../docs/evidencia/r3-contour/$name.png")
            out.parentFile!!.mkdirs()
            out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            assertTrue(out.length() > 1000)
        }
        render("before", R3BeforeVector, emptyMap())
        render("after-blue", art.vector, emptyMap())
        render("after-gray", art.vector, emptyMap(), true)
        val colors = art.paintParts.filter { it.id != "tail" }.flatMap { part ->
            val color = when (part.id) { "front_cowl" -> 0xFFDC503AL; "side_panels" -> 0xFF42A880L; "tank" -> 0xFFE7B845L; else -> 0xFF303946L }
            part.layers.map { it to color }
        }.toMap()
        render("after-painted", art.vector, colors)
        assertEquals(0xFFDC503AL, SvgRecolor(layerColors = colors).fillFor("body-front-base", 0))
        assertEquals(0xFF42A880L, SvgRecolor(layerColors = colors).fillFor("body-side-base", 0))
    }
}
