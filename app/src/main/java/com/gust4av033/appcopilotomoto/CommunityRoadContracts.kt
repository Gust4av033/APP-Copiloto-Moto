package com.gust4av033.appcopilotomoto

/** MOD-009 reserved. Pure local contracts; no producer, storage, networking or OSM writes. */
data class OsmRoadSegment(val wayId: Long, val fromNode: Long, val toNode: Long, val osmRevision: String) {
    init { require(wayId > 0 && fromNode > 0 && toNode > 0 && fromNode != toNode && osmRevision.isNotBlank()) }
}
enum class RoadEvidenceTier { OFFICIAL_CARTOGRAPHY, COMMUNITY_PROVISIONAL, VERIFIED_OBSERVATION, CONFIRMED_RESTRICTION }
enum class RoadQuestion(val ttlMs: Long, val critical: Boolean = false) {
    MOTORCYCLE_CONGESTION(900_000), ACCIDENT(7_200_000), ROADWORKS(86_400_000), OBSTACLE(7_200_000),
    CLOSED(3_600_000, true), REOPENED(3_600_000, true), DIRECTION(2_592_000_000, true), TRAFFIC_LIGHT(2_592_000_000)
}
enum class VerificationState { PENDING, IN_REVIEW, CONTRADICTORY, VALIDATED, EXPIRED }

/** A future issuer must verify independence. Different strings alone never establish it. */
data class LimitedContributor(val token: String, val segment: OsmRoadSegment, val validFromEpochMs: Long,
    val expiresAtEpochMs: Long, val independenceVerified: Boolean) {
    init { require(token.length in 8..128 && validFromEpochMs > 0 && expiresAtEpochMs > validFromEpochMs &&
        expiresAtEpochMs - validFromEpochMs <= 86_400_000) }
    fun valid(segment: OsmRoadSegment, epoch: Long) = this.segment == segment && epoch in validFromEpochMs until expiresAtEpochMs
}
data class CommunityAnswer(val segment: OsmRoadSegment, val question: RoadQuestion, val yes: Boolean,
    val contributor: LimitedContributor, val evidence: ContextValue<RoadEvidenceTier>) {
    fun fresh(epoch: Long, elapsed: Long) = contributor.valid(segment, epoch) && contributor.independenceVerified &&
        evidence.source == ContextSource.COMMUNITY_OBSERVATION && !evidence.isSimulated &&
        evidence.confidence >= .7f && evidence.freshness(elapsed) != Freshness.EXPIRED &&
        evidence.capturedAtEpochMs <= epoch && epoch - evidence.capturedAtEpochMs < minOf(question.ttlMs, evidence.ttlMs)
}
data class VerificationAssessment(val state: VerificationState, val yesCount: Int, val noCount: Int,
    val voluntaryRecheck: Boolean, val mayChangeRouting: Boolean = false)
internal fun assessCommunityAnswers(segment: OsmRoadSegment, question: RoadQuestion, answers: List<CommunityAnswer>,
    epoch: Long, elapsed: Long, independentReviewReference: String? = null, officialCorroboration: Boolean = false): VerificationAssessment {
    val matching = answers.filter { it.segment == segment && it.question == question }
    // Duplicate contributors count once; opposing answers from one token are not hidden by a majority.
    val fresh = matching.filter { it.fresh(epoch, elapsed) }
    val grouped = fresh.groupBy { it.contributor.token }
    val conflictingContributor = grouped.values.any { group -> group.map { it.yes }.distinct().size > 1 }
    val votes = grouped.values.map { it.maxBy { answer -> answer.evidence.capturedAtEpochMs } }
    val yes = votes.count { it.yes }; val no = votes.size - yes
    val state = when {
        fresh.isEmpty() -> if (matching.isEmpty()) VerificationState.PENDING else VerificationState.EXPIRED
        conflictingContributor || yes > 0 && no > 0 -> VerificationState.CONTRADICTORY
        votes.size >= 3 && !independentReviewReference.isNullOrBlank() && (!question.critical || officialCorroboration) -> VerificationState.VALIDATED
        else -> VerificationState.IN_REVIEW
    }
    // Even reviewed local fixtures NEVER influence the road engine in this delivery.
    return VerificationAssessment(state, yes, no, state in setOf(VerificationState.CONTRADICTORY, VerificationState.EXPIRED))
}

enum class StopExplanation { UNKNOWN, TRAFFIC_LIGHT, PARKED, VOLUNTARY, TRAFFIC }
enum class IncidentKind { ACCIDENT, ROADWORKS, OBSTACLE }
data class RoadIncidentObservation(val segment: OsmRoadSegment, val kind: IncidentKind,
    val evidence: ContextValue<RoadEvidenceTier>)
data class RoadAccessObservation(val segment: OsmRoadSegment, val closed: Boolean,
    val evidence: ContextValue<RoadEvidenceTier>)
enum class RoadDirection { BOTH, FROM_TO, TO_FROM }
data class RoadDirectionObservation(val segment: OsmRoadSegment, val direction: RoadDirection,
    val evidence: ContextValue<RoadEvidenceTier>)
