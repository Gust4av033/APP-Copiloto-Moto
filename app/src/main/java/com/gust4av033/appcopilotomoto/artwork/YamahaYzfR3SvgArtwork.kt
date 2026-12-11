package com.gust4av033.appcopilotomoto.artwork

import com.gust4av033.appcopilotomoto.MotorcyclePaintPart
import com.gust4av033.appcopilotomoto.MotorcycleSvgArtwork
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.SvgPoint

/**
 * Yamaha YZF-R3, dibujo de perfil original para el ID normalizado `yamaha_yzf_r3`.
 *
 * Referencia visual: Yamaha Motor USA, YZF-R3 2027 (mercado de Estados Unidos),
 * https://www.yamahamotorsports.com/models/yzf-r3 — consultada el 2026-12-10.
 * El dibujo es una interpretación propia, no una réplica ni un calco de la fotografía oficial.
 * Año/versión de referencia: 2027; no se afirma disponibilidad ni ficha para El Salvador.
 * Solo la cilindrada de 321 cc se usa en la ficha; el resto de especificaciones queda vacío.
 *
 * Fuente editable: `app/src/main/res/raw/yamaha_yzf_r3.svg`; geometría generada
 * reproduciblemente con `tools/svg_to_kotlin.ps1` en [YamahaYzfR3SvgVector].
 * `viewBox="0 0 360 210"`, fondo transparente, sin scripts, imágenes, gradientes,
 * filtros, texto ni recursos externos.
 *
 * Las cuatro piezas pintables son independientes. Las capas base son las únicas que
 * reciben color; brillos y sombras se conservan. Ruedas, motor, horquilla, escape,
 * parabrisas, luces y asientos no se tiñen.
 */
internal val YamahaYzfR3SvgArtwork = MotorcycleSvgArtwork(
    id = "yamaha_yzf_r3",
    sourceRawName = "yamaha_yzf_r3.svg",
    vector = YamahaYzfR3SvgVector,
    bodyPieces = setOf(
        "body-front-base",
        "body-front-fender-base",
        "body-side-base",
        "body-side-lower-base",
        "body-side-connector-base",
        "body-side-connector2-base",
        "body-tank-base",
        "body-tail-base"
    ),
    accentPieces = emptySet(),
    paintParts = listOf(
        MotorcyclePaintPart("tank", R.string.moto_part_tank, setOf("body-tank-base")),
        MotorcyclePaintPart(
            "side_panels",
            R.string.moto_part_sides,
            setOf(
                "body-side-base",
                "body-side-lower-base",
                "body-side-connector-base",
                "body-side-connector2-base"
            )
        ),
        MotorcyclePaintPart(
            "front_cowl",
            R.string.moto_part_front_cowl,
            setOf("body-front-base", "body-front-fender-base")
        ),
        MotorcyclePaintPart("tail", R.string.moto_part_tail, setOf("body-tail-base"))
    ),
    // Anclajes gráficos del viewBox; no son medidas mecánicas ni certifican piezas reales.
    anchors = mapOf(
        "exhaustPort" to SvgPoint(194f, 132f),
        "exhaustMount" to SvgPoint(170f, 141f)
    ),
    provenance = "SVG vectorial original de perfil, referencia visual Yamaha Motor USA YZF-R3 2027; " +
        "transparente; sin scripts, imágenes, filtros, gradientes, máscaras ni texto; " +
        "cuatro piezas pintables independientes; no afirma disponibilidad ni ficha para El Salvador."
)
