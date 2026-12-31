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

enum class PlaceSearchFailure {
    CONSENT, CONFIGURATION, NETWORK, RATE_LIMITED, DAILY_BUDGET_EXHAUSTED, INVALID_RESPONSE
}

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

enum class PlaceSearchProviderMode(
    val id: String,
    val providerId: String,
    val attribution: String,
    val supportsLiveSuggestions: Boolean
) {
    NOMINIM_MANUAL(
        id = "nominatim_manual",
        providerId = "openstreetmap_nominatim",
        attribution = "© OpenStreetMap contributors",
        supportsLiveSuggestions = false
    ),
    GEOAPIFY_WORKER(
        id = "geoapify_worker",
        providerId = "geoapify_worker",
        attribution = "Powered by Geoapify · © OpenStreetMap contributors",
        supportsLiveSuggestions = true
    );

    companion object {
        fun fromId(id: String?): PlaceSearchProviderMode =
            entries.firstOrNull { it.id == id } ?: NOMINIM_MANUAL
    }
}

/**
 * Adaptador Nominatim / Worker compatible (OpenStreetMap). Sin clave en la APK:
 * endpoint público de la OSMF con su política de uso (máx. 1 petición/s en total,
 * User-Agent válido, atribución visible, con búsqueda manual y sin bulk) o Worker
 * propio HTTPS compatible. El endpoint es configurable en el teléfono para poder
 * cambiar de servicio sin actualizar la app. No envía GPS, sesión ni historial:
 * solo el texto que la persona escribió.
 */
