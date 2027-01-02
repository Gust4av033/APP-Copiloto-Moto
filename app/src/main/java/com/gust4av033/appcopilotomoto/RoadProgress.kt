package com.gust4av033.appcopilotomoto

import kotlin.math.*

enum class RoadPosition { ON_ROUTE, UNCERTAIN, OFF_ROUTE, RECALCULATING }

data class RoadTurn(val instruction: String, val distanceMeters: Int)

data class RoadProgress(
    val position: RoadPosition,
    val remainingMeters: Int? = null,
    val remainingSeconds: Int? = null,
    val arrivalEpochMs: Long? = null,
    val nextTurn: RoadTurn? = null
) {
    val remainingMinutes: Int? get() = remainingSeconds?.let { (it + 59) / 60 }
}

/** Tracks one plan. A repeated, stale or ambiguous fix cannot confirm a deviation. */
internal class RoadProgressTracker(private val plan: RoadRoutePlan) {
    private val shape = plan.shape
    private val cumulative = DoubleArray(shape.size)
    private var lastFix = 0L
    private var outsideSince: Long? = null
    private var outsideCount = 0

    private val turns = plan.maneuvers.drop(1).filter { it.beginShapeIndex?.let { index -> index in shape.indices } == true }

    init {
        for (i in 1 until shape.size) {
            val a = shape[i - 1]
            val b = shape[i]
            cumulative[i] = cumulative[i - 1] + distanceMeters(a.latitude, a.longitude, b.latitude, b.longitude)
        }
    }

    fun update(gps: ContextValue<LocationSample>, now: Long): ContextValue<RoadProgress>? {
        val fix = gps.value
        if (gps.source != ContextSource.ANDROID_GPS || gps.isSimulated ||
            gps.freshness(now) == Freshness.EXPIRED || !fix.usableForTripContext(now) ||
            fix.elapsedRealtimeMs <= lastFix || fix.elapsedRealtimeMs < plan.calculatedAtElapsedMs) return null
        val gap = fix.elapsedRealtimeMs - lastFix
        lastFix = fix.elapsedRealtimeMs
        val accuracy = fix.horizontalAccuracyMeters ?: return null
        val match = if (accuracy <= 25f) match(fix, accuracy) else null
        val progress = when {
            match == null -> uncertain()
            match.separation > max(45.0, accuracy * 2.5) -> {
                if (gap > 4_000 || outsideSince == null) {
                    outsideSince = lastFix
                    outsideCount = 0
                }
                outsideCount++
                if (outsideCount >= 3 && lastFix - checkNotNull(outsideSince) >= 5_000)
                    RoadProgress(RoadPosition.OFF_ROUTE) else RoadProgress(RoadPosition.UNCERTAIN)
            }
            match.ambiguous || match.separation > max(15.0, accuracy * 1.25) -> uncertain()
            else -> {
                resetDeviation()
                val total = cumulative.last()
                val meters = (plan.distanceMeters * (1 - match.along / total)).roundToInt()
                val seconds = secondsRemaining(match.along)
                RoadProgress(RoadPosition.ON_ROUTE, meters, seconds, fix.epochMs + seconds * 1_000L,
                    turns.firstNotNullOfOrNull { step ->
                        val at = cumulative[checkNotNull(step.beginShapeIndex)]
                        if (at < match.along) null else RoadTurn(step.instruction,
                            ((at - match.along) * plan.distanceMeters / total).roundToInt())
                    })
            }
        }
        return ContextValue(progress, ContextSource.APP_ROAD_ROUTE, fix.epochMs, lastFix,
            minOf(gps.confidence, plan.confidence), minOf(gps.ttlMs, 8_000L))
    }

    private fun uncertain(): RoadProgress {
        resetDeviation()
        return RoadProgress(RoadPosition.UNCERTAIN)
    }

    private fun resetDeviation() {
        outsideSince = null
        outsideCount = 0
    }

