package com.gust4av033.appcopilotomoto

import java.time.LocalDate

/** Estado calculado únicamente con fecha, kilometraje y planes registrados. */
enum class MaintenancePlanStatus { DUE, UPCOMING, UNKNOWN, CANCELLED }

/** Plan preventivo configurable por el usuario. No incluye intervalos de fabricante. */
data class MaintenancePlan(
    val id: String,
    val motorcycleId: Long,
    val title: String,
    val notes: String,
    val intervalKmMeters: Long?,
    val intervalMonths: Int?,
    val lastServiceDate: LocalDate?,
    val lastServiceOdometerMeters: Long?,
    val cancelled: Boolean,
    val createdAtMs: Long
) {
    fun nextDueDate(): LocalDate? =
        if (intervalMonths != null) lastServiceDate?.plusMonths(intervalMonths.toLong()) else null

    fun nextDueOdometerMeters(): Long? =
        if (intervalKmMeters != null) lastServiceOdometerMeters?.let { it + intervalKmMeters } else null

    /** Si falta algún dato base o el odómetro actual, no se inventa un estado próximo. */
    fun status(today: LocalDate, currentOdometerMeters: Long?): MaintenancePlanStatus {
        if (cancelled) return MaintenancePlanStatus.CANCELLED
        val dueDate = nextDueDate()
        val dateKnown = intervalMonths == null || (dueDate != null)
        val dueKm = nextDueOdometerMeters()
        val kmKnown = intervalKmMeters == null || (dueKm != null && currentOdometerMeters != null)
        val dateDue = intervalMonths != null && dueDate != null && !today.isBefore(dueDate)
        val kmDue = intervalKmMeters != null && dueKm != null && currentOdometerMeters != null &&
            currentOdometerMeters >= dueKm
        if (dateDue || kmDue) return MaintenancePlanStatus.DUE
        if (!dateKnown || !kmKnown) return MaintenancePlanStatus.UNKNOWN
        return MaintenancePlanStatus.UPCOMING
    }
}

data class MaintenancePlanDraft(
    val id: String? = null,
    val title: String,
    val notes: String = "",
    val intervalKm: String = "",
    val intervalMonths: String = "",
    val lastServiceDate: String = "",
    val lastServiceOdometerKm: String = "",
    val motorcycleId: Long? = null
)

fun parseMaintenanceMonths(value: String): Int? {
    val text = value.trim()
    if (!Regex("[0-9]{1,3}").matches(text)) return null
    val months = text.toIntOrNull() ?: return null
    return months.takeIf { it in 1..120 }
}

fun parseOptionalUsdCents(value: String): Long? =
    if (value.isBlank()) null else parseFuelCost(value)

fun MaintenancePlanDraft.isValid(today: LocalDate): Boolean {
    if (title.trim().isEmpty() || title.trim().length > 80 || notes.trim().length > 600) return false
    if (id != null && id.isBlank()) return false
    if (motorcycleId != null && motorcycleId <= 0) return false
    val km = if (intervalKm.isBlank()) null else parseManualKilometers(intervalKm) ?: return false
    if (km != null && km <= 0) return false
    val months = if (intervalMonths.isBlank()) null else parseMaintenanceMonths(intervalMonths) ?: return false
    if (km == null && months == null) return false
    val baselineDate = if (lastServiceDate.isBlank()) null else
        runCatching { LocalDate.parse(lastServiceDate.trim()) }.getOrNull() ?: return false
    if (baselineDate != null && baselineDate.isAfter(today)) return false
    if (lastServiceOdometerKm.isNotBlank() && parseManualKilometers(lastServiceOdometerKm) == null) return false
    return true
}

data class MaintenanceCompletionDraft(
    val planId: String,
    val date: String,
    val odometerKm: String = "",
    val notes: String = "",
    val partsUsd: String = "",
    val laborUsd: String = "",
    val motorcycleId: Long? = null
) {
    fun performedDate(): LocalDate? = runCatching { LocalDate.parse(date.trim()) }.getOrNull()
    fun odometerMeters(): Long? = if (odometerKm.isBlank()) null else parseManualKilometers(odometerKm)
    fun partsCents(): Long? = parseOptionalUsdCents(partsUsd)
    fun laborCents(): Long? = parseOptionalUsdCents(laborUsd)

    /** Misma validación para UI y repositorio; el plan define si el odómetro es obligatorio. */
    fun isValid(plan: MaintenancePlan, today: LocalDate): Boolean {
        if (plan.cancelled || planId != plan.id) return false
        if (motorcycleId != null && (motorcycleId <= 0 || motorcycleId != plan.motorcycleId)) return false
        if (notes.trim().length > 600) return false
        val day = performedDate() ?: return false
        if (day.isAfter(today)) return false
        val odo = odometerMeters()
        if (odometerKm.isNotBlank() && odo == null) return false
        if (plan.intervalKmMeters != null && odo == null) return false
        plan.lastServiceDate?.let { if (day.isBefore(it)) return false }
        plan.lastServiceOdometerMeters?.let { previous -> if (odo != null && odo < previous) return false }
        if (partsUsd.isNotBlank() && partsCents() == null) return false
        if (laborUsd.isNotBlank() && laborCents() == null) return false
        return true
    }
}

/** Copia del plan con el servicio recién registrado, para previsualizar el próximo vencimiento. */
fun MaintenancePlan.afterService(day: LocalDate, odometerMeters: Long?): MaintenancePlan =
    copy(lastServiceDate = day, lastServiceOdometerMeters = odometerMeters)

/** Planes activos vencidos según los datos registrados; base de recordatorios visuales. */
fun MotorcycleData.dueMaintenancePlans(today: LocalDate): List<MaintenancePlan> =
    maintenancePlans.filter { it.status(today, profile?.odometerMeters) == MaintenancePlanStatus.DUE }
