package com.gust4av033.appcopilotomoto

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request

enum class GemmaDownloadPhase { UNAVAILABLE, MISSING, DOWNLOADING, VERIFYING, PAUSING, PAUSED, INSTALLED, STORAGE, NETWORK_ERROR, INVALID_FILE }

data class GemmaDownloadState(val phase: GemmaDownloadPhase = GemmaDownloadPhase.UNAVAILABLE, val percent: Int = 0)

/** Only an explicit Settings action starts networking. Partial data survives process restart. */
internal object GemmaModelDownload {
    private const val REVISION = "c6a1202a829ddd234650c1adaebfa7215c935c8b"
    private const val URL = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/$REVISION/"
    private const val SHA256 = "3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415"
    private const val CACHE_RESERVE = 1_073_741_824L
    private const val SIZE = TripRouteCopilot.MODEL_SIZE
    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
    private val client by lazy {
        OkHttpClient.Builder().followSslRedirects(false).readTimeout(30, TimeUnit.SECONDS).build()
    }
    private val mutableState = MutableStateFlow(GemmaDownloadState())
    val state = mutableState.asStateFlow()
    private var job: Job? = null
    @Volatile private var call: Call? = null

    fun refresh(context: Context) {
        if (job != null) return
        val phase = when {
            BuildConfig.BUILD_TYPE != "fieldTest" || !android.os.Process.is64Bit() -> GemmaDownloadPhase.UNAVAILABLE
            TripRouteCopilot.installed(context) -> GemmaDownloadPhase.INSTALLED
            mutableState.value.phase in setOf(GemmaDownloadPhase.NETWORK_ERROR, GemmaDownloadPhase.STORAGE,
                GemmaDownloadPhase.INVALID_FILE) -> mutableState.value.phase
            partial(context).length() > 0 -> GemmaDownloadPhase.PAUSED
            else -> GemmaDownloadPhase.MISSING
        }
        mutableState.value = GemmaDownloadState(phase, percent(partial(context).length()))
    }

    fun start(context: Context) {
        val app = context.applicationContext
        refresh(app)
        if (TripTestState.running || job != null || mutableState.value.phase in
            setOf(GemmaDownloadPhase.INSTALLED, GemmaDownloadPhase.UNAVAILABLE)) return

        val partial = partial(app)
        mutableState.value = GemmaDownloadState(GemmaDownloadPhase.DOWNLOADING, percent(partial.length()))
        job = scope.launch {
            try {
                val phase = withContext(Dispatchers.IO) { install(app, partial) }
                mutableState.value = GemmaDownloadState(phase, percent(partial.length()))
            } catch (_: IOException) {
                coroutineContext.ensureActive()
                val phase = if (app.filesDir.usableSpace < SIZE - partial.length() + CACHE_RESERVE)
                    GemmaDownloadPhase.STORAGE else GemmaDownloadPhase.NETWORK_ERROR
                mutableState.value = GemmaDownloadState(phase, percent(partial.length()))
            } finally {
                call = null
                job = null
                if (TripRouteCopilot.installed(app)) {
                    mutableState.value = GemmaDownloadState(GemmaDownloadPhase.INSTALLED)
                } else if (!isActive) {
                    mutableState.value = GemmaDownloadState(GemmaDownloadPhase.PAUSED, percent(partial.length()))
                }
            }
        }
    }

    fun pause() {
        val active = job?.takeIf { it.isActive } ?: return
        mutableState.value = mutableState.value.copy(phase = GemmaDownloadPhase.PAUSING)
        active.cancel()
        call?.cancel()
    }

    private fun partial(context: Context) = File(context.filesDir, TripRouteCopilot.MODEL_FILE + "." + REVISION + ".part")
    private fun percent(bytes: Long) = (100L * bytes.coerceIn(0, SIZE) / SIZE).toInt()

    private suspend fun install(context: Context, partial: File): GemmaDownloadPhase {
        if (partial.length() > SIZE && !partial.delete()) throw IOException("Partial file")
        val offset = partial.length()
        if (context.filesDir.usableSpace < SIZE - offset + CACHE_RESERVE) return GemmaDownloadPhase.STORAGE
        if (offset < SIZE) transfer(partial, offset)
        if (partial.length() != SIZE) throw IOException("Incomplete download")
        mutableState.value = GemmaDownloadState(GemmaDownloadPhase.VERIFYING, 100)
        val digest = MessageDigest.getInstance("SHA-256")
        partial.inputStream().buffered(131_072).use { input ->
            val buffer = ByteArray(131_072)
            while (true) {
                coroutineContext.ensureActive()
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        if (digest.digest().joinToString("") { "%02x".format(it) } != SHA256) {
            if (!partial.delete()) throw IOException("Invalid model could not be removed")
            return GemmaDownloadPhase.INVALID_FILE
        }
        coroutineContext.ensureActive()
        if (!partial.renameTo(TripRouteCopilot.modelFile(context))) throw IOException("Model install failed")
        return GemmaDownloadPhase.INSTALLED
    }

    private suspend fun transfer(partial: File, offset: Long) {
        val request = Request.Builder().url(URL + TripRouteCopilot.MODEL_FILE)
            .header("Accept-Encoding", "identity")
            .apply { if (offset > 0) header("Range", "bytes=$offset-") }.build()
        val download = client.newCall(request)
        call = download
        coroutineContext.ensureActive()
        download.execute().use { response ->
            val start = gemmaResponseStart(response.code, response.header("Content-Range"), offset, SIZE)
                ?: throw IOException("Unexpected download response")
            val body = response.body ?: throw IOException("Missing download body")
            if (body.contentLength() != -1L && body.contentLength() != SIZE - start)
                throw IOException("Unexpected download size")
            body.byteStream().use { input ->
                FileOutputStream(partial, start > 0).buffered(131_072).use { output ->
                    val buffer = ByteArray(131_072)
                    var written = start
                    var shown = percent(start)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (written + read > SIZE) throw IOException("Oversized download")
                        output.write(buffer, 0, read)
                        written += read
                        val progress = percent(written)
                        if (progress != shown) {
                            shown = progress
                            mutableState.value = GemmaDownloadState(GemmaDownloadPhase.DOWNLOADING, progress)
                        }
                    }
                }
            }
        }
    }

}

internal fun gemmaResponseStart(code: Int, range: String?, offset: Long, size: Long): Long? = when {
    code == 200 -> 0L
    code == 206 && range == "bytes $offset-" + (size - 1) + "/$size" -> offset
    else -> null
}
