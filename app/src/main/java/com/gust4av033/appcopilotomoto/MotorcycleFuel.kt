package com.gust4av033.appcopilotomoto

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

enum class FuelUnit { LITERS, US_GALLONS }

data class FuelRecord(
    val id: Long, val date: LocalDate, val odometerMeters: Long,
    val volumeMl: Long, val paidCents: Long?, val full: Boolean
)

data class MotorcycleFuelData(
    val tankCapacityMl: Long? = null,
    val records: List<FuelRecord> = emptyList()
)

data class FuelDraft(
    val motorcycleId: Long, val id: Long? = null,
    val date: String, val odometerKm: String, val volume: String,
    val unit: FuelUnit = FuelUnit.LITERS, val paidUsd: String = "",
    val full: Boolean = false, val updateOdometer: Boolean = false
) {
    fun toRecord(today: LocalDate = LocalDate.now()): FuelRecord? {
        val day = runCatching { LocalDate.parse(date.trim()) }.getOrNull() ?: return null
        if (motorcycleId <= 0 || day.isAfter(today) || (id != null && id <= 0) ||
            (updateOdometer && (id != null || day != today))) return null
        val meters = parseManualKilometers(odometerKm) ?: return null
        val ml = parseFuelVolume(volume, unit) ?: return null
        val cents = if (paidUsd.isBlank()) null else parseFuelCost(paidUsd) ?: return null
        return FuelRecord(id ?: 0L, day, meters, ml, cents, full)
    }
}

private fun parseDecimal(text: String, digits: Int, decimals: Int): BigDecimal? {
    val value = text.trim()
    if (!Regex("[0-9]{1,$digits}([.,][0-9]{1,$decimals})?").matches(value)) return null
    return runCatching { BigDecimal(value.replace(',', '.')) }.getOrNull()
}

fun parseFuelVolume(value: String, unit: FuelUnit = FuelUnit.LITERS): Long? {
    val amount = parseDecimal(value, 3, 3) ?: return null
    val liters = if (unit == FuelUnit.US_GALLONS) amount.multiply(BigDecimal("3.785411784")) else amount
    return liters.movePointRight(3).setScale(0, RoundingMode.HALF_UP).longValueExact()
        .takeIf { it in 1L..100_000L }
}

fun parseFuelCost(value: String): Long? =
    parseDecimal(value, 6, 2)?.movePointRight(2)?.longValueExact()

fun fuelLiters(ml: Long): String = BigDecimal.valueOf(ml, 3).stripTrailingZeros().toPlainString()
fun fuelUsd(cents: Long): String = BigDecimal.valueOf(cents, 2).toPlainString()

private val fuelOrder = compareBy<FuelRecord>({ it.date }, { it.odometerMeters }, { it.id })

/** Refill dates and mileage must agree. Same-day receipts are ordered by mileage, then stable ID. */
fun fuelRecordsChronological(records: List<FuelRecord>): Boolean =
    records.sortedWith(fuelOrder).zipWithNext().all { (a, b) -> b.odometerMeters >= a.odometerMeters }

data class FuelSummary(
    val intervalCount: Int = 0,
    val kmPerLiter: Double? = null,
    val costPerKm: Double? = null,
    val totalPaidCents: Long? = null,
    val missingCostCount: Int = 0,
    val totalVolumeMl: Long = 0,
    val remainingLiters: Double? = null,
    val rangeKm: Double? = null,
    val remainingFraction: Double? = null
)

/** Full-to-full, not distance divided by the first purchase. Partials count in the
 * following full interval. All intervals are weighted by their actual distance/fuel.
 * Estimates are based on registered mileage, never on a hardware fuel sensor. */
fun summarizeFuel(data: MotorcycleFuelData, currentMeters: Long?): FuelSummary {
    val records = data.records.sortedWith(fuelOrder)
    var anchor: FuelRecord? = null
    var liters = 0.0
    var dollars = 0.0
    var missing = false
    var measuredKm = 0.0
    var measuredLiters = 0.0
    var measuredCost = 0.0
    var completeCosts = true
    var intervals = 0
    for (record in records) {
        val start = anchor
        if (start != null) {
            liters += record.volumeMl / 1000.0
            dollars += (record.paidCents ?: 0L) / 100.0
            missing = missing || record.paidCents == null
            if (record.full) {
                val km = (record.odometerMeters - start.odometerMeters) / 1000.0
                if (km > 0 && liters > 0) {
                    measuredKm += km
                    measuredLiters += liters
                    measuredCost += dollars
                    completeCosts = completeCosts && !missing
                    intervals++
                }
            }
        }
        if (record.full) {
            anchor = record
            liters = 0.0
            dollars = 0.0
            missing = false
        }
    }
    val efficiency = if (intervals > 0 && measuredLiters > 0) measuredKm / measuredLiters else null
    val capacity = data.tankCapacityMl?.div(1000.0)
    val lastFull = anchor
    val lastRecord = records.lastOrNull()
    val remaining = if (efficiency != null && capacity != null && capacity > 0 &&
        lastFull != null && lastRecord != null && currentMeters != null &&
        currentMeters >= lastRecord.odometerMeters && fuelRecordsChronological(records)) {
        val predicted = capacity + liters - (currentMeters - lastFull.odometerMeters) / 1000.0 / efficiency
        // A prediction well above capacity signals inconsistent records, not a real tank level.
        if (predicted > capacity + 0.05) null else predicted.coerceIn(0.0, capacity)
    } else null
    return FuelSummary(
        intervals, efficiency,
        if (intervals > 0 && completeCosts) measuredCost / measuredKm else null,
        records.mapNotNull { it.paidCents }.takeIf { it.isNotEmpty() }?.sum(),
        records.count { it.paidCents == null }, records.sumOf { it.volumeMl },
        remaining, if (remaining != null && efficiency != null) remaining * efficiency else null,
        if (remaining != null && capacity != null) remaining / capacity else null
    )
}
