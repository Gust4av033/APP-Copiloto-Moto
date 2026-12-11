package com.gust4av033.appcopilotomoto

import org.json.JSONObject

/** Stable IDs belong to a model, never to the currently selected illustration or list position. */
internal data class MotorcyclePaintPart(
    val id: String,
    val labelRes: Int,
    val layers: Set<String>,
    val hitLayers: Set<String> = layers
)

internal fun encodeModelPaints(paints: Map<String, Map<String, Long>>): String =
    JSONObject().apply {
        paints.forEach { (model, parts) -> put(model, JSONObject(parts)) }
    }.toString()

internal fun decodeModelPaints(value: String?): Map<String, Map<String, Long>> {
    if (value.isNullOrBlank()) return emptyMap()
    val json = JSONObject(value)
    return buildMap {
        json.keys().forEach { key ->
            val model = MotorcycleCatalog.canonicalId(key) ?: key
            val parts = json.getJSONObject(key)
            put(model, get(model).orEmpty() + parts.keys().asSequence().associateWith { parts.getLong(it) })
        }
    }
}

internal fun MotorcycleAppearance.partColor(model: String, part: String): Long? =
    modelPaints[MotorcycleCatalog.canonicalId(model)]?.get(part)

internal fun MotorcycleAppearance.withPartColor(model: String, part: String, argb: Long?): MotorcycleAppearance {
    require(argb == null || argb in 0xFF000000L..0xFFFFFFFFL)
    val id = requireNotNull(MotorcycleCatalog.canonicalId(model))
    val parts = modelPaints[id].orEmpty().toMutableMap().apply {
        if (argb == null) remove(part) else put(part, argb)
    }
    return copy(modelPaints = modelPaints.toMutableMap().apply {
        if (parts.isEmpty()) remove(id) else put(id, parts.toMap())
    })
}

/** Immutable local draft. No repository access until the host receives Save. */
internal data class MotorcyclePaintDraft(
    val initial: MotorcycleAppearance,
    val selectedId: String,
    val history: List<MotorcycleAppearance> = emptyList()
) {
    val appearance: MotorcycleAppearance get() = history.lastOrNull() ?: initial
    val canUndo: Boolean get() = history.isNotEmpty()
    fun select(id: String, parts: List<MotorcyclePaintPart>): MotorcyclePaintDraft =
        if (parts.any { it.id == id }) copy(selectedId = id) else this

    fun change(value: MotorcycleAppearance): MotorcyclePaintDraft =
        if (value == appearance) this else copy(history = history + value)

    fun paint(model: String, argb: Long) = change(appearance.withPartColor(model, selectedId, argb))
    // Restore the color at editor entry, including absence of an override (legacy fallback).
    fun restore(model: String) = change(appearance.withPartColor(model, selectedId, initial.partColor(model, selectedId)))
    fun undo() = if (canUndo) copy(history = history.dropLast(1)) else this
}

/** Saveable UI state, also preserves undo across activity recreation. Not a database format. */
internal fun MotorcycleAppearance.encodePaintDraft(): String = JSONObject().apply {
    put("style", style.name); put("body", body.name); put("accent", accent.name)
    put("photo", usePhoto); put("parts", JSONObject(encodeModelPaints(modelPaints)))
}.toString()

internal fun decodePaintDraft(value: String): MotorcycleAppearance = JSONObject(value).let {
    MotorcycleAppearance(MotorcycleStyle.valueOf(it.getString("style")),
        MotorcyclePaint.valueOf(it.getString("body")), MotorcyclePaint.valueOf(it.getString("accent")),
        it.getBoolean("photo"), decodeModelPaints(it.getJSONObject("parts").toString()))
}
