package com.gust4av033.appcopilotomoto

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.*

enum class RoadRouteFailure { CONFIGURATION, CONSENT, GPS_OR_DESTINATION, STOP_REQUIRED, COVERAGE, NETWORK, INVALID_RESPONSE, EXPIRED, LOCAL_ENGINE }
class RoadRouteException(val reason: RoadRouteFailure) : IOException(reason.name)

/** Operator-supplied graph revision, never the revision of the display tiles. No default server. */
data class ValhallaConfiguration(val endpoint: String, val mapVersion: String, val motorcycleBetaAccepted: Boolean) {
    fun routeUrl(): HttpUrl? = endpoint.toHttpUrlOrNull()?.takeIf {
        it.scheme == "https" && it.username.isEmpty() && it.password.isEmpty() &&
            it.query == null && it.fragment == null && it.encodedPath == "/" &&
            it.host !in setOf("valhalla1.openstreetmap.de", "valhalla.openstreetmap.de", "valhalla.mapzen.com") &&
            mapVersion.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,79}")) && motorcycleBetaAccepted
    }?.newBuilder()?.addPathSegment("route")?.build()
}

/** Dedicated client: no cache, redirects, retries, coordinates in URL, or request logging. */
class ValhallaRoadRouteEngine(
    private val config: ValhallaConfiguration,
    private val authorized: () -> Boolean,
    private val epoch: () -> Long = System::currentTimeMillis,
    private val elapsed: () -> Long = android.os.SystemClock::elapsedRealtime,
    private val calls: Call.Factory = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS).callTimeout(20, TimeUnit.SECONDS).build()
) : RoadRouteEngine {
    override val id = "valhalla-motorcycle-beta"
    override suspend fun plan(request: RoadRouteRequest): Result<RoadRoutePlan> = try {
        val url = config.routeUrl() ?: throw RoadRouteException(RoadRouteFailure.CONFIGURATION)
        if (!authorized()) throw RoadRouteException(RoadRouteFailure.CONSENT)
        require(request.sessionId.isNotBlank() && request.requestedAtElapsedMs > 0 && request.departureEpochMs > 0)
        val call = calls.newCall(Request.Builder().url(url).header("Cache-Control", "no-store")
            .post(payload(request).toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build())
        val raw = suspendCancellableCoroutine<String> { continuation ->
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(RoadRouteException(RoadRouteFailure.NETWORK))
                }
                override fun onResponse(call: Call, response: Response) {
                    try {
                        val body = response.use {
                            if (!authorized()) throw RoadRouteException(RoadRouteFailure.CONSENT)
                            if (!it.isSuccessful && it.code !in setOf(400, 404)) throw RoadRouteException(RoadRouteFailure.NETWORK)
                            val source = it.body?.source() ?: throw RoadRouteException(RoadRouteFailure.INVALID_RESPONSE)
                            if (source.request(MAX_RESPONSE_BYTES + 1)) throw RoadRouteException(RoadRouteFailure.INVALID_RESPONSE)
                            source.readUtf8().also { raw ->
                                if (!it.isSuccessful) {
                                    val code = runCatching { JSONObject(raw).getInt("error_code") }.getOrNull()
                                    throw RoadRouteException(if (code in setOf(170, 171, 441, 442)) RoadRouteFailure.COVERAGE else RoadRouteFailure.INVALID_RESPONSE)
                                }
                            }
                        }
                        if (continuation.isActive) continuation.resume(body)
                    } catch (e: Exception) {
                        if (continuation.isActive) continuation.resumeWithException(e)
                    }
                }
            })
        }
        if (!authorized()) throw RoadRouteException(RoadRouteFailure.CONSENT)
        Result.success(parse(raw, request, config.mapVersion, epoch(), elapsed()))
    } catch (e: CancellationException) { throw e }
      catch (e: RoadRouteException) { Result.failure(e) }
      catch (_: Exception) { Result.failure(RoadRouteException(RoadRouteFailure.INVALID_RESPONSE)) }

    companion object {
        private const val MAX_RESPONSE_BYTES = 2_000_000L
        const val TTL_MS = 300_000L
        internal fun payload(request: RoadRouteRequest) = JSONObject()
            .put("locations", JSONArray().put(JSONObject().put("lat", request.origin.latitude).put("lon", request.origin.longitude).put("type", "break"))
                .put(JSONObject().put("lat", request.destination.latitude).put("lon", request.destination.longitude).put("type", "break")))
            .put("costing", "motorcycle").put("units", "kilometers").put("language", "es-ES")
            .put("shape_format", "polyline6").put("directions_type", "instructions")

        internal fun parse(raw: String, request: RoadRouteRequest, mapVersion: String, epoch: Long, elapsed: Long): RoadRoutePlan {
            require(raw.length <= MAX_RESPONSE_BYTES)
            val root = JSONObject(raw)
            if (root.has("error_code")) throw RoadRouteException(if (root.getInt("error_code") in setOf(170, 171, 441, 442))
                RoadRouteFailure.COVERAGE else RoadRouteFailure.INVALID_RESPONSE)
            val trip = root.getJSONObject("trip")
            fun integer(obj: JSONObject, key: String): Int {
                val value = (obj.get(key) as? Number)?.toDouble() ?: error("integer")
                require(value.isFinite() && value in 0.0..Int.MAX_VALUE.toDouble() && value == floor(value))
                return value.toInt()
            }
            require(integer(trip, "status") == 0)
            val scale = when (trip.getString("units")) { "kilometers" -> 1000.0; "miles" -> 1609.344; else -> error("units") }
            fun number(obj: JSONObject, key: String, max: Double): Double = ((obj.get(key) as? Number)?.toDouble()
                ?: error("number")).also { require(it.isFinite() && it in 0.0..max) }
            val summary = trip.getJSONObject("summary")
            val meters = number(summary, "length", 20_000_000 / scale) * scale
            val seconds = number(summary, "time", 30.0 * 86_400)
            require(meters >= 1 && seconds >= 1)
            val legs = trip.getJSONArray("legs")
            // This adapter sends exactly two break locations; extra legs are not silently accepted.
            require(legs.length() == 1)
            val leg = legs.getJSONObject(0)
            val legSummary = leg.getJSONObject("summary")
            require(abs(number(legSummary, "length", 20_000_000 / scale) * scale - meters) <= 2)
            require(abs(number(legSummary, "time", 30.0 * 86_400) - seconds) <= 1)
            val shape = decodePolyline6(leg.getString("shape"))
            require(shape.size >= 2 && shape.size <= 100_000 && shape.distinct().size >= 2)
            require(routePointDistance(shape.first(), request.origin) <= 250)
            require(routePointDistance(shape.last(), RoutePoint(request.destination.latitude, request.destination.longitude)) <= 250)
            val geometricDistance = shape.zipWithNext().sumOf { (a, b) -> routePointDistance(a, b) }
            require(geometricDistance > 0 && abs(geometricDistance - meters) <= max(100.0, meters * .25))
            val maneuvers = leg.getJSONArray("maneuvers")
            require(maneuvers.length() in 2..10_000)
            var distance = 0.0
            var duration = 0.0
            var lastEnd = 0
            val steps = (0 until maneuvers.length()).map { index ->
                val item = maneuvers.getJSONObject(index)
                require(item.getString("travel_mode") == "drive" && item.getString("travel_type") == "motorcycle")
                val begin = integer(item, "begin_shape_index")
                val end = integer(item, "end_shape_index")
                require(begin == lastEnd && end in begin until shape.size)
                val type = integer(item, "type")
                require(type in 0..43)
                if (index == 0) require(type in 1..3 && begin == 0)
                if (index == maneuvers.length() - 1) require(type in 4..6 && end == shape.lastIndex)
                val instruction = item.getString("instruction")
                require(instruction.isNotBlank() && instruction.length <= 2000)
                val length = number(item, "length", 20_000_000 / scale) * scale
                val time = number(item, "time", 30.0 * 86_400)
                RoadRouteManeuver(instruction, shape[begin], distance.roundToInt().coerceAtMost(meters.roundToInt()),
                    type, begin, end, length.roundToInt(), time.roundToInt()).also {
                    distance += length; duration += time; lastEnd = end
                }
            }
            require(abs(distance - meters) <= max(5.0, maneuvers.length() * scale * .002))
            require(abs(duration - seconds) <= max(2.0, maneuvers.length().toDouble()))
            return RoadRoutePlan(request.sessionId, request.destination, "valhalla-motorcycle-beta", mapVersion,
                shape, meters.roundToInt(), seconds.roundToInt(), steps, epoch, elapsed, .7f, TTL_MS)
        }

        internal fun decodePolyline6(encoded: String): List<RoutePoint> {
            require(encoded.length in 4..1_200_000)
            var offset = 0
            fun component(): Long {
                var value = 0L
                var shift = 0
                while (true) {
                    require(offset < encoded.length && shift <= 30)
                    val part = encoded[offset++].code - 63
                    require(part in 0..63)
                    value = value or ((part and 31).toLong() shl shift)
                    if (part < 32) break
                    shift += 5
                }
                return if (value and 1L != 0L) (value shr 1).inv() else value shr 1
            }
            var lat = 0L; var lon = 0L
            return buildList {
                while (offset < encoded.length) {
                    require(size < 100_000)
                    lat += component(); lon += component()
                    add(RoutePoint(lat / 1e6, lon / 1e6))
                }
            }
        }
    }
}

internal fun routePointDistance(a: RoutePoint, b: RoutePoint): Double {
    val lat = Math.toRadians(b.latitude - a.latitude)
    val lon = Math.toRadians(b.longitude - a.longitude)
    val h = sin(lat / 2).pow(2) + cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * sin(lon / 2).pow(2)
    return 12_742_000 * asin(sqrt(h.coerceIn(0.0, 1.0)))
}
