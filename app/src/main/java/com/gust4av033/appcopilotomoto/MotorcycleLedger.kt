package com.gust4av033.appcopilotomoto

import java.time.LocalDate
import java.time.YearMonth

/** Anotaciones manuales de bitácora. No repiten las categorías automáticas de combustible y mantenimiento. */
enum class LogCategory { PARTS_ACCESSORIES, INSURANCE, DOCUMENTS, PARKING_TOLLS, OTHER }

enum class LedgerCategory { FUEL, MAINTENANCE, PARTS_ACCESSORIES, INSURANCE, DOCUMENTS, PARKING_TOLLS, OTHER }

enum class LedgerSource { FUEL, MAINTENANCE, MANUAL }

data class LogEntry(
    val id: String,
    val title: String,
    val date: LocalDate,
    val odometerMeters: Long?,
    val category: LogCategory,
    val costCents: Long?,
    val notes: String,
    val createdAtMs: Long
)

data class LogEntryDraft(
    val id: String? = null,
    val title: String,
    val date: String,
    val odometerKm: String = "",
    val category: LogCategory = LogCategory.OTHER,
    val costUsd: String = "",
    val notes: String = "",
    val motorcycleId: Long? = null
) {
    fun costCents(): Long? = if (costUsd.isBlank()) null else parseOptionalUsdCents(costUsd)
    fun odometerMeters(): Long? = if (odometerKm.isBlank()) null else parseManualKilometers(odometerKm)

    fun isValid(today: LocalDate): Boolean {
        if (motorcycleId != null && motorcycleId <= 0) return false
        if (id != null && id.isBlank()) return false
        if (title.trim().isEmpty() || title.trim().length > 80 || notes.trim().length > 600) return false
        val day = runCatching { LocalDate.parse(date.trim()) }.getOrNull() ?: return false
        if (day.isAfter(today)) return false
        if (odometerKm.isNotBlank() && odometerMeters() == null) return false
        if (costUsd.isNotBlank() && costCents() == null) return false
        return true
    }
}

/** Movimiento unificado de bitácora/gastos. Los importes de combustible y mantenimiento salen de sus módulos. */
data class LedgerItem(
    val id: String,
    val source: LedgerSource,
    val category: LedgerCategory,
    val date: LocalDate,
    val title: String,
    val odometerMeters: Long?,
    val amountCents: Long?,
    val notes: String,
    val fuelVolumeMl: Long? = null
)

data class MonthExpense(val month: YearMonth, val cents: Long)

data class LedgerSummary(
    val totalAllTimeCents: Long,
    val totalThisMonthCents: Long,
    val totalThisYearCents: Long,
    val categoryTotals: Map<LedgerCategory, Long>,
    val pricedCount: Int,
    val missingCostCount: Int,
    val monthly: List<MonthExpense>,
    val distanceMeters: Long?,
    val costPerKm: Double?
)

fun buildLedger(data: MotorcycleData): List<LedgerItem> {
    val fuel = data.fuel.records.map { record ->
        LedgerItem(
            id = "fuel:${record.id}", source = LedgerSource.FUEL, category = LedgerCategory.FUEL,
            date = record.date, title = "", odometerMeters = record.odometerMeters,
            amountCents = record.paidCents, notes = "", fuelVolumeMl = record.volumeMl
        )
    }
    val maintenance = data.maintenance.map { record ->
        LedgerItem(
            id = "maintenance:${record.id}", source = LedgerSource.MAINTENANCE,
            category = LedgerCategory.MAINTENANCE, date = record.date, title = record.title,
            odometerMeters = record.odometerMeters, amountCents = record.totalCostCents, notes = record.notes
        )
    }
    val manual = data.logEntries.map { entry ->
        LedgerItem(
            id = "manual:${entry.id}", source = LedgerSource.MANUAL,
            category = when (entry.category) {
                LogCategory.PARTS_ACCESSORIES -> LedgerCategory.PARTS_ACCESSORIES
                LogCategory.INSURANCE -> LedgerCategory.INSURANCE
                LogCategory.DOCUMENTS -> LedgerCategory.DOCUMENTS
                LogCategory.PARKING_TOLLS -> LedgerCategory.PARKING_TOLLS
                LogCategory.OTHER -> LedgerCategory.OTHER
            },
            date = entry.date, title = entry.title, odometerMeters = entry.odometerMeters,
            amountCents = entry.costCents, notes = entry.notes
        )
    }
    return (fuel + maintenance + manual)
        .sortedWith(compareByDescending<LedgerItem> { it.date }.thenByDescending { it.id })
}

fun filterLedger(items: List<LedgerItem>, source: LedgerSource?, category: LedgerCategory?): List<LedgerItem> =
    items.filter { (source == null || it.source == source) && (category == null || it.category == category) }

/** Rango entre el menor y el mayor kilometraje registrado para esta moto; no usa posiciones GPS. */
fun recordedOdometerSpanMeters(data: MotorcycleData): Long? {
    val values = buildList {
        data.profile?.odometerMeters?.let(::add)
        data.odometerReadings.mapNotNullTo(this) { it.valueMeters }
        data.fuel.records.mapTo(this) { it.odometerMeters }
        data.maintenance.mapNotNullTo(this) { it.odometerMeters }
        data.logEntries.mapNotNullTo(this) { it.odometerMeters }
    }
    if (values.size < 2) return null
    val span = (values.maxOrNull() ?: return null) - (values.minOrNull() ?: return null)
    return span.takeIf { it > 0 }
}

fun ledgerMonthlyTotals(items: List<LedgerItem>, today: LocalDate, months: Int = 6): List<MonthExpense> {
    if (months <= 0) return emptyList()
    val current = YearMonth.from(today)
    val priced = items.filter { it.amountCents != null }
    return (months - 1 downTo 0).map { offset ->
        val month = current.minusMonths(offset.toLong())
        val cents = priced.filter { YearMonth.from(it.date) == month }.sumOf { it.amountCents ?: 0L }
        MonthExpense(month, cents)
    }
}

/** Totales contables a partir de registros cargados por el usuario; sin doble conteo ni estimaciones. */
fun summarizeLedger(data: MotorcycleData, today: LocalDate): LedgerSummary {
    val items = buildLedger(data)
    val current = YearMonth.from(today)
    val priced = items.filter { it.amountCents != null }
    val categoryTotals = linkedMapOf<LedgerCategory, Long>()
    for (item in priced) {
        val amount = item.amountCents ?: continue
        categoryTotals[item.category] = (categoryTotals[item.category] ?: 0L) + amount
    }
    val total = priced.sumOf { it.amountCents ?: 0L }
    val distance = recordedOdometerSpanMeters(data)
    val costPerKm = if (distance != null && priced.isNotEmpty()) total * 10.0 / distance else null
    return LedgerSummary(
        totalAllTimeCents = total,
        totalThisMonthCents = priced.filter { YearMonth.from(it.date) == current }.sumOf { it.amountCents ?: 0L },
        totalThisYearCents = priced.filter { it.date.year == today.year }.sumOf { it.amountCents ?: 0L },
        categoryTotals = categoryTotals,
        pricedCount = priced.size,
        missingCostCount = items.count { it.amountCents == null },
        monthly = ledgerMonthlyTotals(items, today),
        distanceMeters = distance,
        costPerKm = costPerKm
    )
}