internal class NominatimPlaceSearchProvider(
    private val allowed: () -> Boolean,
    private val endpoint: () -> String,
    private val client: OkHttpClient = placeSearchClient(allowed),
    private val countryCode: () -> String = { "SV" },
    private val mode: () -> PlaceSearchProviderMode = { PlaceSearchProviderMode.NOMINIM_MANUAL }
) : PlaceSearchProvider {

    private data class CacheKey(
        val providerId: String,
        val endpoint: String,
        val countryCode: String,
        val query: String
    )

    // Caché solo en memoria aislada por proveedor/endpoint normalizado, país y consulta.
    private val cache = object : LinkedHashMap<CacheKey, List<PlaceSearchResult>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CacheKey, List<PlaceSearchResult>>?) =
            size > MAX_CACHE
    }

    override suspend fun search(query: String): List<PlaceSearchResult> {
        require(PlaceSearchParser.valid(query.trim())) { "invalid query" }
        val trimmed = query.trim()
        if (!allowed()) throw PlaceSearchException(PlaceSearchFailure.CONSENT)
        val rawEndpoint = endpoint()
        val url = searchUrl(rawEndpoint, trimmed)
            ?: throw PlaceSearchException(PlaceSearchFailure.CONFIGURATION)
        val activeMode = PlaceSearchPreferences.effectiveMode(rawEndpoint, mode())
        val localCountry = countryCode().trim().uppercase(Locale.US).ifBlank { "SV" }
        val cacheKey = CacheKey(
            providerId = activeMode.providerId,
            endpoint = PlaceSearchPreferences.normalizeEndpoint(rawEndpoint).lowercase(Locale.US),
            countryCode = localCountry,
            query = trimmed.lowercase(Locale.US)
        )
        synchronized(cache) { cache[cacheKey] }?.let { return it }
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
                                r.code == 429 -> throw PlaceSearchException(
                                    if (r.header("X-Place-Search-Error") == "daily_budget_exhausted") {
                                        PlaceSearchFailure.DAILY_BUDGET_EXHAUSTED
                                    } else {
                                        PlaceSearchFailure.RATE_LIMITED
                                    }
                                )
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
        val results = parseResults(body, localCountry, activeMode.providerId, activeMode.attribution)
        synchronized(cache) { cache[cacheKey] = results }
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

        /** Parsea la respuesta jsonv2; descarta entradas sin coordenadas finitas válidas y conserva el orden relevante. */
        internal fun parseResults(
            body: String,
            localCountryCode: String = "SV",
            providerId: String = PROVIDER_ID,
            attribution: String = ATTRIBUTION
        ): List<PlaceSearchResult> = runCatching {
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
                    runCatching { add(PlaceSearchResult(name, display, lat, lon, countryCode, providerId, attribution)) }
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
    private val configurationEditable = BuildConfig.PLACE_SEARCH_CONFIGURATION_EDITABLE

    fun endpoint(): String = if (configurationEditable) {
        prefs.getString("endpoint", DEFAULT_ENDPOINT).orEmpty()
    } else {
        BuildConfig.PLACE_SEARCH_ENDPOINT
    }

    fun consented(): Boolean =
        prefs.getBoolean(CONSENT_V2_KEY, false) &&
            prefs.getString(CONSENT_SCOPE_KEY, null) == consentScope(endpoint(), mode())

    fun liveSuggestionsEnabled(): Boolean = prefs.getBoolean("live_suggestions_enabled", true)

    fun setLiveSuggestionsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("live_suggestions_enabled", enabled).apply()
    }

    fun mode(): PlaceSearchProviderMode = if (configurationEditable) {
        effectiveMode(endpoint(), PlaceSearchProviderMode.fromId(prefs.getString(MODE_KEY, null)))
    } else {
        PlaceSearchProviderMode.fromId(BuildConfig.PLACE_SEARCH_PROVIDER_MODE)
    }

    fun save(
        endpoint: String,
        consent: Boolean,
        mode: PlaceSearchProviderMode = PlaceSearchProviderMode.NOMINIM_MANUAL
    ) {
        val normalized = if (configurationEditable) normalizeEndpoint(endpoint) else this.endpoint()
        require(validEndpoint(normalized)) { "endpoint" }
        val resolvedMode = if (configurationEditable) effectiveMode(normalized, mode) else this.mode()
        PlaceSearchRuntime.cancel()
        prefs.edit().apply {
            if (configurationEditable) {
                putString("endpoint", normalized)
                putString(MODE_KEY, resolvedMode.id)
            }
            putBoolean(CONSENT_V2_KEY, consent)
            putString(CONSENT_SCOPE_KEY, if (consent) consentScope(normalized, resolvedMode) else "")
        }.apply()
    }

    companion object {
        const val DEFAULT_ENDPOINT = "https://nominatim.openstreetmap.org"
        private const val CONSENT_V2_KEY = "place_search_consent_v2"
        private const val CONSENT_SCOPE_KEY = "place_search_consent_scope_v2"
        private const val MODE_KEY = "place_search_provider_mode_v1"

        fun normalizeEndpoint(endpoint: String): String = endpoint.trim().removeSuffix("/")

        fun effectiveMode(endpoint: String, mode: PlaceSearchProviderMode): PlaceSearchProviderMode {
            val normalized = normalizeEndpoint(endpoint)
            if (normalized.equals(DEFAULT_ENDPOINT, ignoreCase = true)) return PlaceSearchProviderMode.NOMINIM_MANUAL
            return mode
        }

        private fun consentScope(endpoint: String, mode: PlaceSearchProviderMode): String =
            "${mode.id}|${normalizeEndpoint(endpoint).lowercase(Locale.US)}"

        fun supportsLiveAutocomplete(endpoint: String, mode: PlaceSearchProviderMode): Boolean =
            effectiveMode(endpoint, mode).supportsLiveSuggestions && validEndpoint(endpoint)

        fun validEndpoint(endpoint: String): Boolean {
            val url = normalizeEndpoint(endpoint).let { if (it.endsWith("/search")) it else "$it/search" }
                .toHttpUrlOrNull() ?: return false
            return url.scheme == "https" && url.host.isNotBlank() && url.username.isEmpty() && url.password.isEmpty()
        }
    }
}

enum class PlaceSearchStatus { IDLE, LOADING, RESULTS, EMPTY, ERROR }

data class PlaceSearchSessionState(
    val status: PlaceSearchStatus = PlaceSearchStatus.IDLE,
    val results: List<PlaceSearchResult> = emptyList(),
    val failure: PlaceSearchFailure? = null,
    val query: String? = null
)

