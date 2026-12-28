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
class MotorcycleLedgerRepositoryTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val today = LocalDate.of(2026, 12, 28)

    @Before fun clean() { context.deleteDatabase("motorcycles.db") }

    @Test fun manualEntriesPersistEditAndDeleteAndRejectInvalidDraftsAtomically() {
        MotorcycleRepository(context).use { repo ->
            repo.saveProfile(MotorcycleDraft("Moto", "", "12000"))
            repo.saveLogEntry(LogEntryDraft(title = "Seguro", date = "2026-12-01", odometerKm = "12100",
                category = LogCategory.INSURANCE, costUsd = "120.50", notes = "Anual"), today, nowMs = 1000L)
            val saved = repo.load().logEntries.single()
            assertEquals("Seguro", saved.title)
            assertEquals(12_100_000L, saved.odometerMeters)
            assertEquals(LogCategory.INSURANCE, saved.category)
            assertEquals(12050L, saved.costCents)
            assertEquals("Anual", saved.notes)
            assertEquals(1000L, saved.createdAtMs)

            repo.saveLogEntry(LogEntryDraft(id = saved.id, title = "Seguro actualizado", date = "2026-12-02",
                odometerKm = "", category = LogCategory.DOCUMENTS, costUsd = "", notes = ""), today, nowMs = 2000L)
            val edited = repo.load().logEntries.single()
            assertEquals(saved.id, edited.id)
            assertEquals("Seguro actualizado", edited.title)
            assertEquals(LogCategory.DOCUMENTS, edited.category)
            assertNull(edited.costCents)
            assertNull(edited.odometerMeters)
            assertEquals(1000L, edited.createdAtMs)
            assertEquals(LocalDate.of(2026, 12, 2), edited.date)

            val before = repo.load()
            assertTrue(runCatching { repo.saveLogEntry(LogEntryDraft(title = "Futuro",
                date = "2026-12-29"), today) }.isFailure)
            assertTrue(runCatching { repo.saveLogEntry(LogEntryDraft(title = "Costo malo",
                date = "2026-12-01", costUsd = "abc"), today) }.isFailure)
            assertTrue(runCatching { repo.saveLogEntry(LogEntryDraft(title = "Km malo",
                date = "2026-12-01", odometerKm = "-5"), today) }.isFailure)
            assertEquals(before, repo.load())

            repo.deleteLogEntry(saved.id)
            assertTrue(repo.load().logEntries.isEmpty())
            assertTrue(runCatching { repo.deleteLogEntry(saved.id) }.isFailure)
        }
    }

    @Test fun entriesAreIsolatedPerBikeAndRequireTheActiveBike() {
        MotorcycleRepository(context).use { repo ->
            val first = repo.saveProfile(MotorcycleDraft("Uno", "", "1000"))
            repo.saveLogEntry(LogEntryDraft(title = "Primera", date = "2026-12-01", motorcycleId = first), today)
            val entry = repo.load().logEntries.single()
            val second = repo.saveProfile(MotorcycleDraft("Dos", "", "2000", createNew = true))
            assertTrue(repo.load().logEntries.isEmpty())

            assertTrue(runCatching { repo.deleteLogEntry(entry.id) }.isFailure)
            assertTrue(runCatching { repo.saveLogEntry(LogEntryDraft(title = "Cruzada",
                date = "2026-12-01", motorcycleId = first), today) }.isFailure)
            assertTrue(runCatching { repo.saveLogEntry(LogEntryDraft(id = entry.id, title = "Editada",
                date = "2026-12-01", motorcycleId = second), today) }.isFailure)
            assertTrue(runCatching { repo.saveLogEntry(LogEntryDraft(id = entry.id, title = "Editada fuera",
                date = "2026-12-01"), today) }.isFailure)

            repo.activateProfile(first)
            assertEquals(entry, repo.load().logEntries.single())
            repo.saveLogEntry(LogEntryDraft(id = entry.id, title = "Editada",
                date = "2026-12-01", motorcycleId = first), today)
            assertEquals("Editada", repo.load().logEntries.single().title)
            repo.deleteLogEntry(entry.id)
            assertTrue(repo.load().logEntries.isEmpty())
            // La segunda moto no recibió ni perdió datos por las operaciones rechazadas.
            repo.activateProfile(second)
            assertTrue(repo.load().logEntries.isEmpty())
        }
    }

    @Test fun v10MigrationCreatesLogTableWithoutLosingFuelMaintenanceOrPlans() {
        val before: MotorcycleData
        MotorcycleRepository(context).use { repo ->
            repo.saveProfile(MotorcycleDraft("Moto v10", "", "12500"))
            repo.saveFuel(FuelDraft(1L, date = "2026-12-01", odometerKm = "12400", volume = "2.5",
                paidUsd = "4.75", full = true), today)
            repo.saveMaintenance(MaintenanceDraft(title = "Cadena", date = "2026-12-01", odometerKm = "12400",
                notes = "Ajuste", nextDate = "", nextOdometerKm = "", partsUsd = "10"), today)
            repo.saveMaintenancePlan(MaintenancePlanDraft(title = "Aceite", intervalKm = "3000",
                lastServiceOdometerKm = "10000"), today)
            before = repo.load()
        }
        SQLiteDatabase.openDatabase(context.getDatabasePath("motorcycles.db").path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("DROP TABLE log_entries")
            db.version = 10
        }
        MotorcycleRepository(context).use { repo ->
            val migrated = repo.load()
            assertEquals(before.profile, migrated.profile)
            assertEquals(before.fuel, migrated.fuel)
            assertEquals(before.maintenance, migrated.maintenance)
            assertEquals(before.maintenancePlans, migrated.maintenancePlans)
            assertTrue(migrated.logEntries.isEmpty())
            repo.saveLogEntry(LogEntryDraft(title = "Tras migrar", date = "2026-12-28", costUsd = "5"), today)
            assertEquals("Tras migrar", repo.load().logEntries.single().title)
        }
    }
}
