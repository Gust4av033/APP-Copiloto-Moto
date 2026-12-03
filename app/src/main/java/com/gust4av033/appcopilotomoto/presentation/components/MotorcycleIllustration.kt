package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.vector.PathParser
import com.gust4av033.appcopilotomoto.MotorcycleArtworks
import com.gust4av033.appcopilotomoto.MotorcycleCatalog
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.gust4av033.appcopilotomoto.MotorcycleAppearance
import com.gust4av033.appcopilotomoto.MotorcyclePaint
import com.gust4av033.appcopilotomoto.MotorcycleStyle
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.presentation.theme.CopilotPalette
import com.gust4av033.appcopilotomoto.presentation.theme.Glass

fun MotorcyclePaint.color(): Color = when (this) {
    MotorcyclePaint.BLUE -> Color(CopilotPalette.Electric)
    MotorcyclePaint.CYAN -> Color(CopilotPalette.Lightning)
    MotorcyclePaint.RED -> Glass.motorcycleRed
    MotorcyclePaint.SILVER -> Glass.motorcycleMetal
    MotorcyclePaint.BLACK -> Glass.motorcycleRubber
}

/** Local vector art, independent of maps, photos and animation frames. */
@Composable
private fun GenericMotorcycleIllustration(appearance: MotorcycleAppearance, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.motorcycle_catalog_art)
    val body = appearance.body.color()
    val accent = appearance.accent.color()
    val rubber = Glass.motorcycleRubber
    val metal = Glass.motorcycleMetal
    val light = Glass.motorcycleLight
    Canvas(modifier.aspectRatio(1.8f).semantics { contentDescription = description }) {
        val unit = minOf(size.width / 360f, size.height / 200f)
        withTransform({
            translate((size.width - 360f * unit) / 2f, (size.height - 200f * unit) / 2f)
            scale(unit, unit, Offset.Zero)
        }) {
            fun line(x: Float, y: Float, x2: Float, y2: Float, color: Color, width: Float) =
                drawLine(color, Offset(x, y), Offset(x2, y2), width, StrokeCap.Round)
            fun panel(color: Color, block: Path.() -> Unit) {
                val path = Path().apply(block)
                drawPath(path, color)
                drawPath(path, metal, style = Stroke(1.2f))
            }
            drawOval(Brush.radialGradient(listOf(accent.copy(alpha = Glass.heroGlowAlpha), Color.Transparent),
                Offset(180f, 164f), 150f), Offset(20f, 150f), Size(320f, 36f))
            val dual = appearance.style == MotorcycleStyle.DUAL_SPORT
            val scooter = appearance.style == MotorcycleStyle.SCOOTER
            val sport = appearance.style == MotorcycleStyle.SPORT
            val radius = if (scooter) 26f else 32f
            for (x in listOf(78f, 282f)) {
                drawCircle(rubber, radius, Offset(x, 150f))
                drawCircle(metal, radius - 7f, Offset(x, 150f), style = Stroke(2f))
                drawCircle(accent, radius - 11f, Offset(x, 150f), style = Stroke(2f))
                for (angle in 0 until 360 step 60) {
                    val radians = Math.toRadians(angle.toDouble())
                    line(x, 150f, x + kotlin.math.cos(radians).toFloat() * (radius - 13f),
                        150f + kotlin.math.sin(radians).toFloat() * (radius - 13f), metal, 1.5f)
                }
                drawCircle(metal, 5f, Offset(x, 150f))
            }
            line(78f, 150f, 155f, 146f, metal, 9f)
            line(78f, 150f, 119f, 105f, metal, 5f)
            line(119f, 105f, 164f, 145f, accent, 5f)
            line(164f, 145f, 226f, 83f, metal, 5f)
            line(226f, 83f, 282f, 150f, metal, 7f)
            line(237f, 92f, 282f, 150f, accent, 3f)
            if (scooter) {
                panel(body) {
                    moveTo(65f, 118f); quadraticTo(70f, 91f, 118f, 91f)
                    lineTo(145f, 126f); lineTo(195f, 126f); lineTo(216f, 64f)
                    quadraticTo(237f, 51f, 248f, 70f); lineTo(231f, 142f)
                    lineTo(119f, 142f); close()
                }
                line(145f, 126f, 197f, 126f, rubber, 7f)
            } else {
                panel(rubber) {
                    moveTo(139f, 104f); lineTo(195f, 105f); lineTo(208f, 132f)
                    lineTo(177f, 151f); lineTo(143f, 138f); close()
                }
                for (y in 112..132 step 6) line(148f, y.toFloat(), 189f, y.toFloat(), metal, 2f)
                drawCircle(metal, 12f, Offset(169f, 137f))
                drawCircle(rubber, 7f, Offset(169f, 137f))
                panel(body) {
                    moveTo(131f, 87f); cubicTo(153f, 61f, 182f, 55f, 205f, 68f)
                    lineTo(222f, 90f); quadraticTo(190f, 110f, 155f, 102f); close()
                }
                panel(body) {
                    moveTo(59f, if (dual) 73f else 88f); lineTo(132f, 88f)
                    lineTo(161f, 107f); lineTo(115f, 114f); close()
                }
                if (sport) panel(body) {
                    moveTo(204f, 66f); lineTo(244f, 63f); lineTo(267f, 87f)
                    lineTo(221f, 108f); lineTo(211f, 143f); lineTo(171f, 145f)
                    lineTo(198f, 99f); close()
                }
                if (appearance.style == MotorcycleStyle.NAKED) {
                    line(130f, 107f, 157f, 130f, accent, 4f)
                    line(157f, 130f, 203f, 100f, accent, 4f)
                }
                line(198f, 139f, 215f, 153f, metal, 4f)
                line(215f, 153f, 100f, 163f, rubber, 11f)
                line(110f, 161f, 146f, 158f, metal, 5f)
            }
            line(79f, if (dual) 77f else 88f, 132f, 88f, rubber, 9f)
            line(138f, 88f, 153f, 94f, rubber, 7f)
            line(228f, 81f, 218f, if (dual) 43f else 53f, metal, 5f)
            line(218f, if (dual) 43f else 53f, 202f, if (dual) 43f else 53f, rubber, 6f)
            line(215f, 50f, 207f, 34f, metal, 2f)
            drawOval(metal, Offset(194f, 27f), Size(19f, 8f))
            if (sport || dual) panel(metal) {
                moveTo(231f, 60f); lineTo(229f, 39f); lineTo(247f, 57f); close()
            }
            panel(light) {
                moveTo(240f, 72f); lineTo(252f, 76f); lineTo(248f, 87f); lineTo(238f, 85f); close()
            }
            line(159f, 81f, 194f, 76f, accent, 4f)
            line(62f, if (dual) 80f else 94f, 72f, if (dual) 80f else 94f, Glass.motorcycleRed, 4f)
            if (dual) line(252f, 104f, 299f, 109f, body, 6f)
            else drawArc(body, 205f, 130f, false, Offset(245f, 113f), Size(74f, 74f), style = Stroke(5f))
        }
    }
}

