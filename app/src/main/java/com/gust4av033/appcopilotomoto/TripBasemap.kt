package com.gust4av033.appcopilotomoto

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject

enum class TripBasemap { NORMAL, SATELLITE, HYBRID }

/** Preparation only. No imagery provider/network permission is shipped or enabled. */
internal data class AuthorizedImagery(val tileTemplate: String, val attribution: String,
    val licenseReference: String, val coverageEvidence: String, val imageryDate: String,
    val maxZoom: Int, val metersPerPixel: Double) {
    fun valid(): Boolean {
        val url = tileTemplate.replace("{z}", "0").replace("{x}", "0").replace("{y}", "0").toHttpUrlOrNull()
        return url != null && url.scheme == "https" && url.username.isEmpty() && url.password.isEmpty() &&
            url.query == null && url.fragment == null && listOf("{z}", "{x}", "{y}").all(tileTemplate::contains) &&
            attribution.isNotBlank() && licenseReference.isNotBlank() && coverageEvidence.isNotBlank() &&
            imageryDate.isNotBlank() && maxZoom in 0..22 && metersPerPixel.isFinite() && metersPerPixel > 0
    }
}

internal object TripBasemapPreparation {
    // Enabling requires a reviewed provider, consent and network allowlist, not just a style URL.
    fun available(mode: TripBasemap) = mode == TripBasemap.NORMAL
    fun preparedStyle(normal: String, mode: TripBasemap, imagery: AuthorizedImagery?): String {
        if (mode == TripBasemap.NORMAL || imagery?.valid() != true) return normal
        val style = JSONObject(normal)
        style.getJSONObject("sources").put("authorized-imagery", JSONObject().put("type", "raster")
            .put("tiles", JSONArray().put(imagery.tileTemplate)).put("tileSize", 256)
            .put("maxzoom", imagery.maxZoom).put("attribution", imagery.attribution))
        val layers = JSONArray().put(JSONObject().put("id", "authorized-imagery").put("type", "raster").put("source", "authorized-imagery"))
        val original = style.getJSONArray("layers")
        for (i in 0 until original.length()) {
            val layer = original.getJSONObject(i)
            val source = layer.optString("source")
            val appOverlay = source in setOf("trip-recorded-route", "app-planned-road-route", "trip-observed-fix", "trip-motorcycle-3d")
            val streetLabel = mode == TripBasemap.HYBRID && layer.optString("id").startsWith("highway-name-") && layer.optString("type") == "symbol"
            if (appOverlay || streetLabel) layers.put(layer)
        }
        // Camera and observation state live outside styles; keep overlay sources and their data intact.
        return style.put("layers", layers).toString()
    }
}
