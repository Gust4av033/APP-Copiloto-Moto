package com.gust4av033.appcopilotomoto

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import android.os.SystemClock
import kotlinx.coroutines.runBlocking

/** JNI and bundled graph check. The endpoints are public landmarks, not a trip or GPS replay. */
object LocalRoadEngineSmoke {
    @JvmStatic
    fun run(instrumentation: Instrumentation) {
        val result = Bundle()
        try {
            val request = RoadRouteRequest(
                sessionId = "android-local-engine-probe",
                origin = RoutePoint(13.70077, -89.2243),
                destination = TargetDestination("Punto público de prueba", 13.69818, -89.19228),
                departureEpochMs = System.currentTimeMillis(),
                requestedAtElapsedMs = SystemClock.elapsedRealtime()
            )
            val plan = runBlocking {
                LocalValhallaRoadRouteEngine(instrumentation.targetContext).plan(request).getOrThrow()
            }
            check(plan.engineId == LocalValhallaRoadRouteEngine.ENGINE_ID)
            check(plan.mapVersion == BundledRoadGraph.MAP_VERSION)
            check(plan.distanceMeters == 3474 && plan.maneuvers.size == 4 && plan.shape.size >= 2)
            result.putString("stream", "Local Valhalla produced the expected 3474 m route and 4 maneuvers.\n")
            instrumentation.finish(Activity.RESULT_OK, result)
        } catch (failure: Exception) {
            result.putString("stream", "Local Valhalla route probe failed: ${failure.javaClass.simpleName}: ${failure.message}\n")
            instrumentation.finish(Activity.RESULT_CANCELED, result)
        }
    }
}
