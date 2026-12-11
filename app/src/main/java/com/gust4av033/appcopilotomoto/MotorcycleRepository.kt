package com.gust4av033.appcopilotomoto

import android.content.ContentValues
import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID
import org.json.JSONObject

enum class MotorcycleStyle { COMMUTER, SPORT, NAKED, SCOOTER, DUAL_SPORT }
enum class MotorcyclePaint { BLUE, CYAN, RED, SILVER, BLACK }

/** Stable local choices; missing or future values fall back without losing the rider's profile. */
data class MotorcycleAppearance(
    val style: MotorcycleStyle = MotorcycleStyle.COMMUTER,
    val body: MotorcyclePaint = MotorcyclePaint.BLUE,
    val accent: MotorcyclePaint = MotorcyclePaint.CYAN,
    val usePhoto: Boolean = false,
    /** Opaque ARGB by canonical model ID and stable piece ID. Legacy body/accent remain the fallback. */
    val modelPaints: Map<String, Map<String, Long>> = emptyMap()
)

private inline fun <reified T : Enum<T>> storedChoice(value: String?, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == value } ?: fallback

data class MotorcycleProfile(
    val name: String,
    val model: String,
    val odometerMeters: Long?,
    val photoName: String?,
    val catalogId: String? = null,
    val specificationOverrides: Map<String, String> = emptyMap(),
    val year: String? = null,
    val variant: String? = null,
    val realColor: String? = null,
    val plate: String? = null,
    val appearance: MotorcycleAppearance = MotorcycleAppearance()
)
data class MotorcycleDraft(
    val name: String,
    val model: String,
    val odometerKm: String,
    val catalogId: String? = null,
    val specificationOverrides: Map<String, String> = emptyMap(),
    val year: String = "",
    val variant: String = "",
    val realColor: String = "",
    val plate: String = "",
    val appearance: MotorcycleAppearance = MotorcycleAppearance(),
    /** Temporary picker grant; imported by the existing worker, never written to the database. */
    val photoUri: String? = null
)
data class MaintenanceRecord(
    val id: String, val title: String, val date: LocalDate, val odometerMeters: Long?,
    val notes: String, val nextDate: LocalDate?, val nextOdometerMeters: Long?
) {
    fun isDue(today: LocalDate, manualOdometerMeters: Long?): Boolean =
        nextDate?.let { !today.isBefore(it) } == true ||
            (nextOdometerMeters != null && manualOdometerMeters != null && manualOdometerMeters >= nextOdometerMeters)
}
data class MaintenanceDraft(
    val id: String? = null, val title: String, val date: String, val odometerKm: String,
    val notes: String, val nextDate: String, val nextOdometerKm: String
)
data class MotorcycleData(val profile: MotorcycleProfile? = null, val maintenance: List<MaintenanceRecord> = emptyList())

/** Kilometres entered by the rider, never derived from a GPS trip. No grouping separators. */
fun parseManualKilometers(value: String): Long? {
    val text = value.trim()
    if (!Regex("[0-9]{1,7}([.,][0-9]{1,3})?").matches(text)) return null
    return runCatching { BigDecimal(text.replace(',', '.')).movePointRight(3).longValueExact() }.getOrNull()
}

fun manualKilometers(meters: Long?): String = meters?.let {
    BigDecimal.valueOf(it, 3).stripTrailingZeros().toPlainString()
}.orEmpty()

fun MotorcycleDraft.isValid() = validMotorcycleOverrides(specificationOverrides) &&
    (photoUri == null || photoUri.startsWith("content://")) &&
    name.trim().isNotEmpty() && name.trim().length <= 60 &&
    (catalogId == null || MotorcycleCatalog.find(catalogId) != null) &&
    model.trim().length <= 100 &&
    (odometerKm.isBlank() || parseManualKilometers(odometerKm) != null) &&
    (year.isBlank() || (year.trim().length == 4 && year.trim().all(Char::isDigit))) &&
    variant.trim().length <= 80 && realColor.trim().length <= 60 && plate.trim().length <= 20