/** Both hero and editor use this resolver. Saved style never changes a referenced model's outline. */
@Composable
fun MotorcycleIllustration(appearance: MotorcycleAppearance, modifier: Modifier = Modifier, catalogId: String? = null) {
    val art = MotorcycleArtworks.find(catalogId)
    val entry = MotorcycleCatalog.find(catalogId)
    Column(modifier) {
        if (art == null) {
            GenericMotorcycleIllustration(if (catalogId == null) appearance else appearance.copy(style = MotorcycleStyle.COMMUTER),
                Modifier.fillMaxWidth().testTag("motorcycle_art_fallback"))
        } else {
            val paths = remember(art.id) { listOf(art.tank, art.side, art.cowl, art.seat, art.engine, art.exhaust).map { PathParser().parsePathString(it).toPath() } }
            val body = appearance.body.color()
            val trim = appearance.accent.color()
            val rubber = Glass.motorcycleRubber
            val metal = Glass.motorcycleMetal
            val description = stringResource(R.string.motorcycle_art_reference, entry?.model.orEmpty())
            Canvas(Modifier.fillMaxWidth().aspectRatio(1.8f).testTag("motorcycle_art_${art.id}")
                .semantics { contentDescription = description }) {
                val unit = minOf(size.width / 360f, size.height / 210f)
                withTransform({
                    translate((size.width - 360f * unit) / 2f, (size.height - 210f * unit) / 2f)
                    scale(unit, unit, Offset.Zero)
                }) {
                    fun line(x: Float, y: Float, x2: Float, y2: Float, ink: Color, width: Float) =
                        drawLine(ink, Offset(x, y), Offset(x2, y2), width, StrokeCap.Round)
                    val rear = Offset(78f, 157f)
                    val front = Offset(280f, 157f)
                    listOf(rear to art.rearRadius, front to art.frontRadius).forEach { (center, radius) ->
                        drawCircle(rubber, radius, center)
                        drawCircle(metal, radius - 7f, center, style = Stroke(2f))
                        repeat(art.spokes) { i ->
                            val angle = i * 2 * Math.PI / art.spokes
                            val end = center + Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat()) * (radius - 9f)
                            drawLine(metal, center, end, if (art.spokes > 8) 1f else 3f)
                        }
                        drawCircle(metal, 5f, center)
                    }
                    if (art.frontDisc) drawCircle(metal, 15f, front, style = Stroke(3f))
                    line(78f,157f,166f,150f,metal,7f)
                    line(118f,99f,166f,150f,rubber,7f)
                    line(166f,150f,222f,91f,rubber,7f)
                    if (art.monoshock) line(132f,123f,160f,100f,trim,6f)
                    else {
                        line(87f,150f,113f,104f,metal,7f)
                        for (i in 0..7) line(94f+i*2f,140f-i*4f,102f+i*2f,144f-i*4f,trim,2f)
                    }
                    line(235f,85f,280f,157f,metal,6f)
                    line(235f,85f,257f,121f,if (art.invertedFork) trim else rubber,if (art.invertedFork) 9f else 5f)
                    drawPath(paths[4], rubber)
                    drawPath(paths[4], metal, style=Stroke(1f))
                    for (y in 112..132 step 5) line(150f,y.toFloat(),185f,y.toFloat(),metal,2f)
                    drawCircle(metal,12f,Offset(171f,143f))
                    drawCircle(rubber,7f,Offset(171f,143f))
                    // Each model supplies independent body and headlamp outlines; only drawing operations are shared.
                    paths.take(3).forEach { path -> drawPath(path,body); drawPath(path,metal,style=Stroke(1f)) }
                    drawPath(paths[0], trim, style = Stroke(2f))
                    val seatY = if (art.monoshock) 85f else if (art.id == "suzuki_gn125f") 98f else 92f
                    drawPath(paths[3], rubber)
                    drawPath(paths[3], metal, style=Stroke(1f))
                    line(68f,seatY-12f,49f,seatY-12f,metal,3f)
                    line(49f,seatY-12f,45f,seatY,metal,3f)
                    line(229f,72f,219f,48f,metal,4f)
                    line(219f,48f,201f,48f,rubber,5f)
                    line(213f,47f,207f,31f,metal,2f)
                    drawOval(rubber, Offset(195f,25f), Size(20f,9f))
                    line(246f,75f,249f,87f,Glass.motorcycleLight,4f)
                    line(62f,seatY+5f,69f,seatY+6f,Glass.motorcycleRed,4f)
                    drawPath(paths[5], if (art.id == "suzuki_gn125f") metal else rubber)
                    drawPath(paths[5], metal, style=Stroke(1f))
                    drawArc(body,210f,120f,false,Offset(240f,117f),Size(80f,80f),style=Stroke(5f))
                }
            }
        }
        Text(stringResource(if (art == null) R.string.motorcycle_art_pending else R.string.motorcycle_art_partial),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
