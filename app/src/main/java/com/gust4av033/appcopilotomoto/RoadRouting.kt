package com.gust4av033.appcopilotomoto

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.*

enum class RoadRouteStatus { IDLE, CALCULATING, READY, ERROR }
data class RoadRoutingState(val status: RoadRouteStatus = RoadRouteStatus.IDLE,
    val plan: RoadRoutePlan? = null, val failure: RoadRouteFailure? = null) {
    fun validPlan(now: Long): RoadRoutePlan? = plan?.takeIf {
        status == RoadRouteStatus.READY && !it.isSimulated && it.observation().freshness(now) != Freshness.EXPIRED
    }

    /** Milisegundos de vigencia restantes; null si no hay una ruta calculada que mostrar. */
    fun remainingMs(now: Long): Long? = plan?.takeIf { status == RoadRouteStatus.READY && !it.isSimulated }
        ?.observation()?.let { (it.ttlMs - it.ageMs(now)).coerceAtLeast(0L) }

    /** La ruta existió y su vigencia terminó: se distingue de cancelar o no haber calculado. */
    fun expired(now: Long): Boolean = status == RoadRouteStatus.READY && plan != null &&
        !plan.isSimulated && validPlan(now) == null
}

/** One operation including its lifetime. Cancellation also rejects non-cooperative late results. */
internal class RoadRouteCoordinator(private val scope: CoroutineScope, private val publish: (RoadRoutingState) -> Unit) {
    private var generation = 0L
    private var job: Job? = null
    fun cancel() { generation++; job?.cancel(); job = null; publish(RoadRoutingState()) }
    fun fail(reason: RoadRouteFailure) { cancel(); publish(RoadRoutingState(RoadRouteStatus.ERROR, failure = reason)) }
    fun calculate(request: RoadRouteRequest, engine: RoadRouteEngine, current: () -> Boolean,
        elapsed: () -> Long) {
        cancel()
        val token = generation
        publish(RoadRoutingState(RoadRouteStatus.CALCULATING))
        job = scope.launch {
            val result = engine.plan(request)
            if (token != generation || !current()) return@launch
            result.fold(onSuccess = { plan ->
                if (plan.sessionId != request.sessionId || plan.destination != request.destination || plan.isSimulated ||
                    plan.observation().freshness(elapsed()) == Freshness.EXPIRED) {
                    publish(RoadRoutingState(RoadRouteStatus.ERROR, failure = RoadRouteFailure.INVALID_RESPONSE))
                } else publish(RoadRoutingState(RoadRouteStatus.READY, plan))
            }, onFailure = { error -> publish(RoadRoutingState(RoadRouteStatus.ERROR,
                failure = (error as? RoadRouteException)?.reason ?: RoadRouteFailure.NETWORK)) })
        }
    }
}

internal class RoadRoutingPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("road_routing", Context.MODE_PRIVATE)
    fun configuration() = ValhallaConfiguration(prefs.getString("endpoint", "").orEmpty(),
        prefs.getString("graph_revision", "").orEmpty(), prefs.getBoolean("motorcycle_beta", false))
    fun consented() = prefs.getBoolean("remote_coordinates_consent_v1", false)
    fun save(config: ValhallaConfiguration, consent: Boolean) {
        require(!consent || config.routeUrl() != null)
        RoadRoutingRuntime.cancel()
        prefs.edit().putString("endpoint", config.endpoint.trim()).putString("graph_revision", config.mapVersion.trim())
            .putBoolean("motorcycle_beta", config.motorcycleBetaAccepted)
            .putBoolean("remote_coordinates_consent_v1", consent).apply()
    }
}

/** Manual edits require a recent, accurate speed observation during an active session. */
internal fun roadRouteManualAllowed(active: Boolean, snapshot: TripContextSnapshot, now: Long): Boolean {
    if (!active) return true
    val observed = snapshot.location ?: return false
    if (observed.source != ContextSource.ANDROID_GPS || observed.isSimulated || observed.freshness(now) == Freshness.EXPIRED) return false
    val fix = observed.value
    return fix.usableForTripContext(now) && (fix.horizontalAccuracyMeters ?: Float.POSITIVE_INFINITY) <= 25f &&
        fix.speedMetersPerSec?.let { it.isFinite() && it in 0f..0.5f } == true &&
        fix.speedAccuracyMetersPerSec?.let { it.isFinite() && it in 0f..1f } == true
}

