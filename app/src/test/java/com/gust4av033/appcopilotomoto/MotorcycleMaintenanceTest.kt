package com.gust4av033.appcopilotomoto

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class MotorcycleMaintenanceTest {
    private val today = LocalDate.of(2026, 11, 24)

    private fun plan(
        intervalKmMeters: Long? = 3_000_000L,
        intervalMonths: Int? = 3,
        lastServiceDate: LocalDate? = LocalDate.of(2026, 10, 24),
        lastServiceOdometerMeters: Long? = 12_000_000L,
        cancelled: Boolean = false
    ) = MaintenancePlan("plan-1", 1L, "Aceite", "", intervalKmMeters, intervalMonths,
        lastServiceDate, lastServiceOdometerMeters, cancelled, 1L)

    @Test fun statusIsComputedOnlyFromRecordedDataAndAnyReachedTriggerIsDue() {
        val p = plan()
        assertEquals(MaintenancePlanStatus.UPCOMING, p.status(today, 12_500_000L))
        assertEquals(MaintenancePlanStatus.UPCOMING, p.status(today, 14_999_999L))
        assertEquals(MaintenancePlanStatus.DUE, p.status(today, 15_000_000L))
        assertEquals(MaintenancePlanStatus.DUE, p.status(LocalDate.of(2027, 1, 24), 12_500_000L))
        // La fecha vencida sigue siendo un vencimiento registrado aunque falte el odómetro actual.
        assertEquals(MaintenancePlanStatus.DUE, p.status(LocalDate.of(2027, 1, 24), null))
        // Sin odómetro actual no se afirma que esté próximo: el km configurado no se puede evaluar.
        assertEquals(MaintenancePlanStatus.UNKNOWN, p.status(today, null))
        assertEquals(MaintenancePlanStatus.UNKNOWN, p.copy(lastServiceOdometerMeters = null).status(today, 12_500_000L))
        assertEquals(MaintenancePlanStatus.UPCOMING, p.copy(intervalMonths = null).status(LocalDate.of(2030, 1, 1), 12_500_000L))
        assertEquals(MaintenancePlanStatus.UPCOMING, p.copy(intervalKmMeters = null).status(today, null))
        assertEquals(MaintenancePlanStatus.CANCELLED, p.copy(cancelled = true).status(today, 15_000_000L))
        assertEquals(MaintenancePlanStatus.UNKNOWN, plan(lastServiceDate = null, lastServiceOdometerMeters = null)
            .status(today, 15_000_000L))
        // Solo la fecha configurada con base conocida no depende del tablero.
        assertEquals(MaintenancePlanStatus.DUE,
            p.copy(intervalKmMeters = null, intervalMonths = 1).status(today, null))
        assertNull(p.copy(intervalMonths = null).nextDueDate())
        assertNull(p.copy(intervalKmMeters = null).nextDueOdometerMeters())
    }

    @Test fun draftsRejectMissingIntervalsInvalidDatesAndInvalidCosts() {
        assertTrue(MaintenancePlanDraft(title = "Aceite", intervalKm = "3000", motorcycleId = 1L).isValid(today))
        assertTrue(MaintenancePlanDraft(title = "Fecha", intervalMonths = "6", lastServiceDate = "2026-10-01",
            motorcycleId = 1L).isValid(today))
        assertFalse(MaintenancePlanDraft(title = "", intervalKm = "3000").isValid(today))
        assertFalse(MaintenancePlanDraft(title = "Sin intervalo").isValid(today))
        assertFalse(MaintenancePlanDraft(title = "Cero", intervalKm = "0").isValid(today))
        assertFalse(MaintenancePlanDraft(title = "Mes cero", intervalMonths = "0").isValid(today))
        assertFalse(MaintenancePlanDraft(title = "Mes largo", intervalMonths = "121").isValid(today))
        assertFalse(MaintenancePlanDraft(title = "Futuro", intervalMonths = "6", lastServiceDate = "2026-11-25").isValid(today))
        assertFalse(MaintenancePlanDraft(title = "Base inválida", intervalKm = "100", lastServiceOdometerKm = "-1").isValid(today))
        assertFalse(MaintenancePlanDraft(title = "Otro", intervalKm = "100", motorcycleId = 0L).isValid(today))
        assertEquals(6, parseMaintenanceMonths("6"))
        assertNull(parseMaintenanceMonths("0"))
        assertNull(parseMaintenanceMonths("1.5"))
        assertNull(parseOptionalUsdCents(""))
        assertEquals(1250L, parseOptionalUsdCents("12.50"))
        assertNull(parseOptionalUsdCents("-1"))
    }

    @Test fun completionRequiresOdometerForKmPlansAndPreviewsNextService() {
        val p = plan()
        assertFalse(MaintenanceCompletionDraft(p.id, "2026-11-24", odometerKm = "", motorcycleId = 1L).isValid(p, today))
        val valid = MaintenanceCompletionDraft(p.id, "2026-11-24", odometerKm = "15000",
            notes = "Filtro", partsUsd = "12.50", laborUsd = "30", motorcycleId = 1L)
        assertTrue(valid.isValid(p, today))
        assertEquals(15_000_000L, valid.odometerMeters())
        assertEquals(1250L, valid.partsCents())
        assertEquals(3000L, valid.laborCents())
        assertFalse(valid.copy(date = "2026-11-25").isValid(p, today))
        assertFalse(valid.copy(odometerKm = "11999").isValid(p, today))
        assertFalse(valid.copy(date = "2026-10-23").isValid(p, today))
        assertFalse(valid.copy(partsUsd = "abc").isValid(p, today))
        assertFalse(valid.isValid(p.copy(cancelled = true), today))
        assertFalse(valid.copy(motorcycleId = 2L).isValid(p, today))

        val dateOnly = plan(intervalKmMeters = null)
        assertTrue(MaintenanceCompletionDraft(dateOnly.id, "2026-11-24", odometerKm = "", motorcycleId = 1L)
            .isValid(dateOnly, today))

        val updated = p.afterService(LocalDate.of(2026, 11, 24), 15_000_000L)
        assertEquals(LocalDate.of(2027, 2, 24), updated.nextDueDate())
        assertEquals(18_000_000L, updated.nextDueOdometerMeters())
        assertEquals(MaintenancePlanStatus.UPCOMING, updated.status(today, 15_000_000L))
    }

    @Test fun duePlansHelperUsesActiveBikeDataOnly() {
        val data = MotorcycleData(
            profile = MotorcycleProfile("Moto", "", 15_000_000L, null, id = 1L),
            maintenancePlans = listOf(plan(), plan().copy(id = "cancelled", cancelled = true))
        )
        assertEquals(listOf("plan-1"), data.dueMaintenancePlans(today).map { it.id })
        assertEquals(emptyList<String>(), data.copy(profile = data.profile!!.copy(odometerMeters = 12_000_000L))
            .dueMaintenancePlans(today).map { it.id })
    }
}
