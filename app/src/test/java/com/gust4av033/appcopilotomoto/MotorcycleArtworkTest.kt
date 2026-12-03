package com.gust4av033.appcopilotomoto

import org.junit.Assert.*
import org.junit.Test

class MotorcycleArtworkTest {
    @Test fun referencedModelsResolveIndependentlyAndLegacyIdsNormalize() {
        val expected = setOf("hero_ignitor125", "hero_ecodeluxe", "hero_hunk150xtec", "bajaj_boxer150",
            "bajaj_ns200", "suzuki_gn125f", "suzuki_ax4", "honda_cbf150s")
        assertEquals(expected, MotorcycleArtworks.referenced.keys)
        expected.forEach { id ->
            assertNotNull(MotorcycleCatalog.find(id))
            assertEquals(id, MotorcycleArtworks.find(id)?.id)
        }
        assertEquals(MotorcycleArtworks.find("hero_ignitor125"), MotorcycleArtworks.find("hero_ignitor_125"))
        assertEquals(expected.size, MotorcycleArtworks.referenced.values.map { it.tank }.distinct().size)
    }
    @Test fun unverifiedUnknownAndManualModelsUseHonestFallback() {
        assertNull(MotorcycleArtworks.find(null))
        assertNull(MotorcycleArtworks.find("future_model"))
        val pending = MotorcycleCatalog.entries.filter { it.id !in MotorcycleArtworks.referenced }
        assertEquals(22, pending.size)
        pending.forEach { assertNull(MotorcycleArtworks.find(it.id)) }
    }
    @Test fun distinctMechanicalFeaturesAreNotFlattenedIntoOneCommuter() {
        assertTrue(MotorcycleArtworks.find("bajaj_ns200")!!.invertedFork)
        assertTrue(MotorcycleArtworks.find("hero_hunk150xtec")!!.monoshock)
        assertFalse(MotorcycleArtworks.find("hero_ignitor125")!!.monoshock)
        assertFalse(MotorcycleArtworks.find("hero_ecodeluxe")!!.frontDisc)
        assertEquals(16, MotorcycleArtworks.find("suzuki_ax4")!!.spokes)
    }
}
