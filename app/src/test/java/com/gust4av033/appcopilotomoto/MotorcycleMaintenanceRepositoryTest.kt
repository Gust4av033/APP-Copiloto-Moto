package com.gust4av033.appcopilotomoto

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MotorcycleMaintenanceRepositoryTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val today = LocalDate.of(2026, 11, 24)

    @Before fun clean() { context.deleteDatabase("motorcycles.db") }

    private fun planDraft(bikeId: Long) = MaintenancePlanDraft(
        title = "Aceite y filtro", notes = "Manual del propietario",
        intervalKm = "3000", intervalMonths = "3",
        lastServiceDate = "2026-10-24", lastServiceOdometerKm = "12000", motorcycleId = bikeId
    )

    @Test fun planSurvivesReopenAndCompletingItAdvancesNextServiceAtomically() {
        val bikeId: Long
        val planId: String
        MotorcycleRepository(context).use { repo ->
            bikeId = repo.saveProfile(MotorcycleDraft("Moto", "", "12500"))
            repo.saveMaintenancePlan(planDraft(bikeId), today, nowMs = 111L)
            val saved = repo.load()
            assertEquals(1, saved.maintenancePlans.size)
            val plan = saved.maintenancePlans.single()
            planId = plan.id
            assertEquals(bikeId, plan.motorcycleId)
            assertEquals(3_000_000L, plan.intervalKmMeters)
            assertEquals(3, plan.intervalMonths)
            assertEquals(LocalDate.of(2027, 1, 24), plan.nextDueDate())
            assertEquals(15_000_000L, plan.nextDueOdometerMeters())
            assertEquals(MaintenancePlanStatus.UPCOMING, plan.status(today, 12_500_000L))
        }
        MotorcycleRepository(context).use { repo ->
            val plan = repo.load().maintenancePlans.single()
            val completion = MaintenanceCompletionDraft(planId, "2026-11-24", "15000", "Filtro nuevo", "12.50", "30", bikeId)
            repo.completeMaintenancePlan(completion, today, nowMs = 222L)
            val data = repo.load()
            val record = data.maintenance.single()
            assertEquals("Aceite y filtro", record.title)
            assertEquals(LocalDate.of(2026, 11, 24), record.date)
            assertEquals(15_000_000L, record.odometerMeters)
            assertEquals("Filtro nuevo", record.notes)
            assertEquals(1250L, record.partsCents)
            assertEquals(3000L, record.laborCents)
            assertEquals(4250L, record.totalCostCents)
            assertEquals(planId, record.planId)
            assertEquals(LocalDate.of(2027, 2, 24), record.nextDate)
            assertEquals(18_000_000L, record.nextOdometerMeters)
            val updated = data.maintenancePlans.single()
            assertEquals(LocalDate.of(2026, 11, 24), updated.lastServiceDate)
            assertEquals(15_000_000L, updated.lastServiceOdometerMeters)
            assertEquals(LocalDate.of(2027, 2, 24), updated.nextDueDate())
            assertEquals(18_000_000L, updated.nextDueOdometerMeters())
            assertEquals(MaintenancePlanStatus.UPCOMING, updated.status(today, 15_000_000L))

            val before = repo.load()
            // Sin odómetro no se puede completar un plan por km; el error no deja un registro a medias.
            assertTrue(runCatching {
                repo.completeMaintenancePlan(completion.copy(planId = planId, odometerKm = ""), today)
            }.isFailure)
            assertTrue(runCatching {
                repo.completeMaintenancePlan(completion.copy(odometerKm = "14999"), today)
            }.isFailure)
            assertTrue(runCatching {
                repo.completeMaintenancePlan(completion.copy(date = "2026-11-23"), today)
            }.isFailure)
            assertTrue(runCatching {
                repo.completeMaintenancePlan(completion.copy(date = "2026-11-25"), today)
            }.isFailure)
            assertTrue(runCatching {
                repo.completeMaintenancePlan(completion.copy(partsUsd = "invalido"), today)
            }.isFailure)
            assertEquals(before, repo.load())
        }
    }

    @Test fun onlyDatePlanCanCompleteWithoutOdometerAndCancelPreservesHistory() {
        MotorcycleRepository(context).use { repo ->
            val bikeId = repo.saveProfile(MotorcycleDraft("Moto", "", "2000"))
            repo.saveMaintenancePlan(MaintenancePlanDraft(title = "Revisión anual", intervalMonths = "12",
                lastServiceDate = "2025-11-24", motorcycleId = bikeId), today)
            val planId = repo.load().maintenancePlans.single().id
            repo.completeMaintenancePlan(MaintenanceCompletionDraft(planId, "2026-11-24", motorcycleId = bikeId), today)
            val updated = repo.load().maintenancePlans.single()
            assertNull(updated.lastServiceOdometerMeters)
            assertEquals(LocalDate.of(2027, 11, 24), updated.nextDueDate())
            val record = repo.load().maintenance.single()
            assertNull(record.odometerMeters)
            assertNull(record.totalCostCents)
            assertEquals(LocalDate.of(2027, 11, 24), record.nextDate)
            repo.cancelMaintenancePlan(planId)
            val after = repo.load()
            assertTrue(after.maintenancePlans.single().cancelled)
            assertEquals(MaintenancePlanStatus.CANCELLED,
                after.maintenancePlans.single().status(today, 2_000_000L))
            assertEquals(1, after.maintenance.size)
            assertTrue(runCatching { repo.cancelMaintenancePlan(planId) }.isFailure)
            assertTrue(runCatching {
                repo.completeMaintenancePlan(MaintenanceCompletionDraft(planId, "2026-11-24", motorcycleId = bikeId), today)
            }.isFailure)
            assertTrue(runCatching {
                repo.saveMaintenancePlan(MaintenancePlanDraft(id = planId, title = "Editado", intervalKm = "100",
                    motorcycleId = bikeId), today)
            }.isFailure)
        }
    }

    @Test fun plansAreIsolatedPerBikeAndEditableOnlyWhileActive() {
        MotorcycleRepository(context).use { repo ->
            val first = repo.saveProfile(MotorcycleDraft("Uno", "", "1000"))
            repo.saveMaintenancePlan(planDraft(first), today)
            val plan = repo.load().maintenancePlans.single()
            val second = repo.saveProfile(MotorcycleDraft("Dos", "", "2000", createNew = true))
            assertTrue(repo.load().maintenancePlans.isEmpty())
            assertTrue(runCatching {
                repo.completeMaintenancePlan(MaintenanceCompletionDraft(plan.id, "2026-11-24", "2000", motorcycleId = second), today)
            }.isFailure)
            assertTrue(runCatching {
                repo.saveMaintenancePlan(planDraft(first).copy(id = plan.id), today)
            }.isFailure)
            repo.activateProfile(first)
            repo.saveMaintenancePlan(planDraft(first).copy(id = plan.id, title = "Editado", intervalKm = "4000",
                intervalMonths = ""), today)
            val edited = repo.load().maintenancePlans.single()
            assertEquals("Editado", edited.title)
            assertEquals(4_000_000L, edited.intervalKmMeters)
            assertNull(edited.intervalMonths)
            assertEquals(plan.createdAtMs, edited.createdAtMs)
            assertEquals(plan.lastServiceDate, edited.lastServiceDate)
        }
    }

    @Test fun manualMaintenanceCostsAreOptionalAndPreservedOnEdit() {
        MotorcycleRepository(context).use { repo ->
            repo.saveProfile(MotorcycleDraft("Moto", "", "12000"))
            repo.saveMaintenance(MaintenanceDraft(title = "Cadena", date = "2026-11-01", odometerKm = "12000",
                notes = "", nextDate = "", nextOdometerKm = "", partsUsd = "25.5", laborUsd = "10"), today)
            val saved = repo.load().maintenance.single()
            assertEquals(2550L, saved.partsCents)
            assertEquals(1000L, saved.laborCents)
            assertEquals(3550L, saved.totalCostCents)
            repo.saveMaintenance(MaintenanceDraft(id = saved.id, title = "Cadena y piñón", date = "2026-11-01",
                odometerKm = "12000", notes = "", nextDate = "", nextOdometerKm = "", partsUsd = "30", laborUsd = ""), today)
            val edited = repo.load().maintenance.single()
            assertEquals(3000L, edited.partsCents)
            assertNull(edited.laborCents)
            assertEquals(3000L, edited.totalCostCents)
            assertTrue(runCatching {
                repo.saveMaintenance(MaintenanceDraft(title = "Mal", date = "2026-11-01", odometerKm = "",
                    notes = "", nextDate = "", nextOdometerKm = "", partsUsd = "abc"), today)
            }.isFailure)
            assertEquals(edited, repo.load().maintenance.single())
        }
    }

    @Test fun v9MigrationAddsMaintenanceColumnsAndPlansWithoutLosingExistingData() {
        val bikeId: Long
        val before: MotorcycleData
        MotorcycleRepository(context).use { repo ->
            bikeId = repo.saveProfile(MotorcycleDraft("Moto v9", "", "12000"))
            repo.saveMaintenance(MaintenanceDraft(title = "Servicio previo", date = "2026-10-24", odometerKm = "12000",
                notes = "Conservar", nextDate = "", nextOdometerKm = ""), today)
            before = repo.load()
        }
        // Simula la base v9: maintenance sin columnas de costos/plan y sin tabla de planes.
        SQLiteDatabase.openDatabase(context.getDatabasePath("motorcycles.db").path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("""CREATE TABLE maintenance_old (
                id TEXT PRIMARY KEY, motorcycle_id INTEGER NOT NULL REFERENCES motorcycles(id) ON DELETE CASCADE,
                title TEXT NOT NULL, performed_date TEXT NOT NULL, odometer_meters INTEGER,
                notes TEXT NOT NULL, next_date TEXT, next_odometer_meters INTEGER)""")
            db.execSQL("INSERT INTO maintenance_old SELECT id,motorcycle_id,title,performed_date,odometer_meters,notes,next_date,next_odometer_meters FROM maintenance")
            db.execSQL("DROP TABLE maintenance")
            db.execSQL("ALTER TABLE maintenance_old RENAME TO maintenance")
            db.execSQL("DROP TABLE maintenance_plans")
            db.version = 9
        }
        MotorcycleRepository(context).use { repo ->
            val migrated = repo.load()
            assertEquals(before.profile, migrated.profile)
            assertEquals(before.fuel, migrated.fuel)
            assertEquals(1, migrated.maintenance.size)
            val old = migrated.maintenance.single()
            assertEquals("Servicio previo", old.title)
            assertEquals("Conservar", old.notes)
            assertNull(old.partsCents)
            assertNull(old.laborCents)
            assertNull(old.planId)
            assertTrue(migrated.maintenancePlans.isEmpty())
            repo.saveMaintenancePlan(planDraft(bikeId), today)
            assertEquals(1, repo.load().maintenancePlans.size)
            assertEquals(1, repo.load().maintenance.size)
        }
    }
}