/** Una búsqueda a la vez: cancelar o buscar de nuevo invalida la respuesta tardía anterior. */
internal class PlaceSearchCoordinator(
    private val scope: CoroutineScope,
    private val publish: (PlaceSearchSessionState) -> Unit
) {
    private var generation = 0L
    private var job: Job? = null
    private var onSettled: ((PlaceSearchSessionState) -> Unit)? = null

    fun cancelVoiceRequest() {
        if (onSettled != null) cancel()
    }

    fun cancel() {
        generation++
        job?.cancel()
        job = null
        val callback = onSettled
        onSettled = null
        val idle = PlaceSearchSessionState()
        publish(idle)
        callback?.invoke(idle)
    }

    fun search(query: String, provider: PlaceSearchProvider,
        onSettled: ((PlaceSearchSessionState) -> Unit)? = null) {
        cancel()
        val token = generation
        this.onSettled = onSettled
        publish(PlaceSearchSessionState(PlaceSearchStatus.LOADING, query = query))
        job = scope.launch {
            val state = try {
                val results = provider.search(query)
                if (results.isEmpty()) PlaceSearchSessionState(PlaceSearchStatus.EMPTY)
                else PlaceSearchSessionState(PlaceSearchStatus.RESULTS, results)
            } catch (e: CancellationException) {
                throw e
            } catch (e: PlaceSearchException) {
                PlaceSearchSessionState(PlaceSearchStatus.ERROR, failure = e.failure)
            } catch (e: Exception) {
                PlaceSearchSessionState(PlaceSearchStatus.ERROR, failure = PlaceSearchFailure.NETWORK)
            }
            if (token != generation) return@launch
            job = null
            val callback = this@PlaceSearchCoordinator.onSettled
            this@PlaceSearchCoordinator.onSettled = null
            val outcome = state.copy(query = query)
            publish(outcome)
            callback?.invoke(outcome)
        }
    }
}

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

/** Publica el estado real del proveedor para la hoja y el servicio de voz. */
internal object PlaceSearchRuntime {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val coordinator = PlaceSearchCoordinator(scope) { state = it }
    var state by mutableStateOf(PlaceSearchSessionState())
        private set
    // Un solo proveedor por proceso: conserva la caché en memoria entre búsquedas.
    @Volatile private var provider: NominatimPlaceSearchProvider? = null

    fun cancel() { coordinator.cancel() }

    fun cancelVoiceRequest() { coordinator.cancelVoiceRequest() }

    fun search(context: Context, query: String, automatic: Boolean = false,
        onSettled: ((PlaceSearchSessionState) -> Unit)? = null) {
        val app = context.applicationContext
        val prefs = PlaceSearchPreferences(app)
        if (automatic && (!prefs.liveSuggestionsEnabled() ||
                !PlaceSearchPreferences.supportsLiveAutocomplete(prefs.endpoint(), prefs.mode()))) return
        if (!prefs.consented()) { publishError(PlaceSearchFailure.CONSENT, onSettled); return }
        if (!PlaceSearchPreferences.validEndpoint(prefs.endpoint())) {
            publishError(PlaceSearchFailure.CONFIGURATION, onSettled)
            return
        }
        coordinator.search(query, providerFor(app), onSettled)
    }

    private fun providerFor(app: Context): NominatimPlaceSearchProvider = provider ?: NominatimPlaceSearchProvider(
        allowed = { PlaceSearchPreferences(app).consented() },
        endpoint = { PlaceSearchPreferences(app).endpoint() },
        countryCode = { placeSearchCountryCode(app) },
        mode = { PlaceSearchPreferences(app).mode() }
    ).also { provider = it }

    private fun publishError(failure: PlaceSearchFailure, onSettled: ((PlaceSearchSessionState) -> Unit)? = null) {
        coordinator.cancel()
        val error = PlaceSearchSessionState(PlaceSearchStatus.ERROR, failure = failure)
        state = error
        onSettled?.invoke(error)
    }
}

internal fun PlaceSearchFailure.messageRes(): Int = when (this) {
    PlaceSearchFailure.CONSENT -> R.string.place_search_error_consent
    PlaceSearchFailure.CONFIGURATION -> R.string.place_search_error_configuration
    PlaceSearchFailure.NETWORK -> R.string.place_search_error_network
    PlaceSearchFailure.RATE_LIMITED -> R.string.place_search_error_rate_limited
    PlaceSearchFailure.DAILY_BUDGET_EXHAUSTED -> R.string.place_search_error_daily_budget
    PlaceSearchFailure.INVALID_RESPONSE -> R.string.place_search_error_invalid_response
}