    private data class Match(val separation: Double, val along: Double, val ambiguous: Boolean = false)

    private fun match(fix: LocationSample, accuracy: Float): Match? {
        val latitudeScale = 111_195.0
        val longitudeScale = latitudeScale * cos(Math.toRadians(fix.latitude))
        val candidates = ArrayList<Match>()
        var best: Match? = null
        for (i in 1 until shape.size) {
            val a = shape[i - 1]
            val b = shape[i]
            val x = (a.longitude - fix.longitude) * longitudeScale
            val y = (a.latitude - fix.latitude) * latitudeScale
            val dx = (b.longitude - a.longitude) * longitudeScale
            val dy = (b.latitude - a.latitude) * latitudeScale
            val lengthSquared = dx * dx + dy * dy
            if (lengthSquared == 0.0) continue
            val fraction = (-(x * dx + y * dy) / lengthSquared).coerceIn(0.0, 1.0)
            val separation = hypot(x + fraction * dx, y + fraction * dy)
            val along = cumulative[i - 1] + fraction * (cumulative[i] - cumulative[i - 1])
            val candidate = Match(separation, along)
            if (separation <= max(30.0, accuracy * 2.0)) candidates += candidate
            if (best == null || separation < best.separation) best = candidate
        }
        return best?.let { chosen ->
            chosen.copy(ambiguous = candidates.any {
                it.separation <= chosen.separation + max(8.0, accuracy.toDouble()) &&
                    abs(it.along - chosen.along) > 65.0
            })
        }
    }

    private fun secondsRemaining(along: Double): Int {
        val timed = plan.maneuvers.filter { (it.durationSeconds ?: 0) > 0 }
        val totalTime = timed.sumOf { it.durationSeconds ?: 0 }
        if (abs(totalTime - plan.durationSeconds) > max(3, plan.durationSeconds / 10) ||
            timed.any {
                val start = it.beginShapeIndex
                val end = it.endShapeIndex
                start == null || end == null || start !in cumulative.indices ||
                    end !in cumulative.indices || cumulative[end] <= cumulative[start]
            }) return (plan.durationSeconds * (1 - along / cumulative.last())).roundToInt()
        return timed.sumOf {
            val start = cumulative[checkNotNull(it.beginShapeIndex)]
            val end = cumulative[checkNotNull(it.endShapeIndex)]
            checkNotNull(it.durationSeconds) * ((end - along) / (end - start)).coerceIn(0.0, 1.0)
        }.roundToInt()
    }
}

/** Arrival uses the selected pin and multiple fresh fixes at a stop. */
internal class RoadArrivalTracker(val destination: TargetDestination) {
    private var lastFix = 0L
    private var nearSince = 0L
    private var count = 0

    fun arrived(gps: ContextValue<LocationSample>?, now: Long): Boolean {
        if (gps == null || gps.source != ContextSource.ANDROID_GPS || gps.isSimulated ||
            gps.freshness(now) == Freshness.EXPIRED || !gps.value.usableForTripContext(now)) {
            reset()
            return false
        }
        val fix = gps.value
        if (fix.elapsedRealtimeMs <= lastFix) return false
        if (fix.elapsedRealtimeMs - lastFix > 5_000) reset()
        lastFix = fix.elapsedRealtimeMs
        val accuracy = fix.horizontalAccuracyMeters ?: return false
        val distance = distanceMeters(fix.latitude, fix.longitude, destination.latitude, destination.longitude)
        val stopped = fix.speedMetersPerSec?.let { it in 0f..0.5f } == true &&
            fix.speedAccuracyMetersPerSec?.let { it in 0f..1f } == true
        if (!stopped || accuracy > 12f || distance + accuracy > 30.0) {
            reset()
            return false
        }
        if (count == 0) nearSince = lastFix
        count++
        return count >= 3 && lastFix - nearSince >= 4_000
    }

    private fun reset() { count = 0; nearSince = 0 }
}
