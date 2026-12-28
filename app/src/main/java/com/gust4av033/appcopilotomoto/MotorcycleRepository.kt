package com.gust4av033.appcopilotomoto

import android.content.ContentValues
import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID
import org.json.JSONArray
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
    val appearance: MotorcycleAppearance = MotorcycleAppearance(),
    val id: Long = 1L,
    val archived: Boolean = false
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
    val photoUri: String? = null,
    /** Explicit creation is never an overwrite of the active bike. */
    val createNew: Boolean = false,
    val targetId: Long? = null
)
data class MaintenanceRecord(
    val id: String, val title: String, val date: LocalDate, val odometerMeters: Long?,
    val notes: String, val nextDate: LocalDate?, val nextOdometerMeters: Long?,
    val partsCents: Long? = null, val laborCents: Long? = null, val planId: String? = null
) {
    fun isDue(today: LocalDate, manualOdometerMeters: Long?): Boolean =
        nextDate?.let { !today.isBefore(it) } == true ||
            (nextOdometerMeters != null && manualOdometerMeters != null && manualOdometerMeters >= nextOdometerMeters)

    val totalCostCents: Long?
        get() = if (partsCents == null && laborCents == null) null else (partsCents ?: 0L) + (laborCents ?: 0L)
}
data class MaintenanceDraft(
    val id: String? = null, val title: String, val date: String, val odometerKm: String,
    val notes: String, val nextDate: String, val nextOdometerKm: String,
    val motorcycleId: Long? = null,
    val partsUsd: String = "", val laborUsd: String = "", val planId: String? = null
)
data class MotorcycleData(
    val profile: MotorcycleProfile? = null,
    val maintenance: List<MaintenanceRecord> = emptyList(),
    val garage: List<MotorcycleProfile> = listOfNotNull(profile),
    val odometerReadings: List<OdometerReading> = emptyList(),
    val fuel: MotorcycleFuelData = MotorcycleFuelData(),
    val maintenancePlans: List<MaintenancePlan> = emptyList(),
    val logEntries: List<LogEntry> = emptyList(),
    val obdSettings: ObdSettings? = null,
    val obdSessions: List<ObdSnapshot> = emptyList()
)

/** Kilometres entered by the rider. No grouping separators. */
fun parseManualKilometers(value: String): Long? {
    val text = value.trim()
    if (!Regex("[0-9]{1,7}([.,][0-9]{1,3})?").matches(text)) return null
    return runCatching { BigDecimal(text.replace(',', '.')).movePointRight(3).longValueExact() }.getOrNull()
}

fun manualKilometers(meters: Long?): String = meters?.let {
    BigDecimal.valueOf(it, 3).stripTrailingZeros().toPlainString()
}.orEmpty()

fun MotorcycleDraft.isValid() = (!createNew || targetId == null) &&
    (targetId == null || targetId > 0) && validMotorcycleOverrides(specificationOverrides) &&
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
    if (partsUsd.isNotBlank() && parseOptionalUsdCents(partsUsd) == null) return false
    if (laborUsd.isNotBlank() && parseOptionalUsdCents(laborUsd) == null) return false
    return title.trim().isNotEmpty() && title.trim().length <= 80 && notes.trim().length <= 600 &&
        !performed.isAfter(today) && (next == null || !next.isBefore(performed)) &&
        (km == null || dueKm == null || dueKm > km)
}

/** Local SQLite store. UI calls it on a dedicated worker; it has no audio or location side effects. */
class MotorcycleRepository(context: Context) : AutoCloseable {
    // Preserve the rider's file on corruption so a read failure cannot silently reset the profile.
    private val helper = object : SQLiteOpenHelper(context.applicationContext, "motorcycles.db", null, 13,
        DatabaseErrorHandler { }) {
        override fun onConfigure(db: SQLiteDatabase) { db.setForeignKeyConstraintsEnabled(true) }
        override fun onCreate(db: SQLiteDatabase) {
            createGarageTables(db)
            createOdometerTables(db)
            createFuelTables(db)
            createMaintenancePlanTables(db, addLegacyColumns = true)
            createLogTables(db)
            createObdTables(db)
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
            if (oldVersion < 7) migrateSingleBike(db)
            if (oldVersion < 8) {
                createOdometerTables(db)
                // Existing values survive; their observation date is unknown, never invented.
                db.execSQL("INSERT INTO odometer_readings(motorcycle_id,value_meters,source) SELECT id,odometer_meters,'LEGACY' FROM motorcycles WHERE odometer_meters IS NOT NULL")
            }
            if (oldVersion < 9) createFuelTables(db)
            if (oldVersion < 10) createMaintenancePlanTables(db, addLegacyColumns = true)
            if (oldVersion < 11) createLogTables(db)
            if (oldVersion < 12) createObdTables(db)
            if (oldVersion in 11..12) {
                db.execSQL("ALTER TABLE log_entries RENAME TO log_entries_previous")
                createLogTables(db)
                db.execSQL("""INSERT INTO log_entries(rowid,id,motorcycle_id,title,entry_date,odometer_meters,category,cost_cents,notes,created_at_ms)
                    SELECT rowid,id,motorcycle_id,title,entry_date,odometer_meters,category,cost_cents,notes,created_at_ms FROM log_entries_previous""")
                db.execSQL("DROP TABLE log_entries_previous")
                createLogIndex(db)
            }
        }
    }

