package com.gust4av033.appcopilotomoto

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.OLDEST_SDK, 35])
class MotorcycleRepositoryTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val today = LocalDate.of(2026, 11, 24)
    @Before fun clean() { context.deleteDatabase("motorcycles.db") }
    private fun draft() = MaintenanceDraft(title = "Aceite", date = "2026-10-24", odometerKm = "12000",
        notes = "Filtro cambiado", nextDate = "2027-01-24", nextOdometerKm = "15000")

    @Test fun masterCatalogueHasConsistentBrandsAndFeaturedEntry() {
        assertEquals(11, MotorcycleCatalog.brands.size)
        assertEquals(31, MotorcycleCatalog.entries.size)
        assertEquals(31, MotorcycleCatalog.entries.map { it.id }.toSet().size)
        assertEquals(11, MotorcycleCatalog.entries.map { it.brandId }.toSet().size)
        assertTrue(MotorcycleCatalog.entries.all { MotorcycleCatalog.brandForEntry(it) != null })
        assertEquals(listOf("hero_ignitor125"), MotorcycleCatalog.entries.filter { it.featured }.map { it.id })
        assertEquals("Hero Ignitor 125", MotorcycleCatalog.find("hero_ignitor125")!!.model)
    }

    @Test fun r3SearchLoadsOfficialReferenceAndLeavesUnverifiedSpecsEmpty() {
        assertEquals(listOf("yamaha_yzf_r3"), MotorcycleCatalog.search("R3").map { it.id })
        val r3 = MotorcycleCatalog.find("yamaha_yzf_r3")!!
        assertEquals("Yamaha", MotorcycleCatalog.brandForEntry(r3)!!.name)
        assertEquals("Deportiva carenada", r3.category)
        assertEquals(mapOf("DISPLACEMENT" to "321"), r3.specifications)
        assertEquals("2027", r3.year); assertEquals("2027", r3.sourceYear)
        assertEquals("Estados Unidos (referencia)", r3.market)
        assertEquals("https://www.yamahamotorsports.com/models/yzf-r3", r3.sourceUrl)
        assertNotNull(MotorcycleSvgArtworks.find("yamaha_yzf_r3"))
    }

    @Test fun canonicalIdNormalizesEveryLegacyIdentifier() {
        assertEquals("hero_ignitor125", MotorcycleCatalog.canonicalId("hero_ignitor_125"))
        assertEquals("hero_ignitor125", MotorcycleCatalog.canonicalId("hero_ignitor125"))
        assertNull(MotorcycleCatalog.canonicalId(null))
        assertEquals("unknown_model", MotorcycleCatalog.canonicalId("unknown_model"))
        assertEquals("Hero Ignitor 125", MotorcycleCatalog.find("hero_ignitor_125")!!.model)
    }

    @Test fun katanaSmx200FuelIsStoredInLitresNotGallons() {
        // Local Salvadoran listings publish 2.9 gallons (~11 L); litres must not repeat the gallon figure.
        assertEquals("11", MotorcycleCatalog.find("katana_smx200")!!.specifications["FUEL"])
    }

    @Test fun legacyCatalogIdIsNormalizedWhenSavedAndLoaded() {
        MotorcycleRepository(context).use {
            it.saveProfile(MotorcycleDraft("Ignitor heredada", "Hero Ignitor 125", "", "hero_ignitor_125"))
        }
        MotorcycleRepository(context).use {
            assertEquals("hero_ignitor125", it.load().profile!!.catalogId)
        }
    }

    @Test fun riderDetailsAndManualRecordSurviveReopening() {
        MotorcycleRepository(context).use {
            it.saveProfile(MotorcycleDraft("Mi trabajo", "Marca escrita modelo escrito", "12500",
                null, emptyMap(), "2024", "Sin especificar", "Azul personalizado", "P123456"))
        }
        MotorcycleRepository(context).use {
            val profile = it.load().profile!!
            assertEquals("2024", profile.year)
            assertEquals("Sin especificar", profile.variant)
            assertEquals("Azul personalizado", profile.realColor)
            assertEquals("P123456", profile.plate)
            assertNull(profile.catalogId)
        }
    }

    @Test fun migratesVersionOneWithoutLosingTheBikePhotoOrMaintenance() {
        val file = context.getDatabasePath("motorcycles.db").apply { parentFile?.mkdirs() }
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE motorcycles (id INTEGER PRIMARY KEY, user_id TEXT NOT NULL, name TEXT NOT NULL, model TEXT NOT NULL, odometer_meters INTEGER, photo_name TEXT)")
            db.execSQL("CREATE TABLE maintenance (id TEXT PRIMARY KEY, motorcycle_id INTEGER, title TEXT, performed_date TEXT, odometer_meters INTEGER, notes TEXT, next_date TEXT, next_odometer_meters INTEGER)")
            db.execSQL("INSERT INTO motorcycles VALUES (1, 'local', 'Mi moto anterior', 'Modelo escrito', 12345000, 'moto_abc.jpg')")
            db.execSQL("INSERT INTO maintenance VALUES ('service', 1, 'Aceite', '2026-10-24', 12000000, 'Registro conservado', NULL, 15000000)")
            db.version = 1
        }
        MotorcycleRepository(context).use {
            val before = it.load()
            assertNull(before.profile!!.catalogId)
            it.saveProfile(MotorcycleDraft(before.profile.name, "ignored text", "12345", "hero_ignitor_125"))
            val after = it.load()
            assertEquals(before.maintenance, after.maintenance)
            assertEquals(before.profile.photoName, after.profile!!.photoName)
            assertEquals(before.profile.odometerMeters, after.profile.odometerMeters)
        }
        MotorcycleRepository(context).use {
            assertEquals("hero_ignitor125", it.load().profile!!.catalogId)
            assertEquals("Hero Ignitor 125", it.load().profile!!.model)
            val before = it.load()
            assertTrue(runCatching { it.saveProfile(MotorcycleDraft("Moto", "Unknown", "0", "missing-model")) }.isFailure)
            assertEquals(before, it.load())
        }
    }

    @Test fun versionTwoPreservesDataAndPersonalSpecificationsSurviveReopening() {
        val file = context.getDatabasePath("motorcycles.db").apply { parentFile?.mkdirs() }
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE motorcycles (id INTEGER PRIMARY KEY, user_id TEXT, name TEXT, model TEXT, odometer_meters INTEGER, photo_name TEXT, catalog_id TEXT)")
            db.execSQL("CREATE TABLE maintenance (id TEXT PRIMARY KEY, motorcycle_id INTEGER, title TEXT, performed_date TEXT, odometer_meters INTEGER, notes TEXT, next_date TEXT, next_odometer_meters INTEGER)")
            db.execSQL("INSERT INTO motorcycles VALUES (1,'local','Ignitor 2025','Hero Ignitor 125',240000,NULL,'hero_ignitor_125')")
            db.version = 2
        }
        MotorcycleRepository(context).use {
            val old = it.load().profile!!
            assertEquals(240000L, old.odometerMeters)
            assertTrue(old.specificationOverrides.isEmpty())
            it.saveProfile(MotorcycleDraft(old.name, old.model, "240", old.catalogId, mapOf("FUEL" to "9.8")))
            it.saveMaintenance(draft(), today)
        }
        MotorcycleRepository(context).use {
            val before = it.load()
            assertEquals("9.8", before.profile!!.specificationOverrides["FUEL"])
            assertEquals(1, before.maintenance.size)
            assertTrue(runCatching { it.saveProfile(MotorcycleDraft("Moto", "", "0", "hero_ignitor_125", mapOf("FUEL" to "-10"))) }.isFailure)
            assertTrue(runCatching { it.saveProfile(MotorcycleDraft("Moto", "", "0", "hero_ignitor_125", mapOf("GEARS" to "4.5"))) }.isFailure)
            assertEquals(before, it.load())
            it.saveProfile(MotorcycleDraft("Ignitor", "", "240", "hero_ignitor_125"))
            assertTrue(it.load().profile!!.specificationOverrides.isEmpty())
            assertEquals(before.maintenance, it.load().maintenance)
        }
        assertEquals("10", MotorcycleCatalog.find("hero_ignitor_125")!!.specifications["FUEL"])
    }

    @Test fun profileAndMaintenanceSurviveClosingAndReopeningDatabase() {
        MotorcycleRepository(context).use {
            assertNull(it.load().profile)
            it.saveProfile(MotorcycleDraft("Mi moto", "Modelo", "12500,25"))
            it.setPhoto("moto_abc-123.jpg")
            it.saveMaintenance(draft(), today)
        }
        MotorcycleRepository(context).use {
            val initial = it.load()
            assertEquals(12_500_250L, initial.profile?.odometerMeters)
            assertEquals("moto_abc-123.jpg", initial.profile?.photoName)
            assertEquals("Filtro cambiado", initial.maintenance.single().notes)
            it.saveProfile(MotorcycleDraft("Nuevo nombre", "Modelo 2", "13000"))
            assertEquals(initial.maintenance, it.load().maintenance)
            assertEquals("moto_abc-123.jpg", it.load().profile?.photoName)
        }
    }

    @Test fun maintenanceCanBeCorrectedAndDeletedPersistently() {
        val id = MotorcycleRepository(context).use {
            it.saveProfile(MotorcycleDraft("Moto", "", "0"))
            it.saveMaintenance(draft(), today)
            val id = it.load().maintenance.single().id
            it.saveMaintenance(draft().copy(id = id, title = "Aceite y filtro", nextOdometerKm = "16000"), today)
            assertEquals(1, it.load().maintenance.size)
            id
        }
        MotorcycleRepository(context).use {
            assertEquals("Aceite y filtro", it.load().maintenance.single().title)
            it.deleteMaintenance(id)
        }
        MotorcycleRepository(context).use { assertTrue(it.load().maintenance.isEmpty()) }
    }

    @Test fun unreadableDatabaseFailsWithoutDeletingOrReplacingRiderData() {
        MotorcycleRepository(context).use { it.saveProfile(MotorcycleDraft("Moto", "", "12000")) }
        val file = context.getDatabasePath("motorcycles.db")
        val damaged = "damaged database retained for recovery".toByteArray()
        file.writeBytes(damaged)
        assertTrue(runCatching { MotorcycleRepository(context).use { it.load() } }.isFailure)
        assertArrayEquals(damaged, file.readBytes())
    }

    @Test fun migratesVersionSixWithForeignKeysAndKeepsExistingPaintPhotoAndService() {
        val file = context.getDatabasePath("motorcycles.db").apply { parentFile?.mkdirs() }
        val paints = mapOf("hero_ignitor125" to mapOf("tank" to 0xFFFF0000L))
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.setForeignKeyConstraintsEnabled(true)
            db.execSQL("""CREATE TABLE motorcycles (id INTEGER PRIMARY KEY CHECK(id=1), user_id TEXT NOT NULL,
                name TEXT NOT NULL, model TEXT NOT NULL, odometer_meters INTEGER, photo_name TEXT,
                catalog_id TEXT, specification_overrides TEXT, year TEXT, variant TEXT, real_color TEXT, plate TEXT,
                visual_style TEXT, body_color TEXT, accent_color TEXT, use_photo INTEGER NOT NULL DEFAULT 0,
                model_paints TEXT)""")
            db.execSQL("""CREATE TABLE maintenance (id TEXT PRIMARY KEY,
                motorcycle_id INTEGER NOT NULL REFERENCES motorcycles(id) ON DELETE CASCADE,
                title TEXT NOT NULL, performed_date TEXT NOT NULL, odometer_meters INTEGER, notes TEXT NOT NULL,
                next_date TEXT, next_odometer_meters INTEGER)""")
            db.execSQL("""INSERT INTO motorcycles VALUES (1,'local','Mi Hero','Hero Ignitor 125',12500000,
                'moto_abc.jpg','hero_ignitor125','{}','2023',NULL,'Azul',NULL,'COMMUTER','BLUE','CYAN',1,?)""",
                arrayOf(encodeModelPaints(paints)))
            db.execSQL("INSERT INTO maintenance VALUES ('aceite',1,'Servicio','2026-10-24',12000000,'Original',NULL,15000000)")
            db.version = 6
        }
        MotorcycleRepository(context).use { repository ->
            val state = repository.load()
            assertEquals(1L, state.profile!!.id)
            assertEquals(state.profile, state.garage.single())
            assertEquals(12_500_000L, state.profile.odometerMeters)
            assertEquals("moto_abc.jpg", state.profile.photoName)
            assertEquals(paints, state.profile.appearance.modelPaints)
            assertTrue(state.profile.appearance.usePhoto)
            assertEquals("aceite", state.maintenance.single().id)
            val id = repository.saveProfile(MotorcycleDraft("R3", "", "1000", "yamaha_yzf_r3", createNew = true))
            assertTrue(id > 1L)
            assertEquals(id, repository.load().profile!!.id)
            assertTrue(repository.load().maintenance.isEmpty())
            repository.activateProfile(1L)
            assertEquals(state.profile, repository.load().profile)
            assertEquals(state.maintenance, repository.load().maintenance)
        }
    }

    @Test fun garageKeepsTwoInstancesOfSameModelIndependentIncludingColorsAndPhotos() {
        val firstPaint = MotorcycleAppearance(modelPaints = mapOf("hero_ignitor125" to mapOf("tank" to 0xFFFF0000L)))
        val otherPaint = MotorcycleAppearance(modelPaints = mapOf("hero_ignitor125" to mapOf("tank" to 0xFFFFFFFFL)))
        val ids = MotorcycleRepository(context).use { repo ->
            val first = repo.saveProfile(MotorcycleDraft("Hero roja", "", "12500", "hero_ignitor125",
                appearance = firstPaint, createNew = true), "moto_abc.jpg")
            repo.saveMaintenance(draft().copy(motorcycleId = first), today)
            val oldRecord = repo.load().maintenance.single()
            val second = repo.saveProfile(MotorcycleDraft("Hero blanca", "", "200", "hero_ignitor125",
                appearance = otherPaint, createNew = true), "moto_def.jpg")
            assertNotEquals(first, second)
            assertEquals(2, repo.load().garage.size)
            assertEquals(second, repo.load().profile!!.id)
            assertTrue(repo.load().maintenance.isEmpty())
            val before = repo.load()
            assertTrue(runCatching { repo.saveMaintenance(draft().copy(id = oldRecord.id), today) }.isFailure)
            assertTrue(runCatching { repo.deleteMaintenance(oldRecord.id) }.isFailure)
            assertTrue(runCatching { repo.saveMaintenance(draft().copy(motorcycleId = first), today) }.isFailure)
            assertTrue(runCatching { repo.saveProfile(MotorcycleDraft("Incorrecta", "", "0", targetId = first)) }.isFailure)
            assertEquals(before, repo.load())
            repo.saveMaintenance(draft().copy(title = "Servicio de segunda", motorcycleId = second), today)
            first to second
        }
        MotorcycleRepository(context).use { repo ->
            assertEquals(ids.second, repo.load().profile!!.id)
            assertEquals("moto_def.jpg", repo.load().profile!!.photoName)
            assertEquals(otherPaint, repo.load().profile!!.appearance)
            assertEquals("Servicio de segunda", repo.load().maintenance.single().title)
            repo.activateProfile(ids.first)
            assertEquals("moto_abc.jpg", repo.load().profile!!.photoName)
            assertEquals(12_500_000L, repo.load().profile!!.odometerMeters)
            assertEquals(firstPaint, repo.load().profile!!.appearance)
            assertEquals("Aceite", repo.load().maintenance.single().title)
        }
    }

    @Test fun archiveAndRestoreAreReversibleIncludingLastBikeAndRejectArchivedActivation() {
        val first = MotorcycleRepository(context).use { repo ->
            val id = repo.saveProfile(MotorcycleDraft("Primera", "Moto A", "200"))
            repo.saveMaintenance(draft().copy(motorcycleId = id), today)
            val second = repo.saveProfile(MotorcycleDraft("Segunda", "Moto B", "500", createNew = true))
            repo.archiveProfile(second)
            assertEquals(id, repo.load().profile!!.id)
            assertTrue(runCatching { repo.activateProfile(second) }.isFailure)
            repo.archiveProfile(id)
            val empty = repo.load()
            assertNull(empty.profile)
            assertEquals(2, empty.garage.count { it.archived })
            assertTrue(empty.maintenance.isEmpty())
            assertTrue(runCatching { repo.saveMaintenance(draft(), today) }.isFailure)
            id
        }
        MotorcycleRepository(context).use { repo ->
            repo.restoreProfile(first)
            assertEquals(first, repo.load().profile!!.id)
            assertFalse(repo.load().profile!!.archived)
            assertEquals("Aceite", repo.load().maintenance.single().title)
            val archived = repo.load().garage.single { it.archived }
            repo.restoreProfile(archived.id)
            assertEquals(first, repo.load().profile!!.id)
            assertEquals(0, repo.load().garage.count { it.archived })
            repo.activateProfile(archived.id)
            assertTrue(repo.load().maintenance.isEmpty())
        }
    }

    @Test fun invalidInputsLeaveSavedDataIntact() {
        MotorcycleRepository(context).use {
            it.saveProfile(MotorcycleDraft("Moto", "", "12000"))
            val before = it.load()
            for (invalid in listOf("-1", "NaN", "Infinity", "12.000,50", "1e5", "1.2345", "10000000")) {
                assertNull(invalid, parseManualKilometers(invalid))
                assertTrue(runCatching { it.saveProfile(MotorcycleDraft("Moto", "", invalid)) }.isFailure)
            }
            assertTrue(runCatching { it.saveMaintenance(draft().copy(date = "2027-01-01"), today) }.isFailure)
            assertTrue(runCatching { it.saveMaintenance(draft().copy(date = "2026-02-30"), today) }.isFailure)
            assertTrue(runCatching { it.saveMaintenance(draft().copy(nextOdometerKm = "11999"), today) }.isFailure)
            assertEquals(before, it.load())
        }
        assertEquals(0L, parseManualKilometers("0"))
        assertEquals(12345L, parseManualKilometers("12,345"))
        assertEquals(12345L, parseManualKilometers("12.345"))
    }

    @Test fun dueStatusUsesEnteredOdometerAndDateWithExplicitUnknownMileage() {
        val item = MaintenanceRecord("id", "Aceite", today.minusDays(1), 10_000_000, "", null, 12_000_000)
        assertFalse(item.isDue(today, null))
        assertFalse(item.isDue(today, 11_999_999))
        assertTrue(item.isDue(today, 12_000_000))
        assertTrue(item.copy(nextDate = today).isDue(today, null))
        assertFalse(item.copy(nextDate = today.plusDays(1)).isDue(today, null))
    }

    @Test fun gpsDistanceIsIndependentAndMissingOrCorruptHistoryIsNotAFabricatedDistance() {
        val root = Files.createTempDirectory("motorcycle-gps").toFile()
        try {
            val trips = File(root, "trips").apply { mkdirs() }
            val index = File(trips, "trips_index.json")
            val repository = TripRepository(root)
            assertEquals(0.0 to 0, repository.recordedDistance())
            index.writeText(JSONArray().put(JSONObject().put("distanceMeters", 1234.5))
                .put(JSONObject().put("distanceMeters", 500.0)).toString())
            assertEquals(1734.5 to 2, repository.recordedDistance())
            MotorcycleRepository(context).use {
                it.saveProfile(MotorcycleDraft("Moto", "", "9000"))
                repository.recordedDistance()
                assertEquals(9_000_000L, it.load().profile?.odometerMeters)
            }
            index.writeText("invalid")
            assertTrue(runCatching { repository.recordedDistance() }.isFailure)
            repository.forget()
            assertEquals(0.0 to 0, repository.recordedDistance())
        } finally { root.deleteRecursively() }
    }
}
