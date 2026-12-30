package com.gust4av033.appcopilotomoto

import java.io.File
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BundledRoadGraphTest {
    @Test fun installsPackIntoPrivateStorageWithNoRemoteTileSource() {
        val app = RuntimeEnvironment.getApplication()
        assertTrue(BundledRoadGraph.available(app))
        val first = BundledRoadGraph.configFile(app)
        val config = JSONObject(first.readText())
        val mjolnir = config.getJSONObject("mjolnir")
        assertTrue(first.canonicalFile.toPath().startsWith(app.noBackupFilesDir.canonicalFile.toPath()))
        assertFalse(mjolnir.has("tile_url"))
        assertFalse(mjolnir.has("traffic_extract"))
        val tiles = File(mjolnir.getString("tile_dir"))
        assertTrue(tiles.walkTopDown().any { it.isFile && it.extension == "gph" && it.length() > 0 })
        assertEquals(first, BundledRoadGraph.configFile(app))
    }
}
