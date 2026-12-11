package com.gust4av033.appcopilotomoto.artwork

import com.gust4av033.appcopilotomoto.MotorcycleSvgArtwork
import com.gust4av033.appcopilotomoto.SvgPoint
import com.gust4av033.appcopilotomoto.MotorcyclePaintPart
import com.gust4av033.appcopilotomoto.R

/**
 * SVG entregado por el usuario, generado con Gemini, asignado al ID normalizado `hero_ignitor125`
 * (alias legado `hero_ignitor_125` resuelto por `MotorcycleCatalog.canonicalId`).
 *
 * Procedencia: archivo `hero_ignitor125.svg` entregado por el usuario, generado con Gemini;
 * original editable en `app/src/main/res/raw/hero_ignitor125.svg`; geometría generada
 * reproduciblemente (`tools/svg_to_kotlin.ps1`) en [HeroIgnitor125SvgVector].
 * `viewBox="0 0 360 210"`. No se incorpora la imagen PNG de comparación. No se afirma derechos
 * de uso libre. El comentario del SVG "Modelo 2025" NO verifica el año; año/fidelidad OEM pendientes.
 * "Renderizado fiel al SVG" != "representación verificada de la moto real". Referencias externas
 * proporcionadas: ninguna adicional en esta entrega. Modelo original de la app sigue en
 * `HeroIgnitor125Artwork`; este SVG es una capa adicional, no lo sustituye en el registro Kotlin.
 */
internal val HeroIgnitor125SvgArtwork = MotorcycleSvgArtwork(
    id = "hero_ignitor125",
    sourceRawName = "hero_ignitor125.svg",
    vector = HeroIgnitor125SvgVector,
    // IDs reales confirmados en el SVG; solo capa base, se conservan brillo/sombra; no se recolorea por hex.
    bodyPieces = setOf(
        "body-tank-base",   // carrocería tanque
        "body-side-base",   // carrocería lateral
        "body-front-base",  // carrocería carenado frontal
        "front-fender-base" // guardabarros delantero (mismo `#C81E2B` en origen; recoloreo solo por ID)
    ),
    // El SVG aprobado no define pieza de acento; acento guardado del usuario se conserva pero no aplica.
    accentPieces = emptySet(),
    paintParts = listOf(
        MotorcyclePaintPart("tank", R.string.moto_part_tank, setOf("body-tank-base")),
        MotorcyclePaintPart("side_panels", R.string.moto_part_sides, setOf("body-side-base")),
        MotorcyclePaintPart("front_fender", R.string.moto_part_front_fender, setOf("front-fender-base")),
        MotorcyclePaintPart("front_cowl", R.string.moto_part_front_cowl, setOf("body-front-base"))
    ),
    // Anclajes gráficos del viewBox (no medida mecánica; no certifican compatibilidad de piezas reales).
    anchors = mapOf(
        "exhaustPort" to SvgPoint(214f, 109f),   // inicio del colector dibujado
        "exhaustMount" to SvgPoint(122f, 121f)   // sujeción superior (no la entrada del silenciador)
        // "rearRack" -> null (sin ancla; se conserva null) ; "exhaustInlet" no registrado:
        // entrada posible ~(155,160) sin anillo/agujero transparente explícito en la fuente; no verificada.
    ),
    provenance = "SVG vectorial real (155 paths, 45 circles, 1 ellipse, 13 grupos); transparente; " +
        "sin scripts, recursos externos, imágenes embebidas, filtros, gradientes, clipPath, mask ni texto; " +
        "original de Gemini; fuente y metadatos separados del dibujo."
)
