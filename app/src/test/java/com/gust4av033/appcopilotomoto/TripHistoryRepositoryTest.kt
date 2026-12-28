package com.gust4av033.appcopilotomoto

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TripHistoryRepositoryTest {
    @get:Rule val temp = TemporaryFolder()

    private fun repository(): Pair<TripRepository, File> {
        val root = temp.newFolder()
        val directory = File(root, "trips").apply { mkdirs() }
        return TripRepository(root) to directory
    }

    private fun writeIndex(directory: File, vararg ids: Pair<String, Long>) {
        val array = JSONArray()
        ids.forEach { (id, started) ->
            array.put(JSONObject().put("id", id).put("startedAtEpochMs", started)
                .put("endedAtEpochMs", started + 600_000).put("distanceMeters", 12_400.0)
                .put("durationMs", 600_000).put("stops", 1).put("slows", 2)
                .put("samples", 120).put("events", 3))
        }
        File(directory, "trips_index.json").writeText(array.toString())
    }

    @Test fun historyIsNewestFirstAndMarksMissingRawTraces() {
        val (repository, directory) = repository()
        writeIndex(directory, "old_1" to 1_000L, "new_2" to 2_000L)
        File(directory, "trip_new_2.jsonl").writeText("""{"type":"sample","lat":13.7,"lon":-89.2,"epochMs":2000}
""")
        val history = repository.history()
        assertEquals(listOf("new_2", "old_1"), history.map { it.id })
        assertTrue(history[0].traceAvailable)
        assertFalse(history[1].traceAvailable)
        assertEquals(12_400.0, history[0].distanceMeters, 0.001)
        assertTrue(history.all { it.motorcycleId == null })
    }

    @Test fun newTripStoresOnlyTheIdentityCapturedAtStartAndLegacyRemainsUnassigned() {
        val (repository, directory) = repository()
        writeIndex(directory, "legacy" to 1_000L)
        val firstId = repository.start(epochMs = 2_000L, motorcycleId = 42L)
        // A valid real sample is enough to persist a completed summary, even at rest.
        repository.append(LocationSample(2_000L, 100L, 13.7, -89.2, null,
            0f, null, null, null, 5f, "gps", false), MovementState.DETENIDO)
        assertTrue(repository.finish(3_000L) != null)
        val nextId = repository.start(epochMs = 4_000L)
        repository.append(LocationSample(4_000L, 100L, 13.7, -89.2, null,
            0f, null, null, null, 5f, "gps", false), MovementState.DETENIDO)
        assertTrue(repository.finish(5_000L) != null)
        val trips = repository.history().associateBy { it.id }
        assertEquals(42L, trips.getValue(firstId).motorcycleId)
        assertNull(trips.getValue(nextId).motorcycleId)
        assertNull(trips.getValue("legacy").motorcycleId)
    }

    @Test fun deletingOneTripKeepsTheRestAndRemovesItsTrace() {
        val (repository, directory) = repository()
        writeIndex(directory, "old_1" to 1_000L, "new_2" to 2_000L)
        val trace = File(directory, "trip_new_2.jsonl").apply { writeText("{}") }
        assertTrue(repository.deleteTrip("new_2"))
        assertFalse(trace.exists())
        assertEquals(listOf("old_1"), repository.history().map { it.id })
        assertFalse(repository.deleteTrip("absent"))
    }

    @Test fun exportUsesTheSelectedRealTrace() {
        val (repository, directory) = repository()
        writeIndex(directory, "trip_a" to 1_000L)
        File(directory, "trip_trip_a.jsonl").writeText(
            """{"type":"sample","lat":13.70,"lon":-89.20,"epochMs":1000,"elapsedMs":10}
{"type":"sample","lat":13.71,"lon":-89.21,"epochMs":2000,"elapsedMs":20}
""")
        val payload = requireNotNull(repository.exportTrip("trip_a", false))
        assertTrue(payload.contains("\"kind\": \"real\""))
        assertTrue(payload.contains("privacyTrimMeters"))
        assertNull(repository.exportTrip("missing", false))
    }

    @Test fun unreadableIndexIsReportedAndPreserved() {
        val (repository, directory) = repository()
        val index = File(directory, "trips_index.json").apply { writeText("incomplete") }
        assertThrows(org.json.JSONException::class.java) { repository.history() }
        assertThrows(org.json.JSONException::class.java) { repository.deleteTrip("trip_a") }
        assertEquals("incomplete", index.readText())
    }
}
