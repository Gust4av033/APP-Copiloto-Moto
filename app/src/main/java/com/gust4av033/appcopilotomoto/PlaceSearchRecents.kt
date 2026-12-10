package com.gust4av033.appcopilotomoto

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Destinos usados desde el buscador propio. Se guardan solo en este teléfono,
 * sin texto de consultas, sin GPS y sin salir a la red. Máximo [MAX] entradas.
 */
internal object PlaceSearchRecents {
    private const val PREFS = "place_search_recents"
    private const val KEY = "items_v1"
    private const val MAX = 5

    fun list(context: Context): List<TargetDestination> = runCatching {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyList()
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val label = item.optString("label").trim()
                val latitude = item.optDouble("lat", Double.NaN)
                val longitude = item.optDouble("lon", Double.NaN)
                if (label.isEmpty() || label.length > 160 || !latitude.isFinite() || !longitude.isFinite()) continue
                runCatching { add(TargetDestination(label, latitude, longitude)) }
            }
        }
    }.getOrDefault(emptyList())

    fun record(context: Context, target: TargetDestination): List<TargetDestination> {
        val next = (listOf(target) + list(context).filterNot {
            it.label.equals(target.label, ignoreCase = true) &&
                kotlin.math.abs(it.latitude - target.latitude) < 1e-6 &&
                kotlin.math.abs(it.longitude - target.longitude) < 1e-6
        }).take(MAX)
        save(context, next)
        return next
    }

    fun clear(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY).apply()
    }

    private fun save(context: Context, targets: List<TargetDestination>) {
        val array = JSONArray()
        targets.forEach { target ->
            array.put(JSONObject().put("label", target.label).put("lat", target.latitude).put("lon", target.longitude))
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, array.toString()).apply()
    }
}
