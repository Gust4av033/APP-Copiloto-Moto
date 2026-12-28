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
class MotorcycleFuelRepositoryTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val today = LocalDate.of(2026, 12, 28)
    @Before fun clean() { context.deleteDatabase("motorcycles.db") }
    private fun draft(id: Long) = FuelDraft(id, date = today.toString(), odometerKm = "1001", volume = "2.5",
        paidUsd = "4.75", full = true)

    @Test fun perBikeRecordsCapacityAndOptionalManualReadingAreAtomic() {
        MotorcycleRepository(context).use { repo ->
            val first = repo.saveProfile(MotorcycleDraft("Uno", "", "1000"))
            repo.saveFuelCapacity(first, "10")
            repo.saveFuel(draft(first).copy(updateOdometer = true), today, nowMs = 3000L)
            val before = repo.load()
            assertEquals(1001_000L, before.profile!!.odometerMeters)
            assertEquals(10_000L, before.fuel.tankCapacityMl)
            assertEquals(2500L, before.fuel.records.single().volumeMl)
            assertEquals(OdometerSource.MANUAL, before.odometerReadings.first().source)
            assertTrue(runCatching { repo.saveFuel(draft(first), today) }.isFailure)
            assertEquals(before, repo.load())
            val second = repo.saveProfile(MotorcycleDraft("Dos", "", "2000", createNew = true))
            assertTrue(repo.load().fuel.records.isEmpty())
            assertNull(repo.load().fuel.tankCapacityMl)
            assertTrue(runCatching { repo.saveFuel(draft(first), today) }.isFailure)
            assertTrue(runCatching { repo.deleteFuel(first, before.fuel.records.single().id) }.isFailure)
            repo.saveFuelCapacity(second, "12")
            repo.activateProfile(first)
            assertEquals(before.fuel, repo.load().fuel)
            val refuel = repo.load().fuel.records.single()
            repo.saveFuel(draft(first).copy(id = refuel.id, volume = "3"), today)
            assertEquals(3000L, repo.load().fuel.records.single().volumeMl)
            repo.deleteFuel(first, refuel.id)
            assertTrue(repo.load().fuel.records.isEmpty())
            assertEquals(1001_000L, repo.load().profile!!.odometerMeters)
        }
    }

    @Test fun optionalDashboardReadingCannotTrailAnotherSameDayReceipt() {
        MotorcycleRepository(context).use { repo ->
            val bike = repo.saveProfile(MotorcycleDraft("Uno", "", "1000"))
            // A same-day receipt with higher odometer is stored first (without updating dashboard).
            repo.saveFuel(draft(bike).copy(odometerKm = "1010", updateOdometer = false), today)
            val before = repo.load()
            // Attempting to confirm a lower "current" dashboard reading must fail atomically.
            assertTrue(runCatching {
                repo.saveFuel(draft(bike).copy(odometerKm = "1005", updateOdometer = true), today)
            }.isFailure)
            assertEquals(before, repo.load())
            // Confirming the highest reading is accepted and records a manual baseline.
            repo.saveFuel(draft(bike).copy(odometerKm = "1010", volume = "3", updateOdometer = true), today)
            assertEquals(1_010_000L, repo.load().profile!!.odometerMeters)
            assertEquals(OdometerSource.MANUAL, repo.load().odometerReadings.first().source)
            assertEquals(2, repo.load().fuel.records.size)
        }
    }

    @Test fun v8MigrationKeepsGarageAndMileageWithoutInventedFuel() {
        val before = MotorcycleRepository(context).use {
            it.saveProfile(MotorcycleDraft("Anterior", "", "1000"))
            it.load()
        }
        SQLiteDatabase.openDatabase(context.getDatabasePath("motorcycles.db").path, null, SQLiteDatabase.OPEN_READWRITE).use {
            it.execSQL("DROP TABLE fuel_records")
            it.execSQL("DROP TABLE fuel_settings")
            it.version = 8
        }
        MotorcycleRepository(context).use {
            assertEquals(before, it.load())
            it.saveFuel(draft(before.profile!!.id), today)
            assertEquals(1, it.load().fuel.records.size)
            assertEquals(1000_000L, it.load().profile!!.odometerMeters)
        }
    }
}
