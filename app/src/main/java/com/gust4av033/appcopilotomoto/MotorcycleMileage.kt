package com.gust4av033.appcopilotomoto

import kotlin.math.roundToLong

enum class OdometerSource { MANUAL, LEGACY, GPS_CONFIRMED }

data class OdometerReading(
    val id: Long,
    val recordedAtMs: Long?,
    val previousMeters: Long?,
    val valueMeters: Long?,
    val source: OdometerSource,
    val tripId: String? = null,
    val deltaMeters: Long? = null
)

private const val MAX_ODOMETER_METERS = 9_999_999_999L

/** Only trips wholly after the last independent manual observation can be offered.
 * A newer manual reading supersedes earlier unconfirmed distances. Legacy dates are unknown. */
fun eligibleTripMeters(trip: StoredTrip, motorcycleId: Long, currentMeters: Long?,
    readings: List<OdometerReading>): Long? {
    if (currentMeters == null || currentMeters !in 0L..MAX_ODOMETER_METERS || trip.motorcycleId != motorcycleId ||
        trip.samples < 2 || trip.durationMs <= 0 || !trip.distanceMeters.isFinite() ||
        trip.distanceMeters <= 0 || trip.distanceMeters > MAX_ODOMETER_METERS.toDouble() ||
        readings.any { it.tripId == trip.id }) return null
    val baseline = readings.firstOrNull { it.source != OdometerSource.GPS_CONFIRMED } ?: return null
    val observedAt = baseline.recordedAtMs ?: return null
    if (baseline.valueMeters == null || trip.startedAtEpochMs < observedAt) return null
    val delta = trip.distanceMeters.roundToLong()
    return delta.takeIf { it > 0 && it <= MAX_ODOMETER_METERS - currentMeters }
}