    companion object {
        /** Read-only snapshot of the committed active identity at GPS session start.
         * No database creation or migration from the voice service. Failure leaves the trip unassigned. */
        fun snapshotActiveId(context: Context): Long? = runCatching {
            val file = context.getDatabasePath("motorcycles.db")
            if (!file.isFile) return@runCatching null
            SQLiteDatabase.openDatabase(file.path, null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
                DatabaseErrorHandler { }).use { db ->
                if (db.version < 7) null else db.rawQuery(
                    "SELECT id FROM motorcycles WHERE active=1 AND archived=0", null
                ).use { if (it.moveToFirst()) it.getLong(0) else null }
            }
        }.getOrNull()
    }

    private fun createOdometerTables(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE odometer_readings (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            motorcycle_id INTEGER NOT NULL REFERENCES motorcycles(id) ON DELETE CASCADE,
            recorded_at_ms INTEGER, previous_meters INTEGER, value_meters INTEGER,
            source TEXT NOT NULL CHECK(source IN ('MANUAL','LEGACY','GPS_CONFIRMED')),
            trip_id TEXT UNIQUE, delta_meters INTEGER)""")
        db.execSQL("CREATE INDEX odometer_by_motorcycle ON odometer_readings(motorcycle_id,id)")
    }

    private fun readings(db: SQLiteDatabase, id: Long): List<OdometerReading> =
        db.rawQuery("SELECT id,recorded_at_ms,previous_meters,value_meters,source,trip_id,delta_meters FROM odometer_readings WHERE motorcycle_id=? ORDER BY id DESC",
            arrayOf(id.toString())).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    fun number(column: Int): Long? = if (cursor.isNull(column)) null else cursor.getLong(column)
                    add(OdometerReading(cursor.getLong(0), number(1), number(2), number(3),
                        OdometerSource.valueOf(cursor.getString(4)), cursor.getString(5), number(6)))
                }
            }
        }

    private fun currentOdometer(db: SQLiteDatabase, id: Long): Long? =
        db.rawQuery("SELECT odometer_meters FROM motorcycles WHERE id=?", arrayOf(id.toString())).use {
            check(it.moveToFirst())
            if (it.isNull(0)) null else it.getLong(0)
        }

    private fun recordReading(db: SQLiteDatabase, id: Long, previous: Long?, value: Long?,
        source: OdometerSource, nowMs: Long, tripId: String? = null, delta: Long? = null) {
        db.insertOrThrow("odometer_readings", null, ContentValues().apply {
            put("motorcycle_id", id); put("recorded_at_ms", nowMs); put("previous_meters", previous)
            put("value_meters", value); put("source", source.name); put("trip_id", tripId); put("delta_meters", delta)
        })
    }

    private fun setOdometer(db: SQLiteDatabase, id: Long, value: Long?) {
        check(db.update("motorcycles", ContentValues().apply { put("odometer_meters", value) },
            "id=? AND active=1 AND archived=0", arrayOf(id.toString())) == 1)
    }

    /** Explicit new observation, even if the displayed value is unchanged. */
    fun updateOdometer(id: Long, km: String, nowMs: Long = System.currentTimeMillis()) {
        val value = parseManualKilometers(km) ?: throw IllegalArgumentException("Invalid odometer")
        val db = helper.writableDatabase
        transaction(db) {
            require(activeId(db) == id)
            val previous = currentOdometer(db, id)
            setOdometer(db, id, value)
            recordReading(db, id, previous, value, OdometerSource.MANUAL, nowMs)
        }
    }

    /** Revalidate identity, baseline, expected reading and duplicate trip inside one transaction. */
    fun applyTripDistance(trip: StoredTrip, id: Long, expectedMeters: Long,
        nowMs: Long = System.currentTimeMillis()) {
        val db = helper.writableDatabase
        transaction(db) {
            require(activeId(db) == id)
            val previous = currentOdometer(db, id)
            require(previous == expectedMeters)
            val delta = eligibleTripMeters(trip, id, previous, readings(db, id))
                ?: throw IllegalArgumentException("Trip is not eligible")
            val value = expectedMeters + delta
            setOdometer(db, id, value)
            recordReading(db, id, previous, value, OdometerSource.GPS_CONFIRMED, nowMs, trip.id, delta)
        }
    }

    private fun createFuelTables(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE fuel_settings (
            motorcycle_id INTEGER PRIMARY KEY REFERENCES motorcycles(id) ON DELETE CASCADE,
            capacity_ml INTEGER NOT NULL CHECK(capacity_ml BETWEEN 1 AND 100000))""")
        db.execSQL("""CREATE TABLE fuel_records (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            motorcycle_id INTEGER NOT NULL REFERENCES motorcycles(id) ON DELETE CASCADE,
            refuel_date TEXT NOT NULL, odometer_meters INTEGER NOT NULL CHECK(odometer_meters >= 0),
            volume_ml INTEGER NOT NULL CHECK(volume_ml BETWEEN 1 AND 100000),
            paid_cents INTEGER CHECK(paid_cents >= 0),
            full INTEGER NOT NULL CHECK(full IN (0,1)))""")
        db.execSQL("CREATE INDEX fuel_by_motorcycle ON fuel_records(motorcycle_id,refuel_date,odometer_meters,id)")
    }

    private fun loadFuel(db: SQLiteDatabase, id: Long): MotorcycleFuelData {
        val capacity = db.rawQuery("SELECT capacity_ml FROM fuel_settings WHERE motorcycle_id=?", arrayOf(id.toString())).use {
            if (it.moveToFirst()) it.getLong(0) else null
        }
        val records = db.rawQuery("SELECT id,refuel_date,odometer_meters,volume_ml,paid_cents,full FROM fuel_records WHERE motorcycle_id=? ORDER BY refuel_date DESC,odometer_meters DESC,id DESC",
            arrayOf(id.toString())).use {
            buildList {
                while (it.moveToNext()) add(FuelRecord(it.getLong(0), LocalDate.parse(it.getString(1)),
                    it.getLong(2), it.getLong(3), if (it.isNull(4)) null else it.getLong(4), it.getInt(5) == 1))
            }
        }
        return MotorcycleFuelData(capacity, records)
    }

    fun saveFuelCapacity(id: Long, liters: String) {
        val capacity = if (liters.isBlank()) null else requireNotNull(parseFuelVolume(liters))
        val db = helper.writableDatabase
        transaction(db) {
            require(activeId(db) == id)
            if (capacity == null) db.delete("fuel_settings", "motorcycle_id=?", arrayOf(id.toString()))
            else db.insertWithOnConflict("fuel_settings", null, ContentValues().apply {
                put("motorcycle_id", id); put("capacity_ml", capacity)
            }, SQLiteDatabase.CONFLICT_REPLACE).also { check(it != -1L) }
        }
    }

    fun saveFuel(draft: FuelDraft, today: LocalDate = LocalDate.now(), nowMs: Long = System.currentTimeMillis()) {
        val record = requireNotNull(draft.toRecord(today))
        val db = helper.writableDatabase
        transaction(db) {
            val id = draft.motorcycleId
            require(activeId(db) == id)
            val existing = loadFuel(db, id).records
            require(draft.id == null || existing.any { it.id == draft.id })
            val others = existing.filter { it.id != draft.id }
            require(others.none { it.copy(id = record.id) == record }) // identical receipt, no double entry
            require(fuelRecordsChronological(others + record))
            val values = ContentValues().apply {
                put("motorcycle_id", id); put("refuel_date", record.date.toString())
                put("odometer_meters", record.odometerMeters); put("volume_ml", record.volumeMl)
                put("paid_cents", record.paidCents); put("full", if (record.full) 1 else 0)
            }
            if (draft.id == null) db.insertOrThrow("fuel_records", null, values)
            else check(db.update("fuel_records", values, "id=? AND motorcycle_id=?",
                arrayOf(draft.id.toString(), id.toString())) == 1)
            if (draft.updateOdometer) {
                val previous = currentOdometer(db, id)
                // The dashboard reading is "today": it cannot trail an already logged receipt.
                require(previous == null || record.odometerMeters >= previous)
                require(others.all { record.odometerMeters >= it.odometerMeters })
                setOdometer(db, id, record.odometerMeters)
                recordReading(db, id, previous, record.odometerMeters, OdometerSource.MANUAL, nowMs)
            }
        }
    }

    fun deleteFuel(id: Long, recordId: Long) {
        val db = helper.writableDatabase
        transaction(db) {
            require(activeId(db) == id)
            check(db.delete("fuel_records", "id=? AND motorcycle_id=?", arrayOf(recordId.toString(), id.toString())) == 1)
        }
    }

    private fun createGarageTables(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE motorcycles (
            id INTEGER PRIMARY KEY AUTOINCREMENT, user_id TEXT NOT NULL,
            name TEXT NOT NULL, model TEXT NOT NULL, odometer_meters INTEGER, photo_name TEXT,
            catalog_id TEXT, specification_overrides TEXT, year TEXT, variant TEXT, real_color TEXT, plate TEXT,
            visual_style TEXT, body_color TEXT, accent_color TEXT, use_photo INTEGER NOT NULL DEFAULT 0,
            model_paints TEXT, archived INTEGER NOT NULL DEFAULT 0 CHECK(archived IN (0,1)),
            active INTEGER NOT NULL DEFAULT 0 CHECK(active IN (0,1)),
            CHECK(archived = 0 OR active = 0))""")
        db.execSQL("CREATE UNIQUE INDEX motorcycles_one_active ON motorcycles(active) WHERE active=1")
        db.execSQL("""CREATE TABLE maintenance (
            id TEXT PRIMARY KEY, motorcycle_id INTEGER NOT NULL REFERENCES motorcycles(id) ON DELETE CASCADE,
            title TEXT NOT NULL, performed_date TEXT NOT NULL, odometer_meters INTEGER,
            notes TEXT NOT NULL, next_date TEXT, next_odometer_meters INTEGER)""")
        db.execSQL("CREATE INDEX maintenance_by_motorcycle ON maintenance(motorcycle_id)")
    }

    private fun addColumnIfMissing(db: SQLiteDatabase, table: String, column: String, definition: String) {
        val exists = db.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
            var found = false
            while (cursor.moveToNext()) {
                if (cursor.getString(1) == column) {
                    found = true
                    break
                }
            }
            found
        }
        if (!exists) db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
    }

    /** v10: columnas aditivas de costos en el historial y planes preventivos por moto. */
    private fun createMaintenancePlanTables(db: SQLiteDatabase, addLegacyColumns: Boolean) {
        if (addLegacyColumns) {
            addColumnIfMissing(db, "maintenance", "parts_cents",
                "INTEGER CHECK(parts_cents IS NULL OR parts_cents >= 0)")
            addColumnIfMissing(db, "maintenance", "labor_cents",
                "INTEGER CHECK(labor_cents IS NULL OR labor_cents >= 0)")
            addColumnIfMissing(db, "maintenance", "plan_id", "TEXT")
        }
        db.execSQL("""CREATE TABLE IF NOT EXISTS maintenance_plans (
            id TEXT PRIMARY KEY,
            motorcycle_id INTEGER NOT NULL REFERENCES motorcycles(id) ON DELETE CASCADE,
            title TEXT NOT NULL,
            notes TEXT NOT NULL DEFAULT '',
            interval_km_meters INTEGER CHECK(interval_km_meters IS NULL OR interval_km_meters > 0),
            interval_months INTEGER CHECK(interval_months IS NULL OR interval_months BETWEEN 1 AND 120),
            last_service_date TEXT,
            last_service_odometer_meters INTEGER CHECK(last_service_odometer_meters IS NULL OR last_service_odometer_meters >= 0),
            cancelled INTEGER NOT NULL DEFAULT 0 CHECK(cancelled IN (0,1)),
            created_at_ms INTEGER NOT NULL,
            CHECK(interval_km_meters IS NOT NULL OR interval_months IS NOT NULL))""")
        db.execSQL("CREATE INDEX IF NOT EXISTS maintenance_plans_by_motorcycle ON maintenance_plans(motorcycle_id, cancelled, created_at_ms)")
    }

    /** v11: bitácora manual y gastos adicionales por moto; no duplica combustible ni mantenimiento. */
    private fun createLogTables(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS log_entries (
            id TEXT PRIMARY KEY,
            motorcycle_id INTEGER NOT NULL REFERENCES motorcycles(id) ON DELETE CASCADE,
            title TEXT NOT NULL,
            entry_date TEXT NOT NULL,
            odometer_meters INTEGER CHECK(odometer_meters IS NULL OR odometer_meters >= 0),
            category TEXT NOT NULL CHECK(category IN ('PARTS_ACCESSORIES','INSURANCE','DOCUMENTS','PARKING_TOLLS','OTHER','REPAIR','MODIFICATION','OBSERVATION')),
            cost_cents INTEGER CHECK(cost_cents IS NULL OR cost_cents >= 0),
            notes TEXT NOT NULL DEFAULT '',
            created_at_ms INTEGER NOT NULL)""")
        createLogIndex(db)
    }

    private fun createLogIndex(db: SQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS log_entries_by_motorcycle ON log_entries(motorcycle_id, entry_date DESC, created_at_ms DESC)")
    }

    /** v12: configuración OBD-II opcional e historial local de lecturas por moto. */
    private fun createObdTables(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS obd_settings (
            motorcycle_id INTEGER PRIMARY KEY REFERENCES motorcycles(id) ON DELETE CASCADE,
            enabled INTEGER NOT NULL DEFAULT 0 CHECK(enabled IN (0,1)),
            adapter_address TEXT,
            adapter_name TEXT,
            connector TEXT NOT NULL DEFAULT 'OBD2_16_PIN' CHECK(connector IN ('OBD2_16_PIN','OTHER')),
            compatibility_declared INTEGER NOT NULL DEFAULT 0 CHECK(compatibility_declared IN (0,1)),
            updated_at_ms INTEGER NOT NULL)""")
        db.execSQL("""CREATE TABLE IF NOT EXISTS obd_sessions (
            id TEXT PRIMARY KEY,
            motorcycle_id INTEGER NOT NULL REFERENCES motorcycles(id) ON DELETE CASCADE,
            captured_at_ms INTEGER NOT NULL,
            captured_at_elapsed_ms INTEGER NOT NULL,
            source TEXT NOT NULL CHECK(source IN ('BLUETOOTH_CLASSIC_SPP','SIMULATOR')),
            adapter_name TEXT NOT NULL,
            adapter_address TEXT NOT NULL,
            protocol_code TEXT,
            supported_pids TEXT NOT NULL,
            readings_json TEXT NOT NULL,
            adapter_voltage REAL,
            stored_dtcs TEXT NOT NULL,
            pending_dtcs TEXT NOT NULL,
            permanent_dtcs TEXT NOT NULL,
            ttl_ms INTEGER NOT NULL)""")
        db.execSQL("CREATE INDEX IF NOT EXISTS obd_sessions_by_motorcycle ON obd_sessions(motorcycle_id, captured_at_ms DESC)")
    }

    private fun loadObdSettings(db: SQLiteDatabase, motorcycleId: Long): ObdSettings? =
        db.rawQuery("SELECT enabled, adapter_address, adapter_name, connector, compatibility_declared, " +
            "updated_at_ms FROM obd_settings WHERE motorcycle_id=?", arrayOf(motorcycleId.toString())).use { cursor ->
            if (!cursor.moveToFirst()) return null
            ObdSettings(
                motorcycleId = motorcycleId,
                enabled = cursor.getInt(0) != 0,
                adapterAddress = cursor.getString(1),
                adapterName = cursor.getString(2),
                connector = runCatching { ObdConnector.valueOf(cursor.getString(3)) }.getOrDefault(ObdConnector.OTHER),
                compatibilityDeclared = cursor.getInt(4) != 0,
                updatedAtMs = cursor.getLong(5)
            )
        }

    private fun encodeReadings(readings: List<ObdPidReading>): String {
        val array = JSONArray()
        for (reading in readings) {
            array.put(JSONObject().apply {
                put("pid", reading.pid)
                put("value", reading.value)
                put("raw", reading.rawHex)
            })
        }
        return array.toString()
    }

    private fun decodeReadings(json: String): List<ObdPidReading> {
        val array = JSONArray(json)
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                add(ObdPidReading(item.getInt("pid"), item.getDouble("value"), item.optString("raw")))
            }
        }
    }

    private fun encodeDtc(report: ObdDtcReport): String = JSONObject().apply {
        put("available", report.available)
        put("codes", JSONArray(report.codes))
    }.toString()

    private fun decodeDtc(json: String): ObdDtcReport {
        val item = JSONObject(json)
        val array = item.optJSONArray("codes") ?: JSONArray()
        val codes = buildList {
            for (index in 0 until array.length()) add(array.getString(index))
        }
        return ObdDtcReport(item.optBoolean("available", false), codes)
    }

    private fun loadObdSnapshots(db: SQLiteDatabase, motorcycleId: Long): List<ObdSnapshot> =
        db.rawQuery("SELECT id, captured_at_ms, captured_at_elapsed_ms, source, adapter_name, adapter_address, " +
            "protocol_code, supported_pids, readings_json, adapter_voltage, stored_dtcs, pending_dtcs, " +
            "permanent_dtcs, ttl_ms FROM obd_sessions WHERE motorcycle_id=? " +
            "ORDER BY captured_at_ms DESC, rowid DESC", arrayOf(motorcycleId.toString())).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val pidsJson = JSONArray(cursor.getString(7))
                    val pids = buildList {
                        for (index in 0 until pidsJson.length()) add(pidsJson.getInt(index))
                    }
                    add(ObdSnapshot(
                        id = cursor.getString(0),
                        motorcycleId = motorcycleId,
                        capturedAtMs = cursor.getLong(1),
                        capturedAtElapsedMs = cursor.getLong(2),
                        source = ObdSnapshotSource.fromCode(cursor.getString(3)),
                        adapterName = cursor.getString(4),
                        adapterAddress = cursor.getString(5),
                        protocolCode = if (cursor.isNull(6)) null else cursor.getString(6),
                        supportedPids = pids,
                        readings = decodeReadings(cursor.getString(8)),
                        adapterVoltage = if (cursor.isNull(9)) null else cursor.getDouble(9),
                        storedDtcs = decodeDtc(cursor.getString(10)),
                        pendingDtcs = decodeDtc(cursor.getString(11)),
                        permanentDtcs = decodeDtc(cursor.getString(12)),
                        ttlMs = cursor.getLong(13)
                    ))
                }
            }
        }

    private fun loadLogEntries(db: SQLiteDatabase, motorcycleId: Long): List<LogEntry> =
        db.rawQuery("SELECT id,title,entry_date,odometer_meters,category,cost_cents,notes,created_at_ms " +
            "FROM log_entries WHERE motorcycle_id=? ORDER BY entry_date DESC, created_at_ms DESC, rowid DESC",
            arrayOf(motorcycleId.toString())).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(LogEntry(
                    id = cursor.getString(0), title = cursor.getString(1),
                    date = LocalDate.parse(cursor.getString(2)),
                    odometerMeters = if (cursor.isNull(3)) null else cursor.getLong(3),
                    category = LogCategory.valueOf(cursor.getString(4)),
                    costCents = if (cursor.isNull(5)) null else cursor.getLong(5),
                    notes = cursor.getString(6), createdAtMs = cursor.getLong(7)
                ))
            }
        }

    private fun loadPlans(db: SQLiteDatabase, motorcycleId: Long): List<MaintenancePlan> =
        db.rawQuery("SELECT id,motorcycle_id,title,notes,interval_km_meters,interval_months,last_service_date," +
            "last_service_odometer_meters,cancelled,created_at_ms FROM maintenance_plans WHERE motorcycle_id=? " +
            "ORDER BY cancelled, created_at_ms, id", arrayOf(motorcycleId.toString())).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    fun number(column: Int): Long? = if (cursor.isNull(column)) null else cursor.getLong(column)
                    add(MaintenancePlan(
                        id = cursor.getString(0), motorcycleId = cursor.getLong(1),
                        title = cursor.getString(2), notes = cursor.getString(3),
                        intervalKmMeters = number(4), intervalMonths = number(5)?.toInt(),
                        lastServiceDate = cursor.getString(6)?.let(LocalDate::parse),
                        lastServiceOdometerMeters = number(7), cancelled = cursor.getInt(8) != 0,
                        createdAtMs = cursor.getLong(9)
                    ))
                }
            }
        }

    /** SQLiteOpenHelper invokes onUpgrade inside a transaction. Copy every existing row and
     * preserve the previous IDs, photo filenames and paint data; never attribute old GPS history. */
    private fun migrateSingleBike(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE maintenance RENAME TO maintenance_legacy")
        db.execSQL("ALTER TABLE motorcycles RENAME TO motorcycles_legacy")
        createGarageTables(db)
        val columns = "id,user_id,name,model,odometer_meters,photo_name,catalog_id,specification_overrides," +
            "year,variant,real_color,plate,visual_style,body_color,accent_color,use_photo,model_paints"
        db.execSQL("INSERT INTO motorcycles ($columns,archived,active) SELECT $columns,0,CASE WHEN id=1 THEN 1 ELSE 0 END FROM motorcycles_legacy")
        db.execSQL("INSERT INTO maintenance (id,motorcycle_id,title,performed_date,odometer_meters,notes,next_date,next_odometer_meters) " +
            "SELECT id,motorcycle_id,title,performed_date,odometer_meters,notes,next_date,next_odometer_meters FROM maintenance_legacy")
        db.rawQuery("PRAGMA foreign_key_check(maintenance)", null).use { check(!it.moveToFirst()) }
        db.execSQL("DROP TABLE maintenance_legacy")
        db.execSQL("DROP TABLE motorcycles_legacy")
    }

    private fun activeId(db: SQLiteDatabase): Long? =
        db.rawQuery("SELECT id FROM motorcycles WHERE active=1 AND archived=0", null).use {
            if (it.moveToFirst()) it.getLong(0) else null
        }

    private fun setActive(db: SQLiteDatabase, id: Long) {
        val eligible = db.rawQuery("SELECT id FROM motorcycles WHERE id=? AND archived=0", arrayOf(id.toString())).use { it.moveToFirst() }
        require(eligible)
        db.execSQL("UPDATE motorcycles SET active=0 WHERE active=1")
        check(db.update("motorcycles", ContentValues().apply { put("active", 1) },
            "id=? AND archived=0", arrayOf(id.toString())) == 1)
    }

    private inline fun <T> transaction(db: SQLiteDatabase, block: () -> T): T {
        db.beginTransaction()
        try {
            val result = block()
            db.setTransactionSuccessful()
            return result
        } finally { db.endTransaction() }
    }

    fun activateProfile(id: Long) {
        val db = helper.writableDatabase
        transaction(db) { setActive(db, id) }
    }

    /** Archive is reversible and does not delete photos or records. If necessary select
     * the oldest remaining unarchived profile; no active bike if all are archived. */
    fun archiveProfile(id: Long) {
        val db = helper.writableDatabase
        transaction(db) {
            val wasActive = activeId(db) == id
            check(db.update("motorcycles", ContentValues().apply { put("active", 0); put("archived", 1) },
                "id=? AND archived=0", arrayOf(id.toString())) == 1)
            if (wasActive) {
                val next = db.rawQuery("SELECT id FROM motorcycles WHERE archived=0 ORDER BY id LIMIT 1", null).use {
                    if (it.moveToFirst()) it.getLong(0) else null
                }
                next?.let { setActive(db, it) }
            }
        }
    }

    fun restoreProfile(id: Long) {
        val db = helper.writableDatabase
        transaction(db) {
            check(db.update("motorcycles", ContentValues().apply { put("archived", 0) },
                "id=? AND archived=1", arrayOf(id.toString())) == 1)
            if (activeId(db) == null) setActive(db, id)
        }
    }

    fun load(): MotorcycleData {
        val db = helper.readableDatabase
        var active: MotorcycleProfile? = null
        val garage = db.rawQuery("SELECT name, model, odometer_meters, photo_name, catalog_id, specification_overrides, year, variant, real_color, plate, visual_style, body_color, accent_color, use_photo, model_paints, id, archived, active FROM motorcycles ORDER BY archived, id", null).use {
            buildList {
                while (it.moveToNext()) {
                    val profile = MotorcycleProfile(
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
                            decodeModelPaints(it.getString(14))),
                        id = it.getLong(15), archived = it.getInt(16) != 0
                    )
                    if (it.getInt(17) != 0) active = profile
                    add(profile)
                }
            }
        }
        check(active != null || garage.all { it.archived })
        val selected = active
        val records = if (selected == null) emptyList() else db.rawQuery(
            "SELECT id, title, performed_date, odometer_meters, notes, next_date, next_odometer_meters, " +
                "parts_cents, labor_cents, plan_id FROM maintenance WHERE motorcycle_id=? " +
                "ORDER BY performed_date DESC, rowid DESC",
            arrayOf(selected.id.toString())).use {
            buildList {
                while (it.moveToNext()) add(MaintenanceRecord(it.getString(0), it.getString(1), LocalDate.parse(it.getString(2)),
                    if (it.isNull(3)) null else it.getLong(3), it.getString(4),
                    it.getString(5)?.let(LocalDate::parse), if (it.isNull(6)) null else it.getLong(6),
                    if (it.isNull(7)) null else it.getLong(7), if (it.isNull(8)) null else it.getLong(8),
                    it.getString(9)))
            }
        }
        return MotorcycleData(selected, records, garage, selected?.let { readings(db, it.id) }.orEmpty(),
            selected?.let { loadFuel(db, it.id) } ?: MotorcycleFuelData(),
            selected?.let { loadPlans(db, it.id) }.orEmpty(),
            selected?.let { loadLogEntries(db, it.id) }.orEmpty(),
            selected?.let { loadObdSettings(db, it.id) },
            selected?.let { loadObdSnapshots(db, it.id) }.orEmpty())
    }

    private fun decodeSpecifications(json: String?): Map<String, String> {
        if (json == null) return emptyMap()
        val objectValue = JSONObject(json)
        return objectValue.keys().asSequence().associateWith { objectValue.getString(it) }
            .also { check(validMotorcycleOverrides(it)) }
    }

    fun saveProfile(draft: MotorcycleDraft, importedPhotoName: String? = null, nowMs: Long = System.currentTimeMillis()): Long {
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
        return transaction(db) {
            val selected = activeId(db)
            val newReading = draft.odometerKm.takeIf(String::isNotBlank)?.let(::parseManualKilometers)
            require(draft.targetId == null || draft.targetId == selected)
            if (draft.createNew || selected == null) {
                db.execSQL("UPDATE motorcycles SET active=0 WHERE active=1")
                values.put("user_id", "local")
                values.put("active", 1)
                val newId = db.insertOrThrow("motorcycles", null, values)
                if (newReading != null) recordReading(db, newId, null, newReading, OdometerSource.MANUAL, nowMs)
                newId
            } else {
                val previous = currentOdometer(db, selected)
                check(db.update("motorcycles", values, "id=? AND archived=0", arrayOf(selected.toString())) == 1)
                if (previous != newReading) recordReading(db, selected, previous, newReading, OdometerSource.MANUAL, nowMs)
                selected
            }
        }
    }

    fun setPhoto(name: String?) {
        require(name == null || Regex("moto_[a-f0-9-]+\\.jpg").matches(name))
        val db = helper.writableDatabase
        transaction(db) {
            val selected = checkNotNull(activeId(db))
            val values = ContentValues().apply { put("photo_name", name) }
            check(db.update("motorcycles", values, "id=?", arrayOf(selected.toString())) == 1)
        }
    }

    fun saveMaintenance(draft: MaintenanceDraft, today: LocalDate = LocalDate.now()) {
        require(draft.isValid(today))
        val db = helper.writableDatabase
        transaction(db) {
            val selected = checkNotNull(activeId(db))
            require(draft.motorcycleId == null || draft.motorcycleId == selected)
            val existingPlanId = if (draft.id != null) db.rawQuery(
                "SELECT plan_id FROM maintenance WHERE id=? AND motorcycle_id=?",
                arrayOf(draft.id, selected.toString())).use { if (it.moveToFirst() && !it.isNull(0)) it.getString(0) else null }
            else null
            val planId = draft.planId ?: existingPlanId
            if (planId != null) require(loadPlan(db, selected, planId) != null)
            val values = ContentValues().apply {
                put("motorcycle_id", selected); put("title", draft.title.trim()); put("performed_date", draft.date.trim())
                put("odometer_meters", draft.odometerKm.takeIf(String::isNotBlank)?.let(::parseManualKilometers))
                put("notes", draft.notes.trim()); put("next_date", draft.nextDate.trim().takeIf(String::isNotEmpty))
                put("next_odometer_meters", draft.nextOdometerKm.takeIf(String::isNotBlank)?.let(::parseManualKilometers))
                put("parts_cents", parseOptionalUsdCents(draft.partsUsd))
                put("labor_cents", parseOptionalUsdCents(draft.laborUsd))
                put("plan_id", planId)
            }
            if (draft.id == null) {
                values.put("id", UUID.randomUUID().toString())
                db.insertOrThrow("maintenance", null, values)
            } else check(db.update("maintenance", values, "id=? AND motorcycle_id=?", arrayOf(draft.id, selected.toString())) == 1)
        }
    }

    fun deleteMaintenance(id: String) {
        val db = helper.writableDatabase
        transaction(db) {
            val selected = checkNotNull(activeId(db))
            check(db.delete("maintenance", "id=? AND motorcycle_id=?", arrayOf(id, selected.toString())) == 1)
        }
    }

    private fun loadPlan(db: SQLiteDatabase, motorcycleId: Long, planId: String): MaintenancePlan? =
        db.rawQuery("SELECT id,motorcycle_id,title,notes,interval_km_meters,interval_months,last_service_date," +
            "last_service_odometer_meters,cancelled,created_at_ms FROM maintenance_plans WHERE id=? AND motorcycle_id=?",
            arrayOf(planId, motorcycleId.toString())).use { cursor ->
            if (!cursor.moveToFirst()) return null
            fun number(column: Int): Long? = if (cursor.isNull(column)) null else cursor.getLong(column)
            MaintenancePlan(cursor.getString(0), cursor.getLong(1), cursor.getString(2), cursor.getString(3),
                number(4), number(5)?.toInt(), cursor.getString(6)?.let(LocalDate::parse),
                number(7), cursor.getInt(8) != 0, cursor.getLong(9))
        }

    fun saveMaintenancePlan(draft: MaintenancePlanDraft, today: LocalDate = LocalDate.now(),
        nowMs: Long = System.currentTimeMillis()) {
        require(draft.isValid(today))
        val intervalKm = draft.intervalKm.takeIf(String::isNotBlank)?.let(::parseManualKilometers)
        val intervalMonths = draft.intervalMonths.takeIf(String::isNotBlank)?.let(::parseMaintenanceMonths)
        val baselineDate = draft.lastServiceDate.trim().takeIf(String::isNotEmpty)
        val baselineOdo = draft.lastServiceOdometerKm.takeIf(String::isNotBlank)?.let(::parseManualKilometers)
        val db = helper.writableDatabase
        transaction(db) {
            val selected = checkNotNull(activeId(db))
            require(draft.motorcycleId == null || draft.motorcycleId == selected)
            val values = ContentValues().apply {
                put("motorcycle_id", selected); put("title", draft.title.trim()); put("notes", draft.notes.trim())
                put("interval_km_meters", intervalKm); put("interval_months", intervalMonths)
                put("last_service_date", baselineDate); put("last_service_odometer_meters", baselineOdo)
            }
            if (draft.id == null) {
                values.put("id", UUID.randomUUID().toString()); values.put("cancelled", 0)
                values.put("created_at_ms", nowMs)
                db.insertOrThrow("maintenance_plans", null, values)
            } else check(db.update("maintenance_plans", values,
                "id=? AND motorcycle_id=? AND cancelled=0", arrayOf(draft.id, selected.toString())) == 1)
        }
    }

    fun cancelMaintenancePlan(id: String) {
        val db = helper.writableDatabase
        transaction(db) {
            val selected = checkNotNull(activeId(db))
            check(db.update("maintenance_plans", ContentValues().apply { put("cancelled", 1) },
                "id=? AND motorcycle_id=? AND cancelled=0", arrayOf(id, selected.toString())) == 1)
        }
    }

    /** Un solo ciclo guarda el trabajo realizado y adelanta la base del plan recurrente. */
    fun completeMaintenancePlan(draft: MaintenanceCompletionDraft, today: LocalDate = LocalDate.now(),
        nowMs: Long = System.currentTimeMillis()) {
        val db = helper.writableDatabase
        transaction(db) {
            val selected = checkNotNull(activeId(db))
            require(draft.motorcycleId == null || draft.motorcycleId == selected)
            val plan = requireNotNull(loadPlan(db, selected, draft.planId))
            require(draft.isValid(plan.copy(motorcycleId = selected), today))
            val day = requireNotNull(draft.performedDate())
            val odometer = draft.odometerMeters()
            val updated = plan.afterService(day, odometer)
            val nextDate = updated.nextDueDate()
            val nextOdometer = updated.nextDueOdometerMeters()
            db.insertOrThrow("maintenance", null, ContentValues().apply {
                put("id", UUID.randomUUID().toString()); put("motorcycle_id", selected)
                put("title", plan.title); put("performed_date", day.toString())
                put("odometer_meters", odometer); put("notes", draft.notes.trim())
                put("next_date", nextDate?.toString()); put("next_odometer_meters", nextOdometer)
                put("parts_cents", draft.partsCents()); put("labor_cents", draft.laborCents())
                put("plan_id", plan.id)
            })
            check(db.update("maintenance_plans", ContentValues().apply {
                put("last_service_date", day.toString()); put("last_service_odometer_meters", odometer)
            }, "id=? AND motorcycle_id=? AND cancelled=0", arrayOf(plan.id, selected.toString())) == 1)
        }
    }

    fun saveLogEntry(draft: LogEntryDraft, today: LocalDate = LocalDate.now(),
        nowMs: Long = System.currentTimeMillis()) {
        require(draft.isValid(today))
        val db = helper.writableDatabase
        transaction(db) {
            val selected = checkNotNull(activeId(db))
            require(draft.motorcycleId == null || draft.motorcycleId == selected)
            val values = ContentValues().apply {
                put("motorcycle_id", selected); put("title", draft.title.trim())
                put("entry_date", draft.date.trim()); put("odometer_meters", draft.odometerMeters())
                put("category", draft.category.name); put("cost_cents", draft.costCents())
                put("notes", draft.notes.trim())
            }
            if (draft.id == null) {
                values.put("id", UUID.randomUUID().toString()); values.put("created_at_ms", nowMs)
                db.insertOrThrow("log_entries", null, values)
            } else check(db.update("log_entries", values, "id=? AND motorcycle_id=?",
                arrayOf(draft.id, selected.toString())) == 1)
        }
    }

    fun deleteLogEntry(id: String) {
        val db = helper.writableDatabase
        transaction(db) {
            val selected = checkNotNull(activeId(db))
            check(db.delete("log_entries", "id=? AND motorcycle_id=?",
                arrayOf(id, selected.toString())) == 1)
        }
    }

    fun saveObdSettings(draft: ObdSettingsDraft, nowMs: Long = System.currentTimeMillis()) {
        require(draft.isValid())
        val db = helper.writableDatabase
        transaction(db) {
            val selected = checkNotNull(activeId(db))
            require(draft.motorcycleId == null || draft.motorcycleId == selected)
            val values = ContentValues().apply {
                put("enabled", if (draft.enabled) 1 else 0)
                put("adapter_address", draft.normalizedAddress())
                put("adapter_name", draft.normalizedName())
                put("connector", draft.connector.name)
                put("compatibility_declared", if (draft.compatibilityDeclared) 1 else 0)
                put("updated_at_ms", nowMs)
            }
            val updated = db.update("obd_settings", values, "motorcycle_id=?", arrayOf(selected.toString()))
            if (updated == 0) {
                values.put("motorcycle_id", selected)
                db.insertOrThrow("obd_settings", null, values)
            } else check(updated == 1)
        }
    }

    /** Guarda una instantánea ya capturada para la moto activa; rechaza sesiones de otra moto o arquitectura obsoleta. */
    fun saveObdSnapshot(snapshot: ObdSnapshot, expectedMotorcycleId: Long) {
        require(snapshot.motorcycleId == expectedMotorcycleId)
        val db = helper.writableDatabase
        transaction(db) {
            require(activeId(db) == expectedMotorcycleId)
            val supported = JSONArray().apply { snapshot.supportedPids.forEach(::put) }
            val values = ContentValues().apply {
                put("id", snapshot.id)
                put("motorcycle_id", snapshot.motorcycleId)
                put("captured_at_ms", snapshot.capturedAtMs)
                put("captured_at_elapsed_ms", snapshot.capturedAtElapsedMs)
                put("source", snapshot.source.code)
                put("adapter_name", snapshot.adapterName)
                put("adapter_address", snapshot.adapterAddress)
                put("protocol_code", snapshot.protocolCode)
                put("supported_pids", supported.toString())
                put("readings_json", encodeReadings(snapshot.readings))
                put("adapter_voltage", snapshot.adapterVoltage)
                put("stored_dtcs", encodeDtc(snapshot.storedDtcs))
                put("pending_dtcs", encodeDtc(snapshot.pendingDtcs))
                put("permanent_dtcs", encodeDtc(snapshot.permanentDtcs))
                put("ttl_ms", snapshot.ttlMs)
            }
            db.insertOrThrow("obd_sessions", null, values)
        }
    }

    override fun close() = helper.close()
}
