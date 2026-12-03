package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.gust4av033.appcopilotomoto.MotorcycleAppearance
import com.gust4av033.appcopilotomoto.MotorcycleArtwork
import com.gust4av033.appcopilotomoto.MotorcycleEngineStyle
import com.gust4av033.appcopilotomoto.MotorcycleHandlebarStyle
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import kotlin.math.cos
import kotlin.math.sin

/** Paths Compose preparseados por ID; se reutilizan sin recalcular por frame. */
internal data class ParsedMotorcyclePaths(
    val tank: Path,
    val side: Path,
    val cowl: Path,
    val seat: Path,
    val engine: Path,
    val exhaust: Path,
    val shroud: Path?,
    val visor: Path?,
    val headlight: Path?,
    val bellyPan: Path?,
    val frame: Path?,
    val frontFender: Path?,
    val rearFender: Path?,
    val rearRack: Path?,
    val exhaustShield: Path?
)

/**
 * Renderizador de modelos identificados: dibuja el arte [art] sin tocar su geometría.
 * El estilo libre guardado no altera la silueta de un modelo con arte; solo pintura y foto sí.
 * El `remember` conserva el estado por ID; la personalización de color no invalida la geometría.
 */
@Composable
internal fun ReferencedMotorcycleIllustration(
    appearance: MotorcycleAppearance,
    art: MotorcycleArtwork,
    model: String,
    modifier: Modifier = Modifier
) {
    val paths = remember(art.id) {
        ParsedMotorcyclePaths(
            tank = art.tank.toComposePath(),
            side = art.side.toComposePath(),
            cowl = art.cowl.toComposePath(),
            seat = art.seat.toComposePath(),
            engine = art.engine.toComposePath(),
            exhaust = art.exhaust.toComposePath(),
            shroud = art.shroud.toOptionalComposePath(),
            visor = art.visor.toOptionalComposePath(),
            headlight = art.headlight.toOptionalComposePath(),
            bellyPan = art.bellyPan.toOptionalComposePath(),
            frame = art.frame.toOptionalComposePath(),
            frontFender = art.frontFender.toOptionalComposePath(),
            rearFender = art.rearFender.toOptionalComposePath(),
            rearRack = art.rearRack.toOptionalComposePath(),
            exhaustShield = art.exhaustShield.toOptionalComposePath()
        )
    }
    val body = appearance.body.color()
    val trim = appearance.accent.color()
    val rubber = Glass.motorcycleRubber
    val metal = Glass.motorcycleMetal
    val light = Glass.motorcycleLight
    val description = stringResource(R.string.motorcycle_art_reference, model)

    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(1.8f)
            .testTag("motorcycle_art_${art.id}")
            .semantics { contentDescription = description }
    ) {
        val unit = minOf(size.width / 360f, size.height / 210f)
        withTransform({
            translate((size.width - 360f * unit) / 2f, (size.height - 210f * unit) / 2f)
            scale(unit, unit, Offset.Zero)
        }) {
            fun line(x: Float, y: Float, x2: Float, y2: Float, ink: Color, width: Float) =
                drawLine(ink, Offset(x, y), Offset(x2, y2), width, StrokeCap.Round)

            val groundY = 191f
            val rear = Offset(art.rearX, groundY - art.rearRadius)
            val front = Offset(art.frontX, groundY - art.frontRadius)
            val pivot = Offset(158f, 150f)
            val head = Offset(art.headX, art.headY)

            // Ground shadow & subtle accent glow
            drawOval(
                Brush.radialGradient(
                    listOf(trim.copy(alpha = Glass.heroGlowAlpha), Color.Transparent),
                    Offset(180f, groundY + 1f),
                    155f
                ),
                Offset(22f, groundY - 8f),
                Size(316f, 20f)
            )

            // Rear mudguard / tire hugger behind wheel
            paths.rearFender?.let { rearFenderPath ->
                val fenderColor = if (art.chromeFenders) metal else rubber
                drawPath(rearFenderPath, fenderColor)
                drawPath(rearFenderPath, metal, style = Stroke(1.1f))
            }

            // Wheels & brakes
            drawWheel(rear, art.rearRadius, art, art.rearDisc, false, rubber, metal, trim)
            drawWheel(front, art.frontRadius, art, art.frontDisc, true, rubber, metal, trim)

            // Swingarm & chain guard
            if (art.chainCover) {
                val chainPath = Path().apply {
                    moveTo(rear.x, rear.y - 6f)
                    lineTo(pivot.x - 4f, pivot.y - 5f)
                    lineTo(pivot.x - 4f, pivot.y + 7f)
                    lineTo(rear.x, rear.y + 8f)
                    close()
                }
                drawPath(chainPath, rubber)
                drawPath(chainPath, metal, style = Stroke(1.2f))
            }
            line(rear.x, rear.y, pivot.x, pivot.y, metal, 6.5f)
            line(rear.x + 2f, rear.y, pivot.x - 2f, pivot.y, rubber.copy(alpha = 0.45f), 2.5f)

            // Subframe & main frame
            line(112f, 99f, pivot.x, pivot.y, rubber, 6f)
            if (paths.frame != null) {
                // Exposed perimeter frame (e.g., Pulsar NS200)
                drawPath(paths.frame, metal)
                drawPath(paths.frame, rubber, style = Stroke(1.2f, join = StrokeJoin.Round))
            } else {
                line(pivot.x, pivot.y, head.x - 10f, head.y + 10f, rubber, 6f)
                if (art.engineStyle != MotorcycleEngineStyle.AIR_HORIZONTAL) {
                    line(head.x - 12f, head.y + 12f, 198f, 148f, rubber, 4.5f)
                }
            }

            // Rear suspension (monoshock vs twin shocks / SNS)
            if (art.monoshock) {
                val monoStart = Offset(131f, 128f)
                val monoEnd = Offset(155f, 102f)
                drawLine(metal, monoStart, monoEnd, 4.5f, StrokeCap.Round)
                for (i in 0..5) {
                    val t = 0.18f + i * 0.12f
                    val cx = monoStart.x + (monoEnd.x - monoStart.x) * t
                    val cy = monoStart.y + (monoEnd.y - monoStart.y) * t
                    line(cx - 4.5f, cy - 3.5f, cx + 4.5f, cy + 3.5f, trim, 2.3f)
                }
            } else {
                val shockBottom = Offset(rear.x + 8f, rear.y - 6f)
                val shockTop = Offset(rear.x + 30f, 106f)
                drawLine(metal, shockBottom, shockTop, 5.5f, StrokeCap.Round)
                val coils = if (art.snsShocks) 9 else 7
                val coilColor = if (art.chromeFenders) metal else trim
                for (i in 0 until coils) {
                    val t = 0.16f + i * (0.68f / coils)
                    val cx = shockBottom.x + (shockTop.x - shockBottom.x) * t
                    val cy = shockBottom.y + (shockTop.y - shockBottom.y) * t
                    line(cx - 3.8f, cy - 1.6f, cx + 3.8f, cy + 1.6f, coilColor, if (art.snsShocks) 2.2f else 1.8f)
                }
            }

            // Front fork (USD inverted vs conventional vs rubber gaiters)
            val forkMid = Offset(
                head.x + (front.x - head.x) * 0.56f,
                head.y + (front.y - head.y) * 0.56f
            )
            drawLine(metal, head, front, 5.5f, StrokeCap.Round)
            if (art.invertedFork) {
                drawLine(trim, head, forkMid, 9.2f, StrokeCap.Round)
                drawLine(metal, head, forkMid, 2.2f, StrokeCap.Round)
                drawLine(metal, forkMid, front, 4.5f, StrokeCap.Round)
            } else {
                drawLine(metal, head, forkMid, 4.5f, StrokeCap.Round)
                drawLine(rubber, forkMid, front, 6.8f, StrokeCap.Round)
                drawLine(metal.copy(alpha = 0.55f), forkMid, front, 1.5f, StrokeCap.Round)
                if (art.forkGaiters) {
                    val gaiterStart = Offset(
                        head.x + (front.x - head.x) * 0.24f,
                        head.y + (front.y - head.y) * 0.24f
                    )
                    drawLine(rubber, gaiterStart, forkMid, 8.2f, StrokeCap.Butt)
                    for (i in 0..5) {
                        val t = 0.26f + i * 0.05f
                        val gx = head.x + (front.x - head.x) * t
                        val gy = head.y + (front.y - head.y) * t
                        line(gx - 4f, gy + 2f, gx + 4f, gy - 2f, metal.copy(alpha = 0.45f), 1.2f)
                    }
                }
            }

            // Engine block & model-specific cooling details
            drawPath(paths.engine, rubber)
            drawPath(paths.engine, metal, style = Stroke(1.1f))
            when (art.engineStyle) {
                MotorcycleEngineStyle.AIR_HORIZONTAL -> {
                    for (x in 186..210 step 5) {
                        line(x.toFloat(), 132f, x.toFloat(), 147f, metal, 1.5f)
                    }
                    drawCircle(metal, 10.5f, Offset(164f, 144f))
                    drawCircle(rubber, 6.2f, Offset(164f, 144f))
                }
                MotorcycleEngineStyle.AIR_SEMI_VERTICAL -> {
                    for (i in 0..4) {
                        line(158f + i * 2f, 114f + i * 4.2f, 187f + i * 2f, 110f + i * 4.2f, metal, 1.6f)
                    }
                    drawCircle(metal, 11.5f, Offset(171f, 143f))
                    drawCircle(rubber, 6.5f, Offset(171f, 143f))
                }
                MotorcycleEngineStyle.AIR_VERTICAL -> {
                    for (y in 115..131 step 4) {
                        line(155f, y.toFloat(), 184f, y.toFloat(), metal, 1.6f)
                    }
                    drawCircle(metal, 11.5f, Offset(169f, 144f))
                    drawCircle(rubber, 6.5f, Offset(169f, 144f))
                }
                MotorcycleEngineStyle.LIQUID_COOLED -> {
                    // Front radiator & smooth liquid-cooled engine cover
                    drawRect(rubber, Offset(214f, 107f), Size(9f, 25f))
                    drawRect(metal, Offset(214f, 107f), Size(9f, 25f), style = Stroke(1.1f))
                    for (y in 111..128 step 4) {
                        line(215f, y.toFloat(), 222f, y.toFloat(), metal.copy(alpha = 0.7f), 1f)
                    }
                    drawCircle(metal, 12f, Offset(176f, 141f))
                    drawCircle(rubber, 7f, Offset(176f, 141f))
                }
            }

            // Exhaust header pipe
            val headerStart = when (art.engineStyle) {
                MotorcycleEngineStyle.AIR_HORIZONTAL -> Offset(205f, 147f)
                MotorcycleEngineStyle.LIQUID_COOLED -> Offset(204f, 134f)
                else -> Offset(194f, 132f)
            }
            val headerPath = Path().apply {
                moveTo(headerStart.x, headerStart.y)
                quadraticTo(headerStart.x + 12f, 152f, 188f, 159f)
            }
            drawPath(headerPath, if (art.chromeExhaust) metal else rubber, style = Stroke(4.2f, cap = StrokeCap.Round))
            drawPath(headerPath, metal.copy(alpha = 0.65f), style = Stroke(1.2f, cap = StrokeCap.Round))

            // Engine belly pan / cowl (NS200, Hunk 150 XTEC)
            paths.bellyPan?.let { belly ->
                drawPath(belly, body)
                drawPath(belly, trim, style = Stroke(1.4f))
            }

            // Front fender (painted, elevated, or chrome)
            paths.frontFender?.let { frontFenderPath ->
                val fenderColor = if (art.chromeFenders) metal else body
                drawPath(frontFenderPath, fenderColor)
                drawPath(frontFenderPath, metal, style = Stroke(1.1f))
            } ?: drawArc(
                if (art.chromeFenders) metal else body,
                210f, 120f, false,
                Offset(front.x - 40f, front.y - 40f),
                Size(80f, 80f),
                style = Stroke(5f)
            )

            // Side panel, fuel tank & tank shroud
            drawPath(paths.side, body)
            drawPath(paths.side, metal, style = Stroke(1.1f))

            drawPath(paths.tank, body)
            drawPath(paths.tank, metal, style = Stroke(1.1f))
            drawPath(paths.tank, trim, style = Stroke(1.8f))

            paths.shroud?.let { shroudPath ->
                drawPath(shroudPath, body)
                drawPath(shroudPath, trim, style = Stroke(1.5f))
            }

            // Rear rack / grab rail
            paths.rearRack?.let { rackPath ->
                drawPath(rackPath, metal, style = Stroke(3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            // Seat
            drawPath(paths.seat, rubber)
            drawPath(paths.seat, metal, style = Stroke(1.1f))

            // Handlebars, gauges & mirror
            when (art.handlebarStyle) {
                MotorcycleHandlebarStyle.CLIP_ON -> {
                    line(head.x - 4f, head.y - 4f, head.x - 16f, head.y - 12f, metal, 4f)
                    line(head.x - 16f, head.y - 12f, head.x - 27f, head.y - 10f, rubber, 5f)
                    line(head.x - 9f, head.y - 12f, head.x - 16f, head.y - 28f, metal, 2f)
                    drawOval(rubber, Offset(head.x - 28f, head.y - 34f), Size(18f, 7f))
                }
                MotorcycleHandlebarStyle.CRUISER -> {
                    // Twin chrome gauges
                    drawOval(metal, Offset(head.x - 2f, head.y - 24f), Size(11f, 12f))
                    drawOval(rubber, Offset(head.x, head.y - 22f), Size(7f, 8f))
                    line(head.x - 3f, head.y - 6f, head.x - 16f, head.y - 37f, metal, 4.2f)
                    line(head.x - 16f, head.y - 37f, head.x - 34f, head.y - 34f, rubber, 5.2f)
                    line(head.x - 14f, head.y - 36f, head.x - 18f, head.y - 52f, metal, 2f)
                    drawCircle(metal, 5.5f, Offset(head.x - 20f, head.y - 54f))
                }
                MotorcycleHandlebarStyle.SPORT_BAR -> {
                    line(head.x - 4f, head.y - 6f, head.x - 15f, head.y - 22f, metal, 4f)
                    line(head.x - 15f, head.y - 22f, head.x - 29f, head.y - 21f, rubber, 5f)
                    line(head.x - 12f, head.y - 22f, head.x - 19f, head.y - 38f, metal, 2f)
                    drawOval(rubber, Offset(head.x - 31f, head.y - 44f), Size(18f, 7.5f))
                }
                MotorcycleHandlebarStyle.COMMUTER -> {
                    line(head.x - 4f, head.y - 6f, head.x - 14f, head.y - 26f, metal, 4f)
                    line(head.x - 14f, head.y - 26f, head.x - 29f, head.y - 26f, rubber, 5f)
                    line(head.x - 12f, head.y - 26f, head.x - 18f, head.y - 42f, metal, 2f)
                    drawOval(rubber, Offset(head.x - 30f, head.y - 48f), Size(18f, 8f))
                }
            }

            // Headlamp cowl, visor & headlamp lens
            paths.visor?.let { visorPath ->
                drawPath(visorPath, rubber.copy(alpha = 0.88f))
                drawPath(visorPath, metal, style = Stroke(1f))
            }
            val cowlFill = if (art.roundHeadlamp) {
                if (art.chromeFenders) metal else rubber
            } else {
                body
            }
            drawPath(paths.cowl, cowlFill)
            drawPath(paths.cowl, metal, style = Stroke(1.3f))
            paths.headlight?.let { lensPath ->
                drawPath(lensPath, light)
                drawPath(lensPath, metal, style = Stroke(0.9f))
            } ?: line(head.x + 12f, head.y - 6f, head.x + 15f, head.y + 6f, light, 4f)

            // Tail light
            line(art.tailLightX - 4f, art.tailLightY, art.tailLightX + 4f, art.tailLightY + 1f, Glass.motorcycleRed, 4.2f)

            // Main exhaust muffler & heat shield
            drawPath(paths.exhaust, if (art.chromeExhaust) metal else rubber)
            drawPath(paths.exhaust, metal, style = Stroke(1.1f))
            paths.exhaustShield?.let { shieldPath ->
                drawPath(shieldPath, metal)
            }
        }
    }
}

private fun DrawScope.drawWheel(
    center: Offset,
    radius: Float,
    art: MotorcycleArtwork,
    hasDisc: Boolean,
    isFront: Boolean,
    rubber: Color,
    metal: Color,
    trim: Color
) {
    val rimRadius = radius - 7.5f
    drawCircle(rubber, radius, center)
    drawCircle(metal.copy(alpha = 0.18f), radius - 2.2f, center, style = Stroke(1f))
    drawCircle(metal, rimRadius, center, style = Stroke(2.2f))
    if (art.rimStripe) {
        drawCircle(trim.copy(alpha = 0.85f), rimRadius - 1.5f, center, style = Stroke(1.3f))
    }
    drawCircle(rubber.copy(alpha = 0.9f), rimRadius - 3.2f, center)

    val spokeEndRadius = rimRadius - 2f
    when {
        art.spokes >= 14 -> {
            // Wire-spoked wheel (e.g., Suzuki AX4)
            repeat(art.spokes) { i ->
                val angle = i * 2.0 * Math.PI / art.spokes
                val hubOffset = Offset(
                    cos(angle + 0.35).toFloat() * 4f,
                    sin(angle + 0.35).toFloat() * 4f
                )
                val rimPoint = center + Offset(
                    cos(angle).toFloat() * spokeEndRadius,
                    sin(angle).toFloat() * spokeEndRadius
                )
                drawLine(metal.copy(alpha = 0.9f), center + hubOffset, rimPoint, 1.05f)
            }
        }
        art.splitSpokes -> {
            // Split Y-spoke sport alloy wheel (e.g., Pulsar NS200)
            val pairs = (art.spokes / 2).coerceAtLeast(5)
            repeat(pairs) { i ->
                val baseAngle = i * 2.0 * Math.PI / pairs
                for (delta in listOf(-0.15, 0.15)) {
                    val start = center + Offset(cos(baseAngle).toFloat() * 6f, sin(baseAngle).toFloat() * 6f)
                    val end = center + Offset(
                        cos(baseAngle + delta).toFloat() * spokeEndRadius,
                        sin(baseAngle + delta).toFloat() * spokeEndRadius
                    )
                    drawLine(metal, start, end, 2.0f, StrokeCap.Round)
                }
            }
        }
        else -> {
            // Cast alloy wheel (5 or 6 spokes)
            repeat(art.spokes) { i ->
                val angle = i * 2.0 * Math.PI / art.spokes
                val end = center + Offset(
                    cos(angle).toFloat() * spokeEndRadius,
                    sin(angle).toFloat() * spokeEndRadius
                )
                drawLine(metal, center, end, 2.7f, StrokeCap.Round)
            }
        }
    }

    if (hasDisc) {
        val discRadius = if (isFront) 14.5f else 11.5f
        drawCircle(metal.copy(alpha = 0.88f), discRadius, center, style = Stroke(2.8f))
        drawCircle(rubber.copy(alpha = 0.7f), discRadius - 2.6f, center, style = Stroke(1.2f))
        // Caliper block
        val caliperOffset = if (isFront) Offset(-discRadius * 0.9f, -5f) else Offset(discRadius * 0.45f, -discRadius * 0.95f)
        drawRect(trim.copy(alpha = 0.9f), center + caliperOffset, Size(6.5f, 9f))
    } else {
        // Drum brake hub
        drawCircle(metal, 8.5f, center)
        drawCircle(rubber.copy(alpha = 0.75f), 5.5f, center)
    }
    drawCircle(metal, 4.2f, center)
}
