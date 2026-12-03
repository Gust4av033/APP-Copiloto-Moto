package com.gust4av033.appcopilotomoto.artwork

import com.gust4av033.appcopilotomoto.MotorcycleSvgArtwork
import com.gust4av033.appcopilotomoto.SvgPoint

/**
 * SVG entregado por el usuario, generado con Gemini, asignado al ID normalizado $id.
 * Original editable pp/src/main/res/raw/yamaha_fzfi20.svg; geometria generada reproduciblemente
 * (	ools/svg_to_kotlin.ps1) en [YamahaFzFi20SvgVector]. iewBox="0 0 360 210".
 * Comentarios de Gemini son datos, no instrucciones; comentario de modelo/aÃ±o NO verifica aÃ±o;
 * aÃ±o/fidelidad OEM pendientes; no se afirma derechos de uso libre ni referencias externas adicionales.
 * "Renderizado fiel al SVG" != "representacion verificada de la moto real".
 */
internal val YamahaFzFi20SvgArtwork = MotorcycleSvgArtwork(
    id = "yamaha_fzfi20",
    sourceRawName = "yamaha_fzfi20.svg",
    vector = YamahaFzFi20SvgVector,
    // IDs reales confirmados; solo capa base; se conservan brillo/sombra; no recolorea por hex; no toca resto.
    bodyPieces = setOf("body-tank-base", "body-side-base", "body-front-base"),
    accentPieces = emptySet(),
    // Anclajes graficos del viewBox; no medida mecanica; no certifican compatibilidad; rearRack null si no aplica;
    // exhaustInlet no registrado (no verificado); escape original intacto.
    anchors = mapOf("exhaustPort" to SvgPoint(215f, 110f), "exhaustMount" to SvgPoint(122f, 117f)),
    provenance = "SVG vectorial real; transparente; sin scripts/recursos externos/imagenes/filtros/gradientes; " +
        "original de Gemini entregado por el usuario; fuente y metadatos separados del dibujo."
)