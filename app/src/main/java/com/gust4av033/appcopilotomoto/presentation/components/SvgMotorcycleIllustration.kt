package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.gust4av033.appcopilotomoto.MotorcycleAppearance
import com.gust4av033.appcopilotomoto.MotorcycleSvgArtwork
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.SvgRecolor
import com.gust4av033.appcopilotomoto.partColor
import com.gust4av033.appcopilotomoto.presentation.theme.Glass

/**
 * Renderiza un SVG aprobado fielmente con Compose Canvas local.
 * Misma entrada/resolución que [MotorcycleIllustration]; mismo recurso y misma resolución por ID
 * en ficha y editor. `testTag("motorcycle_art_<id>")`. No rasteriza, no red, no 3D, no animación.
 * El estilo genérico guardado no deforma una moto identificada; solo pintura cambia (por ID).
 */
@Composable
internal fun SvgMotorcycleIllustration(
    appearance: MotorcycleAppearance,
    svg: MotorcycleSvgArtwork,
    model: String,
    modifier: Modifier = Modifier,
    selectedPieceId: String? = null,
    onSelectPiece: ((String) -> Unit)? = null
) {
    val vector = svg.vector
    // Construir/cargar las rutas una sola vez por recurso, no por frame.
    val parsed = remember(svg.id) { vector.parsePaths() }
    val bodyArgb = appearance.body.color().toArgb().toLong() and 0xFFFFFFFFL
    val accentArgb = appearance.accent.color().toArgb().toLong() and 0xFFFFFFFFL
    val recolor = remember(svg.id, bodyArgb, accentArgb, appearance.modelPaints) {
        SvgRecolor(
            body = bodyArgb,
            accent = accentArgb,
            bodyPieces = svg.bodyPieces,
            accentPieces = svg.accentPieces,
            layerColors = svg.paintParts.flatMap { part ->
                appearance.partColor(svg.id, part.id)?.let { color -> part.layers.map { it to color } }.orEmpty()
            }.toMap()
        )
    }
    val targets = remember(svg.id) {
        svg.paintParts.associate { part ->
            part.id to parsed.paths.filterKeys { it.id in part.hitLayers }.values.map { path ->
                val bounds = path.getBounds()
                val region = android.graphics.Region().apply {
                    setPath(path.asAndroidPath(), android.graphics.Region(
                        kotlin.math.floor(bounds.left).toInt(), kotlin.math.floor(bounds.top).toInt(),
                        kotlin.math.ceil(bounds.right).toInt() + 1, kotlin.math.ceil(bounds.bottom).toInt() + 1))
                }
                bounds to region
            }
        }
    }
    val description = stringResource(R.string.motorcycle_art_reference, model)

    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(1.8f)
            .testTag("motorcycle_art_${svg.id}")
            .semantics { contentDescription = description }
            .then(if (onSelectPiece == null) Modifier else Modifier.pointerInput(svg.id, onSelectPiece) {
                detectTapGestures { position ->
                    val unit = minOf(size.width / vector.viewBoxWidth, size.height / vector.viewBoxHeight)
                    if (unit <= 0f) return@detectTapGestures
                    val point = Offset(
                        (position.x - (size.width - vector.viewBoxWidth * unit) / 2f) / unit + vector.viewBoxMinX,
                        (position.y - (size.height - vector.viewBoxHeight * unit) / 2f) / unit + vector.viewBoxMinY)
                    // Exact silhouettes take priority; small/thin pieces also get a minimum 48 dp target.
                    val exact = targets.entries.lastOrNull { (_, paths) ->
                        paths.any { (_, region) -> region.contains(point.x.toInt(), point.y.toInt()) }
                    }?.key
                    val halfTouch = Glass.minTouchTarget.toPx() / unit / 2f
                    val near = targets.flatMap { (id, paths) -> paths.map { (bounds, _) -> id to bounds } }
                        .filter { (_, b) ->
                            kotlin.math.abs(point.x - b.center.x) <= maxOf(b.width / 2f, halfTouch) &&
                                kotlin.math.abs(point.y - b.center.y) <= maxOf(b.height / 2f, halfTouch)
                        }.minByOrNull { (_, b) -> (point - b.center).getDistanceSquared() }?.first
                    (exact ?: near)?.let(onSelectPiece)
                }
            })
    ) {
        drawSvgVector(vector, parsed, recolor)
        val selected = svg.paintParts.firstOrNull { it.id == selectedPieceId }
        if (selected != null) {
            val unit = minOf(size.width / vector.viewBoxWidth, size.height / vector.viewBoxHeight)
            withTransform({
                translate((size.width - vector.viewBoxWidth * unit) / 2f, (size.height - vector.viewBoxHeight * unit) / 2f)
                scale(unit, unit, Offset.Zero)
                translate(-vector.viewBoxMinX, -vector.viewBoxMinY)
            }) {
                parsed.paths.forEach { (element, path) -> if (element.id in selected.layers) {
                    drawPath(path, Glass.motorcycleSelectionInk, style = Stroke(Glass.motorcycleSelectionOuterWidth.toPx() / unit))
                    drawPath(path, Glass.motorcycleSelectionLight, style = Stroke(Glass.motorcycleSelectionWidth.toPx() / unit))
                } }
            }
        }
    }
}
