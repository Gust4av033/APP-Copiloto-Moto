package com.gust4av033.appcopilotomoto

import org.junit.Assert.*
import org.junit.Test

/** In-memory fixtures only; does not claim actual independent riders or community evidence. */
class CommunityRoadContractsTest {
    private val segment = OsmRoadSegment(1, 2, 3, "fixture-osm-v1")
    private fun rider(id: Int) = LimitedContributor("fixture-$id", segment, 10_000, 90_000, true)
    private fun evidence() = ContextValue(RoadEvidenceTier.COMMUNITY_PROVISIONAL, ContextSource.COMMUNITY_OBSERVATION, 10_000, 1_000, .8f, 60_000)
    private fun vote(id: Int, yes: Boolean = true) = CommunityAnswer(segment, RoadQuestion.DIRECTION, yes, rider(id), evidence())
    @Test fun oneVoteAndDuplicatesNeverValidateCriticalChanges() {
        val repeated = List(8) { vote(1) }
        val result = assessCommunityAnswers(segment, RoadQuestion.DIRECTION, repeated, 12_000, 3_000, "review", true)
        assertEquals(1, result.yesCount); assertEquals(VerificationState.IN_REVIEW, result.state)
        assertFalse(result.mayChangeRouting)
    }
    @Test fun contradictoryExpiredAndUnreviewedReportsRequestVoluntaryReview() {
        val conflicting = assessCommunityAnswers(segment, RoadQuestion.DIRECTION, listOf(vote(1), vote(2, false)), 12_000, 3_000)
        assertEquals(VerificationState.CONTRADICTORY, conflicting.state); assertTrue(conflicting.voluntaryRecheck)
        val sameToken = assessCommunityAnswers(segment, RoadQuestion.DIRECTION, listOf(vote(1), vote(1, false)), 12_000, 3_000)
        assertEquals(VerificationState.CONTRADICTORY, sameToken.state)
        val expired = assessCommunityAnswers(segment, RoadQuestion.DIRECTION, listOf(vote(1)), 80_000, 71_000)
        assertEquals(VerificationState.EXPIRED, expired.state); assertTrue(expired.voluntaryRecheck)
        val votes = (1..5).map { vote(it) }
        assertEquals(VerificationState.IN_REVIEW, assessCommunityAnswers(segment, RoadQuestion.DIRECTION, votes, 12_000, 3_000).state)
        assertEquals(VerificationState.IN_REVIEW, assessCommunityAnswers(segment, RoadQuestion.DIRECTION, votes, 12_000, 3_000, "review").state)
        val reviewed = assessCommunityAnswers(segment, RoadQuestion.DIRECTION, votes, 12_000, 3_000, "review", true)
        assertEquals(VerificationState.VALIDATED, reviewed.state); assertFalse(reviewed.mayChangeRouting)
        assertTrue(RoadQuestion.ACCIDENT.ttlMs < RoadQuestion.DIRECTION.ttlMs)
    }
    @Test fun fiveStoppedMotorcyclesAreOnlyACandidateWithIndependentRecentAccurateEvidence() {
        val observations = (1..5).map { MotorcycleSpeedObservation(segment, rider(it), 0f, 120_000, 4f, StopExplanation.UNKNOWN, evidence()) }
        val history = LocalMotorcycleBaseline(segment, 6f, true, evidence())
        fun assess(samples: List<MotorcycleSpeedObservation>, baseline: LocalMotorcycleBaseline? = history) = congestionCandidate(segment, samples, 12_000, 3_000, baseline)
        assertTrue(assess(observations).candidate); assertFalse(assess(observations).confirmed)
        assertFalse(assess(observations.take(4)).candidate)
        assertFalse(assess(List(8) { observations.first() }).candidate)
        assertFalse(assess(observations, null).candidate)
        for (reason in listOf(StopExplanation.TRAFFIC_LIGHT, StopExplanation.PARKED, StopExplanation.VOLUNTARY))
            assertFalse(assess(observations.map { it.copy(explanation = reason) }).candidate)
        assertFalse(assess(observations.map { it.copy(accuracyMeters = 30f) }).candidate)
        assertFalse(assess(observations.map { it.copy(stoppedForMs = 5_000) }).candidate)
        assertFalse(assess(observations.map { it.copy(contributor = it.contributor.copy(independenceVerified = false)) }).candidate)
        assertFalse(congestionCandidate(segment, observations, 80_000, 71_000, history).candidate)
        assertFalse(assess(observations, history.copy(authorizedHistory = false)).candidate)
        assertTrue(assess(observations).calibrationLocalOnly)
    }
    @Test fun privacyRequiresSeparateConsentTrimsBothEndsAndRejectsReplay() {
        val points = (0..20).map { RoutePoint(13.7 + it * .001, -89.2) }
        assertTrue(preparePrivateTrace(points, false, false).isEmpty())
        assertTrue(preparePrivateTrace(points, true, true).isEmpty())
        assertTrue(preparePrivateTrace(points.take(5), true, false).isEmpty())
        val shared = preparePrivateTrace(points, true, false)
        assertTrue(shared.isNotEmpty())
        shared.forEach {
            val point = RoutePoint(it.latitude, it.longitude)
            assertTrue(routePointDistance(point, points.first()) >= 300)
            assertTrue(routePointDistance(point, points.last()) >= 300)
        }
        assertFalse(mayShowCommunityQuestion(CommunityQuestionMoment.RIDING, true))
        assertFalse(mayShowCommunityQuestion(CommunityQuestionMoment.PARKED, false))
        assertFalse(mayShowCommunityQuestion(CommunityQuestionMoment.UNKNOWN, true))
        assertTrue(mayShowCommunityQuestion(CommunityQuestionMoment.PARKED, true))
    }
}
