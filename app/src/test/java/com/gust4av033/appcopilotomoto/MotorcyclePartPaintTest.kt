package com.gust4av033.appcopilotomoto

import android.content.Context
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class MotorcyclePartPaintTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val hero = "hero_ignitor125"
    private val scooter = "honda_dio110"
    private val r3 = "yamaha_yzf_r3"
    private val red = 0xFFED1020L
    private val black = 0xFF101010L
    private val white = 0xFFFFFFFFL
    @Before fun before() { context.deleteDatabase("motorcycles.db") }
    @After fun after() { context.deleteDatabase("motorcycles.db") }

    @Test fun onlyAdaptedModelsDeclareRealDisjointPaintAndTouchLayers() {
        assertEquals(setOf(hero, scooter, r3), MotorcycleSvgArtworks.referenced.values.filter { it.paintParts.isNotEmpty() }.map { it.id }.toSet())
        for (id in listOf(hero, scooter, r3)) {
            val art = MotorcycleSvgArtworks.find(id)!!
            val paths = art.vector.groups.flatMap { it.elements }.filterIsInstance<SvgPathElement>().associateBy { it.id }
            assertEquals(art.paintParts.size, art.paintParts.map { it.id }.toSet().size)
            val layers = art.paintParts.flatMap { it.layers }
            assertEquals(layers.size, layers.toSet().size)
            art.paintParts.forEach { part ->
                assertTrue(part.layers.isNotEmpty()); assertTrue(part.hitLayers.isNotEmpty())
                (part.layers + part.hitLayers).forEach { layer -> assertNotNull(paths[layer]?.style?.fill) }
            }
        }
        assertEquals(setOf("side_panels", "front_shield"), MotorcycleSvgArtworks.find(scooter)!!.paintParts.map { it.id }.toSet())
        assertEquals(setOf("tank", "side_panels", "front_cowl", "tail"), MotorcycleSvgArtworks.find(r3)!!.paintParts.map { it.id }.toSet())
    }

    @Test fun r3PaintsSideTankAndTailIndependentlyAndNeverLeaksHeroColors() {
        val art = MotorcycleSvgArtworks.find(r3)!!
        val heroInitial = MotorcycleAppearance().withPartColor(hero, "tank", 0xFF00A8E8L)
        var draft = MotorcyclePaintDraft(heroInitial, "side_panels")
            .paint(r3, red)
            .select("tank", art.paintParts).paint(r3, white)
            .select("tail", art.paintParts).paint(r3, black)
        assertEquals(red, draft.appearance.partColor(r3, "side_panels"))
        assertEquals(white, draft.appearance.partColor(r3, "tank"))
        assertEquals(black, draft.appearance.partColor(r3, "tail"))
        assertNull(draft.appearance.partColor(r3, "front_cowl"))
        assertEquals(0xFF00A8E8L, draft.appearance.partColor(hero, "tank"))
        assertNull(draft.appearance.partColor(hero, "side_panels"))
        // Solo las capas base cambian; brillos, sombras, ruedas, motor, luces y parabrisas conservan su color.
        val recolor = SvgRecolor(
            body = red,
            bodyPieces = art.bodyPieces,
            layerColors = mapOf(
                "body-side-base" to red, "body-tank-base" to white, "body-tail-base" to black
            )
        )
        assertEquals(red, recolor.fillFor("body-side-base", 0xFF1E4FD8L))
        assertEquals(white, recolor.fillFor("body-tank-base", 0xFF1E4FD8L))
        assertEquals(black, recolor.fillFor("body-tail-base", 0xFF1E4FD8L))
        assertEquals(red, recolor.fillFor("body-side-lower-base", 0xFF1E4FD8L))
        assertEquals(0xFFFFFFFFL, recolor.fillFor("body-side-light", 0xFFFFFFFFL))
        assertEquals(0x00000000L, recolor.fillFor("body-tail-shadow", 0x00000000L))
        assertEquals(0xFF0B1830L, recolor.fillFor(null, 0xFF0B1830L))
    }

    @Test fun r3ColorsSurviveSaveCloseReopenWhileHeroKeepsItsOwn() {
        val heroAppearance = MotorcycleAppearance().withPartColor(hero, "tank", 0xFF00A8E8L)
        fun save(id: String, appearance: MotorcycleAppearance) = MotorcycleRepository(context).use {
            it.saveProfile(MotorcycleDraft("Moto", "", "", catalogId = id, appearance = appearance))
        }
        save(r3, heroAppearance.withPartColor(r3, "side_panels", red)
            .withPartColor(r3, "tank", white).withPartColor(r3, "tail", black))
        var reopened = MotorcycleRepository(context).use { it.load().profile!! }
        assertEquals(r3, reopened.catalogId)
        assertEquals(red, reopened.appearance.partColor(r3, "side_panels"))
        assertEquals(white, reopened.appearance.partColor(r3, "tank"))
        assertEquals(black, reopened.appearance.partColor(r3, "tail"))
        assertEquals(0xFF00A8E8L, reopened.appearance.partColor(hero, "tank"))
        // Volver al Hero no hereda los colores de la R3 ni borra los del Hero.
        save(hero, reopened.appearance)
        reopened = MotorcycleRepository(context).use { it.load().profile!! }
        assertNull(reopened.appearance.partColor(hero, "side_panels"))
        assertEquals(0xFF00A8E8L, reopened.appearance.partColor(hero, "tank"))
        assertEquals(red, reopened.appearance.partColor(r3, "side_panels"))
    }

    @Test fun independentHeroColorsUndoRestoreAndLegacyFallback() {
        val initial = MotorcycleAppearance(body = MotorcyclePaint.SILVER, accent = MotorcyclePaint.RED)
        val parts = MotorcycleSvgArtworks.find(hero)!!.paintParts
        val tank = MotorcyclePaintDraft(initial, "tank").paint(hero, red)
        val fender = tank.select("front_fender", parts).paint(hero, black)
        assertEquals(red, fender.appearance.partColor(hero, "tank"))
        assertEquals(black, fender.appearance.partColor(hero, "front_fender"))
        assertEquals(tank.appearance, fender.undo().appearance)
        assertNull(fender.restore(hero).appearance.partColor(hero, "front_fender"))
        assertEquals(red, fender.restore(hero).appearance.partColor(hero, "tank"))
        assertEquals(MotorcyclePaint.SILVER, fender.appearance.body)
        assertEquals(MotorcyclePaint.RED, fender.appearance.accent)
        assertEquals(fender, fender.select("not_a_part", parts))
        assertEquals(initial, tank.undo().appearance)
    }

    @Test fun saveCloseReopenKeepsEachModelAndCancelDoesNotWrite() {
        val first = MotorcyclePaintDraft(MotorcycleAppearance(), "tank").paint(hero, red)
            .select("front_fender", MotorcycleSvgArtworks.find(hero)!!.paintParts).paint(hero, black)
        fun save(id: String, appearance: MotorcycleAppearance) = MotorcycleRepository(context).use {
            it.saveProfile(MotorcycleDraft("Mi moto", "", "125.5", catalogId = id, appearance = appearance))
        }
        // Undo fender, save and close: tank red, fender falls back to old blue.
        save(hero, first.undo().appearance)
        var appearance = MotorcycleRepository(context).use { it.load().profile!!.appearance }
        assertEquals(red, appearance.partColor(hero, "tank"))
        assertNull(appearance.partColor(hero, "front_fender"))
        // Reopen and save black fender. Selecting a scooter never copies Hero colors.
        appearance = appearance.withPartColor(hero, "front_fender", black)
        save(hero, appearance)
        save(scooter, appearance)
        appearance = MotorcycleRepository(context).use { it.load().profile!!.appearance }
        assertNull(appearance.partColor(scooter, "side_panels"))
        val scooterDraft = MotorcyclePaintDraft(appearance, "side_panels").paint(scooter, black)
            .select("front_shield", MotorcycleSvgArtworks.find(scooter)!!.paintParts).paint(scooter, red)
        save(scooter, scooterDraft.undo().appearance)
        val reopened = MotorcycleRepository(context).use { it.load().profile!!.appearance }
        assertEquals(black, reopened.partColor(scooter, "side_panels"))
        assertNull(reopened.partColor(scooter, "front_shield"))
        assertEquals(red, reopened.partColor(hero, "tank"))
        assertEquals(black, reopened.partColor(hero, "front_fender"))
        // An abandoned local draft has no persistence side effects.
        MotorcyclePaintDraft(reopened, "side_panels").paint(scooter, red)
        assertEquals(reopened, MotorcycleRepository(context).use { it.load().profile!!.appearance })
        save("bajaj_boxer150", reopened.copy(body = MotorcyclePaint.CYAN))
        assertEquals(reopened.modelPaints, MotorcycleRepository(context).use { it.load().profile!!.appearance.modelPaints })
    }

    @Test fun versionFiveUpgradePreservesLegacyColorsProfileAndMaintenance() {
        context.openOrCreateDatabase("motorcycles.db", Context.MODE_PRIVATE, null).use { db ->
            db.execSQL("""CREATE TABLE motorcycles (id INTEGER PRIMARY KEY, user_id TEXT NOT NULL,
                name TEXT NOT NULL, model TEXT NOT NULL, odometer_meters INTEGER, photo_name TEXT,
                catalog_id TEXT, specification_overrides TEXT, year TEXT, variant TEXT, real_color TEXT, plate TEXT,
                visual_style TEXT, body_color TEXT, accent_color TEXT, use_photo INTEGER NOT NULL DEFAULT 0)""")
            db.execSQL("""CREATE TABLE maintenance (id TEXT PRIMARY KEY, motorcycle_id INTEGER NOT NULL,
                title TEXT NOT NULL, performed_date TEXT NOT NULL, odometer_meters INTEGER, notes TEXT NOT NULL,
                next_date TEXT, next_odometer_meters INTEGER)""")
            db.execSQL("""INSERT INTO motorcycles VALUES (1,'local','Luna','Ignitor',125500,'moto_abcd.jpg',
                'hero_ignitor_125','{"FUEL":"11"}','2022','Personal','Rojo','P123','COMMUTER','RED','SILVER',1)""")
            db.execSQL("""INSERT INTO maintenance VALUES ('service',1,'Aceite','2026-01-02',120000,'Filtro',NULL,130000)""")
            db.version = 5
        }
        MotorcycleRepository(context).use { repository ->
            val data = repository.load()
            val profile = data.profile!!
            assertEquals("Luna", profile.name); assertEquals("P123", profile.plate)
            assertEquals(125500L, profile.odometerMeters); assertEquals("moto_abcd.jpg", profile.photoName)
            assertEquals(mapOf("FUEL" to "11"), profile.specificationOverrides)
            assertEquals(MotorcycleAppearance(body = MotorcyclePaint.RED, accent = MotorcyclePaint.SILVER, usePhoto = true), profile.appearance)
            repository.saveProfile(MotorcycleDraft(profile.name, profile.model, "125.5", catalogId = hero,
                appearance = profile.appearance.withPartColor(hero, "tank", black)))
            assertEquals(data.maintenance, repository.load().maintenance)
            assertEquals(profile.photoName, repository.load().profile!!.photoName)
        }
    }

    @Test fun aliasAndUnknownFuturePieceSurviveCodecWithoutLeakingIntoAnotherModel() {
        val original = MotorcycleAppearance().withPartColor("hero_ignitor_125", "tank", red)
            .withPartColor(hero, "future_piece", black)
        assertEquals(original, decodePaintDraft(original.encodePaintDraft()))
        assertEquals(red, original.partColor(hero, "tank"))
        assertNull(original.partColor(scooter, "tank"))
        val recolor = SvgRecolor(body = red, bodyPieces = setOf("tank", "fender"), layerColors = mapOf("fender" to black))
        assertEquals(red, recolor.fillFor("tank", 0L))
        assertEquals(black, recolor.fillFor("fender", 0L))
        assertEquals(123L, recolor.fillFor("light", 123L))
    }
}
