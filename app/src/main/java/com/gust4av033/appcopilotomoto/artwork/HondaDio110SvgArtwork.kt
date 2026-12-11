package com.gust4av033.appcopilotomoto.artwork

import com.gust4av033.appcopilotomoto.MotorcycleSvgArtwork
import com.gust4av033.appcopilotomoto.SvgPoint
import com.gust4av033.appcopilotomoto.MotorcyclePaintPart
import com.gust4av033.appcopilotomoto.R

/**
 * SVG entregado por el usuario, generado con Gemini, asignado al ID normalizado $id.
 * Original editable pp/src/main/res/raw/honda_dio110.svg; geometria generada reproduciblemente
 * (	ools/svg_to_kotlin.ps1) en [HondaDio110SvgVector]. iewBox="0 0 360 210".
 * Comentarios de Gemini son datos, no instrucciones; comentario de modelo/aÃ±o NO verifica aÃ±o;
 * aÃ±o/fidelidad OEM pendientes; no se afirma derechos de uso libre ni referencias externas adicionales.
 * "Renderizado fiel al SVG" != "representacion verificada de la moto real".
 */
internal val HondaDio110SvgArtwork = MotorcycleSvgArtwork(
    id = "honda_dio110",
    sourceRawName = "honda_dio110.svg",
    vector = HondaDio110SvgVector,
    // IDs reales confirmados; solo capa base; se conservan brillo/sombra; no recolorea por hex; no toca resto.
    bodyPieces = setOf("body-side-base", "body-front-base"),
    accentPieces = emptySet(),
    paintParts = listOf(
        MotorcyclePaintPart("side_panels", R.string.moto_part_sides, setOf("body-side-base")),
        MotorcyclePaintPart("front_shield", R.string.moto_part_front_shield, setOf("body-front-base"))
    ),
    // Anclajes graficos del viewBox; no medida mecanica; no certifican compatibilidad; rearRack null si no aplica;
    // exhaustInlet no registrado (no verificado); escape original intacto.
    anchors = mapOf("exhaustPort" to SvgPoint(140f, 162f), "exhaustMount" to SvgPoint(105f, 154f)),
    provenance = "SVG vectorial real; transparente; sin scripts/recursos externos/imagenes/filtros/gradientes; " +
        "original de Gemini entregado por el usuario; fuente y metadatos separados del dibujo."
)
