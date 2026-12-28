package com.gust4av033.appcopilotomoto

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MotorcycleObdRepositoryTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val today = LocalDate.of(2026, 12, 28)
    private val mac = "00:11:22:33:44:55"

    @Before fun clean() { context.deleteDatabase("motorcycles.db") }

    private fun validSettings(motorcycleId: Long? = null) = ObdSettingsDraft(
        enabled = true,
        adapterAddress = mac,
        adapterName = "ELM327 v1.5",
        connector = ObdConnector.OBD2_16_PIN,
        compatibilityDeclared = true,
        motorcycleId = motorcycleId
    )

    private fun snapshot(motorcycleId: Long, id: String, capturedAtMs: Long,
        source: ObdSnapshotSource = ObdSnapshotSource.BLUETOOTH_CLASSIC_SPP) = ObdSnapshot(
        id = id,
        motorcycleId = motorcycleId,
        capturedAtMs = capturedAtMs,
        capturedAtElapsedMs = capturedAtMs + 500L,
        source = source,
        adapterName = "ELM327 v1.5",
        adapterAddress = mac,
        protocolCode = "6",
        supportedPids = listOf(0x01, 0x04, 0x05, 0x0C, 0x0D, 0x1F),
        readings = listOf(
            ObdPidReading(0x04, 50.19607843137255, "80"),
            ObdPidReading(0x05, 83.0, "7B"),
            ObdPidReading(0x0C, 1726.0, "1A F8"),
            ObdPidReading(0x0D, 50.0, "32")
        ),
        adapterVoltage = 12.6,
        storedDtcs = ObdDtcReport(true, listOf("P0420", "P0133")),
        pendingDtcs = ObdDtcReport(true, emptyList()),
        permanentDtcs = ObdDtcReport(false, emptyList()),
        ttlMs = 300_000L
    )

    @Test fun settingsAndSnapshotsPersistPerMotorcycleAndRejectInvalidWrites() {
        MotorcycleRepository(context).use { repo ->
            val first = repo.saveProfile(MotorcycleDraft("Moto OBD", "", "12000"))
            repo.saveObdSettings(validSettings(first), nowMs = 1_000L)
            val settings = repo.load().obdSettings!!
            assertEquals(first, settings.motorcycleId)
            assertTrue(settings.enabled)
            assertEquals(mac, settings.adapterAddress)
            assertEquals("ELM327 v1.5", settings.adapterName)
            assertEquals(ObdConnector.OBD2_16_PIN, settings.connector)
            assertTrue(settings.compatibilityDeclared)
            assertEquals(1_000L, settings.updatedAtMs)
            assertTrue(settings.canRead())

            // Actualizar configuración no borra historial.
            val older = snapshot(first, "snap-old", 10_000L)
            val newer = snapshot(first, "snap-new", 20_000L, ObdSnapshotSource.SIMULATOR)
            repo.saveObdSnapshot(older, first)
            repo.saveObdSnapshot(newer, first)
            assertEquals(listOf(newer, older), repo.load().obdSessions)

            repo.saveObdSettings(ObdSettingsDraft(enabled = false, connector = ObdConnector.OTHER,
                motorcycleId = first), nowMs = 2_000L)
            val disabled = repo.load().obdSettings!!
            assertFalse(disabled.enabled)
            assertFalse(disabled.canRead())
            assertNull(disabled.adapterAddress)
            assertEquals(ObdConnector.OTHER, disabled.connector)
            assertEquals(2_000L, disabled.updatedAtMs)
            assertEquals(listOf(newer, older), repo.load().obdSessions)

            val before = repo.load()
            assertTrue(runCatching { repo.saveObdSettings(ObdSettingsDraft(enabled = true,
                adapterAddress = mac, adapterName = "ELM327", compatibilityDeclared = true,
                connector = ObdConnector.OTHER, motorcycleId = first)) }.isFailure)
            assertTrue(runCatching { repo.saveObdSettings(ObdSettingsDraft(enabled = true,
                adapterAddress = "malformada", adapterName = "ELM327", compatibilityDeclared = true)) }.isFailure)
            assertTrue(runCatching { repo.saveObdSnapshot(older, first + 1) }.isFailure)
            assertEquals(before, repo.load())

            // Otra moto no ve ni recibe los datos OBD de la primera.
            val second = repo.saveProfile(MotorcycleDraft("Segunda", "", "500", createNew = true))
            assertNull(repo.load().obdSettings)
            assertTrue(repo.load().obdSessions.isEmpty())
            assertTrue(runCatching { repo.saveObdSnapshot(older, second) }.isFailure)
            assertTrue(runCatching { repo.saveObdSettings(validSettings(first)) }.isFailure)
            repo.saveObdSettings(validSettings(second), nowMs = 3_000L)
            assertEquals(second, repo.load().obdSettings!!.motorcycleId)
            assertTrue(repo.load().obdSessions.isEmpty())

            repo.activateProfile(first)
            assertEquals(disabled, repo.load().obdSettings)
            assertEquals(listOf(newer, older), repo.load().obdSessions)
        }
    }

    @Test fun v11MigrationCreatesObdTablesWithoutLosingFuelMaintenancePlansOrLogbook() {
        val before: MotorcycleData
        val bikeId: Long
        MotorcycleRepository(context).use { repo ->
            bikeId = repo.saveProfile(MotorcycleDraft("Moto v11", "", "13000"))
            repo.saveFuel(FuelDraft(bikeId, date = "2026-12-01", odometerKm = "12900", volume = "2.5",
                paidUsd = "4.75", full = true), today)
            repo.saveMaintenance(MaintenanceDraft(title = "Cadena", date = "2026-12-01", odometerKm = "12900",
                notes = "Ajuste", nextDate = "", nextOdometerKm = "", partsUsd = "10"), today)
            repo.saveMaintenancePlan(MaintenancePlanDraft(title = "Aceite", intervalKm = "3000",
                lastServiceOdometerKm = "10000"), today)
            repo.saveLogEntry(LogEntryDraft(title = "Seguro", date = "2026-12-01", costUsd = "50"), today)
            before = repo.load()
            assertNull(before.obdSettings)
            assertTrue(before.obdSessions.isEmpty())
        }
        SQLiteDatabase.openDatabase(context.getDatabasePath("motorcycles.db").path, null,
            SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("DROP TABLE obd_sessions")
            db.execSQL("DROP TABLE obd_settings")
            db.version = 11
        }
        MotorcycleRepository(context).use { repo ->
            val migrated = repo.load()
            assertEquals(before.profile, migrated.profile)
            assertEquals(before.fuel, migrated.fuel)
            assertEquals(before.maintenance, migrated.maintenance)
            assertEquals(before.maintenancePlans, migrated.maintenancePlans)
            assertEquals(before.logEntries, migrated.logEntries)
            assertNull(migrated.obdSettings)
            assertTrue(migrated.obdSessions.isEmpty())

            repo.saveObdSettings(validSettings(bikeId), nowMs = 5_000L)
            val savedSnapshot = snapshot(bikeId, "snap-migrated", 30_000L)
            repo.saveObdSnapshot(savedSnapshot, bikeId)
            val reloaded = repo.load()
            assertEquals(5_000L, reloaded.obdSettings!!.updatedAtMs)
            assertEquals(listOf(savedSnapshot), reloaded.obdSessions)
        }
    }

    @Test fun obdTablesUseForeignKeysWithCascade() {
        val bikeId: Long
        MotorcycleRepository(context).use { repo ->
            bikeId = repo.saveProfile(MotorcycleDraft("Moto FK", "", "1000"))
            repo.saveObdSettings(validSettings(bikeId))
            repo.saveObdSnapshot(snapshot(bikeId, "snap-fk", 1_000L), bikeId)
        }
        SQLiteDatabase.openDatabase(context.getDatabasePath("motorcycles.db").path, null,
            SQLiteDatabase.OPEN_READWRITE).use { db ->
            assertEquals(12, db.version)
            db.execSQL("PRAGMA foreign_keys=ON")
            assertEquals(1, count(db, "obd_settings"))
            assertEquals(1, count(db, "obd_sessions"))
            assertEquals(1, db.delete("motorcycles", "id=?", arrayOf(bikeId.toString())))
            assertEquals(0, count(db, "obd_settings"))
            assertEquals(0, count(db, "obd_sessions"))
        }
    }

    private fun count(db: SQLiteDatabase, table: String): Int =
        db.rawQuery("SELECT COUNT(*) FROM $table", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }
}
