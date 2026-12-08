package com.gust4av033.appcopilotomoto

import android.content.Context
import android.os.SystemClock
import android.telephony.TelephonyManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Fuente real de un resultado propio; nunca se presenta una app externa como resultado de APP. */
data class PlaceSearchResult(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val countryCode: String = "",
    val providerId: String = NominatimPlaceSearchProvider.PROVIDER_ID,
    val attribution: String = NominatimPlaceSearchProvider.ATTRIBUTION
) {
    init {
        require(name.isNotBlank() && address.isNotBlank())
        require(latitude.isFinite() && latitude in -90.0..90.0 && longitude.isFinite() && longitude in -180.0..180.0)
    }
    fun toTargetDestination(): TargetDestination = TargetDestination(name, latitude, longitude)
}

enum class PlaceSearchFailure { CONSENT, CONFIGURATION, NETWORK, RATE_LIMITED, INVALID_RESPONSE }

internal class PlaceSearchException(val failure: PlaceSearchFailure) :
    Exception(failure.name)

/**
 * Geocodificación por texto, desacoplada de la UI. Es distinto de [PlacesProvider]
 * (POI por zona/ruta de Fase 7, sin implementación de red): aquí el usuario escribe
 * un lugar y se consulta con espera breve mientras escribe, además de por botón o teclado.
 */
internal interface PlaceSearchProvider {
    suspend fun search(query: String): List<PlaceSearchResult>
}

/**
 * Adaptador Nominatim (OpenStreetMap). Sin clave ni contratación: endpoint público
 * de la OSMF con su política de uso (máx. 1 petición/s en total, User-Agent válido,
 * atribución © OpenStreetMap contributors, con espera viva limitada y sin bulk; ver la nota
 * de trazabilidad). El endpoint es configurable en el teléfono para poder cambiar
 * de servicio sin actualizar la app, como exige esa política. No envía GPS, sesión
 * ni historial: solo el texto que la persona escribió.
 */
