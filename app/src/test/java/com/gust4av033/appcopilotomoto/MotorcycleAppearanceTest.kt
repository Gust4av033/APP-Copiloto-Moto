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
class MotorcycleAppearanceTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before fun clearBefore() { context.deleteDatabase("motorcycles.db") }
    @After fun clearAfter() { context.deleteDatabase("motorcycles.db") }

    @Test fun versionFourKeepsProfilePhotoOverridesAndMaintenance() {
        context.openOrCreateDatabase("motorcycles.db", Context.MODE_PRIVATE, null).use { db ->
            db.execSQL("""CREATE TABLE motorcycles (id INTEGER PRIMARY KEY, user_id TEXT NOT NULL,
                name TEXT NOT NULL, model TEXT NOT NULL, odometer_meters INTEGER, photo_name TEXT,
                catalog_id TEXT, specification_overrides TEXT, year TEXT, variant TEXT, real_color TEXT, plate TEXT)""")
            db.execSQL("""CREATE TABLE maintenance (id TEXT PRIMARY KEY, motorcycle_id INTEGER NOT NULL,
                title TEXT NOT NULL, performed_date TEXT NOT NULL, odometer_meters INTEGER, notes TEXT NOT NULL,
                next_date TEXT, next_odometer_meters INTEGER)""")
            db.execSQL("""INSERT INTO motorcycles VALUES (1, 'local', 'Luna', 'Ignitor', 12500500,
                'moto_abcd.jpg', 'hero_ignitor_125', '{"FUEL":"11"}', '2022', 'Personal', 'Rojo', 'P123')""")
            db.execSQL("""INSERT INTO maintenance VALUES ('service', 1, 'Aceite', '2026-01-02', 12000000,
                'Filtro nuevo', '2026-06-02', 15000000)""")
            db.version = 4
        }
        MotorcycleRepository(context).use { repository ->
            val data = repository.load()
            val profile = requireNotNull(data.profile)
            assertEquals("Luna", profile.name)
            assertEquals("hero_ignitor125", profile.catalogId)
            assertEquals(12500500L, profile.odometerMeters)
            assertEquals("moto_abcd.jpg", profile.photoName)
            assertEquals(mapOf("FUEL" to "11"), profile.specificationOverrides)
            assertEquals("2022", profile.year)
            assertEquals("Personal", profile.variant)
            assertEquals("Rojo", profile.realColor)
            assertEquals("P123", profile.plate)
            assertEquals(MotorcycleAppearance(), profile.appearance)
            assertEquals("Filtro nuevo", data.maintenance.single().notes)
            assertEquals(15000000L, data.maintenance.single().nextOdometerMeters)
        }
    }

    @Test fun appearanceAndAutomaticTransmissionSurviveReopenAndPhotoChanges() {
        val appearance = MotorcycleAppearance(MotorcycleStyle.SCOOTER, MotorcyclePaint.RED, MotorcyclePaint.SILVER, true)
        MotorcycleRepository(context).use { repository ->
            repository.saveProfile(MotorcycleDraft("Luna", "Scooter", "120.5",
                specificationOverrides = mapOf("GEARS" to "AUTO"), appearance = appearance), "moto_abcd.jpg")
        }
        MotorcycleRepository(context).use { repository ->
            val profile = requireNotNull(repository.load().profile)
            assertEquals(appearance, profile.appearance)
            assertEquals("AUTO", profile.specificationOverrides["GEARS"])
            assertEquals(120500L, profile.odometerMeters)
            assertEquals("moto_abcd.jpg", profile.photoName)
            repository.setPhoto(null)
            assertEquals(appearance, repository.load().profile?.appearance)
        }
    }

    @Test fun unknownVisualChoicesFallBackWithoutDiscardingProfile() {
        MotorcycleRepository(context).use { it.saveProfile(MotorcycleDraft("Luna", "Mi moto", "100")) }
        context.openOrCreateDatabase("motorcycles.db", Context.MODE_PRIVATE, null).use {
            it.execSQL("UPDATE motorcycles SET visual_style='FUTURE', body_color='FUTURE', accent_color=NULL")
        }
        MotorcycleRepository(context).use {
            assertEquals("Luna", it.load().profile?.name)
            assertEquals(MotorcycleAppearance(), it.load().profile?.appearance)
        }
    }
}
