package com.gust4av033.appcopilotomoto

/**
 * Modelo mínimo de un SVG vectorial ya validado (subconjunto usado por los dibujos aprobados).
 * Sin dependencias Compose; los `d` se entregan intactos a `PathParser` en el renderizador.
 *
 * Subconjunto soportado (el resto se rechaza en la conversión, no se descarta en silencio):
 * elementos `g`, `path`, `circle`, `ellipse`; atributos `id`, `d`, `cx`, `cy`, `r`, `rx`, `ry`,
 * `fill`, `stroke`, `stroke-width`, `stroke-linecap`, `stroke-linejoin`, `opacity`, `fill-rule`,
 * `stroke-dasharray`, `stroke-dashoffset`;
 * `fill`/`stroke` = color `#RGB`/`#RRGGBB`/`#RRGGBBAA` o `none`; `viewBox`. Sin `transform`, sin
 * `style`, sin gradientes, `filter`, `clipPath`, `mask`, `<use>`, `<text>`, `<image>`, `<script>`,
 * sin recursos externos ni `href`. No es un parser SVG general.
 */
internal data class SvgVector(
    val viewBoxMinX: Float,
    val viewBoxMinY: Float,
    val viewBoxWidth: Float,
    val viewBoxHeight: Float,
    val groups: List<SvgGroup>
)

/** Grupo `<g id>`; el orden de grupos y elementos es el orden de documento (orden de capas). */
internal data class SvgGroup(
    val id: String?,
    val elements: List<SvgElement>
)

internal sealed interface SvgElement {
    val id: String?
    val style: SvgPaintStyle
}

internal data class SvgPathElement(
    override val id: String?,
    val d: String,
    override val style: SvgPaintStyle,
    val fillRule: SvgFillRule
) : SvgElement

internal data class SvgCircleElement(
    override val id: String?,
    val cx: Float,
    val cy: Float,
    val r: Float,
    override val style: SvgPaintStyle
) : SvgElement

internal data class SvgRectElement(
    override val id: String?,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val rx: Float,
    val ry: Float,
    override val style: SvgPaintStyle
) : SvgElement

internal data class SvgEllipseElement(
    override val id: String?,
    val cx: Float,
    val cy: Float,
    val rx: Float,
    val ry: Float,
    override val style: SvgPaintStyle
) : SvgElement

/** Estilo de pintura literal del SVG. `fill`/`stroke` null = `none`. `opacity` 0..1 elemento. */
internal data class SvgPaintStyle(
    val fill: Long?,            // ARGB 0xAARRGGBB; null = fill="none" (o pendiente por defecto aplicado en conversión)
    val stroke: Long?,          // ARGB; null = stroke="none"
    val strokeWidth: Float,     // ancho de trazo; <=0 = sin trazo
    val strokeLineCap: SvgStrokeCap,
    val strokeLineJoin: SvgStrokeJoin,
    val opacity: Float,         // opacidad de elemento 0..1, multiplica fill y stroke conservando alfa del color
    val dashArray: List<Float> = emptyList(), // stroke-dasharray; vacio = solido
    val dashOffset: Float = 0f   // stroke-dashoffset
)

internal enum class SvgStrokeCap { BUTT, ROUND, SQUARE }
internal enum class SvgStrokeJoin { MITER, ROUND, BEVEL }
internal enum class SvgFillRule { NONZERO, EVENODD }

/** Punto en coordenadas gráficas del `viewBox`. */
data class SvgPoint(val x: Float, val y: Float)

/**
 * Recoloreo selectivo por ID de pieza. Solo se recolorea la capa base (`fill`) de los IDs
 * listados; se conservan capas de brillo/sombra (`*-light`, `*-shadow`, etc.) con su opacidad;
 * no se recolorea por valor hexadecimal; no se toca trazo, cromado, neumático, asiento, motor,
 * luces ni escape salvo que su ID esté explícitamente listado.
 */
internal data class SvgRecolor(
    val body: Long? = null,    // ARGB o null = sin cambio
    val accent: Long? = null,
    val bodyPieces: Set<String> = emptySet(),
    val accentPieces: Set<String> = emptySet(),
    val layerColors: Map<String, Long> = emptyMap()
) {
    fun fillFor(id: String?, base: Long): Long {
        if (id == null) return base
        layerColors[id]?.let { return it }
        if (id in bodyPieces && body != null) return body
        if (id in accentPieces && accent != null) return accent
        return base
    }
}