fun MaintenanceDraft.isValid(today: LocalDate): Boolean {
    val performed = runCatching { LocalDate.parse(date.trim()) }.getOrNull() ?: return false
    val next = if (nextDate.isBlank()) null else runCatching { LocalDate.parse(nextDate.trim()) }.getOrNull() ?: return false
    val km = if (odometerKm.isBlank()) null else parseManualKilometers(odometerKm) ?: return false
    val dueKm = if (nextOdometerKm.isBlank()) null else parseManualKilometers(nextOdometerKm) ?: return false
    return title.trim().isNotEmpty() && title.trim().length <= 80 && notes.trim().length <= 600 &&
        !performed.isAfter(today) && (next == null || !next.isBefore(performed)) &&
        (km == null || dueKm == null || dueKm > km)
}

/** Local SQLite store. UI calls it on a dedicated worker; it has no audio or location side effects. */
class MotorcycleRepository(context: Context) : AutoCloseable {
    // Preserve the rider's file on corruption so a read failure cannot silently reset the profile.
    private val helper = object : SQLiteOpenHelper(context.applicationContext, "motorcycles.db", null, 6,
        DatabaseErrorHandler { }) {
        override fun onConfigure(db: SQLiteDatabase) { db.setForeignKeyConstraintsEnabled(true) }
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("""CREATE TABLE motorcycles (
                id INTEGER PRIMARY KEY CHECK(id = 1), user_id TEXT NOT NULL,
                name TEXT NOT NULL, model TEXT NOT NULL, odometer_meters INTEGER, photo_name TEXT,
                catalog_id TEXT, specification_overrides TEXT, year TEXT, variant TEXT, real_color TEXT, plate TEXT,
                visual_style TEXT, body_color TEXT, accent_color TEXT, use_photo INTEGER NOT NULL DEFAULT 0,
                model_paints TEXT)""")
            db.execSQL("""CREATE TABLE maintenance (
                id TEXT PRIMARY KEY, motorcycle_id INTEGER NOT NULL REFERENCES motorcycles(id) ON DELETE CASCADE,
                title TEXT NOT NULL, performed_date TEXT NOT NULL, odometer_meters INTEGER,
                notes TEXT NOT NULL, next_date TEXT, next_odometer_meters INTEGER)""")
        }
        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 6) db.execSQL("ALTER TABLE motorcycles ADD COLUMN model_paints TEXT")
            if (oldVersion < 2) db.execSQL("ALTER TABLE motorcycles ADD COLUMN catalog_id TEXT")
            if (oldVersion < 3) db.execSQL("ALTER TABLE motorcycles ADD COLUMN specification_overrides TEXT")
            if (oldVersion < 4) {
                db.execSQL("ALTER TABLE motorcycles ADD COLUMN year TEXT")
                db.execSQL("ALTER TABLE motorcycles ADD COLUMN variant TEXT")
                db.execSQL("ALTER TABLE motorcycles ADD COLUMN real_color TEXT")
                db.execSQL("ALTER TABLE motorcycles ADD COLUMN plate TEXT")
            }
            if (oldVersion < 5) {
                db.execSQL("ALTER TABLE motorcycles ADD COLUMN visual_style TEXT")
                db.execSQL("ALTER TABLE motorcycles ADD COLUMN body_color TEXT")
                db.execSQL("ALTER TABLE motorcycles ADD COLUMN accent_color TEXT")
                db.execSQL("ALTER TABLE motorcycles ADD COLUMN use_photo INTEGER NOT NULL DEFAULT 0")
            }
        }
    }

    fun load(): MotorcycleData {
        val db = helper.readableDatabase
        val profile = db.rawQuery("SELECT name, model, odometer_meters, photo_name, catalog_id, specification_overrides, year, variant, real_color, plate, visual_style, body_color, accent_color, use_photo, model_paints FROM motorcycles WHERE id=1", null).use {
            if (it.moveToFirst()) MotorcycleProfile(
                name = it.getString(0), model = it.getString(1),
                odometerMeters = if (it.isNull(2)) null else it.getLong(2),
                photoName = it.getString(3),
                catalogId = MotorcycleCatalog.canonicalId(it.getString(4)),
                specificationOverrides = decodeSpecifications(it.getString(5)),
                year = it.getString(6), variant = it.getString(7),
                realColor = it.getString(8), plate = it.getString(9),
                appearance = MotorcycleAppearance(
                    storedChoice(it.getString(10), MotorcycleStyle.COMMUTER),
                    storedChoice(it.getString(11), MotorcyclePaint.BLUE),
                    storedChoice(it.getString(12), MotorcyclePaint.CYAN), it.getInt(13) != 0,
                    decodeModelPaints(it.getString(14)))) else null
        }
        val records = db.rawQuery("SELECT id, title, performed_date, odometer_meters, notes, next_date, next_odometer_meters FROM maintenance WHERE motorcycle_id=1 ORDER BY performed_date DESC, rowid DESC", null).use {
            buildList {
                while (it.moveToNext()) add(MaintenanceRecord(it.getString(0), it.getString(1), LocalDate.parse(it.getString(2)),
                    if (it.isNull(3)) null else it.getLong(3), it.getString(4),
                    it.getString(5)?.let(LocalDate::parse), if (it.isNull(6)) null else it.getLong(6)))
            }
        }
        return MotorcycleData(profile, records)
    }

    private fun decodeSpecifications(json: String?): Map<String, String> {
        if (json == null) return emptyMap()
        val objectValue = JSONObject(json)
        return objectValue.keys().asSequence().associateWith { objectValue.getString(it) }
            .also { check(validMotorcycleOverrides(it)) }
    }

    fun saveProfile(draft: MotorcycleDraft, importedPhotoName: String? = null) {
        require(draft.isValid())
        require(importedPhotoName == null || Regex("moto_[a-f0-9-]+\\.jpg").matches(importedPhotoName))
        val db = helper.writableDatabase
        val values = ContentValues().apply {
            if (importedPhotoName != null) put("photo_name", importedPhotoName)
            put("name", draft.name.trim()); put("model", MotorcycleCatalog.find(draft.catalogId)?.model ?: draft.model.trim())
            put("catalog_id", MotorcycleCatalog.canonicalId(draft.catalogId))
            put("specification_overrides", JSONObject(draft.specificationOverrides).toString())
            put("odometer_meters", draft.odometerKm.takeIf(String::isNotBlank)?.let(::parseManualKilometers))
            put("year", draft.year.trim().takeIf(String::isNotEmpty))
            put("variant", draft.variant.trim().takeIf(String::isNotEmpty))
            put("real_color", draft.realColor.trim().takeIf(String::isNotEmpty))
            put("plate", draft.plate.trim().takeIf(String::isNotEmpty))
            put("visual_style", draft.appearance.style.name)
            put("body_color", draft.appearance.body.name)
            put("accent_color", draft.appearance.accent.name)
            put("use_photo", if (draft.appearance.usePhoto) 1 else 0)
            put("model_paints", encodeModelPaints(draft.appearance.modelPaints))
        }
        db.beginTransaction()
        try {
            if (db.update("motorcycles", values, "id=1", null) == 0) {
                values.put("id", 1); values.put("user_id", "local")
                db.insertOrThrow("motorcycles", null, values)
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun setPhoto(name: String?) {
        require(name == null || Regex("moto_[a-f0-9-]+\\.jpg").matches(name))
        val values = ContentValues().apply { put("photo_name", name) }
        check(helper.writableDatabase.update("motorcycles", values, "id=1", null) == 1)
    }

    fun saveMaintenance(draft: MaintenanceDraft, today: LocalDate = LocalDate.now()) {
        require(draft.isValid(today))
        val db = helper.writableDatabase
        val values = ContentValues().apply {
            put("motorcycle_id", 1); put("title", draft.title.trim()); put("performed_date", draft.date.trim())
            put("odometer_meters", draft.odometerKm.takeIf(String::isNotBlank)?.let(::parseManualKilometers))
            put("notes", draft.notes.trim()); put("next_date", draft.nextDate.trim().takeIf(String::isNotEmpty))
            put("next_odometer_meters", draft.nextOdometerKm.takeIf(String::isNotBlank)?.let(::parseManualKilometers))
        }
        if (draft.id == null) {
            values.put("id", UUID.randomUUID().toString())
            db.insertOrThrow("maintenance", null, values)
        } else check(db.update("maintenance", values, "id=? AND motorcycle_id=1", arrayOf(draft.id)) == 1)
    }

    fun deleteMaintenance(id: String) {
        check(helper.writableDatabase.delete("maintenance", "id=? AND motorcycle_id=1", arrayOf(id)) == 1)
    }

    override fun close() = helper.close()
}
