package com.gust4av033.appcopilotomoto

import org.junit.Assert.*
import org.junit.Test

class MotorcycleCatalogSearchTest {
    @Test fun combinesBrandModelAndDecimalDisplacement() {
        assertEquals(listOf("hero_ignitor125"), MotorcycleCatalog.search("HÉRO 124,7 Ignitor").map { it.id })
        assertTrue(MotorcycleCatalog.search("125", "honda").all { it.brandId == "honda" })
        assertTrue(MotorcycleCatalog.search("Ignitor", "honda").isEmpty())
        assertTrue(MotorcycleCatalog.search("   ").first().featured)
    }

    @Test fun automaticIsOnlyValidForTransmissionAndUnknownSpecsStayUnknown() {
        assertTrue(MotorcycleSpec.GEARS.valid("AUTO"))
        assertFalse(MotorcycleSpec.GEARS.valid("0"))
        assertFalse(MotorcycleSpec.FUEL.valid("AUTO"))
        assertFalse(MotorcycleSpec.GEARS.valid("5.5"))
        assertNull(MotorcycleCatalog.find("honda_dio110")?.specifications?.get("FUEL"))
        assertEquals("124.7", MotorcycleCatalog.find("hero_ignitor_125")?.specifications?.get("DISPLACEMENT"))
        // A PDF publication date is not a verified model year.
        assertNull(MotorcycleCatalog.find("hero_ignitor125")?.year)
        assertEquals("2023", MotorcycleCatalog.find("hero_ignitor125")?.sourceYear)
    }
}
