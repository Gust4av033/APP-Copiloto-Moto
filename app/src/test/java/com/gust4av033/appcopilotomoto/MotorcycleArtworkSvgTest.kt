package com.gust4av033.appcopilotomoto

import org.junit.Assert.*
import org.junit.Test

class MotorcycleArtworkSvgTest {

    @Test fun svgResolvesCanonicalIdAndLegacyAlias() {
        val svg = MotorcycleSvgArtworks.find("hero_ignitor125")
        assertNotNull(svg)
        assertEquals("hero_ignitor125", svg!!.id)
        assertEquals(svg, MotorcycleSvgArtworks.find("hero_ignitor_125")) // alias legado
        assertEquals(svg, MotorcycleSvgArtworks.find("hero_ignitor125"))
    }

    @Test fun unknownOrUnsupportedModelsKeepExplicitFallback() {
        assertNull(MotorcycleSvgArtworks.find(null))
        assertNull(MotorcycleSvgArtworks.find("future_model"))
        assertNull(MotorcycleSvgArtworks.find("not_a_registered_model"))
        assertNull(MotorcycleSvgArtworks.find("not_a_registered_model")) // sin SVG aprobado
    }

    @Test fun vectorPreservesViewBoxOrderAndElementCounts() {
        val v = MotorcycleSvgArtworks.find("hero_ignitor125")!!.vector
        assertEquals(0f, v.viewBoxMinX); assertEquals(0f, v.viewBoxMinY)
        assertEquals(360f, v.viewBoxWidth); assertEquals(210f, v.viewBoxHeight)
        assertEquals(13, v.groups.size)
        val elements = v.groups.flatMap { it.elements }
        assertEquals(155, elements.count { it is SvgPathElement })
        assertEquals(45, elements.count { it is SvgCircleElement })
        assertEquals(1, elements.count { it is SvgEllipseElement })
        assertEquals(201, elements.size) // nada se descarta en silencio
        // orden de documento conservado
        assertEquals("frame", v.groups.first().id)
        assertEquals("exhaust-stock", v.groups.first { it.id == "exhaust-stock" }.id)
    }

    @Test fun transparencyAndStrokesArePreserved() {
        val v = MotorcycleSvgArtworks.find("hero_ignitor125")!!.vector
        val elements = v.groups.flatMap { it.elements }
        // rueda: anillo de neumático con centro transparente (fill=none + stroke)
        val tire = elements.filterIsInstance<SvgCircleElement>().first { it.r == 41.5f && it.style.stroke != null }
        assertNull(tire.style.fill)
        assertEquals(12f, tire.style.strokeWidth)
        assertNotNull(tire.style.stroke)
        // pieza fill="none" con trazo (luces/sombras internas)
        assertTrue(elements.any { it.style.fill == null && it.style.stroke != null })
        // opacidad de elemento conservada (luces/sombras con opacidad < 1)
        assertTrue(elements.any { it.style.opacity in 0f..0.999f })
        // extremos/uniones de trazo conservados
        assertTrue(elements.any { it.style.strokeLineCap == SvgStrokeCap.ROUND })
        assertTrue(elements.any { it.style.strokeLineJoin == SvgStrokeJoin.ROUND })
        // escape original conservado en su grupo
        val exhaust = v.groups.first { it.id == "exhaust-stock" }.elements
        assertTrue(exhaust.any { it.id == "exhaust-muffler-base" })
        // ningún elemento con trazo perdido ni con ancho 0 forzado
        assertTrue(elements.filter { it.style.stroke != null }.all { it.style.strokeWidth > 0f })
    }

    @Test fun bodyRecolorIsSelectiveAndExcludesShadesChromeAndStroke() {
        val svg = MotorcycleSvgArtworks.find("hero_ignitor125")!!
        assertEquals(
            setOf("body-tank-base", "body-side-base", "body-front-base", "front-fender-base"),
            svg.bodyPieces
        )
        assertTrue(svg.accentPieces.isEmpty())
        val recolor = SvgRecolor(body = 0xFF0000FFL, accent = 0xFF00FF00L, bodyPieces = svg.bodyPieces, accentPieces = svg.accentPieces)
        val red = 0xFFC81E2BL
        // capa base de pieza listada -> color de carrocería
        assertEquals(0xFF0000FFL, recolor.fillFor("body-tank-base", red))
        assertEquals(0xFF0000FFL, recolor.fillFor("body-side-base", red))
        assertEquals(0xFF0000FFL, recolor.fillFor("body-front-base", red))
        assertEquals(0xFF0000FFL, recolor.fillFor("front-fender-base", red))
        // brillos/sombras NO se recolorean aunque compartan hex
        assertEquals(0xFFFFFFFFL, recolor.fillFor("body-tank-light", 0xFFFFFFFFL))
        assertEquals(0xFF000000L, recolor.fillFor("body-tank-shadow", 0xFF000000L))
        assertEquals(red, recolor.fillFor("body-side-trim-base", red)) // cromo no listado
        // no recolorea por valor hexadecimal
        assertEquals(red, recolor.fillFor("exhaust-muffler-base", red))
        assertEquals(red, recolor.fillFor(null, red))
        // acento separado; vacío para este SVG
        assertEquals(red, recolor.fillFor("body-side-trim-base", red))
    }

    @Test fun anchorsAreGraphicalSeparateAndExtensible() {
        val svg = MotorcycleSvgArtworks.find("hero_ignitor125")!!
        assertEquals(SvgPoint(214f, 109f), svg.anchors["exhaustPort"])
        assertEquals(SvgPoint(122f, 121f), svg.anchors["exhaustMount"])
        assertFalse(svg.anchors.containsKey("rearRack"))      // sigue null
        assertFalse(svg.anchors.containsKey("exhaustInlet"))  // no verificado, no registrado
        // metadatos separados del dibujo
        assertEquals("hero_ignitor125.svg", svg.sourceRawName)
        assertTrue(svg.provenance.isNotBlank())
    }
}
