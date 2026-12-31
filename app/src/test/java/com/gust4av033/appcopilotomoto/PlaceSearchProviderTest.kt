package com.gust4av033.appcopilotomoto

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlaceSearchProviderTest {

    @Test fun livePreferencePersistsWithoutChangingSearchAuthorizationOrProvider() {
        val app = RuntimeEnvironment.getApplication()
        val prefs = PlaceSearchPreferences(app)
        prefs.save("https://places.example", true, PlaceSearchProviderMode.GEOAPIFY_WORKER)
        val endpoint = prefs.endpoint()
        val mode = prefs.mode()
        assertTrue(prefs.liveSuggestionsEnabled())

        prefs.setLiveSuggestionsEnabled(false)
        val reopened = PlaceSearchPreferences(app)
        assertFalse(reopened.liveSuggestionsEnabled())
        assertTrue(reopened.consented())
        assertEquals(endpoint, reopened.endpoint())
        assertEquals(mode, reopened.mode())
    }

    // Fixture identificado con forma Nominatim jsonv2; no es una respuesta real de red.
    private val fixture = """
        [{"name":"Plaza Central","display_name":"Plaza Central, San Salvador, El Salvador","lat":"13.6929","lon":"-89.2182","address":{"country_code":"sv"}},
         {"name":"","display_name":"Calle Fixture 12, Santa Ana, El Salvador","lat":"13.9947","lon":"-89.5597","address":{"country_code":"sv"}},
         {"name":"Mala","display_name":"Sin coordenadas válidas","lat":"999","lon":"-89.0"},
         {"name":"SinDatos","display_name":""}]
    """.trimIndent()

    @Test fun parseKeepsOnlyRealFiniteCoordinatesWithNameAddressAndSource() {
        val results = NominatimPlaceSearchProvider.parseResults(fixture)
        assertEquals(2, results.size)
        assertEquals("Plaza Central", results[0].name)
        assertEquals("Plaza Central, San Salvador, El Salvador", results[0].address)
        assertEquals(13.6929, results[0].latitude, 0.0001)
        assertEquals(-89.2182, results[0].longitude, 0.0001)
        assertEquals("openstreetmap_nominatim", results[0].providerId)
        assertEquals("© OpenStreetMap contributors", results[0].attribution)
        // Sin nombre explícito se usa el primer segmento de display_name.
        assertEquals("Calle Fixture 12", results[1].name)
        assertEquals("SV", results[0].countryCode)
        assertEquals(TargetDestination("Plaza Central", 13.6929, -89.2182), results[0].toTargetDestination())
    }

    @Test fun localCountryResultsArePrioritizedWithoutRemovingForeignResults() {
        val body = """
            [
              {"name":"Mercado extranjero","display_name":"Mercado extranjero, Guatemala","lat":"14.6","lon":"-90.5","address":{"country_code":"GT"}},
              {"name":"Plaza local","display_name":"Plaza local, San Salvador, El Salvador","lat":"13.7","lon":"-89.2","address":{"country_code":"SV"}},
              {"name":"Otro exterior","display_name":"Otro exterior, México","lat":"19.4","lon":"-99.1","address":{"country_code":"MX"}}
            ]
        """.trimIndent()
        val results = NominatimPlaceSearchProvider.parseResults(body, "SV")
        assertEquals(listOf("Plaza local", "Mercado extranjero", "Otro exterior"), results.map { it.name })
        assertEquals(3, results.size)
    }

    @Test fun invalidJsonIsInvalidResponseNotInventedResults() {
        val error = assertThrows(PlaceSearchException::class.java) {
            NominatimPlaceSearchProvider.parseResults("not json")
        }
        assertEquals(PlaceSearchFailure.INVALID_RESPONSE, error.failure)
        assertThrows(PlaceSearchException::class.java) {
            NominatimPlaceSearchProvider.parseResults("{\"error\":\"x\"}")
        }
    }

    @Test fun urlSendsOnlyQueryTextWithElSalvadorBiasAndHttps() {
        val url = NominatimPlaceSearchProvider.searchUrl("https://nominatim.openstreetmap.org", "plaza central")
        assertEquals("https", url!!.scheme)
        assertEquals("/search", url.encodedPath)
        assertEquals("plaza central", url.queryParameter("q"))
        assertEquals("8", url.queryParameter("limit"))
        assertEquals(NominatimPlaceSearchProvider.EL_SALVADOR_VIEWBOX, url.queryParameter("viewbox"))
        assertEquals("0", url.queryParameter("bounded"))
        // Nunca GPS ni sesión en la consulta.
        assertNull(url.queryParameter("lat")); assertNull(url.queryParameter("lon"))
        assertNull(url.queryParameter("session"))
        assertNull(NominatimPlaceSearchProvider.searchUrl("http://nominatim.openstreetmap.org", "plaza"))
        assertNull(NominatimPlaceSearchProvider.searchUrl("https://user@openstreetmap.org", "plaza"))
        assertNull(NominatimPlaceSearchProvider.searchUrl("", "plaza"))
    }

    @Test fun providerMapsTransportRateLimitAndConsentWithoutSendingGps() = runBlocking {
        var allowed = true
        var code = 200
        var body = fixture
        var calls = 0
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            calls++
            assertEquals("GET", chain.request().method)
            assertEquals("/search", chain.request().url.encodedPath)
            assertTrue(chain.request().url.query!!.contains("q="))
            assertFalse(chain.request().url.query!!.contains("lat="))
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(code).message("fixture").body(body.toResponseBody()).build()
        }.build()
        val provider = NominatimPlaceSearchProvider({ allowed }, { "https://nominatim.openstreetmap.org" }, client)

        assertEquals(2, provider.search("plaza").size)
        // Misma consulta: caché en memoria, sin segunda petición (política Nominatim).
        assertEquals(2, provider.search("  PLAZA ").size)
        assertEquals(1, calls)

        code = 429; body = "[]"
        assertEquals(PlaceSearchFailure.RATE_LIMITED, assertThrows(PlaceSearchException::class.java) {
            runBlocking { provider.search("otra") }
        }.failure)
        code = 200; body = "{\"error\":1}"
        assertEquals(PlaceSearchFailure.INVALID_RESPONSE, assertThrows(PlaceSearchException::class.java) {
            runBlocking { provider.search("otra2") }
        }.failure)
        val requestsBeforeRevokingConsent = calls
        allowed = false
        assertEquals(PlaceSearchFailure.CONSENT, assertThrows(PlaceSearchException::class.java) {
            runBlocking { provider.search("otra3") }
        }.failure)
        assertEquals(requestsBeforeRevokingConsent, calls)
        client.dispatcher.executorService.shutdown()
    }

    @Test fun dailyBudget429HasItsOwnFailureForRecoveryGuidance() = runBlocking {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(429).message("budget exhausted")
                .header("X-Place-Search-Error", "daily_budget_exhausted")
                .body("""{"error":"daily_budget_exhausted"}""".toResponseBody()).build()
        }.build()
        val provider = NominatimPlaceSearchProvider(
            allowed = { true },
            endpoint = { "https://worker.example" },
            client = client,
            mode = { PlaceSearchProviderMode.GEOAPIFY_WORKER }
        )

        val error = assertThrows(PlaceSearchException::class.java) {
            runBlocking { provider.search("walmart") }
        }
        assertEquals(PlaceSearchFailure.DAILY_BUDGET_EXHAUSTED, error.failure)
        client.dispatcher.executorService.shutdown()
    }

    @Test fun cancelledOrSupersededSearchCannotPublishLateResult() = runBlocking {
        val states = mutableListOf<PlaceSearchSessionState>()
        val coordinator = PlaceSearchCoordinator(this, states::add)
        val pending = CompletableDeferred<List<PlaceSearchResult>>()
        val late = object : PlaceSearchProvider {
            override suspend fun search(query: String): List<PlaceSearchResult> =
                withContext(NonCancellable) { pending.await() }
        }
        coordinator.search("plaza", late); yield()
        coordinator.cancel()
        pending.complete(listOf(PlaceSearchResult("Tardío", "Dirección tardía", 13.7, -89.2))); yield(); yield()
        assertEquals(PlaceSearchStatus.IDLE, states.last().status)
        assertFalse(states.any { it.status == PlaceSearchStatus.RESULTS })

        // Una búsqueda nueva invalida la anterior aunque la vieja termine tarde.
        val pending2 = CompletableDeferred<List<PlaceSearchResult>>()
        val late2 = object : PlaceSearchProvider {
            override suspend fun search(query: String): List<PlaceSearchResult> =
                withContext(NonCancellable) { pending2.await() }
        }
        val fast = object : PlaceSearchProvider {
            override suspend fun search(query: String) = listOf(
                PlaceSearchResult("Nuevo", "Dirección nueva", 13.7, -89.2))
        }
        coordinator.search("vieja", late2); yield()
        coordinator.search("nueva", fast); yield()
        pending2.complete(listOf(PlaceSearchResult("Viejo", "Dirección vieja", 13.0, -89.0))); yield(); yield()
        assertEquals(PlaceSearchStatus.RESULTS, states.last().status)
        assertEquals("Nuevo", states.last().results.single().name)
        coordinator.cancel()
    }

    @Test fun coordinatorPublishesLoadingEmptyAndErrors() = runBlocking {
        val states = mutableListOf<PlaceSearchSessionState>()
        val coordinator = PlaceSearchCoordinator(this, states::add)
        val empty = object : PlaceSearchProvider { override suspend fun search(query: String) = emptyList<PlaceSearchResult>() }
        coordinator.search("nada", empty); yield()
        assertEquals(PlaceSearchStatus.EMPTY, states.last().status)
        val failing = object : PlaceSearchProvider {
            override suspend fun search(query: String): List<PlaceSearchResult> =
                throw PlaceSearchException(PlaceSearchFailure.NETWORK)
        }
        coordinator.search("plaza", failing); yield()
        assertEquals(PlaceSearchStatus.ERROR, states.last().status)
        assertEquals(PlaceSearchFailure.NETWORK, states.last().failure)
        assertTrue(states.any { it.status == PlaceSearchStatus.LOADING })
        coordinator.cancel()
    }

    @Test fun supersededVoiceSearchSettlesOnceWithoutCancellingManualResults() = runBlocking {
        val published = mutableListOf<PlaceSearchSessionState>()
        val spoken = mutableListOf<PlaceSearchSessionState>()
        val coordinator = PlaceSearchCoordinator(this, published::add)
        val pending = CompletableDeferred<List<PlaceSearchResult>>()
        val delayed = object : PlaceSearchProvider {
            override suspend fun search(query: String) = withContext(NonCancellable) { pending.await() }
        }
        val manualPlace = PlaceSearchResult("Parque", "Dirección", 13.7, -89.2)
        val manual = object : PlaceSearchProvider {
            override suspend fun search(query: String) = listOf(manualPlace)
        }
        coordinator.search("voz", delayed, spoken::add)
        yield()
        coordinator.search("teclado", manual)
        coordinator.cancelVoiceRequest()
        yield()
        pending.complete(listOf(manualPlace.copy(name = "Obsoleto")))
        yield()
        assertEquals(listOf(PlaceSearchSessionState()), spoken)
        assertEquals("teclado", published.last().query)
        assertEquals(listOf(manualPlace), published.last().results)
    }

    @Test fun cacheIsIsolatedByEndpointCountryAndProviderMode() = runBlocking {
        var endpoint = "https://nominatim.openstreetmap.org"
        var mode = PlaceSearchProviderMode.NOMINIM_MANUAL
        var country = "SV"
        var calls = 0
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            calls++
            val host = chain.request().url.host
            val body = if (host == "worker.example") {
                """[{"name":"UES Worker","display_name":"Universidad de El Salvador, San Salvador","lat":"13.7159","lon":"-89.2033","address":{"country_code":"sv"}}]"""
            } else {
                """[{"name":"UES Nominatim","display_name":"Universidad de El Salvador, San Salvador","lat":"13.7159","lon":"-89.2033","address":{"country_code":"sv"}}]"""
            }
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(200).message("ok").body(body.toResponseBody()).build()
        }.build()
        val provider = NominatimPlaceSearchProvider(
            allowed = { true },
            endpoint = { endpoint },
            client = client,
            countryCode = { country },
            mode = { mode }
        )

        val nominatimResults = provider.search("universidad")
        assertEquals(1, calls)
        assertEquals("UES Nominatim", nominatimResults.single().name)
        assertEquals("openstreetmap_nominatim", nominatimResults.single().providerId)
        assertEquals("© OpenStreetMap contributors", nominatimResults.single().attribution)

        // Cambiar endpoint/modo no devuelve la caché de Nominatim.
        endpoint = "https://worker.example/"
        mode = PlaceSearchProviderMode.GEOAPIFY_WORKER
        val workerResults = provider.search("universidad")
        assertEquals(2, calls)
        assertEquals("UES Worker", workerResults.single().name)
        assertEquals("geoapify_worker", workerResults.single().providerId)
        assertEquals("Powered by Geoapify · © OpenStreetMap contributors", workerResults.single().attribution)

        // Mismo endpoint normalizado sin barra final sí reutiliza su propia caché.
        endpoint = "https://worker.example"
        assertEquals("UES Worker", provider.search("UNIVERSIDAD").single().name)
        assertEquals(2, calls)

        // Cambiar país también aísla la clave de caché.
        country = "GT"
        provider.search("universidad")
        assertEquals(3, calls)
        client.dispatcher.executorService.shutdown()
    }
}