internal class NominatimPlaceSearchProvider(
    private val allowed: () -> Boolean,
    private val endpoint: () -> String,
    private val client: OkHttpClient = placeSearchClient(allowed),
    private val countryCode: () -> String = { "SV" }
) : PlaceSearchProvider {

    // Caché solo en memoria (la política pide cachear): no persiste consultas ni coordenadas.
    private val cache = object : LinkedHashMap<String, List<PlaceSearchResult>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<PlaceSearchResult>>?) =
            size > MAX_CACHE
    }

    override suspend fun search(query: String): List<PlaceSearchResult> {
        require(PlaceSearchParser.valid(query.trim())) { "invalid query" }
        val trimmed = query.trim()
        synchronized(cache) { cache[trimmed.lowercase()] }?.let { return it }
        if (!allowed()) throw PlaceSearchException(PlaceSearchFailure.CONSENT)
        val url = searchUrl(endpoint(), trimmed)
            ?: throw PlaceSearchException(PlaceSearchFailure.CONFIGURATION)
        val request = Request.Builder().url(url).build()
        val body = suspendCancellableCoroutine<String> { continuation ->
            val call: Call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(
                        PlaceSearchException(PlaceSearchFailure.NETWORK))
                }
                override fun onResponse(call: Call, response: Response) {
                    val result = runCatching {
                        response.use { r ->
                            when {
                                r.code == 429 -> throw PlaceSearchException(PlaceSearchFailure.RATE_LIMITED)
                                !r.isSuccessful -> throw PlaceSearchException(PlaceSearchFailure.NETWORK)
                                else -> {
                                    val source = checkNotNull(r.body).source()
                                    check(!source.request(MAX_BODY_BYTES + 1L)) { "too large" }
                                    source.readUtf8()
                                }
                            }
                        }
                    }
                    if (continuation.isActive) result.fold(continuation::resume, continuation::resumeWithException)
                }
            })
        }
        if (!allowed()) throw PlaceSearchException(PlaceSearchFailure.CONSENT)
        val results = parseResults(body, countryCode())
        synchronized(cache) { cache[trimmed.lowercase()] = results }
        return results
    }

    companion object {
        const val PROVIDER_ID = "openstreetmap_nominatim"
        const val PROVIDER_LABEL = "OpenStreetMap · Nominatim"
        const val ATTRIBUTION = "© OpenStreetMap contributors"
        const val MAX_BODY_BYTES = 256 * 1024L
        const val MAX_CACHE = 20
        // Sesgo (no restricción) hacia El Salvador: bounded=0 prefiere la caja, no excluye fuera.
        const val EL_SALVADOR_VIEWBOX = "-90.13,13.87,-87.68,11.98"

        internal fun searchUrl(endpoint: String, query: String): HttpUrl? {
            val base = endpoint.trim().removeSuffix("/").let { if (it.endsWith("/search")) it else "$it/search" }
                .toHttpUrlOrNull() ?: return null
            if (base.scheme != "https" || base.host.isBlank() || base.username.isNotEmpty()) return null
            return base.newBuilder()
                .addQueryParameter("q", query)
                .addQueryParameter("format", "jsonv2")
                .addQueryParameter("limit", "8")
                .addQueryParameter("addressdetails", "1")
                .addQueryParameter("accept-language", "es")
                .addQueryParameter("viewbox", EL_SALVADOR_VIEWBOX)
                .addQueryParameter("bounded", "0")
                .build()
        }

        /** Parsea la respuesta jsonv2; descarta entradas sin coordenadas finitas válidas. */
        internal fun parseResults(body: String, localCountryCode: String = "SV"): List<PlaceSearchResult> = runCatching {
            val array = JSONArray(body)
            val parsed = buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val lat = item.optString("lat").toDoubleOrNull() ?: continue
                    val lon = item.optString("lon").toDoubleOrNull() ?: continue
                    val display = item.optString("display_name").trim()
                    if (display.isEmpty()) continue
                    val name = item.optString("name").trim().ifBlank { display.substringBefore(",").trim() }
                    if (name.isEmpty()) continue
                    val countryCode = item.optJSONObject("address")?.optString("country_code")
                        ?.trim()?.uppercase().orEmpty()
                    runCatching { add(PlaceSearchResult(name, display, lat, lon, countryCode)) }
                }
            }
            val local = localCountryCode.trim().uppercase()
            parsed.sortedWith(compareByDescending<PlaceSearchResult> { it.countryCode == local })
        }.getOrElse { throw PlaceSearchException(PlaceSearchFailure.INVALID_RESPONSE) }
    }
}

private fun placeSearchClient(allowed: () -> Boolean): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).callTimeout(20, TimeUnit.SECONDS)
    .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
    .addInterceptor { chain ->
        val request = chain.request()
        val url = request.url
        if (!allowed() || request.method != "GET" || url.scheme != "https" || url.port != 443 ||
            !url.encodedPath.endsWith("/search") || url.username.isNotEmpty()) throw IOException("Place search disabled")
        chain.proceed(request.newBuilder().header("User-Agent", TripTilePolicy.USER_AGENT).build())
    }.build()

/** Consentimiento y endpoint propios, separados de mapas, clima y rutas Valhalla. Apagado por defecto. */
internal class PlaceSearchPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("place_search", Context.MODE_PRIVATE)
    fun endpoint(): String = prefs.getString("endpoint", DEFAULT_ENDPOINT).orEmpty()
    fun consented(): Boolean = prefs.getBoolean(CONSENT_KEY, false)
    fun save(endpoint: String, consent: Boolean) {
        require(validEndpoint(endpoint)) { "endpoint" }
        PlaceSearchRuntime.cancel()
        prefs.edit().putString("endpoint", endpoint.trim().removeSuffix("/"))
            .putBoolean(CONSENT_KEY, consent).apply()
    }
    companion object {
        const val DEFAULT_ENDPOINT = "https://nominatim.openstreetmap.org"
        private const val CONSENT_KEY = "place_search_consent_v1"
        fun validEndpoint(endpoint: String): Boolean {
            val url = endpoint.trim().removeSuffix("/").let { if (it.endsWith("/search")) it else "$it/search" }
                .toHttpUrlOrNull() ?: return false
            return url.scheme == "https" && url.host.isNotBlank() && url.username.isEmpty() && url.password.isEmpty()
        }
    }
}

enum class PlaceSearchStatus { IDLE, LOADING, RESULTS, EMPTY, ERROR }

