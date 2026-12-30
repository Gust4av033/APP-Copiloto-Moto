package com.gust4av033.appcopilotomoto

import org.junit.Assert.*
import org.junit.Test

class SharedDestinationTest {
    private fun parse(text: String) = SharedDestinationParser.parse(text, "Punto compartido")

    @Test fun mapsDirectionsUseTheDestinationAndIgnoreOrigin() {
        val target = (parse("https://www.google.com/maps/dir/?api=1&origin=13.1%2C-89.1&destination=13.7%2C-89.2")
            as SharedDestination.Point).target
        assertEquals(TargetDestination("Punto compartido", 13.7, -89.2), target)
        assertEquals(SharedDestination.Address("Santa Tecla"), parse("https://www.google.com/maps/dir//Santa+Tecla/"))
        assertNull(parse("https://www.google.com/maps/dir/?origin=13.1,-89.1"))
    }

    @Test fun sharedPlaceUsesItsPinInsteadOfTheViewport() {
        val shared = parse("Ubicación compartida: https://www.google.com/maps/place/Parque/@13,-89,15z/data=!3d13.7!4d-89.2")
        assertEquals(SharedDestination.Point(TargetDestination("Parque", 13.7, -89.2)), shared)
        assertNull(parse("https://www.google.com/maps/@13,-89,15z"))
    }

    @Test fun addressesCoordinatesAndShortLinksRemainDistinct() {
        assertEquals(SharedDestination.Address("Colonia Escalón, San Salvador"), parse("Colonia Escalón, San Salvador"))
        assertEquals(SharedDestination.Address("Santa Ana"), parse("geo:0,0?q=Santa+Ana"))
        assertEquals(SharedDestination.Point(TargetDestination("Parque", 13.7, -89.2)),
            parse("geo:0,0?q=13.7%2C-89.2(Parque)"))
        assertTrue(parse("https://maps.app.goo.gl/not-a-live-test-link") is SharedDestination.ShortLink)
        assertNull(parse("https://maps.app.goo.gl.example.com/redirect"))
        assertNull(parse("https://evil@maps.app.goo.gl/redirect"))
        assertNull(parse("geo:0,0"))
        assertNull(parse("91,-89"))
    }
}
