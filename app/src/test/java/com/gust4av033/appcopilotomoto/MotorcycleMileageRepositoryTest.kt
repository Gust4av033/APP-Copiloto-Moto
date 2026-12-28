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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MotorcycleMileageRepositoryTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    @Before fun clean() { context.deleteDatabase("motorcycles.db") }

    private fun trip(owner: Long?, id: String = "trip-a", started: Long = 2000L, meters: Double = 1234.6) =
        StoredTrip(id, started, meters, 60_000L, 20, false, owner)

    @Test fun snapshotReadsCommittedGarageWithoutCreatingDatabase() {
        assertNull(MotorcycleRepository.snapshotActiveId(context))
        assertFalse(context.getDatabasePath("motorcycles.db").exists())
        val (one, two) = MotorcycleRepository(context).use {
            val first = it.saveProfile(MotorcycleDraft("Uno", "", "100"))
            val second = it.saveProfile(MotorcycleDraft("Dos", "", "200", createNew = true))
            first to second
        }
        assertEquals(two, MotorcycleRepository.snapshotActiveId(context))
        MotorcycleRepository(context).use { it.activateProfile(one) }
        assertEquals(one, MotorcycleRepository.snapshotActiveId(context))
    }

    @Test fun confirmedTripUpdatesOnlyItsBikeOnceAndPreservesAuditAfterSwitch() {
        MotorcycleRepository(context).use { repo ->
            val first = repo.saveProfile(MotorcycleDraft("Uno", "", "100"), nowMs = 1000L)
            val second = repo.saveProfile(MotorcycleDraft("Dos", "", "90", createNew = true), nowMs = 1000L)
            assertTrue(runCatching { repo.applyTripDistance(trip(first), first, 100_000L) }.isFailure)
            assertTrue(runCatching { repo.applyTripDistance(trip(first), second, 90_000L) }.isFailure)
            repo.activateProfile(first)
            assertTrue(runCatching { repo.applyTripDistance(trip(null), first, 100_000L) }.isFailure)
            repo.applyTripDistance(trip(first), first, 100_000L, nowMs = 3000L)
            val after = repo.load()
            assertEquals(101_235L, after.profile!!.odometerMeters)
            assertEquals(OdometerSource.GPS_CONFIRMED, after.odometerReadings.first().source)
            assertEquals(1235L, after.odometerReadings.first().deltaMeters)
            assertTrue(runCatching { repo.applyTripDistance(trip(first), first, 101_235L) }.isFailure)
            assertTrue(runCatching { repo.applyTripDistance(trip(first, "trip-b"), first, 100_000L) }.isFailure)
            assertEquals(after, repo.load())
            repo.activateProfile(second)
            assertEquals(90_000L, repo.load().profile!!.odometerMeters)
            assertEquals(1, repo.load().odometerReadings.size)
            repo.activateProfile(first)
            assertEquals(after.odometerReadings, repo.load().odometerReadings)
        }
    }

    @Test fun manualCorrectionSupersedesEarlierTripsAndReconfirmingSameValueRecordsNewBaseline() {
        MotorcycleRepository(context).use { repo ->
            val id = repo.saveProfile(MotorcycleDraft("Uno", "", "100"), nowMs = 1000L)
            repo.updateOdometer(id, "100", nowMs = 4000L)
            assertEquals(2, repo.load().odometerReadings.size)
            assertTrue(runCatching { repo.applyTripDistance(trip(id, started = 2000L), id, 100_000L) }.isFailure)
            repo.updateOdometer(id, "95", nowMs = 5000L)
            repo.applyTripDistance(trip(id, started = 6000L), id, 95_000L, nowMs = 7000L)
            assertEquals(96_235L, repo.load().profile!!.odometerMeters)
            val before = repo.load()
            repo.saveProfile(MotorcycleDraft("Renombrada", "", "96.235", targetId = id), nowMs = 8000L)
            assertEquals(before.odometerReadings, repo.load().odometerReadings)
        }
    }

    @Test fun versionSevenMigratesWithUnknownLegacyDateAndNoFabricatedDistance() {
        val id = MotorcycleRepository(context).use {
            it.saveProfile(MotorcycleDraft("Moto anterior", "", "12500"))
        }
        SQLiteDatabase.openDatabase(context.getDatabasePath("motorcycles.db").path, null, SQLiteDatabase.OPEN_READWRITE).use {
            it.execSQL("DROP TABLE fuel_records")
            it.execSQL("DROP TABLE fuel_settings")
            it.execSQL("DROP TABLE odometer_readings")
            it.version = 7
        }
        MotorcycleRepository(context).use { repo ->
            val data = repo.load()
            assertEquals(id, data.profile!!.id)
            assertEquals(12_500_000L, data.profile.odometerMeters)
            val legacy = data.odometerReadings.single()
            assertEquals(OdometerSource.LEGACY, legacy.source)
            assertNull(legacy.recordedAtMs)
            assertEquals(12_500_000L, legacy.valueMeters)
            assertNull(eligibleTripMeters(trip(id), id, data.profile.odometerMeters, data.odometerReadings))
            repo.updateOdometer(id, "12500", nowMs = 1000L)
            repo.applyTripDistance(trip(id), id, 12_500_000L, nowMs = 3000L)
            assertEquals(12_501_235L, repo.load().profile!!.odometerMeters)
        }
    }

    @Test fun invalidDistanceDoesNotChangeReading() {
        MotorcycleRepository(context).use { repo ->
            val id = repo.saveProfile(MotorcycleDraft("Uno", "", "9999999.999"), nowMs = 1000L)
            val before = repo.load()
            listOf(trip(id, meters = Double.NaN), trip(id, meters = 0.0), trip(id)).forEach {
                assertTrue(runCatching { repo.applyTripDistance(it, id, 9_999_999_999L) }.isFailure)
            }
            assertEquals(before, repo.load())
        }
    }
}