data class PlaceSearchSessionState(
    val status: PlaceSearchStatus = PlaceSearchStatus.IDLE,
    val results: List<PlaceSearchResult> = emptyList(),
    val failure: PlaceSearchFailure? = null
)

/** Una búsqueda a la vez: cancelar o buscar de nuevo invalida la respuesta tardía anterior. */
internal class PlaceSearchCoordinator(
    private val scope: CoroutineScope,
    private val publish: (PlaceSearchSessionState) -> Unit
) {
    private var generation = 0L
    private var job: Job? = null
    fun cancel() { generation++; job?.cancel(); job = null; publish(PlaceSearchSessionState()) }
    fun search(query: String, provider: PlaceSearchProvider) {
        cancel()
        val token = generation
        publish(PlaceSearchSessionState(PlaceSearchStatus.LOADING))
        job = scope.launch {
            try {
                val results = provider.search(query)
                if (token != generation) return@launch
                publish(if (results.isEmpty()) PlaceSearchSessionState(PlaceSearchStatus.EMPTY)
                    else PlaceSearchSessionState(PlaceSearchStatus.RESULTS, results))
            } catch (e: CancellationException) {
                throw e
            } catch (e: PlaceSearchException) {
                if (token == generation) publish(PlaceSearchSessionState(PlaceSearchStatus.ERROR, failure = e.failure))
            } catch (e: Exception) {
                if (token == generation) publish(PlaceSearchSessionState(PlaceSearchStatus.ERROR,
                    failure = PlaceSearchFailure.NETWORK))
            }
        }
    }
}

/**
 * Puente entre la actividad y la hoja de búsqueda. No abre GPS/micrófono/voz: solo
 * ejecuta la consulta escrita que ya pasó el consentimiento, y publica el estado
 * real (cargando/resultados/vacío/error). Éxito de envío a una app externa no cuenta.
 */
internal fun placeSearchCountryCode(context: Context): String {
    val networkCode = (context.applicationContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager)
        ?.networkCountryIso
        ?.trim()
        ?.uppercase(Locale.US)
        ?.takeIf { it.matches(Regex("[A-Z]{2}")) }
    if (networkCode != null) return networkCode
    val localeCode = Locale.getDefault().country
        .trim().uppercase(Locale.US)
        .takeIf { it.matches(Regex("[A-Z]{2}")) }
    return localeCode ?: "SV"
}

internal object PlaceSearchRuntime {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val coordinator = PlaceSearchCoordinator(scope) { state = it }
    var state by mutableStateOf(PlaceSearchSessionState())
        private set
    // Un solo proveedor por proceso: conserva la caché en memoria entre búsquedas.
    @Volatile private var provider: NominatimPlaceSearchProvider? = null

    fun cancel() { coordinator.cancel() }

    fun search(context: Context, query: String) {
        val app = context.applicationContext
        val prefs = PlaceSearchPreferences(app)
        if (!prefs.consented()) { publishError(PlaceSearchFailure.CONSENT); return }
        if (!PlaceSearchPreferences.validEndpoint(prefs.endpoint())) { publishError(PlaceSearchFailure.CONFIGURATION); return }
        val current = provider ?: NominatimPlaceSearchProvider(
            allowed = { PlaceSearchPreferences(app).consented() },
            endpoint = { PlaceSearchPreferences(app).endpoint() },
            countryCode = { placeSearchCountryCode(app) }
        ).also { provider = it }
        coordinator.search(query, current)
    }

    private fun publishError(failure: PlaceSearchFailure) {
        coordinator.cancel()
        state = PlaceSearchSessionState(PlaceSearchStatus.ERROR, failure = failure)
    }
}

internal fun PlaceSearchFailure.messageRes(): Int = when (this) {
    PlaceSearchFailure.CONSENT -> R.string.place_search_error_consent
    PlaceSearchFailure.CONFIGURATION -> R.string.place_search_error_configuration
    PlaceSearchFailure.NETWORK -> R.string.place_search_error_network
    PlaceSearchFailure.RATE_LIMITED -> R.string.place_search_error_rate_limited
    PlaceSearchFailure.INVALID_RESPONSE -> R.string.place_search_error_invalid_response
}
