package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.gust4av033.appcopilotomoto.MotorcycleAppearance
import com.gust4av033.appcopilotomoto.MotorcycleSvgArtwork
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.SvgRecolor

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
    modifier: Modifier = Modifier
) {
    val vector = svg.vector
    // Construir/cargar las rutas una sola vez por recurso, no por frame.
    val parsed = remember(svg.id) { vector.parsePaths() }
    val bodyArgb = appearance.body.color().toArgb().toLong() and 0xFFFFFFFFL
    val accentArgb = appearance.accent.color().toArgb().toLong() and 0xFFFFFFFFL
    val recolor = remember(svg.id, bodyArgb, accentArgb) {
        SvgRecolor(
            body = bodyArgb,
            accent = accentArgb,
            bodyPieces = svg.bodyPieces,
            accentPieces = svg.accentPieces
        )
    }
    val description = stringResource(R.string.motorcycle_art_reference, model)

    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(1.8f)
            .testTag("motorcycle_art_${svg.id}")
            .semantics { contentDescription = description }
    ) {
        drawSvgVector(vector, parsed, recolor)
    }
}