data class TrafficSignalObservation(val segment: OsmRoadSegment, val exists: Boolean,
    val evidence: ContextValue<RoadEvidenceTier>)
/** Personal calibration is not a community baseline; a future caller must preserve this scope. */
data class LocalMotorcycleBaseline(val segment: OsmRoadSegment, val speedMps: Float,
    val authorizedHistory: Boolean, val evidence: ContextValue<RoadEvidenceTier>, val communityRepresentative: Boolean = false) {
    init { require(speedMps.isFinite() && speedMps >= 0 && !communityRepresentative) }
}
data class MotorcycleSpeedObservation(val segment: OsmRoadSegment, val contributor: LimitedContributor,
    val speedMetersPerSecond: Float, val stoppedForMs: Long, val accuracyMeters: Float,
    val explanation: StopExplanation, val evidence: ContextValue<RoadEvidenceTier>)
data class MotorcycleCongestionCandidate(val independentCount: Int, val candidate: Boolean,
    val confidence: Float, val confirmed: Boolean = false, val calibrationLocalOnly: Boolean = true)
internal fun congestionCandidate(segment: OsmRoadSegment, samples: List<MotorcycleSpeedObservation>, epoch: Long,
    elapsed: Long, habitualMotorcycleSpeed: LocalMotorcycleBaseline?): MotorcycleCongestionCandidate {
    val baseline = habitualMotorcycleSpeed?.takeIf { it.segment == segment && it.authorizedHistory &&
        it.evidence.freshness(elapsed) != Freshness.EXPIRED && !it.evidence.isSimulated && it.evidence.confidence >= .7f &&
        it.evidence.capturedAtEpochMs <= epoch && epoch - it.evidence.capturedAtEpochMs < it.evidence.ttlMs && it.speedMps >= 3f }
    val valid = samples.filter { it.segment == segment && it.contributor.valid(segment, epoch) &&
        it.contributor.independenceVerified && it.evidence.source == ContextSource.COMMUNITY_OBSERVATION &&
        it.evidence.freshness(elapsed) != Freshness.EXPIRED &&
        it.evidence.capturedAtEpochMs <= epoch && epoch - it.evidence.capturedAtEpochMs < 300_000 &&
        it.evidence.ageMs(elapsed) < 300_000 && !it.evidence.isSimulated && it.evidence.confidence >= .7f &&
        it.accuracyMeters.isFinite() && it.accuracyMeters in 0f..15f &&
        it.speedMetersPerSecond.isFinite() && it.speedMetersPerSecond in 0f..0.5f &&
        it.stoppedForMs in 90_000..300_000 && it.explanation in setOf(StopExplanation.UNKNOWN, StopExplanation.TRAFFIC)
    }.distinctBy { it.contributor.token }
    val candidate = valid.size >= 5 && baseline != null
    return MotorcycleCongestionCandidate(valid.size, candidate, if (candidate) minOf(.75f, valid.map { it.evidence.confidence }.average().toFloat()) else 0f)
}

data class VerifiedRoadIncident(val segment: OsmRoadSegment, val question: RoadQuestion,
    val tier: RoadEvidenceTier, val evidence: ContextValue<String>, val reviewReference: String)
/** Reserved adapter seam; nothing implements it or passes its output to Valhalla yet. */
interface VerifiedRoadIncidentProvider { suspend fun observations(segments: Set<OsmRoadSegment>): List<VerifiedRoadIncident> }

data class CoarseSharedPoint(val latitude: Double, val longitude: Double)
internal fun preparePrivateTrace(points: List<RoutePoint>, separateConsent: Boolean, isReplay: Boolean): List<CoarseSharedPoint> {
    if (!separateConsent || isReplay || points.size < 3) return emptyList()
    val distances = mutableListOf(0.0)
    points.zipWithNext().forEach { (a, b) -> distances.add(distances.last() + routePointDistance(a, b)) }
    val total = distances.last()
    if (total <= 600) return emptyList()
    return points.mapIndexedNotNull { i, point ->
        if (distances[i] < 300 || total - distances[i] < 300) return@mapIndexedNotNull null
        val coarse = RoutePoint(kotlin.math.round(point.latitude * 1000) / 1000, kotlin.math.round(point.longitude * 1000) / 1000)
        if (routePointDistance(points.first(), coarse) < 300 || routePointDistance(points.last(), coarse) < 300) null
        else CoarseSharedPoint(coarse.latitude, coarse.longitude)
    }.distinct()
}

enum class CommunityQuestionMoment { BEFORE_TRIP, AFTER_TRIP, PARKED, RIDING, UNKNOWN }
internal fun mayShowCommunityQuestion(moment: CommunityQuestionMoment, voluntary: Boolean) = voluntary &&
    moment in setOf(CommunityQuestionMoment.BEFORE_TRIP, CommunityQuestionMoment.AFTER_TRIP, CommunityQuestionMoment.PARKED)
