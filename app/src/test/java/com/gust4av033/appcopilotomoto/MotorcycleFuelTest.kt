package com.gust4av033.appcopilotomoto

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class MotorcycleFuelTest {
    private val date = LocalDate.of(2026, 12, 1)
    private fun record(id: Long, km: Long, liters: Long, full: Boolean, cost: Long? = 500L) =
        FuelRecord(id, date.plusDays(id), km * 1000L, liters * 1000L, cost, full)

    @Test fun fullToFullExcludesInitialPurchaseAndIncludesPartials() {
        val data = MotorcycleFuelData(10_000, listOf(
            record(1, 1000, 8, true), record(2, 1100, 3, false, 300),
            record(3, 1300, 7, true, 700)))
        val summary = summarizeFuel(data, 1_360_000)
        assertEquals(1, summary.intervalCount)
        assertEquals(30.0, summary.kmPerLiter!!, .001)
        assertEquals(10.0 / 300, summary.costPerKm!!, .00001)
        assertEquals(8.0, summary.remainingLiters!!, .001)
        assertEquals(240.0, summary.rangeKm!!, .001)
        assertEquals(1500L, summary.totalPaidCents)
    }

    @Test fun noFabricatedRangeBeforeTwoFullsOrWithoutCapacityOrCurrentMileage() {
        val first = record(1, 1000, 10, true)
        val second = record(2, 1300, 10, true)
        assertNull(summarizeFuel(MotorcycleFuelData(10_000, listOf(first)), 1_000_000).rangeKm)
        assertNull(summarizeFuel(MotorcycleFuelData(null, listOf(first, second)), 1_300_000).rangeKm)
        assertNull(summarizeFuel(MotorcycleFuelData(10_000, listOf(first, second)), 1_200_000).rangeKm)
        assertNull(summarizeFuel(MotorcycleFuelData(10_000, listOf(first, second)), null).rangeKm)
    }

    @Test fun partialAfterFullUpdatesEstimateAndMissingCostDoesNotBecomeZero() {
        val data = MotorcycleFuelData(10_000, listOf(
            record(1, 1000, 8, true), record(2, 1300, 10, true, null),
            record(3, 1360, 1, false, 100)))
        val summary = summarizeFuel(data, 1_360_000)
        assertEquals(9.0, summary.remainingLiters!!, .001)
        assertNull(summary.costPerKm)
        assertEquals(1, summary.missingCostCount)
        assertEquals(0.0, summarizeFuel(data, 2_000_000).rangeKm!!, .001)
    }

    @Test fun impossibleOverCapacityEstimateIsWithheld() {
        val data = MotorcycleFuelData(10_000, listOf(
            record(1, 1000, 10, true), record(2, 1300, 10, true), record(3, 1301, 5, false)))
        assertNull(summarizeFuel(data, 1_301_000).rangeKm)
    }

    @Test fun weightedIntervalsAndCostCompletenessAcrossSeveralTanks() {
        val complete = MotorcycleFuelData(12_000, listOf(
            record(1, 1000, 8, true, 800),
            record(2, 1100, 3, false, 300),
            record(3, 1300, 7, true, 700),
            record(4, 1500, 4, false, 450),
            record(5, 1600, 6, true, 650)))
        val summary = summarizeFuel(complete, 1_660_000)
        // Two intervals: 300 km / 10 L and 300 km / 10 L.
        assertEquals(2, summary.intervalCount)
        assertEquals(30.0, summary.kmPerLiter!!, .001)
        assertEquals(2900L, summary.totalPaidCents)
        assertEquals(21.0 / 600.0, summary.costPerKm!!, .0001)
        // After the full at 1600 km: 12 L - 60 km / 30 km/L = 10 L.
        assertEquals(10.0, summary.remainingLiters!!, .001)
        assertEquals(300.0, summary.rangeKm!!, .001)
        assertNull(summarizeFuel(complete, 1_560_000).remainingLiters)

        val missingPartialPrice = complete.copy(records = complete.records.map {
            if (it.id == 4L) it.copy(paidCents = null) else it
        })
        val missing = summarizeFuel(missingPartialPrice, 1_660_000)
        assertEquals(30.0, missing.kmPerLiter!!, .001)
        assertNull(missing.costPerKm)
        assertEquals(1, missing.missingCostCount)
    }

    @Test fun unitConversionAndInvalidInput() {
        assertEquals(3785L, parseFuelVolume("1", FuelUnit.US_GALLONS))
        assertEquals(1250L, parseFuelVolume("1,25"))
        assertEquals(850L, parseFuelCost("8.50"))
        listOf("", "0", "-2", "NaN", "100.001", "1.2345").forEach { assertNull(parseFuelVolume(it)) }
        assertNull(parseFuelCost("1.005"))
        assertFalse(fuelRecordsChronological(listOf(record(1, 200, 1, true), record(2, 199, 1, false))))
    }
}
