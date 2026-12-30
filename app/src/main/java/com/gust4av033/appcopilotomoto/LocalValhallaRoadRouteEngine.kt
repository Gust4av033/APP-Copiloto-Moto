package com.gust4av033.appcopilotomoto

import android.content.Context
import android.os.SystemClock
import com.valhalla.valhalla.Valhalla
import com.valhalla.valhalla.ValhallaException
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.zip.ZipInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Local, versioned OpenStreetMap graph. The native engine sees only private files. */
internal object BundledRoadGraph {
    const val MAP_VERSION = "sv-2026-12-28"
    private const val ASSET_DIRECTORY = "road-routing"
    private const val ARCHIVE = "$MAP_VERSION.zip"
    private const val CONFIG = "valhalla.json"
    private const val MAX_UNPACKED_BYTES = 80L * 1024 * 1024
    private val tileName = Regex("""tiles/[0-2]/(?:[0-9]{3}/)+[0-9]{3}\.gph""")

    fun available(context: Context): Boolean =
        runCatching { context.assets.list(ASSET_DIRECTORY)?.contains(ARCHIVE) == true }.getOrDefault(false)

    /** The caller serializes installation. Publish the directory only after extraction succeeds. */
    fun configFile(context: Context): File {
        val root = File(context.noBackupFilesDir, ASSET_DIRECTORY)
        val installed = File(root, MAP_VERSION)
        val configFile = File(installed, CONFIG)
        if (configFile.isFile) return configFile
        if (!root.isDirectory && !root.mkdirs()) throw IOException("Cannot create road graph directory")
        val staging = Files.createTempDirectory(root.toPath(), "install-").toFile()
        try {
            val seen = mutableSetOf<String>()
            var unpacked = 0L
            ZipInputStream(context.assets.open("$ASSET_DIRECTORY/$ARCHIVE").buffered()).use { zip ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name
                    require(name == CONFIG || tileName.matches(name))
                    require(seen.size < 1000 && seen.add(name))
                    val target = File(staging, name)
                    target.parentFile?.mkdirs()
                    target.outputStream().buffered().use { output ->
                        while (true) {
                            val count = zip.read(buffer)
                            if (count < 0) break
                            unpacked += count
                            require(unpacked <= MAX_UNPACKED_BYTES)
                            output.write(buffer, 0, count)
                        }
                    }
                }
            }
            require(CONFIG in seen && seen.size > 1)
            val extractedConfig = File(staging, CONFIG)
            val config = JSONObject(extractedConfig.readText())
            val tiles = config.getJSONObject("mjolnir")
            tiles.remove("tile_url")
            tiles.remove("tile_extract")
            tiles.remove("traffic_extract")
            tiles.put("tile_dir", File(installed, "tiles").absolutePath)
            extractedConfig.writeText(config.toString())
            if (!staging.renameTo(installed)) throw IOException("Cannot install road graph")
            return configFile
        } finally {
            if (staging.exists()) staging.deleteRecursively()
        }
    }
}

internal class LocalValhallaRoadRouteEngine(context: Context) : RoadRouteEngine {
    private val app = context.applicationContext
    override val id = ENGINE_ID

    override suspend fun plan(request: RoadRouteRequest): Result<RoadRoutePlan> = try {
        val plan = withContext(Dispatchers.IO) {
            nativeAccess.withLock {
                val config = BundledRoadGraph.configFile(app)
                ensureActive()
                val raw = Valhalla(config.absolutePath).use { actor ->
                    actor.routeRaw(ValhallaRoadRouteEngine.payload(request).toString())
                }
                ensureActive()
                ValhallaRoadRouteEngine.parse(raw, request, BundledRoadGraph.MAP_VERSION,
                    System.currentTimeMillis(), SystemClock.elapsedRealtime()).copy(engineId = id)
            }
        }
        Result.success(plan)
    } catch (e: CancellationException) {
        throw e
    } catch (e: RoadRouteException) {
        Result.failure(e)
    } catch (e: ValhallaException.Internal) {
        // In 0.6.2 the public exception exposes the native code only in its message.
        // Keep the message out of UI and diagnostics because the wrapper owns its contents.
        val code = e.message?.let { nativeErrorCode.find(it)?.groupValues?.get(1)?.toIntOrNull() }
        Result.failure(RoadRouteException(
            if (code in setOf(170, 171, 441, 442)) RoadRouteFailure.COVERAGE else RoadRouteFailure.LOCAL_ENGINE
        ))
    } catch (_: IOException) {
        Result.failure(RoadRouteException(RoadRouteFailure.LOCAL_ENGINE))
    } catch (_: LinkageError) {
        Result.failure(RoadRouteException(RoadRouteFailure.LOCAL_ENGINE))
    } catch (_: Exception) {
        Result.failure(RoadRouteException(RoadRouteFailure.INVALID_RESPONSE))
    }

    companion object {
        const val ENGINE_ID = "valhalla-local-motorcycle-beta"
        private val nativeAccess = Mutex()
        private val nativeErrorCode = Regex("""^ValhallaError\(code=(-?[0-9]+),""")
    }
}