/** No microphone, focus, GPS collection or foreground-app changes. Called only by explicit UI events. */
internal object RoadRoutingRuntime {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val coordinator = RoadRouteCoordinator(scope) { TripNavigationState.routing(it) }
    private var lifetime: Job? = null
    fun cancel() { lifetime?.cancel(); lifetime = null; coordinator.cancel() }
    fun calculate(context: Context) {
        cancel()
        val app = context.applicationContext
        val prefs = RoadRoutingPreferences(app)
        val config = prefs.configuration()
        val remote = prefs.consented()
        if (remote && config.routeUrl() == null) { coordinator.fail(RoadRouteFailure.CONFIGURATION); return }
        if (!remote && !BundledRoadGraph.available(app)) { coordinator.fail(RoadRouteFailure.LOCAL_ENGINE); return }
        val now = SystemClock.elapsedRealtime()
        val trip = TripNavigationState.context
        val snapshot = TripContextCollector.routeCardSnapshot(app, nowElapsed = now)
        if (!roadRouteManualAllowed(trip.sessionId != null, snapshot, now)) { coordinator.fail(RoadRouteFailure.STOP_REQUIRED); return }
        val request = roadRouteRequest(trip, snapshot, now, System.currentTimeMillis())
        if (!TripLocationAccess.available(app) || request == null) { coordinator.fail(RoadRouteFailure.GPS_OR_DESTINATION); return }
        fun current(): Boolean {
            val live = TripNavigationState.context
            return live.sessionId == trip.sessionId && live.ownDestination == trip.ownDestination &&
                live.ownDestinationSetAtElapsedMs == trip.ownDestinationSetAtElapsedMs &&
                TripLocationAccess.available(app) && prefs.consented() == remote &&
                (!remote || prefs.configuration() == config)
        }
        val engine = if (remote) ValhallaRoadRouteEngine(config, ::current) else LocalValhallaRoadRouteEngine(app)
        coordinator.calculate(request, engine, ::current, SystemClock::elapsedRealtime)
        lifetime = scope.launch {
            while (isActive) {
                if (!current()) { coordinator.cancel(); break }
                val state = TripNavigationState.context.roadRouting
                if (state.status == RoadRouteStatus.CALCULATING && roadRouteRequest(trip,
                        TripContextCollector.routeCardSnapshot(app), SystemClock.elapsedRealtime(), System.currentTimeMillis()) == null) {
                    coordinator.fail(RoadRouteFailure.GPS_OR_DESTINATION); break
                }
                if (state.status == RoadRouteStatus.READY && state.validPlan(SystemClock.elapsedRealtime()) == null) {
                    coordinator.fail(RoadRouteFailure.EXPIRED); break
                }
                if (state.status == RoadRouteStatus.ERROR) break
                delay(250)
            }
        }
    }
}

fun RoadRoutingState.messageResource(now: Long): Int = when {
    status == RoadRouteStatus.CALCULATING -> R.string.road_route_calculating
    validPlan(now) != null -> R.string.road_route_ready
    status == RoadRouteStatus.READY || failure == RoadRouteFailure.EXPIRED -> R.string.road_route_expired
    failure == RoadRouteFailure.COVERAGE -> R.string.road_route_coverage
    failure == RoadRouteFailure.NETWORK -> R.string.road_route_network
    failure == RoadRouteFailure.LOCAL_ENGINE -> R.string.road_route_local_error
    failure == RoadRouteFailure.INVALID_RESPONSE -> R.string.road_route_invalid
    failure == RoadRouteFailure.STOP_REQUIRED -> R.string.road_route_stop_required
    failure == RoadRouteFailure.GPS_OR_DESTINATION -> R.string.road_route_requirements
    failure == RoadRouteFailure.CONSENT -> R.string.road_route_consent_required
    else -> R.string.road_route_unconfigured
}
