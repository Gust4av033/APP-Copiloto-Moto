package com.gust4av033.appcopilotomoto

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class MotorcycleLedgerTest {
    private val today = LocalDate.of(2026, 12, 28)

    private fun sampleData() = MotorcycleData(
        profile = MotorcycleProfile("Moto", "", 10_500_000L, null),
        maintenance = listOf(MaintenanceRecord(
            id = "m1", title = "Aceite", date = LocalDate.of(2026, 12, 5), odometerMeters = 10_100_000L,
            notes = "Filtro", nextDate = null, nextOdometerMeters = null, partsCents = 1000L, laborCents = 500L
        )),
        fuel = MotorcycleFuelData(records = listOf(
            FuelRecord(1L, LocalDate.of(2026, 12, 10), 10_200_000L, 2500L, 500L, true),
            FuelRecord(2L, LocalDate.of(2026, 11, 15), 10_000_000L, 8000L, null, true)
        )),
        logEntries = listOf(
            LogEntry("l1", "Seguro", LocalDate.of(2025, 12, 20), 9_500_000L,
                LogCategory.INSURANCE, 12000L, "", 1L),
            LogEntry("l2", "Pegatinas", LocalDate.of(2026, 12, 1), null,
                LogCategory.OTHER, null, "Sin costo", 2L)
        )
    )

    @Test fun unifiedLedgerContainsFuelMaintenanceAndManualOnceWithoutDoubleCounting() {
        val data = sampleData()
        val items = buildLedger(data)
        assertEquals(5, items.size)
        assertEquals(setOf("fuel:1", "fuel:2", "maintenance:m1", "manual:l1", "manual:l2"), items.map { it.id }.toSet())
        assertEquals(LocalDate.of(2026, 12, 10), items.first().date)

        val summary = summarizeLedger(data, today)
        assertEquals(14_000L, summary.totalAllTimeCents)
        assertEquals(2_000L, summary.totalThisMonthCents)
        assertEquals(2_000L, summary.totalThisYearCents)
        assertEquals(3, summary.pricedCount)
        assertEquals(2, summary.missingCostCount)
        assertEquals(500L, summary.categoryTotals[LedgerCategory.FUEL])
        assertEquals(1_500L, summary.categoryTotals[LedgerCategory.MAINTENANCE])
        assertEquals(12_000L, summary.categoryTotals[LedgerCategory.INSURANCE])
        assertNull(summary.categoryTotals[LedgerCategory.OTHER])

        // El rango es 9.500.000 m a 10.500.000 m (1.000 km); 140 USD / 1.000 km = 0,14 USD/km.
        assertEquals(1_000_000L, summary.distanceMeters)
        assertEquals(0.14, summary.costPerKm!!, 0.000001)
    }

    @Test fun monthlySeriesCoversLastSixMonthsInOrderAndFiltersWork() {
        val items = buildLedger(sampleData())
        assertEquals(
            listOf(
                YearMonth.of(2026, 7) to 0L, YearMonth.of(2026, 8) to 0L,
                YearMonth.of(2026, 9) to 0L, YearMonth.of(2026, 10) to 0L,
                YearMonth.of(2026, 11) to 0L, YearMonth.of(2026, 12) to 2_000L
            ),
            ledgerMonthlyTotals(items, today).map { it.month to it.cents }
        )
        assertEquals(2, filterLedger(items, LedgerSource.FUEL, null).size)
        assertEquals(2, filterLedger(items, LedgerSource.MANUAL, null).size)
        assertEquals(1, filterLedger(items, null, LedgerCategory.INSURANCE).size)
        assertEquals(0, filterLedger(items, LedgerSource.FUEL, LedgerCategory.INSURANCE).size)
        assertEquals(5, filterLedger(items, null, null).size)
    }

    @Test fun costPerKmAndSpanRemainUnavailableWithInsufficientData() {
        val data = MotorcycleData(
            profile = MotorcycleProfile("Moto", "", 1000L, null),
            logEntries = listOf(LogEntry("l1", "Seguro", LocalDate.of(2026, 12, 1), 1000L,
                LogCategory.INSURANCE, 5000L, "", 1L))
        )
        val summary = summarizeLedger(data, today)
        assertNull(summary.distanceMeters)
        assertNull(summary.costPerKm)
        assertEquals(5_000L, summary.totalAllTimeCents)

        val onlyCostsDistance = data.copy(logEntries = data.logEntries + LogEntry(
            "l2", "Revisión", LocalDate.of(2026, 12, 2), 2000L, LogCategory.OTHER, null, "", 2L))
        assertEquals(1000L, recordedOdometerSpanMeters(onlyCostsDistance))
        assertEquals(50.0, summarizeLedger(onlyCostsDistance, today).costPerKm!!, 0.000001)
        assertNull(recordedOdometerSpanMeters(MotorcycleData()))
    }

    @Test fun logEntryDraftValidationAndCostParsing() {
        val valid = LogEntryDraft(title = "Seguro", date = "2026-12-01", odometerKm = "1234,5",
            category = LogCategory.INSURANCE, costUsd = "12.50", notes = "Anual", motorcycleId = 1L)
        assertTrue(valid.isValid(today))
        assertEquals(1_234_500L, valid.odometerMeters())
        assertEquals(1250L, valid.costCents())

        assertTrue(LogEntryDraft(title = "Nota", date = "2026-12-01", motorcycleId = 1L).isValid(today))
        assertFalse(LogEntryDraft(title = "", date = "2026-12-01").isValid(today))
        assertFalse(LogEntryDraft(title = "Futuro", date = "2026-12-29").isValid(today))
        assertFalse(LogEntryDraft(title = "Fecha", date = "2026-13-01").isValid(today))
        assertFalse(LogEntryDraft(title = "Km", date = "2026-12-01", odometerKm = "-1").isValid(today))
        assertFalse(LogEntryDraft(title = "Costo", date = "2026-12-01", costUsd = "abc").isValid(today))
        assertFalse(LogEntryDraft(title = "Costo", date = "2026-12-01", costUsd = "-1").isValid(today))
        assertFalse(LogEntryDraft(title = "Moto", date = "2026-12-01", motorcycleId = 0L).isValid(today))
        assertFalse(LogEntryDraft(id = " ", title = "Id", date = "2026-12-01").isValid(today))
        assertFalse(LogEntryDraft(title = "x".repeat(81), date = "2026-12-01").isValid(today))
        assertFalse(LogEntryDraft(title = "Notas", date = "2026-12-01", notes = "x".repeat(601)).isValid(today))
    }
}
