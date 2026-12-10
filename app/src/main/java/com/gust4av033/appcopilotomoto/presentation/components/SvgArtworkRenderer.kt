package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import com.gust4av033.appcopilotomoto.SvgCircleElement
import com.gust4av033.appcopilotomoto.SvgElement
import com.gust4av033.appcopilotomoto.SvgEllipseElement
import com.gust4av033.appcopilotomoto.SvgFillRule
import com.gust4av033.appcopilotomoto.SvgPathElement
import com.gust4av033.appcopilotomoto.SvgRecolor
import com.gust4av033.appcopilotomoto.SvgRectElement
import com.gust4av033.appcopilotomoto.SvgStrokeCap
import com.gust4av033.appcopilotomoto.SvgStrokeJoin
import com.gust4av033.appcopilotomoto.SvgVector

/** Paths Compose preparseados una sola vez por elemento; no se recalculan por frame. */
internal data class ParsedSvgPaths(val paths: Map<SvgPathElement, Path>)

internal fun SvgVector.parsePaths(): ParsedSvgPaths =
    ParsedSvgPaths(
        groups.flatMap { it.elements }
            .filterIsInstance<SvgPathElement>()
            .associateWith { element ->
                PathParser().parsePathString(element.d).toPath().apply {
                    fillType = when (element.fillRule) {
                        SvgFillRule.NONZERO -> PathFillType.NonZero
                        SvgFillRule.EVENODD -> PathFillType.EvenOdd
                    }
                }
            }
    )

/**
 * Escala uniforme según `viewBox`, centra, sin recortes; orden de grupos y elementos = orden de
 * documento; pintura por elemento (fill/stroke/ancho/extremos/uniones/opacidad) literal; recoloreo
 * selectivo por [recolor]. No rasteriza, no red, no 3D, no animación.
 */
internal fun DrawScope.drawSvgVector(vector: SvgVector, parsed: ParsedSvgPaths, recolor: SvgRecolor) {
    val vbW = vector.viewBoxWidth
    val vbH = vector.viewBoxHeight
    if (vbW <= 0f || vbH <= 0f || size.width <= 0f || size.height <= 0f) return
    val unit = minOf(size.width / vbW, size.height / vbH)
    withTransform({
        translate((size.width - vbW * unit) / 2f, (size.height - vbH * unit) / 2f)
        scale(unit, unit, Offset.Zero)
        translate(-vector.viewBoxMinX, -vector.viewBoxMinY)
    }) {
        vector.groups.forEach { group ->
            group.elements.forEach { element -> drawSvgElement(element, parsed, recolor) }
        }
    }
}

private fun DrawScope.drawSvgElement(element: SvgElement, parsed: ParsedSvgPaths, recolor: SvgRecolor) {
    val style = element.style
    val opacity = style.opacity.coerceIn(0f, 1f)

    // fill
    style.fill?.let { fillArgb ->
        val fillColor = colorWithAlpha(recolor.fillFor(element.id, fillArgb), opacity)
        when (element) {
            is SvgPathElement -> drawPath(parsed.paths.getValue(element), fillColor, style = Fill)
            is SvgCircleElement -> drawCircle(fillColor, element.r, Offset(element.cx, element.cy))
            is SvgEllipseElement -> drawOval(
                fillColor,
                topLeft = Offset(element.cx - element.rx, element.cy - element.ry),
                size = Size(2f * element.rx, 2f * element.ry)
            )
            is SvgRectElement -> drawRoundRect(
                color = fillColor,
                topLeft = Offset(element.x, element.y),
                size = Size(element.width, element.height),
                cornerRadius = CornerRadius(element.rx, element.ry)
            )
        }
    }

    // stroke
    val strokeArgb = style.stroke
    if (strokeArgb != null && style.strokeWidth > 0f) {
        val strokeColor = colorWithAlpha(strokeArgb, opacity) // trazo NO se recolorea
        val stroke = Stroke(
            width = style.strokeWidth,
            cap = when (style.strokeLineCap) {
                SvgStrokeCap.BUTT -> StrokeCap.Butt
                SvgStrokeCap.ROUND -> StrokeCap.Round
                SvgStrokeCap.SQUARE -> StrokeCap.Square
            },
            pathEffect = if (style.dashArray.isNotEmpty()) PathEffect.dashPathEffect(style.dashArray.toFloatArray(), style.dashOffset) else null,
            join = when (style.strokeLineJoin) {
                SvgStrokeJoin.MITER -> StrokeJoin.Miter
                SvgStrokeJoin.ROUND -> StrokeJoin.Round
                SvgStrokeJoin.BEVEL -> StrokeJoin.Bevel
            }
        )
        when (element) {
            is SvgPathElement -> drawPath(parsed.paths.getValue(element), strokeColor, style = stroke)
            is SvgCircleElement -> drawCircle(
                strokeColor, element.r, Offset(element.cx, element.cy), style = stroke
            )
            is SvgEllipseElement -> drawOval(
                strokeColor,
                topLeft = Offset(element.cx - element.rx, element.cy - element.ry),
                size = Size(2f * element.rx, 2f * element.ry),
                style = stroke
            )
            is SvgRectElement -> drawRoundRect(
                color = strokeColor,
                topLeft = Offset(element.x, element.y),
                size = Size(element.width, element.height),
                cornerRadius = CornerRadius(element.rx, element.ry),
                style = stroke
            )
        }
    }
}

private fun colorWithAlpha(argb: Long, opacity: Float): Color {
    val a = ((argb ushr 24) and 0xFF).toInt()
    val r = ((argb ushr 16) and 0xFF).toInt()
    val g = ((argb ushr 8) and 0xFF).toInt()
    val b = (argb and 0xFF).toInt()
    val outA = (a * opacity.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
    return Color(
        red = r / 255f,
        green = g / 255f,
        blue = b / 255f,
        alpha = outA / 255f
    )
}
