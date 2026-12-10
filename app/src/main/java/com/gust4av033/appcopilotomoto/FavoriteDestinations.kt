package com.gust4av033.appcopilotomoto

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Favoritos del buscador propio. Viven solo en este teléfono, no salen a la red
 * y no se confunden con los favoritos Casa/Trabajo del navegador externo.
 */
internal object FavoriteDestinations {
    private const val PREFS = "place_search_favorites"
    private const val KEY = "items_v1"
    private const val MAX = 16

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
    }.getOrDefault(emptyList()).take(MAX)

    fun contains(targets: List<TargetDestination>, target: TargetDestination): Boolean =
        targets.any { same(it, target) }

    /** Devuelve la lista resultante; guardar dos veces el mismo punto lo quita. */
    fun toggle(context: Context, target: TargetDestination): List<TargetDestination> {
        val current = list(context)
        val next = if (contains(current, target)) current.filterNot { same(it, target) }
        else (listOf(target) + current).take(MAX)
        save(context, next)
        return next
    }

    fun forget(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY).apply()
    }

    private fun same(a: TargetDestination, b: TargetDestination): Boolean =
        a.label.equals(b.label, ignoreCase = true) &&
            kotlin.math.abs(a.latitude - b.latitude) < 1e-6 &&
            kotlin.math.abs(a.longitude - b.longitude) < 1e-6

    private fun save(context: Context, targets: List<TargetDestination>) {
        val array = JSONArray()
        targets.forEach { target ->
            array.put(JSONObject().put("label", target.label)
                .put("lat", target.latitude).put("lon", target.longitude))
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, array.toString()).apply()
    }
}
