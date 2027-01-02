package com.gust4av033.appcopilotomoto

import android.Manifest
import android.app.KeyguardManager
import android.app.role.RoleManager
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.net.Uri
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.ContactsContract
import android.provider.Settings
import android.widget.Toast
import android.view.KeyEvent
import android.view.WindowManager
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.components.MapSearchSheet
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.components.GlassIconButton
import androidx.activity.result.PickVisualMediaRequest
import com.gust4av033.appcopilotomoto.presentation.MotorcycleUiState
import com.gust4av033.appcopilotomoto.presentation.ObdRuntimeUiState
import kotlinx.coroutines.delay
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.AudioDeviceUi
import com.gust4av033.appcopilotomoto.presentation.AudioDevicesUi
import com.gust4av033.appcopilotomoto.presentation.CopilotApp
import com.gust4av033.appcopilotomoto.presentation.CopilotScreen
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.TripHistoryItemUi
import com.gust4av033.appcopilotomoto.presentation.TripHistoryUi
import com.gust4av033.appcopilotomoto.presentation.ProbeUi
import com.gust4av033.appcopilotomoto.presentation.TripMetricsUi
import com.gust4av033.appcopilotomoto.presentation.VoiceRouteUi
import com.gust4av033.appcopilotomoto.presentation.CommandUi
import com.gust4av033.appcopilotomoto.presentation.toCommandUi
import com.gust4av033.appcopilotomoto.presentation.components.DisclosureKind
import com.gust4av033.appcopilotomoto.presentation.components.ProminentDisclosureDialog
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private var roadRoutingConfiguration by mutableStateOf(ValhallaConfiguration("", "", false))
    private var roadRoutingConsented by mutableStateOf(false)
    private val roadRoutingLocalAvailable by lazy { BundledRoadGraph.available(this) }
    private var placeSearchConsented by mutableStateOf(false)
    private var placeSearchLiveSuggestionsEnabled by mutableStateOf(true)
    private var placeSearchEndpoint by mutableStateOf(PlaceSearchPreferences.DEFAULT_ENDPOINT)
    private var placeSearchProviderMode by mutableStateOf(PlaceSearchProviderMode.NOMINIM_MANUAL)
    private var placeSearchRecents by mutableStateOf<List<TargetDestination>>(emptyList())
    private var placeSearchFavorites by mutableStateOf<List<TargetDestination>>(emptyList())
    companion object {
        // Process-owned serial worker keeps photo/DB changes ordered across Activity recreation.
        private val motorcycleWorker = Executors.newSingleThreadExecutor()
        // Lecturas OBD aisladas del worker de SQLite: pueden bloquear varios segundos en Bluetooth.
        private val obdExecutor = Executors.newSingleThreadExecutor()
        const val OBD_READ_OVERALL_TIMEOUT_MS = 30_000L
        const val ACTION_OPEN_PENDING_APP = "com.gust4av033.appcopilotomoto.OPEN_PENDING_APP"
        const val ACTION_OPEN_ASSISTANT = "com.gust4av033.appcopilotomoto.OPEN_ASSISTANT"
    }
    private val settingsStore by lazy { UserSettingsStore(this) }
    private val weatherController by lazy { WeatherController(applicationContext) }
    private fun updateWeather() {
        val now = SystemClock.elapsedRealtime()
        val fix = if (tripLocationEnabled && TripLocationAccess.available(this)) TripRecordingState.mapSession.currentFix(now) else null
        val here = fix?.takeIf { !it.isSimulated }?.let { TargetDestination("", it.latitude, it.longitude) }
        val destination = if (TripTestState.running) TripNavigationState.context.ownDestination
            else nextTripTarget ?: nextTripDestination?.let { NavigationPreferences.coordinates(this, it) }
        weatherController.update(selectedScreen == CopilotScreen.MAP || selectedScreen == CopilotScreen.WEATHER ||
            selectedScreen == CopilotScreen.PREPARE_TRIP, here, destination)
    }
    private var mapOnlineEnabled by mutableStateOf(false)
    private var firstRunGuideVisible by mutableStateOf(false)
    private var motorcycleState by mutableStateOf(MotorcycleUiState())
    private var obdRuntime by mutableStateOf(ObdRuntimeUiState())
    private var obdReadGeneration = 0
    private var obdReadBikeId: Long? = null
    @Volatile private var obdReadLink: ObdLink? = null
    @Volatile private var obdReadAbortFailure: ObdFailure? = null
    private var obdPermissionPendingAction: (() -> Unit)? = null
    private var obdPermissionPendingFailure: ((ObdFailure) -> Unit)? = null
    private val obdTimeoutTask = Runnable {
        if (obdRuntime.reading) abortObdRead(ObdFailure.READ_TIMEOUT)
    }
    private fun ensureObdBtPermission(action: () -> Unit, onFailure: (ObdFailure) -> Unit) {
        if (isDestroyed || audioBusy()) {
            onFailure(ObdFailure.NOT_AT_REST)
            return
        }
        if (ObdBluetooth.hasPermission(this)) action()
        else {
            obdPermissionPendingAction = action
            obdPermissionPendingFailure = onFailure
            obdBluetoothPermission.launch(ObdBluetooth.permissionName())
        }
    }
    private fun listObdAdapters() {
        if (isDestroyed || obdRuntime.listingAdapters) return
        obdRuntime = obdRuntime.copy(listingAdapters = true, adapterError = null)
        val appContext = applicationContext
        obdExecutor.execute {
            val outcome = runCatching { ObdBluetooth.bondedAdapters(appContext) }
            mainHandler.post {
                if (isDestroyed) return@post
                outcome.fold(
                    onSuccess = { adapters -> obdRuntime = obdRuntime.copy(adapters = adapters,
                        adaptersLoaded = true, listingAdapters = false, adapterError = null) },
                    onFailure = { error ->
                        val failure = (error as? ObdException)?.failure ?: ObdFailure.BLUETOOTH_ERROR
                        obdRuntime = obdRuntime.copy(listingAdapters = false, adapterError = failure)
                    }
                )
            }
        }
    }
    private fun startObdRead() {
        if (isDestroyed || audioBusy()) {
            obdRuntime = obdRuntime.copy(error = ObdFailure.NOT_AT_REST)
            return
        }
        if (obdRuntime.reading) return
        val bike = motorcycleState.data.profile ?: return
        val settings = motorcycleState.data.obdSettings
        if (settings == null || !settings.canRead()) {
            obdRuntime = obdRuntime.copy(error = ObdFailure.NOT_CONFIGURED)
            return
        }
        val generation = ++obdReadGeneration
        obdReadAbortFailure = null
        obdReadBikeId = bike.id
        val link = BluetoothSppObdLink(applicationContext)
        obdReadLink = link
        obdRuntime = obdRuntime.copy(reading = true, error = null, listingAdapters = false)
        mainHandler.removeCallbacks(obdTimeoutTask)
        mainHandler.postDelayed(obdTimeoutTask, OBD_READ_OVERALL_TIMEOUT_MS)
        val appContext = applicationContext
        val bikeId = bike.id
        obdExecutor.execute {
            val captured = runCatching {
                ObdSessionReader.capture(link, settings, bikeId, System.currentTimeMillis(),
                    SystemClock.elapsedRealtime())
            }
            runCatching { link.close() }
            val abortedBeforeSave = obdReadAbortFailure
            val stored = if (abortedBeforeSave != null) {
                Result.failure(ObdException(abortedBeforeSave))
            } else captured.mapCatching { snapshot ->
                val abortedNow = obdReadAbortFailure
                if (abortedNow != null) throw ObdException(abortedNow)
                MotorcycleRepository(appContext).use { repository ->
                    repository.saveObdSnapshot(snapshot, bikeId)
                }
            }
            mainHandler.post {
                if (generation != obdReadGeneration || isDestroyed) return@post
                mainHandler.removeCallbacks(obdTimeoutTask)
                if (obdReadLink === link) obdReadLink = null
                obdReadBikeId = null
                val aborted = obdReadAbortFailure
                obdReadAbortFailure = null
                val failure = aborted ?: stored.exceptionOrNull()?.let {
                    (it as? ObdException)?.failure ?: ObdFailure.READ_ERROR
                }
                if (failure != null) {
                    obdRuntime = obdRuntime.copy(reading = false, error = failure)
                } else {
                    obdRuntime = obdRuntime.copy(reading = false, error = null)
                    motorcycleWork()
                }
            }
        }
    }
    private fun abortObdRead(failure: ObdFailure) {
        if (!obdRuntime.reading) return
        if (obdReadAbortFailure == null) obdReadAbortFailure = failure
        runCatching { obdReadLink?.close() }
    }
    private fun motorcycleWork(failureRes: Int = R.string.motorcycle_load_error,
        allowUnloaded: Boolean = false,
        mutation: ((MotorcycleRepository, MotorcyclePhotoStore) -> Unit)? = null) {
        if (isDestroyed || motorcycleState.working) return
        if (mutation != null && (audioBusy() || !allowUnloaded && (!motorcycleState.loaded || motorcycleState.error))) return
        val before = motorcycleState
        motorcycleState = before.copy(working = true, error = false, messageRes = null)
        val appContext = applicationContext
        motorcycleWorker.execute {
            val result = runCatching {
                val photos = MotorcyclePhotoStore(appContext)
                val data = MotorcycleRepository(appContext).use { repository ->
                    mutation?.invoke(repository, photos)
                    repository.load()
                }
                val photo = data.profile?.photoName?.let { name -> runCatching { photos.read(name)?.asImageBitmap() }.getOrNull() }
                val photoMissing = data.profile?.photoName != null && photo == null
                val gps = runCatching { TripRepository(appContext.filesDir).recordedDistance() }
                val history = runCatching { TripRepository(appContext.filesDir).history() }
                val trips = history.getOrNull().orEmpty()
                MotorcycleUiState(data = data, loaded = true, photo = photo,
                    gpsDistanceMeters = gps.getOrNull()?.first, gpsTripCount = gps.getOrNull()?.second ?: 0,
                    gpsReadFailed = gps.isFailure, revision = before.revision + if (mutation != null) 1 else 0,
                    associatedTrips = trips.filter { data.profile != null && it.motorcycleId == data.profile.id },
                    unassignedTripCount = trips.count { it.motorcycleId == null },
                    associatedTripsReadFailed = history.isFailure,
                    messageRes = if (photoMissing) R.string.motorcycle_photo_missing
                        else if (mutation != null) R.string.motorcycle_saved else null)
            }
            mainHandler.post {
                if (!isDestroyed) {
                    motorcycleState = result.getOrElse {
                        before.copy(working = false, error = true, messageRes = failureRes)
                    }
                }
            }
        }
    }
    private val developerChallenge = DeveloperAccessChallenge()
    private var developerEnabled by mutableStateOf(false)
    private var developerDiagnosticsUnlocked by mutableStateOf(BuildConfig.SHOW_DIAGNOSTICS_BY_DEFAULT)
    private var pendingDisclosure by mutableStateOf<DisclosureKind?>(null)
    private var pendingDisclosureAction: (() -> Unit)? = null
    private fun disclose(kind: DisclosureKind, action: () -> Unit) {
        pendingDisclosureAction = action
        pendingDisclosure = kind
    }
    private var developerConfirmationRequested by mutableStateOf(false)
    private var standaloneCommand by mutableStateOf(false)
    private var standaloneVoiceReady by mutableStateOf(false)
    private var standaloneFromPanel = false
    private var standaloneSpeaking by mutableStateOf(false)
    private val standaloneReplySpeaker by lazy { InformationalTripSpeaker(applicationContext, maxSpeechMs = 30_000L) }
    private var copilotColorTheme by mutableStateOf(com.gust4av033.appcopilotomoto.presentation.theme.CopilotColorTheme.NEUTRAL)
    private var configurationNotice by mutableStateOf("")
    private var microphoneGranted by mutableStateOf(false)
    private var bluetoothGranted by mutableStateOf(false)
    private var notificationsGranted by mutableStateOf(false)
    private var callsGranted by mutableStateOf(false)
    private var installedVersion = ""
    private fun canRunDeveloperTools() = developerEnabled && BuildConfig.DEBUG
    private val mainHandler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    // Las lecturas de presentación no esperan detrás de una medición de cinco segundos.
    private val presentationWorker = Executors.newSingleThreadExecutor()
    private var presentationGeneration = 0
    private var presentationSyncGeneration = 0
    private var deviceRefreshInFlight = false
    private var catalogRefreshInFlight = false
    private var catalogLoadedAt = 0L
    private var assistantSelected by mutableStateOf(false)
    private var appCatalogLoading by mutableStateOf(false)
    private val speech by lazy { AndroidSpeechToTextProvider(applicationContext) }
    private val testReadyCueLazy = lazy { TripReadyCue(applicationContext) }
    private val testReadyCue by testReadyCueLazy
    private val media by lazy { MediaActionAdapter(applicationContext) }
    private val actions by lazy { ActionExecutor(this, media) }
    private val audioManager by lazy { getSystemService(AudioManager::class.java) }
    private var audioDevices by mutableStateOf(AudioDevicesUi())
    private var audioDeviceMessage = ""
    private val refreshDevicesTask = object : Runnable {
        override fun run() {
            refreshAudioDevices()
            if (TripTestState.running) {
                val selected = actions.currentMusicPlayer()
                currentTripMusicPlayer = selected.getOrNull()
                currentTripMusicMessage = selected.exceptionOrNull()?.message.orEmpty()
            } else { currentTripMusicPlayer = null; currentTripMusicMessage = "" }
            if (developerEnabled) tripContextReport = "GPS: ${TripRecordingState.locationStatus}\n" + TripContextDiagnostics.report(
                TripContextCollector.snapshot(this@MainActivity), SystemClock.elapsedRealtime(),
                TripRecordingState.movement, TripRecordingState.samples, TripRecordingState.events)
            // Los índices de volumen aún necesitan refresco; las consultas ocurren fuera de UI.
            mainHandler.postDelayed(this, 2_000L)
        }
    }
    private var wakeProvider: WakeWordProvider? = null
    private var wakeResumeTask: Runnable? = null
    private var pendingSpeechStart: Runnable? = null
    private var wakeCycle = 0
    private var consecutiveEmptyCommands = 0
    private val recentWakeDetections = ArrayDeque<Long>()
    private var running by mutableStateOf(false)
    private var listening by mutableStateOf(false)
    private var wakeEnabled by mutableStateOf(false)
    private var wakeTransition by mutableStateOf(false)
    private var wakeDetections by mutableStateOf(0)
    private var wakeSensitivity by mutableFloatStateOf(80f)
    private var wakePhrase by mutableStateOf(WakePhrase.ALEXA)
    private var tripAudioMode by mutableStateOf(WakeAudioMode.BLUETOOTH)
    private var tripCallContact by mutableStateOf<TripCallContact?>(null)
    private var tripCallMessage by mutableStateOf("Para llamar por nombre, habilitá los permisos antes del viaje.")
    private var wakeMessage by mutableStateOf("Elegí una frase e iniciá la sesión con la app abierta.")
    private var message by mutableStateOf("Conectá el casco Bluetooth y pulsá Iniciar prueba.")
    private var voiceMessage by mutableStateOf("Iniciá la reproducción en tu app de música antes de probar la orden.")
    private var appCatalogMessage by mutableStateOf("Buscando las aplicaciones que se pueden abrir…")
    private var appCommands by mutableStateOf<List<String>>(emptyList())
    private var musicPlayers by mutableStateOf<List<MusicPlayer>>(emptyList())
    private var selectedMusicPlayer by mutableStateOf<String?>(null)
    private var currentTripMusicPlayer by mutableStateOf<ResolvedMusicPlayer?>(null)
    private var currentTripMusicMessage by mutableStateOf("")
    private var musicPlayersMessage by mutableStateOf("")
    private var navigationAvailable by mutableStateOf(false)
    private var navigationProvider by mutableStateOf(NavigationApp.WAZE)
    private var navigationHomeAddress by mutableStateOf("")
    private var navigationWorkAddress by mutableStateOf("")
    private var navigationHomeCoordinates by mutableStateOf("")
    private var navigationWorkCoordinates by mutableStateOf("")
    private var nextTripDestination by mutableStateOf<NavigationDestination?>(null)
    private var sharedDestinationInput: String? = null
    private var sharedDestination by mutableStateOf<SharedDestination?>(null)
    private var voicePlaceQuery by mutableStateOf<String?>(null)
    private var nextTripTarget by mutableStateOf<TargetDestination?>(null)
    private var tripContextReport by mutableStateOf("")
    private fun refreshSavedCoordinates() {
        navigationHomeCoordinates = NavigationPreferences.coordinates(this, NavigationDestination.HOME)
            ?.let { "${it.latitude},${it.longitude}" }.orEmpty()
        navigationWorkCoordinates = NavigationPreferences.coordinates(this, NavigationDestination.WORK)
            ?.let { "${it.latitude},${it.longitude}" }.orEmpty()
        nextTripDestination = NavigationPreferences.nextTripDestination(this)
        nextTripTarget = NavigationPreferences.nextTripTarget(this)
    }
    private var tripLocationEnabled by mutableStateOf(false)
    private var tripLocationAvailable by mutableStateOf(false)
    private var lastNavigationRequest by mutableStateOf<NavigationDestination?>(null)
    private var chatCapabilities by mutableStateOf<List<ContactChatCapability>>(emptyList())
    private var chatContactsGranted by mutableStateOf(false)
    private var chatIntegrationMessage by mutableStateOf("")
    private var lastTestCommand by mutableStateOf<CommandUi?>(null)
    private var assistantMessage by mutableStateOf("Opcional: probá el botón del Y12 como acceso a una orden corta.")
    private var audioDiagnostic by mutableStateOf("Actualizá los niveles con la moto detenida y la sesión activa.")
    private var overlayEnabled by mutableStateOf(false)
    private var overlayPermission by mutableStateOf(false)
    private var overlayMessage by mutableStateOf("")
    private var tripButtonBinding by mutableStateOf(TripButtonBinding.NONE)
    private var mediaAccessGranted by mutableStateOf(false)
    private var wazeObservationEnabled by mutableStateOf(false)
    private var wazeObservationGranted by mutableStateOf(false)
    private var wazeScreenEnabled by mutableStateOf(false)
    private var wazeScreenGranted by mutableStateOf(false)
    private var manualActivationOnly by mutableStateOf(false)
    private var buttonProbeActive by mutableStateOf(false)
    private var buttonProbeLog by mutableStateOf<List<String>>(emptyList())
    private var buttonProbeMessage by mutableStateOf("")
    private val buttonProbe by lazy { HeadsetButtonProbe(this) { active, log, status ->
        buttonProbeActive = active
        buttonProbeLog = log
        buttonProbeMessage = status
    } }
    private var selectedScreen by mutableStateOf(
        if (TripTestState.running) CopilotScreen.MAP else CopilotScreen.HOME
    )
    private var tripHistory by mutableStateOf(TripHistoryUi())
    private var tripHistoryRead = 0

    private fun refreshTripHistory() {
        val request = ++tripHistoryRead
        tripHistory = tripHistory.copy(loading = true, failed = false)
        val appContext = applicationContext
        motorcycleWorker.execute {
            val result = runCatching { TripRepository(appContext.filesDir).history() }
            mainHandler.post {
                if (!isDestroyed && request == tripHistoryRead) tripHistory = result.fold(
                    onSuccess = { trips ->
                        TripHistoryUi(items = trips.map {
                            TripHistoryItemUi(it.id, it.startedAtEpochMs,
                                it.distanceMeters, it.durationMs, it.samples, it.traceAvailable)
                        }, loaded = true)
                    },
                    onFailure = { tripHistory.copy(loading = false, failed = true) }
                )
            }
        }
    }

    private fun showTripHistoryNotice(message: Int) {
        configurationNotice = getString(message)
        Toast.makeText(this, configurationNotice, Toast.LENGTH_SHORT).show()
    }

    private fun shareTripExport(payload: String, gpx: Boolean) {
        runCatching {
            val share = Intent(Intent.ACTION_SEND).setType(if (gpx) "application/gpx+xml" else "application/json")
                .putExtra(Intent.EXTRA_TEXT, payload)
            startActivity(Intent.createChooser(share, getString(R.string.trip_export_chooser)))
        }.onFailure { showTripHistoryNotice(R.string.trip_export_failed) }
    }

    private fun shareDestination(target: TargetDestination) {
        val geo = "geo:${target.latitude},${target.longitude}?q=${target.latitude},${target.longitude}" +
            "(${Uri.encode(target.label)})"
        val text = getString(R.string.prepare_share_text, target.label, geo)
        runCatching {
            val share = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, text)
            startActivity(Intent.createChooser(share, getString(R.string.prepare_share_chooser)))
        }.onFailure {
            configurationNotice = getString(R.string.prepare_share_failed)
            Toast.makeText(this, configurationNotice, Toast.LENGTH_LONG).show()
        }
    }

    /** Abre el destino en el navegador elegido; una solicitud no confirma una ruta activa. */
    private fun openExternalDestination(target: TargetDestination) {
        val intent = when (navigationProvider) {
            NavigationApp.WAZE -> Intent(Intent.ACTION_VIEW, Uri.parse(wazeDestinationLink(target)))
                .setPackage(NavigationApp.WAZE.packageName)
            NavigationApp.GOOGLE_MAPS ->
                googleMapsNavigationIntent("${target.latitude},${target.longitude}")
        }
        if (intent.resolveActivity(packageManager) == null) {
            configurationNotice = getString(R.string.prepare_external_missing, navigationProvider.label)
            Toast.makeText(this, configurationNotice, Toast.LENGTH_LONG).show()
            return
        }
        runCatching { startActivity(intent) }.onFailure {
            configurationNotice = getString(R.string.prepare_external_missing, navigationProvider.label)
            Toast.makeText(this, configurationNotice, Toast.LENGTH_LONG).show()
        }
    }

    private fun exportStoredTrip(id: String?, gpx: Boolean) {
        if (audioBusy()) return
        motorcycleWorker.execute {
            val exported = runCatching {
                val repository = TripRepository(filesDir)
                if (id == null) repository.exportLast(gpx) else repository.exportTrip(id, gpx)
            }
            mainHandler.post {
                if (!isDestroyed && !audioBusy() && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    exported.fold(
                        onSuccess = { payload ->
                            if (payload == null) showTripHistoryNotice(R.string.trip_export_empty)
                            else shareTripExport(payload, gpx)
                        },
                        onFailure = { showTripHistoryNotice(R.string.trip_export_failed) }
                    )
                }
            }
        }
    }
    private var result by mutableStateOf<AudioProbeResult?>(null)
    private var pendingAction: (() -> Unit)? = null

    private val audioDevicePermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        audioDeviceMessage = if (granted) "" else getString(R.string.devices_permission_denied)
        refreshAudioDevices()
    }

    private val permissionRequest = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val action = pendingAction
        pendingAction = null
        if (permissions.isNotEmpty() && permissions.values.all { it }) action?.invoke()
        else {
            message = "Se necesita permiso de micrófono y, en Android 12 o posterior, de Bluetooth para esta prueba."
            voiceMessage = message
            TripTestState.status = "Se necesitan los permisos solicitados para mostrar la notificación y usar el micrófono del casco."
        }
    }

    private val tripLocationPermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val granted = TripLocationAccess.permission(this)
        settingsStore.setTripLocationEnabled(granted)
        tripLocationEnabled = granted
        tripLocationAvailable = TripLocationAccess.available(this)
        TripRepository(filesDir).prune()
        configurationNotice = if (granted) "GPS local activado. Los datos quedan en este teléfono."
            else "Contexto GPS no disponible: permiso denegado."
    }

    private val obdBluetoothPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = obdPermissionPendingAction
        val onFailure = obdPermissionPendingFailure
        obdPermissionPendingAction = null
        obdPermissionPendingFailure = null
        if (granted) {
            if (audioBusy()) onFailure?.invoke(ObdFailure.NOT_AT_REST)
            else action?.invoke()
        } else {
            onFailure?.invoke(ObdFailure.PERMISSION_DENIED)
        }
    }

    private val assistantRoleRequest = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        assistantSelected = isSelectedAssistant()
        assistantMessage = if (assistantSelected) {
            "APP es el asistente elegido. Pulsá el Y12 durante la sesión o probá una orden corta sin sesión."
        } else "APP no quedó como asistente. Gemini sigue disponible; podés volver a probar cuando quieras."
    }

    private val callPermissionRequest = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        tripCallMessage = if (listOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE)
                .all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) "Llamadas habilitadas para el contacto elegido."
        else "Sin permiso de teléfono, las órdenes de llamada no marcarán."
    }

    private val chatContactsPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        chatContactsGranted = granted
        chatIntegrationMessage = if (granted) "Contactos habilitados para abrir chats por nombre."
            else "Sin contactos no se pueden resolver chats por nombre. Podés habilitarlos en Ajustes de Android."
    }

    private val namedCallPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        tripCallMessage = if ((listOf(Manifest.permission.READ_CONTACTS) + if (BuildConfig.ALLOW_DIRECT_CALL)
                listOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE) else emptyList())
                .all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) {
            "Listo: podés decir ‘llama a [nombre]’ durante la sesión."
        } else if (BuildConfig.ALLOW_DIRECT_CALL) "Faltan permisos de contactos o llamadas; podés seguir usando música y volumen."
        else "Falta el permiso de contactos para abrir el marcador por nombre."
    }

    private val contactPicker = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data ?: return@registerForActivityResult
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val selected = runCatching {
            val columns = arrayOf(
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
            )
            contentResolver.query(uri, columns, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) null else {
                    val number = cursor.getString(cursor.getColumnIndexOrThrow(columns[0]))
                    val name = cursor.getString(cursor.getColumnIndexOrThrow(columns[1]))
                    TripCallContactStore.save(this, name.orEmpty(), number.orEmpty())
                }
            }
        }.getOrNull()
        if (selected == null) {
            tripCallMessage = "No se pudo guardar ese número. Elegí un contacto con teléfono válido."
        } else {
            tripCallContact = selected
            tripCallMessage = "Contacto de prueba: ${selected.display}."
            if (BuildConfig.ALLOW_DIRECT_CALL && listOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE)
                    .any { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }) {
                callPermissionRequest.launch(arrayOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE))
            }
        }
    }

    private var keepScreenOnDuringTrip by mutableStateOf(true)
    // La apertura por voz requiere una Activity visible y el teléfono desbloqueado.
    private val voiceAppOpener: (String) -> Boolean = { token ->
        lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
            !getSystemService(KeyguardManager::class.java).isKeyguardLocked &&
            openPendingApp(token)
    }

    private val voiceMusicSearcher: (MusicSearchRequest) -> Result<Unit> = { request ->
        runCatching {
            check(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                !getSystemService(KeyguardManager::class.java).isKeyguardLocked) {
                "${request.player.label} requiere APP visible y el teléfono desbloqueado."
            }
            actions.sendMusicSearch(request).getOrThrow()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        TripTestState.restore(this)
        HeadsetSelection.restore(this)
        developerEnabled = settingsStore.developerEnabled(BuildConfig.DEBUG)
        developerDiagnosticsUnlocked = settingsStore.developerDiagnosticsUnlocked()
        installedVersion = runCatching { packageManager.getPackageInfo(packageName, 0).versionName.orEmpty() }
            .getOrNull()?.takeIf(String::isNotBlank) ?: BuildConfig.VERSION_NAME
        copilotColorTheme = com.gust4av033.appcopilotomoto.presentation.theme.CopilotColorTheme.read(this)
        firstRunGuideVisible = !getSharedPreferences("ui_settings", MODE_PRIVATE)
            .getBoolean("first_run_guide_completed", false)
        manualActivationOnly = getSharedPreferences("ui_settings", MODE_PRIVATE)
            .getBoolean(TripActivationPolicy.PREFERENCE, false)
        selectedMusicPlayer = actions.preferredMusicPlayer()
        keepScreenOnDuringTrip = getSharedPreferences("ui_settings", MODE_PRIVATE)
            .getBoolean("keep_screen_on_during_trip", true)
        tripCallContact = TripCallContactStore.load(this)
        tripAudioMode = runCatching {
            WakeAudioMode.valueOf(getSharedPreferences("ui_settings", MODE_PRIVATE)
                .getString("trip_audio_mode", WakeAudioMode.BLUETOOTH.name).orEmpty())
        }.getOrDefault(WakeAudioMode.BLUETOOTH)
        savedInstanceState?.let { saved ->
            selectedScreen = runCatching { CopilotScreen.valueOf(saved.getString("ui_screen").orEmpty()) }
                .getOrDefault(selectedScreen)
            wakePhrase = runCatching { WakePhrase.valueOf(saved.getString("ui_phrase").orEmpty()) }
                .getOrDefault(WakePhrase.ALEXA)
            tripAudioMode = runCatching { WakeAudioMode.valueOf(saved.getString("ui_input").orEmpty()) }
                .getOrDefault(WakeAudioMode.BLUETOOTH)
            wakeSensitivity = saved.getFloat("ui_sensitivity", 80f).coerceIn(40f, 85f)
        }
        val voiceSettings = settingsStore.loadVoice(savedInstanceState?.getString("ui_phrase"),
            savedInstanceState?.takeIf { it.containsKey("ui_sensitivity") }?.getFloat("ui_sensitivity"))
        wakePhrase = WakePhrase.valueOf(voiceSettings.first)
        wakeSensitivity = voiceSettings.second
        if (!canRunDeveloperTools() && (tripAudioMode == WakeAudioMode.PHONE_WAKE || manualActivationOnly)) {
            tripAudioMode = if (manualActivationOnly) WakeAudioMode.BUTTON else WakeAudioMode.BLUETOOTH
            manualActivationOnly = false
            getSharedPreferences("ui_settings", MODE_PRIVATE).edit().putString("trip_audio_mode", tripAudioMode.name)
                .putBoolean(TripActivationPolicy.PREFERENCE, false).apply()
            configurationNotice = getString(R.string.settings_experimental_reset)
        }
        savedInstanceState?.getString("shared_destination_input")?.let { raw ->
            sharedDestinationInput = raw
            sharedDestination = SharedDestinationParser.parse(raw, getString(R.string.map_point_label))
        }
        setContent { AppUi() }
        if (!handleSharedDestination(intent)) handleAssistantInvocation(intent)
    }

    /** Único puente entre el runtime de fase 1 y las pantallas Compose. */
    @Composable
    private fun AppUi() {
        val gemmaDownload by GemmaModelDownload.state.collectAsState()
        LaunchedEffect(selectedScreen, tripLocationEnabled, tripLocationAvailable, TripRecordingState.mapSession.lastFix,
            nextTripDestination, nextTripTarget, TripNavigationState.context.ownDestination) {
            updateWeather()
            if (selectedScreen == CopilotScreen.MAP || selectedScreen == CopilotScreen.HOME ||
                selectedScreen == CopilotScreen.WEATHER || selectedScreen == CopilotScreen.PREPARE_TRIP)
                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) { updateWeather(); delay(5_000) }
            }
        }
        LaunchedEffect(selectedScreen, TripRecordingState.mapSession.endedAtElapsedMs) {
            if (selectedScreen == CopilotScreen.TRIP || selectedScreen == CopilotScreen.HOME) refreshTripHistory()
            if (selectedScreen == CopilotScreen.HOME && !motorcycleState.loaded) motorcycleWork()
        }
        var routeRefresh by remember { mutableLongStateOf(0L) }
        LaunchedEffect(TripTestState.running) {
            if (!TripTestState.running) routeRefresh = 0L
            while (TripTestState.running) {
                routeRefresh = SystemClock.elapsedRealtime()
                tripLocationAvailable = TripLocationAccess.available(this@MainActivity)
                delay(if ((selectedScreen == CopilotScreen.MAP || selectedScreen == CopilotScreen.TRIP) && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) 1_000 else 5_000)
            }
        }
        // The tick requests recomposition; observation age must use the clock at this render.
        val routeNow = maxOf(SystemClock.elapsedRealtime(), routeRefresh)
        val observedRoute = if (TripTestState.running)
            TripContextCollector.routeCardSnapshot(this@MainActivity, nowElapsed = routeNow)
        else TripContextSnapshot()
        pendingDisclosure?.let { kind ->
            ProminentDisclosureDialog(kind, onContinue = {
                val action = pendingDisclosureAction
                pendingDisclosureAction = null
                pendingDisclosure = null
                action?.invoke()
            }, onDismiss = {
                if (kind == DisclosureKind.MICROPHONE) pendingAction = null
                pendingDisclosureAction = null
                pendingDisclosure = null
            })
        }
        val state = CopilotUiState(
            motorcycle = motorcycleState,
            obd = obdRuntime,
            developerAccess = DeveloperAccess(developerEnabled, BuildConfig.DEBUG),
            developerDiagnosticsUnlocked = developerDiagnosticsUnlocked,
            accessibilityWazeAvailable = BuildConfig.ALLOW_ACCESSIBILITY_WAZE,
            developerConfirmationRequested = developerConfirmationRequested,
            installedVersion = installedVersion,
            firstRunGuideVisible = firstRunGuideVisible,
            configurationNotice = configurationNotice,
            microphoneGranted = microphoneGranted,
            bluetoothGranted = bluetoothGranted,
            notificationsGranted = notificationsGranted,
            callsGranted = callsGranted,
            standaloneListening = standaloneCommand && listening,
            standaloneSpeaking = standaloneSpeaking,
            standaloneVoiceReady = standaloneVoiceReady,
            colorTheme = copilotColorTheme,
            interactionPhase = TripTestState.interactionPhase,
            sessionProblem = TripTestState.sessionProblem,
            tripActive = TripTestState.running,
            keepScreenOnDuringTrip = keepScreenOnDuringTrip,
            restoringAudio = TripTestState.restoringAudio,
            commandReady = TripTestState.commandReady,
            callPhase = TripTestState.callPhase,
            measuring = running,
            listening = listening,
            wakeEnabled = wakeEnabled,
            wakeTransition = wakeTransition,
            tripStatus = TripTestState.status,
            lastCommandResult = TripTestState.lastCommandResult,
            pendingAppName = TripTestState.pendingAppName,
            pendingDraftText = TripTestState.pendingDraftText,
            pendingAppToken = TripTestState.pendingAppToken,
            lastTripCommand = TripTestState.lastRoutedCommand?.toCommandUi(),
            lastTestCommand = lastTestCommand,
            metrics = TripMetricsUi(
                detections = TripTestState.detections,
                manualCommands = TripTestState.manualCommands,
                recognized = TripTestState.recognized,
                actions = TripTestState.actions,
                failures = TripTestState.failures,
                readyLatencyMs = TripTestState.lastWakeToSttMs,
                totalLatencyMs = TripTestState.lastLatencyMs
            ),
            phraseId = wakePhrase.name,
            phraseLabel = wakePhrase.label,
            sensitivity = wakeSensitivity,
            inputId = if (TripTestState.running) TripTestState.audioMode.name else tripAudioMode.name,
            switchingMode = TripTestState.switchingMode,
            manualActivationOnly = if (TripTestState.running) TripTestState.manualActivationOnly else manualActivationOnly,
            tripButtonBinding = tripButtonBinding.name,
            mediaAccessGranted = mediaAccessGranted,
            pipelineMetrics = TripTestState.pipeline,
            buttonProbeActive = buttonProbeActive,
            buttonProbeLog = buttonProbeLog,
            buttonProbeMessage = buttonProbeMessage,
            overlayEnabled = overlayEnabled,
            overlayPermissionGranted = overlayPermission,
            overlayHidden = TripTestState.overlayHidden,
            overlayMessage = overlayMessage.ifBlank { TripTestState.overlayMessage },
            audioCaptureGeneration = TripTestState.audioCaptureGeneration,
            audioDevices = audioDevices,
            assistantSelected = assistantSelected,
            assistantMessage = assistantMessage,
            voiceMessage = voiceMessage,
            speechLanguages = SpeechLanguageSupport.snapshot,
            appCatalogMessage = appCatalogMessage,
            appCatalogLoading = appCatalogLoading,
            appCommands = appCommands,
            musicPlayers = musicPlayers,
            selectedMusicPlayer = selectedMusicPlayer,
            musicPlayersMessage = musicPlayersMessage,
            currentTripMusicPlayer = currentTripMusicPlayer,
            currentTripMusicMessage = currentTripMusicMessage,
            navigationAvailable = navigationAvailable,
            navigationProvider = navigationProvider,
            navigationHomeAddress = navigationHomeAddress,
            navigationWorkAddress = navigationWorkAddress,
            navigationHomeCoordinates = navigationHomeCoordinates,
            navigationWorkCoordinates = navigationWorkCoordinates,
            nextTripDestination = nextTripDestination,
            tripLocationEnabled = tripLocationEnabled,
            tripLocationAvailable = tripLocationAvailable,
            tripMap = TripRecordingState.mapSession,
            tripHistory = tripHistory,
            mapOnlineEnabled = mapOnlineEnabled,
            weather = weatherController.state,
            tripContextReport = tripContextReport,
            wazeObservationEnabled = wazeObservationEnabled,
            wazeObservationGranted = wazeObservationGranted,
            wazeObservation = WazeNotificationObservation.snapshot,
            wazeScreenEnabled = wazeScreenEnabled,
            wazeScreenGranted = wazeScreenGranted,
            wazeScreen = WazeScreenState.snapshot,
            navigationContext = TripNavigationState.context,
            gemmaDownload = gemmaDownload,
            roadRoutingConfiguration = roadRoutingConfiguration,
            roadRoutingConsented = roadRoutingConsented,
            roadRoutingLocalAvailable = roadRoutingLocalAvailable,
            placeSearch = PlaceSearchRuntime.state,
            placeSearchConsented = placeSearchConsented,
            placeSearchLiveSuggestionsEnabled = placeSearchLiveSuggestionsEnabled,
            placeSearchEndpoint = placeSearchEndpoint,
            placeSearchProviderMode = placeSearchProviderMode,
            placeSearchRecents = placeSearchRecents,
            placeSearchFavorites = placeSearchFavorites,
            nextTripTarget = nextTripTarget,
            observedRoute = observedRoute,
            observedRouteAtElapsedMs = routeNow,
            navigationNoticesReady = WazeObservationAccess.allowed(this@MainActivity),
            lastNavigationRequest = lastNavigationRequest?.label.orEmpty(),
            chatCapabilities = chatCapabilities,
            chatContactsGranted = chatContactsGranted,
            chatIntegrationMessage = chatIntegrationMessage,
            probeMessage = message,
            wakeMessage = wakeMessage,
            wakeDetections = wakeDetections,
            audioDiagnostic = audioDiagnostic,
            audioBefore = TripTestState.audioBefore,
            audioDuring = TripTestState.audioDuring,
            conversationAudioStatus = TripTestState.conversationAudioStatus,
            informationalSpeechStatus = TripTestState.informationalSpeechStatus,
            greetingWarning = TripTestState.greetingWarning,
            musicSearchStatus = TripTestState.musicSearchStatus,
            audioAfter = TripTestState.audioAfter,
            callMessage = tripCallMessage,
            fixedContact = tripCallContact?.display,
            probe = result?.let {
                ProbeUi(it.requestedInput, it.actualInput, it.selectedOutput, it.durationMs,
                    it.sampleCount, it.rmsDbfs, it.peakDbfs, it.warning)
            }
        )
        LaunchedEffect(state.tripActive, state.switchingMode) {
            if (!state.switchingMode) syncTripPresentation()
            if (!state.tripActive && selectedScreen == CopilotScreen.MOTORCYCLE) motorcycleWork()
        }
        // Iniciar viaje, voz o recuperación de audio cancela y cierra cualquier lectura OBD en curso.
        LaunchedEffect(state.busy) {
            if (state.busy) abortObdRead(ObdFailure.CANCELLED)
        }
        val activeBikeId = state.motorcycle.data.profile?.id
        LaunchedEffect(activeBikeId) {
            if (obdRuntime.reading && obdReadBikeId != null && activeBikeId != obdReadBikeId) {
                abortObdRead(ObdFailure.CANCELLED)
            }
        }
        DisposableEffect(state.tripActive, state.keepScreenOnDuringTrip, state.overlayEnabled,
            state.overlayPermissionGranted, state.overlayHidden) {
            val bubbleActive = state.overlayEnabled && state.overlayPermissionGranted && !state.overlayHidden
            if (state.tripActive && (state.keepScreenOnDuringTrip || bubbleActive)) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
        }
        CopilotApp(
            state = state,
            selectedScreen = selectedScreen,
            modalContent = { navigate -> SharedDestinationContent(observedRoute, routeNow, navigate) },
            onScreenChange = {
                if (it == CopilotScreen.MOTORCYCLE) motorcycleWork()
                if (it != CopilotScreen.TESTS && buttonProbeActive) buttonProbe.stop()
                selectedScreen = if (it == CopilotScreen.TESTS && !developerEnabled) CopilotScreen.DIAGNOSTICS else it
            },
            actions = CopilotActions(
                onDownloadGemma = { if (!audioBusy()) GemmaModelDownload.start(this@MainActivity) },
                onPauseGemma = { GemmaModelDownload.pause() },
                onWeatherEnabled = { enabled ->
                    if (!enabled) weatherController.enabled(false)
                    else if (!audioBusy()) disclose(DisclosureKind.WEATHER) {
                        if (!audioBusy()) { updateWeather(); weatherController.enabled(true) }
                    }
                },
                onWeatherArea = { weatherController.select(it) },
                onRefreshWeather = { updateWeather(); weatherController.refresh() },
                onMapOnlineChange = { enabled ->
                    if (!enabled) {
                        TripMapPreferences(this@MainActivity).setOnlineEnabled(false)
                        mapOnlineEnabled = false
                        TripMapNetwork.cancelRequests()
                    } else if (!audioBusy()) disclose(DisclosureKind.ONLINE_MAP) {
                        if (!audioBusy()) {
                            TripMapPreferences(this@MainActivity).setOnlineEnabled(true)
                            mapOnlineEnabled = true
                        }
                    }
                },
                onOpenTripNavigator = {
                    runCatching {
                        val launch = checkNotNull(packageManager.getLaunchIntentForPackage(navigationProvider.packageName))
                        startActivity(launch)
                    }.onFailure {
                        configurationNotice = getString(R.string.trip_map_navigator_unavailable)
                        Toast.makeText(this@MainActivity, configurationNotice, Toast.LENGTH_LONG).show()
                    }
                },
                onRefreshMotorcycle = { motorcycleWork() },
                onSaveMotorcycle = { draft -> motorcycleWork(
                    if (draft.photoUri != null) R.string.motorcycle_photo_error else R.string.motorcycle_save_error
                ) { repository, photos ->
                    // A new garage entry owns a separate photo; never delete the previous bike's file.
                    val old = if (draft.createNew) null else repository.load().profile?.photoName
                    val imported = draft.photoUri?.let { photos.importPhoto(Uri.parse(it)) }
                    try {
                        repository.saveProfile(draft, imported)
                    } catch (failure: Exception) {
                        imported?.let { runCatching { photos.delete(it) } }
                        throw failure
                    }
                    if (imported != null && old != null) runCatching { photos.delete(old) }
                } },
                onRemoveMotorcyclePhoto = { motorcycleWork(R.string.motorcycle_save_error) { repository, photos ->
                    val old = repository.load().profile?.photoName
                    repository.setPhoto(null)
                    old?.let { runCatching { photos.delete(it) } }
                } },
                onActivateMotorcycle = { id -> motorcycleWork(R.string.motorcycle_save_error) { repository, _ -> repository.activateProfile(id) } },
                onArchiveMotorcycle = { id -> motorcycleWork(R.string.motorcycle_save_error) { repository, _ -> repository.archiveProfile(id) } },
                onRestoreMotorcycle = { id -> motorcycleWork(R.string.motorcycle_save_error) { repository, _ -> repository.restoreProfile(id) } },
                onUpdateMotorcycleOdometer = { id, km -> motorcycleWork(R.string.motorcycle_save_error) { repository, _ ->
                    repository.updateOdometer(id, km)
                } },
                onApplyMotorcycleTrip = { id, tripId, expectedMeters -> motorcycleWork(R.string.motorcycle_save_error) { repository, _ ->
                    val trip = checkNotNull(TripRepository(filesDir).history().find { it.id == tripId })
                    repository.applyTripDistance(trip, id, expectedMeters)
                } },
                onSaveFuel = { draft -> motorcycleWork(R.string.motorcycle_save_error) { repository, _ -> repository.saveFuel(draft) } },
                onDeleteFuel = { id, record -> motorcycleWork(R.string.motorcycle_save_error) { repository, _ -> repository.deleteFuel(id, record) } },
                onSaveFuelCapacity = { id, liters -> motorcycleWork(R.string.motorcycle_save_error) { repository, _ -> repository.saveFuelCapacity(id, liters) } },
                onSaveMaintenance = { draft -> motorcycleWork(R.string.motorcycle_save_error) { repository, _ -> repository.saveMaintenance(draft) } },
                onDeleteMaintenance = { id -> motorcycleWork(R.string.motorcycle_save_error) { repository, _ -> repository.deleteMaintenance(id) } },
                onSaveMaintenancePlan = { draft -> motorcycleWork(R.string.motorcycle_save_error) { repository, _ -> repository.saveMaintenancePlan(draft) } },
                onCompleteMaintenancePlan = { draft -> motorcycleWork(R.string.motorcycle_save_error) { repository, _ -> repository.completeMaintenancePlan(draft) } },
                onCancelMaintenancePlan = { id -> motorcycleWork(R.string.motorcycle_save_error) { repository, _ -> repository.cancelMaintenancePlan(id) } },
                onSaveLogEntry = { draft -> motorcycleWork(R.string.motorcycle_save_error) { repository, _ -> repository.saveLogEntry(draft) } },
                onDeleteLogEntry = { id -> motorcycleWork(R.string.motorcycle_save_error) { repository, _ -> repository.deleteLogEntry(id) } },
                onSaveObdSettings = { draft ->
                    if (draft.isValid() && !obdRuntime.reading && !audioBusy()) {
                        obdRuntime = obdRuntime.copy(error = null)
                        motorcycleWork(R.string.motorcycle_save_error) { repository, _ ->
                            repository.saveObdSettings(draft)
                        }
                    }
                },
                onListObdAdapters = {
                    if (!audioBusy() && !obdRuntime.reading) ensureObdBtPermission(
                        action = { listObdAdapters() },
                        onFailure = { failure ->
                            obdRuntime = obdRuntime.copy(adapterError = failure, listingAdapters = false)
                        }
                    )
                },
                onRunObdRead = {
                    if (!obdRuntime.reading) ensureObdBtPermission(
                        action = { startObdRead() },
                        onFailure = { failure -> obdRuntime = obdRuntime.copy(error = failure) }
                    )
                },
                onCancelObdRead = { abortObdRead(ObdFailure.CANCELLED) },
                onVersionTap = {
                    if (!audioBusy() && developerChallenge.tap(SystemClock.elapsedRealtime())) {
                        if (developerEnabled) {
                            developerChallenge.confirm()
                            developerDiagnosticsUnlocked = !developerDiagnosticsUnlocked
                            settingsStore.setDeveloperDiagnosticsUnlocked(developerDiagnosticsUnlocked)
                            Toast.makeText(this@MainActivity, if (developerDiagnosticsUnlocked) R.string.diagnostics_enabled
                                else R.string.diagnostics_disabled, Toast.LENGTH_SHORT).show()
                        } else developerConfirmationRequested = true
                    }
                },
                onFinishFirstRunGuide = {
                    getSharedPreferences("ui_settings", MODE_PRIVATE).edit()
                        .putBoolean("first_run_guide_completed", true).apply()
                    firstRunGuideVisible = false
                },
                onConfirmDeveloper = {
                    if (!audioBusy() && developerChallenge.confirm()) {
                        settingsStore.setDeveloperEnabled(BuildConfig.DEBUG, true)
                        developerEnabled = true
                        developerDiagnosticsUnlocked = true
                        settingsStore.setDeveloperDiagnosticsUnlocked(true)
                        Toast.makeText(this@MainActivity, R.string.diagnostics_enabled, Toast.LENGTH_SHORT).show()
                    }
                    developerConfirmationRequested = false
                },
                onCancelDeveloper = { developerChallenge.reset(); developerConfirmationRequested = false },
                onDisableDeveloper = {
                    if (!audioBusy()) {
                        developerEnabled = false
                        settingsStore.setDeveloperEnabled(BuildConfig.DEBUG, false)
                        if (!BuildConfig.IS_PLAYSTORE_BUILD) {
                            WazeObservationAccess.setEnabled(this@MainActivity, false)
                            wazeObservationEnabled = false
                        }
                        WazeScreenAccess.setEnabled(this@MainActivity, false)
                        wazeScreenEnabled = false
                        if (tripAudioMode == WakeAudioMode.PHONE_WAKE || manualActivationOnly) {
                            tripAudioMode = if (manualActivationOnly) WakeAudioMode.BUTTON else WakeAudioMode.BLUETOOTH
                            manualActivationOnly = false
                            getSharedPreferences("ui_settings", MODE_PRIVATE).edit().putString("trip_audio_mode", tripAudioMode.name)
                                .putBoolean(TripActivationPolicy.PREFERENCE, false).apply()
                            configurationNotice = getString(R.string.settings_experimental_reset)
                        }
                        developerChallenge.reset()
                        developerConfirmationRequested = false
                        selectedScreen = CopilotScreen.SETTINGS
                    }
                },
                onOpenBasicDiagnostics = { selectedScreen = CopilotScreen.DIAGNOSTICS },
                onOpenAppPermissions = {
                    if (!audioBusy()) runCatching {
                        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                    }.onFailure { configurationNotice = getString(R.string.settings_android_unavailable) }
                },
                onCopyBasicDiagnostics = { report ->
                    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(
                        getString(R.string.settings_basic_help), report))
                },
                onCancelStandaloneCommand = ::cancelVoiceTest,
                onStartStandaloneCommand = {
                    if (!audioBusy()) {
                        voiceMessage = ""
                        requestAudioPermissions {
                            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                                startAssistantCommand(fromPanel = true)
                            }
                        }
                    }
                },
                onColorThemeChange = { theme ->
                    copilotColorTheme = theme
                    com.gust4av033.appcopilotomoto.presentation.theme.CopilotColorTheme.save(this, theme)
                },
                onToggleTrip = { if (TripTestState.running) stopTripTest() else requestTripPermissions() },
                onManualTripCommand = ::requestManualTripCommand,
                onCancelPendingApp = ::cancelPendingApp,
                onOpenPendingApp = { openPendingApp(it) },
                onKeepScreenOnChange = { enabled ->
                    keepScreenOnDuringTrip = enabled
                    getSharedPreferences("ui_settings", MODE_PRIVATE).edit()
                        .putBoolean("keep_screen_on_during_trip", enabled).apply()
                },
                onCopyDiagnostics = { report ->
                    if (developerEnabled) {
                    getSystemService(ClipboardManager::class.java).setPrimaryClip(
                        ClipData.newPlainText(getString(R.string.report_title),
                            "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}\n" +
                                "${java.time.Instant.now()}\n$report")
                    )
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        Toast.makeText(this@MainActivity, R.string.report_copied, Toast.LENGTH_SHORT).show()
                    }
                    }
                },
                onRefreshAudio = {
                    if (developerEnabled) {
                    audioDiagnostic = runCatching { media.audioRouteDiagnostic() }
                        .getOrDefault(getString(R.string.devices_read_error))
                    refreshAudioDevices()
                    }
                },
                onRefreshDevices = ::requestDeviceRefresh,
                onSelectHeadset = ::selectHeadset,
                onOpenAudioControls = ::openAudioControls,
                onSelectAssistant = ::requestAssistantRole,
                onRefreshSpeechLanguages = { if (!audioBusy()) SpeechLanguageSupport.refresh(applicationContext, force = true) },
                onPrepareEnglish = { if (!audioBusy()) SpeechLanguageSupport.prepareEnglish(applicationContext) },
                onToggleListening = { if (canRunDeveloperTools()) { if (listening) cancelVoiceTest() else requestAudioPermissions(::startVoiceTest) } },
                onRefreshApps = { refreshAppCatalog(force = true) },
                onEnableChatContacts = {
                    if (!TripTestState.running && !TripTestState.restoringAudio && !listening && !running && !wakeEnabled && !wakeTransition) {
                        disclose(DisclosureKind.CONTACTS) { chatContactsPermission.launch(Manifest.permission.READ_CONTACTS) }
                    }
                },
                onMusicPlayerChange = { selected ->
                    if (!TripTestState.running && !TripTestState.restoringAudio && !listening && !wakeEnabled && !wakeTransition && !running) {
                        actions.selectMusicPlayer(selected)
                        selectedMusicPlayer = selected
                    }
                },
                onMeasure = ::requestProbe,
                onToggleWake = { if (canRunDeveloperTools()) { if (wakeEnabled) endWakeTest() else requestAudioPermissions(::startWakeTest) } },
                onPhraseChange = { id ->
                    if (!audioBusy()) runCatching { WakePhrase.valueOf(id) }.getOrNull()?.let {
                        wakePhrase = it; settingsStore.saveVoice(it.name, wakeSensitivity)
                    }
                },
                onSensitivityChange = { value ->
                    if (!audioBusy() && value.isFinite()) {
                        wakeSensitivity = value.coerceIn(40f, 85f)
                        settingsStore.saveVoice(wakePhrase.name, wakeSensitivity)
                    }
                },
                onInputChange = ::selectTripMode,
                onManualActivationOnlyChange = ::selectManualActivationOnly,
                onTripButtonBindingChange = { id ->
                    if (!audioBusy() && !buttonProbeActive) {
                        tripButtonBinding = TripButtonBinding.parse(id)
                        getSharedPreferences("ui_settings", MODE_PRIVATE).edit()
                            .putString(TripButtonBinding.PREFERENCE, tripButtonBinding.name).apply()
                    }
                },
                onMediaAccessSettings = {
                    if (!audioBusy()) {
                        disclose(DisclosureKind.NOTIFICATIONS) {
                            runCatching { startActivity(TripMediaAccess.settingsIntent(this)) }
                                .recoverCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                                .onFailure { assistantMessage = "No se pudieron abrir los ajustes de acceso multimedia." }
                        }
                    }
                },
                onTestObservation = { event ->
                    if (canRunDeveloperTools() && event in listOf(PipelineEvent.ACTIVATION_ATTEMPT_ANNOTATED, PipelineEvent.FALSE_POSITIVE_ANNOTATED,
                            PipelineEvent.EXTERNAL_EFFECT_ANNOTATED, PipelineEvent.AUDIO_RESTORED_AUDIBLE_ANNOTATED))
                        TripTestState.record(this, event)
                },
                onToggleButtonProbe = {
                    if (buttonProbeActive) buttonProbe.stop()
                    else if (canRunDeveloperTools() && !audioBusy()) buttonProbe.start()
                },
                onOpenButtonProbe = { selectedScreen = if (developerEnabled) CopilotScreen.TESTS else CopilotScreen.DIAGNOSTICS },
                onForgetNavigationRequest = {
                    if (!audioBusy()) {
                        NavigationRequestStore.forget(this@MainActivity, navigationProvider)
                        lastNavigationRequest = null
                    }
                },
                onNavigationProviderChange = { id ->
                    if (!audioBusy() && !appCatalogLoading) {
                        val selected = NavigationApp.fromId(id)
                        NavigationPreferences.select(this@MainActivity, selected)
                        navigationProvider = selected
                        lastNavigationRequest = NavigationRequestStore.last(this@MainActivity, selected)
                        navigationAvailable = false
                        refreshAppCatalog(force = true)
                    }
                },
                onNavigationAddressSave = { destination, address ->
                    if (!audioBusy()) runCatching {
                        NavigationPreferences.saveAddress(this@MainActivity, destination, address)
                    }.onSuccess {
                        if (destination == NavigationDestination.HOME) navigationHomeAddress = NavigationPreferences.address(this@MainActivity, destination)
                        else navigationWorkAddress = NavigationPreferences.address(this@MainActivity, destination)
                    }.onFailure { configurationNotice = it.message.orEmpty() }
                },
                onNavigationCoordinatesSave = { destination, coordinates ->
                    if (!audioBusy()) runCatching {
                        NavigationPreferences.saveCoordinates(this@MainActivity, destination, coordinates)
                    }.onSuccess { refreshSavedCoordinates() }
                        .onFailure { configurationNotice = it.message.orEmpty() }
                },
                onNavigationPinCurrentGps = { destination ->
                    if (!audioBusy()) {
                        val fix = TripLocationAccess.currentFix(this@MainActivity)
                        if (fix == null) configurationNotice = "GPS no disponible o sin lectura reciente."
                        else runCatching {
                            NavigationPreferences.saveCoordinates(this@MainActivity, destination,
                                "${fix.latitude},${fix.longitude}")
                        }.onSuccess { refreshSavedCoordinates() }
                    }
                },
                onPlaceSearch = { query -> requestPlaceSearch(query) },
                onLivePlaceSearch = { query -> requestPlaceSearch(query, automatic = true) },
                onPlaceSearchLiveSuggestionsChange = { enabled ->
                    if (!roadRouteManualAllowed(TripTestState.running, TripContextCollector.routeCardSnapshot(this@MainActivity), SystemClock.elapsedRealtime())) {
                        configurationNotice = getString(R.string.road_route_stop_required)
                    } else {
                        PlaceSearchPreferences(this@MainActivity).setLiveSuggestionsEnabled(enabled)
                        placeSearchLiveSuggestionsEnabled = enabled
                    }
                },
                onPlaceSearchCancel = { PlaceSearchRuntime.cancel() },
                onClearPlaceSearchRecents = {
                    PlaceSearchRecents.clear(this@MainActivity)
                    placeSearchRecents = emptyList()
                },
                onToggleFavorite = { target ->
                    placeSearchFavorites = FavoriteDestinations.toggle(this@MainActivity, target)
                },
                onShareDestination = { target -> shareDestination(target) },
                onOpenExternalDestination = { target -> openExternalDestination(target) },
                onPlaceSearchConfiguration = ::savePlaceSearchConfiguration,
                onUseAsDestination = { useAsDestination(it) },
                onCalculateRoadRoute = { RoadRoutingRuntime.calculate(this@MainActivity) },
                onCancelRoadRoute = { RoadRoutingRuntime.cancel() },
                onRoadRoutingConfiguration = { config, consent ->
                    if (roadRouteManualAllowed(TripTestState.running, TripContextCollector.routeCardSnapshot(this@MainActivity), SystemClock.elapsedRealtime())) {
                        RoadRoutingPreferences(this@MainActivity).save(config, consent)
                        roadRoutingConfiguration = config
                        roadRoutingConsented = consent
                        configurationNotice = getString(if (consent) R.string.road_route_remote_enabled else
                            if (roadRoutingLocalAvailable) R.string.road_route_local_available else R.string.road_route_local_error)
                    } else configurationNotice = getString(R.string.road_route_stop_required)
                },
                onTripDestinationChange = destinationChange@{ destination ->
                    if (!roadRouteManualAllowed(TripTestState.running, TripContextCollector.routeCardSnapshot(this@MainActivity), SystemClock.elapsedRealtime())) {
                        configurationNotice = getString(R.string.road_route_stop_required)
                        return@destinationChange
                    }
                    val chosen = destination?.let { NavigationPreferences.coordinates(this@MainActivity, it) }
                    if (destination != null && chosen == null) {
                        configurationNotice = getString(R.string.trip_destination_missing_coordinates)
                    } else if (TripTestState.running) {
                        TripNavigationState.chooseOwnDestination(TripNavigationState.context.sessionId, chosen)
                    } else runCatching {
                        NavigationPreferences.planNextTripDestination(this@MainActivity, destination)
                    }.onSuccess { refreshSavedCoordinates() }
                        .onFailure { configurationNotice = it.message.orEmpty() }
                },
                onTripLocationChange = { enabled ->
                    if (!audioBusy()) {
                        if (!enabled) {
                            RoadRoutingRuntime.cancel()
                            settingsStore.setTripLocationEnabled(false)
                            tripLocationEnabled = false
                            tripLocationAvailable = false
                        } else {
                            configurationNotice = "El GPS del viaje queda solo en este teléfono. Concedé ubicación precisa para activarlo."
                            if (TripLocationAccess.permission(this@MainActivity)) {
                                settingsStore.setTripLocationEnabled(true)
                                tripLocationEnabled = true
                                tripLocationAvailable = TripLocationAccess.available(this@MainActivity)
                            } else disclose(DisclosureKind.LOCATION) {
                                tripLocationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION))
                            }
                        }
                    }
                },
                onForgetTripHistory = {
                    if (!audioBusy()) {
                        TripRepository(filesDir).forget()
                        TripRecordingState.clear()
                        tripHistoryRead++
                        tripHistory = TripHistoryUi(loaded = true)
                        motorcycleWork()
                        configurationNotice = "Historial de viajes eliminado del teléfono. Las lecturas de kilometraje confirmadas de Mi Moto se conservan sin coordenadas."
                    }
                },
                onRefreshTripHistory = { if (!audioBusy()) refreshTripHistory() },
                onDeleteTrip = { id ->
                    if (!audioBusy()) {
                        motorcycleWorker.execute {
                            val removed = runCatching { TripRepository(filesDir).deleteTrip(id) }.getOrDefault(false)
                            mainHandler.post {
                                if (!isDestroyed) {
                                    showTripHistoryNotice(if (removed) R.string.trip_history_deleted
                                        else R.string.trip_history_delete_failed)
                                    refreshTripHistory()
                                    motorcycleWork()
                                }
                            }
                        }
                    }
                },
                onExportTrip = { id, gpx -> exportStoredTrip(id, gpx) },
                onExportLastTrip = { gpx -> exportStoredTrip(null, gpx) },
                onWazeObservationChange = { enabled ->
                    if ((BuildConfig.IS_PLAYSTORE_BUILD || canRunDeveloperTools()) && !audioBusy()) {
                        WazeObservationAccess.setEnabled(this@MainActivity, enabled)
                        wazeObservationEnabled = enabled
                    }
                },
                onWazeScreenChange = { enabled ->
                    if (BuildConfig.ALLOW_ACCESSIBILITY_WAZE && canRunDeveloperTools() && !audioBusy()) {
                        WazeScreenAccess.setEnabled(this@MainActivity, enabled)
                        wazeScreenEnabled = enabled
                    }
                },
                onWazeScreenPermission = {
                    if (BuildConfig.ALLOW_ACCESSIBILITY_WAZE && canRunDeveloperTools() && wazeScreenEnabled && !audioBusy()) startActivity(WazeScreenAccess.settingsIntent())
                },
                onWazeObservationPermission = {
                    if ((BuildConfig.IS_PLAYSTORE_BUILD || canRunDeveloperTools()) && wazeObservationEnabled && !audioBusy())
                        disclose(DisclosureKind.NOTIFICATIONS) {
                            startActivity(WazeObservationAccess.settingsIntent(this@MainActivity))
                        }
                },
                onOverlayEnabledChange = { enabled ->
                    if (enabled && !Settings.canDrawOverlays(this@MainActivity)) {
                        disclose(DisclosureKind.OVERLAY) {
                            TripOverlayPreferences.setEnabled(this@MainActivity, true)
                            overlayEnabled = true
                            openOverlaySettings()
                        }
                    } else {
                        TripOverlayPreferences.setEnabled(this@MainActivity, enabled)
                        overlayEnabled = enabled
                        overlayMessage = ""
                    }
                },
                onOverlayPermission = ::requestOverlayPermission,
                onShowOverlay = {
                    if (TripTestState.running) runCatching {
                        startService(Intent(this@MainActivity, TripVoiceService::class.java).setAction(TripVoiceService.ACTION_SHOW_OVERLAY))
                    }.onFailure { overlayMessage = getString(R.string.overlay_error) }
                },
                onEnableNamedCalls = ::requestNamedCallPermissions,
                onChooseContact = ::chooseTripCallContact,
                onClearContact = {
                    if (!audioBusy()) {
                    TripCallContactStore.clear(this@MainActivity)
                    tripCallContact = null
                    tripCallMessage = getString(R.string.contact_removed)
                    }
                },
                onOpenPrivacyPolicy = {
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://gust4av033.github.io/APP-Copiloto-Moto/privacy-policy.html"))) }
                        .onFailure { configurationNotice = getString(R.string.privacy_policy_open_failed) }
                }
            )
        )
    }

    private fun audioBusy() = TripTestState.running || TripTestState.restoringAudio ||
        running || listening || standaloneSpeaking || wakeEnabled || wakeTransition || buttonProbeActive

    private fun requestDeviceRefresh() {
        if (audioBusy()) return
        audioDeviceMessage = ""
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            audioDevicePermission.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else refreshAudioDevices()
    }

    private fun selectHeadset(id: Int?) {
        if (audioBusy() || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) return
        val outcome = runCatching {
            val device = id?.let { requested ->
                BluetoothAudioRouteSelector.availableHeadsets(audioManager).singleOrNull { it.id == requested }
                    ?: error(getString(R.string.devices_selection_lost))
            }
            // Solo configura la próxima captura; no abre micrófonos ni cambia música.
            HeadsetSelection.saveChoice(this, device?.let(BluetoothAudioRouteSelector::identity))
            result = null
            message = getString(R.string.devices_probe_again)
        }
        audioDeviceMessage = outcome.exceptionOrNull()?.message.orEmpty()
        refreshAudioDevices()
    }

    private fun openAudioControls() {
        if (audioBusy()) return
        val panel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_VOLUME
            else Settings.ACTION_SOUND_SETTINGS
        val outcome = runCatching { startActivity(Intent(panel)) }
        if (outcome.isFailure) {
            runCatching { startActivity(Intent(Settings.ACTION_SOUND_SETTINGS)) }.onFailure {
                audioDeviceMessage = getString(R.string.devices_panel_error)
                refreshAudioDevices()
            }
        }
    }

    private fun refreshAudioDevices() {
        if (isDestroyed || presentationWorker.isShutdown || deviceRefreshInFlight) return
        val generation = presentationGeneration
        val preferred = HeadsetSelection.preferred
        val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val granted = !supported ||
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        val initial = AudioDevicesUi(
            supported = supported, permissionGranted = granted,
            selectedId = preferred?.id, selectedLabel = preferred?.name.orEmpty(),
            message = audioDeviceMessage
        )
        if (!supported || !granted) {
            audioDevices = initial
            return
        }
        deviceRefreshInFlight = true
        presentationWorker.execute {
            val snapshot = runCatching {
                val headsets = BluetoothAudioRouteSelector.availableHeadsets(audioManager)
                HeadsetControlStore.forgetDisconnected(headsets.map(BluetoothAudioRouteSelector::identity).toSet())
                val outputDevices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                val inputDevices = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
                val bluetoothOutputs = outputDevices.filter {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                }.map(::audioDeviceLabel).distinct()
                val bluetoothInputs = inputDevices.filter {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                }.map(::audioDeviceLabel).distinct()
                val resolved = BluetoothAudioRouteSelector.communicationHeadset(audioManager)
                val controlHeadset = resolved?.let(BluetoothAudioRouteSelector::identity)
                val controls = HeadsetControlStore.read(this, controlHeadset)
                val outputs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    runCatching {
                        audioManager.getAudioDevicesForAttributes(
                            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
                        ).map(::audioDeviceLabel).distinct().joinToString("\n")
                    }.getOrDefault("")
                } else ""
                val communicationDevice = audioManager.communicationDevice
                initial.copy(
                    headsets = headsets.map { AudioDeviceUi(it.id, it.productName.toString(), audioDeviceLabel(it)) },
                    selectedId = if (preferred == null) null else resolved?.id ?: preferred.id,
                    bluetoothOutputs = bluetoothOutputs,
                    bluetoothInputs = bluetoothInputs,
                    selectedLabel = preferred?.let { chosen ->
                        resolved?.productName?.toString() ?: chosen.name
                    }.orEmpty(),
                    selectionMissing = preferred != null && resolved == null,
                    automaticHeadset = if (preferred == null) resolved?.productName?.toString().orEmpty() else "",
                    controlHeadsetName = controlHeadset?.name?.ifBlank { "Casco Bluetooth" }.orEmpty(),
                    observedControlKeys = controls.mediaKeys,
                    assistantInvocationObserved = controls.assistantInvocation,
                    controlProfilePersistent = controlHeadset?.let { HeadsetControlEvidence.persistentId(it) } != null,
                    communicationRoute = communicationDevice?.let(::audioDeviceLabel).orEmpty(),
                    voiceRoute = when (communicationDevice?.type) {
                        null -> VoiceRouteUi.NONE
                        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> VoiceRouteUi.SCO
                        AudioDeviceInfo.TYPE_BLE_HEADSET -> VoiceRouteUi.LE
                        else -> VoiceRouteUi.OTHER
                    },
                    musicOutput = outputs,
                    musicVolume = media.musicVolume(),
                    communicationVolume = "${audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL)}/${audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL)}"
                )
            }.getOrElse { initial.copy(message = getString(R.string.devices_read_error)) }
            mainHandler.post {
                deviceRefreshInFlight = false
                if (!isDestroyed && generation == presentationGeneration) {
                    // Una selección cambiada mientras se leía el sistema exige otra lectura.
                    if (preferred == HeadsetSelection.preferred) audioDevices = snapshot
                    else refreshAudioDevices()
                }
            }
        }
    }

    private fun audioDeviceLabel(device: AudioDeviceInfo): String {
        val profile = when (device.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> getString(R.string.devices_profile_sco)
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "A2DP"
            AudioDeviceInfo.TYPE_BLE_HEADSET -> getString(R.string.devices_profile_le)
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> getString(R.string.devices_phone_speaker)
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> getString(R.string.devices_phone_earpiece)
            else -> getString(R.string.devices_profile_other, device.type)
        }
        return getString(R.string.devices_device_label, device.productName, profile, device.id)
    }

    private fun useAsDestination(target: TargetDestination): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (!roadRouteManualAllowed(TripTestState.running, TripContextCollector.routeCardSnapshot(this, nowElapsed = now), now)) {
            configurationNotice = getString(R.string.road_route_stop_required)
            return false
        }
        if (TripTestState.running) {
            val session = TripNavigationState.context.sessionId ?: return false
            TripNavigationState.chooseOwnDestination(session, target)
        } else {
            runCatching { NavigationPreferences.planNextCustomDestination(this, target) }.onFailure {
                configurationNotice = it.message.orEmpty()
                return false
            }
            nextTripDestination = null
            nextTripTarget = target
        }
        placeSearchRecents = PlaceSearchRecents.record(this, target)
        return true
    }

    private fun handleSharedDestination(incoming: Intent?): Boolean {
        val raw = when {
            incoming?.action == Intent.ACTION_VIEW && incoming.scheme == "geo" -> incoming.dataString
            incoming?.action == Intent.ACTION_SEND && incoming.type == "text/plain" ->
                runCatching { incoming.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString() }.getOrNull()
            incoming?.action == Intent.ACTION_VIEW -> return true
            else -> return false
        }
        setIntent(Intent(this, MainActivity::class.java))
        sharedDestinationInput = raw
        sharedDestination = raw?.let { SharedDestinationParser.parse(it, getString(R.string.map_point_label)) }
        if (sharedDestination == null) Toast.makeText(this, R.string.shared_destination_invalid, Toast.LENGTH_LONG).show()
        return true
    }

    @Composable
    private fun SharedDestinationContent(
        observed: TripContextSnapshot, now: Long, navigate: (CopilotScreen) -> Unit
    ) {
        val voiceQuery = voicePlaceQuery
        val incoming = voiceQuery?.let { SharedDestination.Address(it) } ?: sharedDestination ?: return
        val manualAllowed = roadRouteManualAllowed(TripTestState.running, observed, now)
        var searching by remember(incoming) { mutableStateOf(false) }
        var resolving by remember(incoming) { mutableStateOf(false) }
        var resolutionFailed by remember(incoming) { mutableStateOf(false) }
        val dismiss = {
            if (voiceQuery != null) voicePlaceQuery = null else sharedDestination = null
        }
        fun confirm(target: TargetDestination) {
            if (useAsDestination(target)) {
                dismiss()
                navigate(CopilotScreen.PREPARE_TRIP)
            }
        }
        if (incoming is SharedDestination.Address && (voiceQuery != null || searching) && manualAllowed) {
            MapSearchSheet(
                consented = placeSearchConsented,
                liveSuggestionsEnabled = false,
                endpoint = placeSearchEndpoint,
                providerMode = placeSearchProviderMode,
                search = PlaceSearchRuntime.state,
                manualAllowed = manualAllowed,
                homeTarget = null, workTarget = null, recents = emptyList(),
                initialQuery = incoming.query,
                onDismiss = dismiss,
                onSearch = { requestPlaceSearch(it) },
                onLiveSearch = {},
                onLiveSuggestionsChange = {},
                onCancel = { PlaceSearchRuntime.cancel() },
                onConfiguration = ::savePlaceSearchConfiguration,
                onUseAsDestination = ::confirm,
                onClearRecents = {},
                submitInitialQuery = voiceQuery != null
            )
            return
        }
        val pointLabel = stringResource(R.string.map_point_label)
        LaunchedEffect(incoming, resolving, manualAllowed) {
            if (incoming is SharedDestination.ShortLink && resolving) {
                if (manualAllowed) {
                    val expanded = SharedDestinationParser.expand(incoming, pointLabel)
                    if (expanded != null) sharedDestination = expanded else resolutionFailed = true
                }
                resolving = false
            }
        }
        AlertDialog(
            onDismissRequest = dismiss,
            title = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Glass.mapDetailsGap),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.shared_destination_title), Modifier.weight(1f))
                    GlassIconButton(R.drawable.ic_arrow_back, stringResource(R.string.road_route_dismiss), onClick = dismiss)
                }
            },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(when (incoming) {
                        is SharedDestination.Point -> stringResource(R.string.shared_destination_point,
                            incoming.target.label, incoming.target.latitude, incoming.target.longitude)
                        is SharedDestination.Address -> incoming.query
                        is SharedDestination.ShortLink -> stringResource(R.string.shared_destination_short)
                    })
                    if (!manualAllowed) Text(stringResource(R.string.road_route_stop_required))
                    if (resolutionFailed) Text(stringResource(R.string.shared_destination_expand_failed))
                    if (resolving) Text(stringResource(R.string.shared_destination_expanding))
                }
            },
            confirmButton = {
                ActionButton(stringResource(when (incoming) {
                    is SharedDestination.Point -> R.string.shared_destination_use
                    is SharedDestination.Address -> R.string.shared_destination_search
                    is SharedDestination.ShortLink -> R.string.shared_destination_expand
                }), primary = true, enabled = manualAllowed && !resolving, onClick = {
                    when (incoming) {
                        is SharedDestination.Point -> confirm(incoming.target)
                        is SharedDestination.Address -> searching = true
                        is SharedDestination.ShortLink -> { resolutionFailed = false; resolving = true }
                    }
                })
            }
        )
    }

    private fun savePlaceSearchConfiguration(endpoint: String, consent: Boolean, mode: PlaceSearchProviderMode) {
        if (!roadRouteManualAllowed(TripTestState.running, TripContextCollector.routeCardSnapshot(this), SystemClock.elapsedRealtime())) {
            configurationNotice = getString(R.string.road_route_stop_required)
        } else runCatching {
            PlaceSearchPreferences(this).save(endpoint, consent, mode)
        }.onSuccess {
            val prefs = PlaceSearchPreferences(this)
            placeSearchEndpoint = prefs.endpoint()
            placeSearchConsented = prefs.consented()
            placeSearchProviderMode = prefs.mode()
        }.onFailure { configurationNotice = getString(R.string.place_search_error_configuration) }
    }

    private fun requestPlaceSearch(query: String, automatic: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!roadRouteManualAllowed(TripTestState.running, TripContextCollector.routeCardSnapshot(this, nowElapsed = now), now)) {
            configurationNotice = getString(R.string.road_route_stop_required)
            return
        }
        PlaceSearchRuntime.search(this, query, automatic)
    }

    override fun onResume() {
        GemmaModelDownload.refresh(this)
        super.onResume()
        roadRoutingConfiguration = RoadRoutingPreferences(this).configuration()
        roadRoutingConsented = RoadRoutingPreferences(this).consented()
        val searchPrefs = PlaceSearchPreferences(this)
        placeSearchEndpoint = searchPrefs.endpoint()
        placeSearchConsented = searchPrefs.consented()
        placeSearchLiveSuggestionsEnabled = searchPrefs.liveSuggestionsEnabled()
        placeSearchProviderMode = searchPrefs.mode()
        placeSearchRecents = PlaceSearchRecents.list(this)
        placeSearchFavorites = FavoriteDestinations.list(this)
        mapOnlineEnabled = TripMapPreferences(this).onlineEnabled()
        if (selectedScreen == CopilotScreen.MOTORCYCLE) motorcycleWork()
        tripLocationEnabled = settingsStore.tripLocationEnabled()
        tripLocationAvailable = TripLocationAccess.available(this)
        refreshSavedCoordinates()
        updateWeather()
        weatherController.foreground(true)
        microphoneGranted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        bluetoothGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        notificationsGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        callsGranted = !BuildConfig.ALLOW_DIRECT_CALL || listOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE)
            .all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
        TripTestState.appVisible = true
        syncTripPresentation()
        TripTestState.openPendingAppFromVoice = voiceAppOpener
        TripTestState.playMusicFromVoice = voiceMusicSearcher
        chatContactsGranted = checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (chatContactsGranted) chatIntegrationMessage = ""
        val languageRefreshGeneration = presentationGeneration
        mainHandler.postDelayed({
            if (!isDestroyed && languageRefreshGeneration == presentationGeneration && !audioBusy()) {
                SpeechLanguageSupport.refresh(applicationContext)
            }
        }, 500L)
        refreshAppCatalog()
        mainHandler.removeCallbacks(refreshDevicesTask)
        mainHandler.postDelayed(refreshDevicesTask, 250L)
    }

    private fun syncTripPresentation() {
        if (isDestroyed || presentationWorker.isShutdown) return
        val generation = ++presentationSyncGeneration
        val activityGeneration = presentationGeneration
        val prefs = getSharedPreferences("ui_settings", MODE_PRIVATE)
        navigationProvider = NavigationPreferences.selected(this)
        navigationHomeAddress = NavigationPreferences.address(this, NavigationDestination.HOME)
        navigationWorkAddress = NavigationPreferences.address(this, NavigationDestination.WORK)
        nextTripDestination = NavigationPreferences.nextTripDestination(this)
        nextTripTarget = NavigationPreferences.nextTripTarget(this)
        lastNavigationRequest = NavigationRequestStore.last(this, navigationProvider)
        wazeObservationEnabled = WazeObservationAccess.enabled(this)
        wazeObservationGranted = WazeObservationAccess.granted(this)
        wazeScreenEnabled = BuildConfig.ALLOW_ACCESSIBILITY_WAZE && WazeScreenAccess.enabled(this)
        wazeScreenGranted = WazeScreenAccess.granted(this)
        if (!WazeScreenAccess.allowed(this)) WazeScreenState.clear()
        if (!WazeObservationAccess.allowed(this)) WazeNotificationObservation.clearSample()
        tripButtonBinding = TripButtonBinding.parse(prefs.getString(TripButtonBinding.PREFERENCE, null))
        manualActivationOnly = if (TripTestState.running) TripTestState.manualActivationOnly else
            prefs.getBoolean(TripActivationPolicy.PREFERENCE, false)
        overlayEnabled = TripOverlayPreferences.enabled(this)
        tripAudioMode = if (TripTestState.running) TripTestState.audioMode else runCatching {
            WakeAudioMode.valueOf(prefs.getString("trip_audio_mode", tripAudioMode.name).orEmpty())
        }.getOrDefault(tripAudioMode)
        // Secure Settings y RoleManager pueden hacer lecturas Binder: no retrasar la primera composición.
        presentationWorker.execute {
            val assistant = runCatching { isSelectedAssistant() }.getOrDefault(false)
            val mediaGranted = runCatching { TripMediaAccess.granted(this) }.getOrDefault(false)
            val canOverlay = Settings.canDrawOverlays(this)
            mainHandler.post {
                if (isDestroyed || activityGeneration != presentationGeneration || generation != presentationSyncGeneration) return@post
                assistantSelected = assistant
                mediaAccessGranted = mediaGranted
                overlayPermission = canOverlay
            }
        }
    }

    private fun requestOverlayPermission() {
        if (Settings.canDrawOverlays(this)) { syncTripPresentation(); return }
        disclose(DisclosureKind.OVERLAY, ::openOverlaySettings)
    }

    private fun openOverlaySettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }.recoverCatching {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
        }.onFailure { overlayMessage = getString(R.string.overlay_permission_error) }
    }

    private fun selectTripMode(id: String) {
        val mode = runCatching { WakeAudioMode.valueOf(id) }.getOrNull() ?: return
        if (audioBusy() || (mode == WakeAudioMode.PHONE_WAKE && !canRunDeveloperTools())) return
        if (mode != WakeAudioMode.PHONE_WAKE) {
            manualActivationOnly = false
            getSharedPreferences("ui_settings", MODE_PRIVATE).edit().putBoolean(TripActivationPolicy.PREFERENCE, false).apply()
        }
        if (TripTestState.running) {
            if (!TripTestState.commandReady || TripTestState.switchingMode || TripTestState.restoringAudio) return
            runCatching {
                startService(Intent(this, TripVoiceService::class.java).setAction(TripVoiceService.ACTION_CHANGE_MODE)
                    .putExtra(TripVoiceService.EXTRA_AUDIO_MODE, mode.name))
            }.onFailure { TripTestState.lastCommandResult = "No se pudo cambiar de modo: ${it.message}." }
        } else if (!audioBusy()) {
            tripAudioMode = mode
            getSharedPreferences("ui_settings", MODE_PRIVATE).edit().putString("trip_audio_mode", mode.name).apply()
        }
    }

    private fun selectManualActivationOnly(enabled: Boolean) {
        if (!canRunDeveloperTools() || audioBusy()) return
        if (TripTestState.running) {
            if (!TripTestState.commandReady || TripTestState.switchingMode || TripTestState.restoringAudio ||
                TripTestState.callPhase != TripCallPhase.NONE) return
            runCatching {
                startService(Intent(this, TripVoiceService::class.java).setAction(TripVoiceService.ACTION_CHANGE_MODE)
                    .putExtra(TripVoiceService.EXTRA_AUDIO_MODE, TripTestState.audioMode.name)
                    .putExtra(TripVoiceService.EXTRA_MANUAL_ONLY, enabled))
            }.onFailure { TripTestState.lastCommandResult = "No se pudo cambiar la activación: ${it.message}." }
        } else if (!audioBusy()) {
            manualActivationOnly = enabled
            getSharedPreferences("ui_settings", MODE_PRIVATE).edit()
                .putBoolean(TripActivationPolicy.PREFERENCE, enabled).apply()
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (buttonProbeActive && buttonProbe.recordActivityKey(event)) return true
        if (TripButtonRuntime.handler?.invoke(event) == true) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (buttonProbeActive && buttonProbe.recordActivityKey(event)) return true
        if (TripButtonRuntime.handler?.invoke(event) == true) return true
        return super.onKeyUp(keyCode, event)
    }

    override fun onStop() {
        if (buttonProbeActive) buttonProbe.stop("Prueba detenida al salir de APP; controles multimedia liberados.")
        if (standaloneFromPanel) cancelVoiceTest()
        super.onStop()
    }

    private fun refreshAppCatalog(force: Boolean = false) {
        if (isDestroyed || presentationWorker.isShutdown || catalogRefreshInFlight) return
        // Reanudar tras una orden no debe volver a enumerar todas las aplicaciones.
        if (!force && catalogLoadedAt != 0L && SystemClock.elapsedRealtime() - catalogLoadedAt < 30_000L) return
        catalogRefreshInFlight = true
        appCatalogLoading = true
        val generation = presentationGeneration
        presentationWorker.execute {
            val available = actions.availableApps()
            val commands = available.mapCatching(AppNameMatcher::catalogCommands)
            val players = actions.availableMusicPlayers()
            val navigation = runCatching { actions.navigationAvailable() }.getOrDefault(false)
            val chats = runCatching { actions.contactChatCapabilities() }
            mainHandler.post {
                catalogRefreshInFlight = false
                if (isDestroyed || generation != presentationGeneration) return@post
                appCatalogLoading = false
                catalogLoadedAt = SystemClock.elapsedRealtime()
                navigationAvailable = navigation
                chatCapabilities = chats.getOrDefault(emptyList())
                chats.exceptionOrNull()?.let { chatIntegrationMessage = "No se pudieron consultar integraciones: ${it.message}." }
                musicPlayers = players.getOrDefault(emptyList())
                musicPlayersMessage = players.exceptionOrNull()?.let { "No se pudieron consultar reproductores: ${it.message}." }.orEmpty()
                appCommands = commands.getOrDefault(emptyList())
                appCatalogMessage = if (commands.isSuccess)
                    "${appCommands.size} accesos disponibles. Decí el comando como aparece aquí."
                else "No se pudo leer la lista de aplicaciones: ${commands.exceptionOrNull()?.message}."
            }
        }
    }

    private fun releaseVoiceAppOpener() {
        if (TripTestState.playMusicFromVoice === voiceMusicSearcher) TripTestState.playMusicFromVoice = null
        if (TripTestState.openPendingAppFromVoice === voiceAppOpener) {
            TripTestState.openPendingAppFromVoice = null
        }
    }

    override fun onPause() {
        weatherController.foreground(false)
        developerChallenge.reset()
        developerConfirmationRequested = false
        TripTestState.appVisible = false
        releaseVoiceAppOpener()
        mainHandler.removeCallbacks(refreshDevicesTask)
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (sharedDestination != null) outState.putString("shared_destination_input", sharedDestinationInput)
        outState.putString("ui_screen", selectedScreen.name)
        outState.putString("ui_phrase", wakePhrase.name)
        outState.putString("ui_input", if (TripTestState.running) TripTestState.audioMode.name else tripAudioMode.name)
        outState.putFloat("ui_sensitivity", wakeSensitivity)
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!handleSharedDestination(intent)) handleAssistantInvocation(intent)
    }

    private fun isSelectedAssistant(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val roles = getSystemService(RoleManager::class.java)
        return roles.isRoleAvailable(RoleManager.ROLE_ASSISTANT) &&
            roles.isRoleHeld(RoleManager.ROLE_ASSISTANT)
    }

    private fun requestAssistantRole() {
        if (audioBusy()) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            assistantMessage = "Esta prueba necesita Android 10 o posterior."
            return
        }
        val roles = getSystemService(RoleManager::class.java)
        when {
            !roles.isRoleAvailable(RoleManager.ROLE_ASSISTANT) ->
                assistantMessage = "Este teléfono no ofrece la selección de asistente a APP."
            roles.isRoleHeld(RoleManager.ROLE_ASSISTANT) ->
                assistantMessage = "APP ya es el asistente elegido. Probá la pulsación larga del Y12."
            else -> runCatching {
                assistantRoleRequest.launch(roles.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT))
            }.onFailure {
                assistantMessage = "No se pudo abrir la selección de asistente: ${it.message ?: "error de Android"}."
            }
        }
    }

    private fun handleAssistantInvocation(incoming: Intent?) {
        if (incoming?.action == ACTION_OPEN_ASSISTANT) {
            setIntent(Intent(this, MainActivity::class.java))
            selectedScreen = CopilotScreen.TRIP
            return
        }
        if (incoming?.action == ACTION_OPEN_PENDING_APP) {
            setIntent(Intent(this, MainActivity::class.java))
            selectedScreen = CopilotScreen.TRIP
            incoming.getStringExtra(TripVoiceService.EXTRA_APP_TOKEN)?.let(::openPendingApp)
            return
        }
        val source = when (incoming?.action) {
            Intent.ACTION_ASSIST -> "ASSIST"
            Intent.ACTION_VOICE_COMMAND -> "VOICE_COMMAND"
            else -> return
        }
        if (buttonProbeActive || HeadsetButtonProbe.isAssistantGuarded()) {
            setIntent(Intent(this, MainActivity::class.java))
            selectedScreen = CopilotScreen.TESTS
            buttonProbe.recordAssistant(source)
            return
        }
        // Consumir el intent: una recreación de la pantalla no debe iniciar otra escucha.
        setIntent(Intent(this, MainActivity::class.java))
        if (TripTestState.running) {
            selectedScreen = CopilotScreen.TRIP
            assistantMessage = "Botón recibido ($source) durante el viaje."
            runCatching {
                startService(Intent(this, TripVoiceService::class.java)
                    .setAction(TripVoiceService.ACTION_MANUAL_COMMAND))
            }.onFailure {
                TripTestState.status = "No se pudo abrir la orden del botón: ${it.message ?: "error de Android"}."
            }
        } else {
            selectedScreen = CopilotScreen.TRIP
            if (wakeEnabled || wakeTransition || running || listening) {
                assistantMessage = "Botón recibido ($source), pero ya hay una escucha activa. Detenela antes de repetir."
            } else {
                assistantMessage = "Botón recibido ($source). Preparando una orden corta por Bluetooth…"
                requestAudioPermissions(::startAssistantCommand)
            }
        }
    }

    private fun requestProbe() {
        if (!canRunDeveloperTools() || audioBusy()) return
        requestAudioPermissions(::startProbe)
    }

    private fun chooseTripCallContact() {
        if (audioBusy()) return
        runCatching {
            contactPicker.launch(Intent(Intent.ACTION_PICK).apply {
                type = ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE
            })
        }.onFailure {
            tripCallMessage = "No se pudo abrir el selector de contactos: ${it.message ?: "sin app disponible"}."
        }
    }

    private fun requestNamedCallPermissions() {
        if (audioBusy()) return
        val needed = (listOf(Manifest.permission.READ_CONTACTS) + if (BuildConfig.ALLOW_DIRECT_CALL)
            listOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE) else emptyList())
            .filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isEmpty()) tripCallMessage = "Los permisos ya están concedidos: decí ‘llama a [nombre]’."
        else if (Manifest.permission.READ_CONTACTS in needed)
            disclose(DisclosureKind.CONTACTS) { namedCallPermissions.launch(needed.toTypedArray()) }
        else namedCallPermissions.launch(needed.toTypedArray())
    }

    private fun requestAudioPermissions(onGranted: () -> Unit) {
        val required = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) required += Manifest.permission.BLUETOOTH_CONNECT
        val missing = required.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) onGranted() else {
            pendingAction = onGranted
            if (Manifest.permission.RECORD_AUDIO in missing)
                disclose(DisclosureKind.MICROPHONE) { permissionRequest.launch(missing.toTypedArray()) }
            else permissionRequest.launch(missing.toTypedArray())
        }
    }

    private fun requestTripPermissions() {
        if (audioBusy()) return
        val required = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) required += Manifest.permission.BLUETOOTH_CONNECT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) required += Manifest.permission.POST_NOTIFICATIONS
        val missing = required.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) startTripTest() else {
            pendingAction = ::startTripTest
            if (Manifest.permission.RECORD_AUDIO in missing)
                disclose(DisclosureKind.MICROPHONE) { permissionRequest.launch(missing.toTypedArray()) }
            else permissionRequest.launch(missing.toTypedArray())
        }
    }

    private fun startTripTest() {
        if (audioBusy()) return
        val intent = Intent(this, TripVoiceService::class.java).setAction(TripVoiceService.ACTION_START)
            .putExtra(TripVoiceService.EXTRA_PHRASE, wakePhrase.name)
            .putExtra(TripVoiceService.EXTRA_SENSITIVITY, wakeSensitivity)
            .putExtra(TripVoiceService.EXTRA_AUDIO_MODE, tripAudioMode.name)
            .putExtra(TripVoiceService.EXTRA_MANUAL_ONLY, manualActivationOnly)
            .putExtra(TripVoiceService.EXTRA_STARTED_VISIBLE, lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        runCatching { startForegroundService(intent) }.onFailure {
            TripTestState.status = "No se pudo iniciar la sesión: ${it.message ?: it.javaClass.simpleName}"
        }
    }

    private fun requestManualTripCommand() {
        if (!TripTestState.running) return
        runCatching {
            startService(Intent(this, TripVoiceService::class.java)
                .setAction(TripVoiceService.ACTION_MANUAL_COMMAND))
        }.onFailure {
            TripTestState.status = "No se pudo abrir la orden: ${it.message ?: it.javaClass.simpleName}"
        }
    }

    private fun openPendingApp(token: String): Boolean {
        val target = TripTestState.pendingAppTarget
        if (!TripTestState.running || TripTestState.pendingAppToken != token || target == null ||
            SystemClock.elapsedRealtime() >= TripTestState.pendingAppExpiresAtMs) {
            return false
        }
        return actions.openAppFromActivity(target).fold(
            onSuccess = {
                // Impide otra apertura mientras el servicio recibe la confirmación.
                TripTestState.pendingAppExpiresAtMs = 0L
                runCatching {
                    startService(Intent(this, TripVoiceService::class.java)
                        .setAction(TripVoiceService.ACTION_APP_OPENED)
                        .putExtra(TripVoiceService.EXTRA_APP_TOKEN, token))
                }
                true
            },
            onFailure = {
                TripTestState.lastCommandResult = "No se pudo abrir ${target.label}: ${it.message}."
                false
            }
        )
    }

    private fun cancelPendingApp(token: String) {
        if (!TripTestState.running) return
        runCatching {
            startService(Intent(this, TripVoiceService::class.java)
                .setAction(TripVoiceService.ACTION_CANCEL_APP)
                .putExtra(TripVoiceService.EXTRA_APP_TOKEN, token))
        }.onFailure { TripTestState.lastCommandResult = "No se pudo cancelar la apertura: ${it.message}." }
    }

    private fun stopTripTest() {
        runCatching {
            startService(Intent(this, TripVoiceService::class.java).setAction(TripVoiceService.ACTION_STOP))
            refreshSavedCoordinates()
        }.onFailure {
            TripTestState.status = "No se pudo detener la sesión: ${it.message ?: it.javaClass.simpleName}"
        }
    }

    private fun startProbe() {
        if (!canRunDeveloperTools() || audioBusy()) return
        result = null
        running = true
        message = "Escuchando cinco segundos…"
        worker.execute {
            val outcome = runCatching { AudioRouteProbe(applicationContext).run() }
            runOnUiThread {
                result = outcome.getOrNull()
                message = if (outcome.isSuccess) "Prueba finalizada." else "Falló la prueba: ${outcome.exceptionOrNull()?.message ?: "Error desconocido"}"
                running = false
            }
        }
    }

    private fun startAssistantCommand(fromPanel: Boolean = false) {
        if (audioBusy()) return
        standaloneFromPanel = fromPanel
        standaloneCommand = true
        standaloneVoiceReady = false
        startVoiceCommand(fromWake = false)
    }

    private fun startVoiceTest() {
        if (!canRunDeveloperTools() || audioBusy()) return
        startVoiceCommand(fromWake = false)
    }

    private fun startVoiceCommand(fromWake: Boolean) {
        if ((!canRunDeveloperTools() && !standaloneCommand) || listening || running) return
        lastTestCommand = null
        listening = true
        voiceMessage = "Esperando un momento antes de abrir el micrófono…"
        val start = SystemClock.elapsedRealtime()
        val task = Runnable {
            pendingSpeechStart = null
            if (!listening || (fromWake && !wakeEnabled)) return@Runnable
            speech.listenOnce(onState = { state ->
                if (listening) when (state) {
                    SpeechCaptureState.READY -> {
                        standaloneVoiceReady = standaloneCommand
                        voiceMessage = "Reconocedor listo. Decí una orden de música, volumen o abrir aplicación."
                        if (fromWake) wakeMessage = "Reconocedor listo: decí la orden ahora."
                    }
                    // El motor puede confundir música o ruido con voz: no es una orden reconocida.
                    SpeechCaptureState.SPEECH_ONSET -> Unit
                    SpeechCaptureState.RESTARTING -> {
                        standaloneVoiceReady = false
                        voiceMessage = "Reabriendo confirmación tras silencio; esperá a que esté lista."
                    }
                }
            }, readySignal = { testReadyCue.play().map { Unit } }, playbackResumePolicy = { heard ->
                when (heard?.let(MinimalIntentRouter::resolve)) {
                    TestIntent.MEDIA_PAUSE -> PlaybackResumePolicy.KEEP_PAUSED
                    TestIntent.MEDIA_SEARCH -> PlaybackResumePolicy.AFTER_ROUTE_RESTORED
                    else -> if (standaloneFromPanel) PlaybackResumePolicy.AFTER_ROUTE_RESTORED else PlaybackResumePolicy.NOW
                }
            }) { outcome ->
                if (!listening) return@listenOnce
                testReadyCue.cancel()
                listening = false
                standaloneCommand = false
                standaloneVoiceReady = false
                val replyFromPanel = standaloneFromPanel
                val elapsed = SystemClock.elapsedRealtime() - start
                val routed = outcome.getOrNull()?.let(MinimalIntentRouter::route)
                lastTestCommand = routed?.toCommandUi()
                val commandRecognized = routed?.intent != null && routed.intent != TestIntent.UNKNOWN
                var spokenReply: String? = null
                var openedExternalApp = false
                voiceMessage = outcome.fold(
                    onSuccess = { heard ->
                        val command = checkNotNull(routed)
                        when (command.intent) {
                            TestIntent.MEDIA_NEXT, TestIntent.MEDIA_PREVIOUS,
                            TestIntent.MEDIA_PLAY, TestIntent.MEDIA_PAUSE,
                            TestIntent.VOLUME_UP, TestIntent.VOLUME_DOWN, TestIntent.VOLUME_SET -> {
                                val action = checkNotNull(actions.executeMedia(command))
                                val change = action.getOrNull() as? VolumeAdjustment
                                val label = actions.description(command.intent, change)
                                spokenReply = when {
                                    action.isFailure -> getString(R.string.copilot_voice_media_failed)
                                    change != null -> label
                                    else -> getString(R.string.copilot_voice_media_dispatched)
                                }
                                if (replyFromPanel && command.intent == TestIntent.MEDIA_PLAY && action.isSuccess) {
                                    speech.cancel(resumePlayback = false)
                                }
                                if (action.isSuccess) "Escuché: ‘$heard’. $label en $elapsed ms. Comprobá el resultado en la música."
                                else "Escuché: ‘$heard’, pero falló el envío de $label: ${action.exceptionOrNull()?.message}"
                            }
                            TestIntent.MEDIA_SEARCH -> {
                                val pausedBySpeech = speech.cancel(resumePlayback = false)
                                if (command.musicTitleInEnglish) {
                                    if (pausedBySpeech) runCatching { media.resumePlayback() }
                                    return@fold "La escucha del título en inglés está disponible durante el viaje: decí ‘busca canción en inglés’."
                                }
                                val sent = actions.prepareMusicSearch(command).mapCatching { request ->
                                    val result = if (request.route != MusicSearchRoute.VISIBLE_INTENT) actions.sendMusicSearch(request)
                                        else voiceMusicSearcher(request)
                                    result.getOrThrow()
                                    if (fromWake && request.route == MusicSearchRoute.VISIBLE_INTENT) endWakeTest("Búsqueda enviada a ${request.player.label}.")
                                    request
                                }
                                if (sent.isFailure && pausedBySpeech) runCatching { media.resumePlayback() }
                                sent.fold(
                                    onSuccess = { "Búsqueda ‘${it.query}’ enviada a ${it.player.label}. Comprobá la canción que reproduzca." },
                                    onFailure = { "No se envió la búsqueda: ${it.message}." }
                                )
                            }
                            TestIntent.SWITCH_MODE -> "Se reconoció modo ${command.audioMode?.modeNumber}; el cambio por voz se ejecuta durante una sesión de viaje."
                            TestIntent.RESET_MUSIC_PLAYER -> "No hay reproductor temporal fuera de una sesión de viaje."
                            TestIntent.OPEN_ASSISTANT -> { selectedScreen = CopilotScreen.TRIP; "APP abierta." }
                            TestIntent.STOP_TTS -> "Escuché: ‘$heard’. Orden Silencio reconocida; aún no hay voz sintetizada para interrumpir."
                            TestIntent.CANCEL -> "Escuché: ‘$heard’. Orden Cancelar reconocida; no se ejecutó ninguna acción."
                            TestIntent.OPEN_APP -> actions.prepareApp(command).fold(
                                onSuccess = { target -> runCatching {
                                    actions.openAppFromActivity(target).getOrThrow()
                                    if (fromWake) endWakeTest("Prueba de activación detenida al abrir ${target.label}.")
                                }.fold(
                                    onSuccess = { openedExternalApp = true; "Abriendo ${target.label}." },
                                    onFailure = { "No se pudo abrir ${target.label}: ${it.message}." }
                                ) },
                                onFailure = { it.message ?: "No se encontró la aplicación." }
                            )
                            TestIntent.SEARCH_PLACE -> {
                                voicePlaceQuery = checkNotNull(command.placeQuery)
                                getString(R.string.place_search_voice_open)
                            }
                            TestIntent.NEXT_TURN, TestIntent.HOW_LONG -> {
                                val now = SystemClock.elapsedRealtime()
                                val snapshot = TripContextCollector.routeCardSnapshot(this@MainActivity, nowElapsed = now)
                                val routing = TripNavigationState.context.roadRouting
                                if (snapshot.hasOwnDestination || routing.local) {
                                    val brief = TripRouteBrief.from(routing, snapshot, now)
                                    if (command.intent == TestIntent.NEXT_TURN) brief.nextTurnAnswer()
                                    else brief.answer(RouteTopic.ETA)
                                } else if (command.intent == TestIntent.NEXT_TURN)
                                    BriefTripContextTtsFormatter.nextTurn(snapshot, now)
                                else BriefTripContextTtsFormatter.remaining(snapshot, now)
                            }
                            TestIntent.TRIP_STATUS -> BriefTripContextTtsFormatter.status(
                                TripContextCollector.snapshot(this@MainActivity), SystemClock.elapsedRealtime(),
                                TripRecordingState.movingMs,
                                TripRecordingState.movement.takeIf { TripRecordingState.samples > 0 })
                            TestIntent.MUSIC_CONTEXT -> DeviceMediaContextAnswers.playing(
                                TripContextCollector.snapshot(this@MainActivity), SystemClock.elapsedRealtime())
                            TestIntent.BATTERY_CONTEXT -> DeviceMediaContextAnswers.battery(
                                TripContextSnapshot(battery = TripContextCollector.batterySnapshot(this@MainActivity)),
                                SystemClock.elapsedRealtime())
                            TestIntent.NAVIGATION_REQUEST_STATUS -> actions.navigationRequestAnswer()
                            TestIntent.NAVIGATE -> "Destino interpretado; la ruta y su confirmación se prueban durante el viaje. No se abrió ningún navegador."
                            TestIntent.OPEN_CONTACT_CHAT -> "Escuché: ‘$heard’. Los chats con confirmación por voz se prueban en la sesión de viaje."
                            TestIntent.DRAFT_CONTACT_MESSAGE -> "Borrador interpretado; dictado y confirmación se prueban en el viaje. No se abrió ni envió un mensaje."
                            TestIntent.CALL_SELECTED, TestIntent.CALL_NAMED, TestIntent.CONFIRM_CALL -> "Escuché: ‘$heard’. Las llamadas por nombre se prueban en la sesión de viaje."
                            TestIntent.STOP_SESSION -> "Escuché: ‘$heard’. ${if (fromWake) "Deteniendo sesión de activación." else "No hay sesión de activación en esta prueba manual."}"
                            TestIntent.UNKNOWN -> if (replyFromPanel && TripRouteCopilot.question(heard) != null)
                                getString(R.string.copilot_voice_route_requires_trip)
                            else {
                                spokenReply = getString(R.string.copilot_voice_unrecognized)
                                "Escuché: ‘$heard’. No coincide con las órdenes de esta prueba; no se ejecutó nada."
                            }
                        }
                    },
                    onFailure = { "No se reconoció la orden: ${it.message ?: "error desconocido"}. Tiempo: $elapsed ms." }
                )
                if (replyFromPanel) {
                    val intent = routed?.intent
                    val canReply = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) &&
                        !openedExternalApp && intent != TestIntent.OPEN_ASSISTANT &&
                        intent != TestIntent.STOP_TTS && intent != TestIntent.CANCEL
                    if (canReply) {
                        speakPanelReply(spokenReply ?: if (outcome.isFailure)
                            getString(R.string.copilot_voice_unrecognized) else voiceMessage)
                    } else finishPanelReply()
                }
                if (fromWake && wakeEnabled) {
                    if (outcome.getOrNull()?.let(MinimalIntentRouter::resolve) == TestIntent.STOP_SESSION) {
                        endWakeTest("Sesión detenida por voz: ‘${outcome.getOrNull()}’.")
                        return@listenOnce
                    }
                    consecutiveEmptyCommands = if (commandRecognized) 0 else consecutiveEmptyCommands + 1
                    if (consecutiveEmptyCommands >= 2) {
                        endWakeTest("Sesión detenida: dos activaciones seguidas sin una orden reconocida. Revisá el resultado de voz y reiniciá la prueba; si se activó sola, bajá la sensibilidad.")
                    } else {
                        scheduleWakeResume(if (commandRecognized) 2_000L else 3_500L)
                    }
                }
            }
        }
        pendingSpeechStart = task
        mainHandler.postDelayed(task, 700L)
    }

    private fun speakPanelReply(reply: String) {
        standaloneSpeaking = true
        val started = runCatching { standaloneReplySpeaker.speak(reply, ::finishPanelReply) }.getOrDefault(false)
        if (!started) finishPanelReply(false)
    }

    private fun finishPanelReply(spoken: Boolean = true) {
        if (!spoken) voiceMessage += "\n" + getString(R.string.copilot_voice_reply_failed)
        standaloneSpeaking = false
        standaloneFromPanel = false
        speech.cancel()
    }

    private fun cancelVoiceTest() {
        val wasSpeaking = standaloneSpeaking
        if (wasSpeaking) standaloneReplySpeaker.cancel()
        if (testReadyCueLazy.isInitialized()) testReadyCue.cancel()
        pendingSpeechStart?.let(mainHandler::removeCallbacks)
        pendingSpeechStart = null
        speech.cancel()
        listening = false
        standaloneCommand = false
        standaloneVoiceReady = false
        standaloneSpeaking = false
        standaloneFromPanel = false
        voiceMessage = if (wasSpeaking) voiceMessage + "\n" + getString(R.string.copilot_voice_reply_stopped)
            else "Escucha cancelada; no se ejecutó ninguna acción."
        if (wakeEnabled) scheduleWakeResume(2_000L)
    }

    private fun startWakeTest() {
        if (!canRunDeveloperTools() || audioBusy()) return
        if (audioBusy()) return
        wakeEnabled = true
        wakeTransition = true
        wakeDetections = 0
        consecutiveEmptyCommands = 0
        recentWakeDetections.clear()
        wakeMessage = "Preparando el detector local…"
        val provider = OpenWakeWordProvider(applicationContext, threshold = (100f - wakeSensitivity) / 100f, wakePhrase = wakePhrase)
        wakeProvider = provider
        val cycle = ++wakeCycle
        worker.execute {
            val outcome = provider.start { score -> onWakeDetected(score, cycle) }
            runOnUiThread {
                if (wakeEnabled && wakeProvider === provider) {
                    if (outcome.isSuccess) armWakeDetector(provider, cycle)
                    else {
                        wakeMessage = "Falló el detector: ${outcome.exceptionOrNull()?.message}"
                        endWakeTest()
                    }
                }
            }
        }
    }

    private fun onWakeDetected(score: Float, cycle: Int) {
        if (!wakeEnabled || wakeTransition || listening || cycle != wakeCycle) return
        val now = SystemClock.elapsedRealtime()
        while (recentWakeDetections.isNotEmpty() && now - recentWakeDetections.first() > 12_000L) {
            recentWakeDetections.removeFirst()
        }
        if (recentWakeDetections.size >= 3) {
            endWakeTest("Sesión detenida: varias activaciones en pocos segundos. Si ocurrieron sin decir la frase, bajá la sensibilidad antes de reiniciar.")
            return
        }
        recentWakeDetections.addLast(now)
        wakeCycle++ // Invalida detecciones del micrófono anterior que llegaron tarde.
        wakeTransition = true
        wakeDetections++
        wakeMessage = "Activación #$wakeDetections (${(score * 100).toInt()} %). Preparando reconocimiento…"
        val provider = wakeProvider ?: return
        worker.execute {
            val outcome = runCatching { provider.pause() }
            runOnUiThread {
                if (wakeEnabled && wakeProvider === provider) {
                    if (outcome.isSuccess) {
                        wakeMessage = "Micrófono de activación liberado. Preparando reconocimiento…"
                        val activeCycle = wakeCycle
                        mainHandler.postDelayed({
                            if (wakeEnabled && wakeProvider === provider && wakeCycle == activeCycle && !listening) {
                                wakeTransition = false
                                startVoiceCommand(fromWake = true)
                            }
                        }, 350L)
                    } else {
                        wakeMessage = "Falló la pausa del detector: ${outcome.exceptionOrNull()?.message}"
                        endWakeTest()
                    }
                }
            }
        }
    }

    private fun armWakeDetector(provider: WakeWordProvider, cycle: Int) {
        wakeTransition = true
        wakeMessage = "Estabilizando audio; esperá antes de decir ‘${provider.phrase}’…"
        mainHandler.postDelayed({
            if (wakeEnabled && wakeProvider === provider && wakeCycle == cycle && !listening) {
                wakeTransition = false
                wakeMessage = "Esperando ‘${provider.phrase}’…"
            }
        }, 1_500L)
    }

    private fun scheduleWakeResume(delayMs: Long) {
        val provider = wakeProvider ?: return
        wakeResumeTask?.let(mainHandler::removeCallbacks)
        wakeTransition = true
        val waitLabel = if (delayMs == 2_000L) "2" else "3,5"
        wakeMessage = "Esperando $waitLabel segundos antes de volver a escuchar ‘${provider.phrase}’…"
        val task = Runnable {
            wakeResumeTask = null
            if (wakeEnabled && wakeProvider === provider && !listening) resumeWakeTest()
        }
        wakeResumeTask = task
        mainHandler.postDelayed(task, delayMs)
    }

    private fun resumeWakeTest() {
        val provider = wakeProvider ?: return
        wakeTransition = true
        val cycle = ++wakeCycle
        worker.execute {
            val outcome = provider.start { score -> onWakeDetected(score, cycle) }
            runOnUiThread {
                if (wakeEnabled && wakeProvider === provider) {
                    if (outcome.isSuccess) armWakeDetector(provider, cycle)
                    else {
                        wakeMessage = "No se reanudó el detector: ${outcome.exceptionOrNull()?.message}"
                        endWakeTest()
                    }
                }
            }
        }
    }

    private fun endWakeTest(reason: String? = null) {
        wakeResumeTask?.let(mainHandler::removeCallbacks)
        wakeResumeTask = null
        wakeCycle++
        wakeEnabled = false
        wakeTransition = true
        pendingSpeechStart?.let(mainHandler::removeCallbacks)
        pendingSpeechStart = null
        if (listening) {
            speech.cancel()
            listening = false
        }
        val provider = wakeProvider
        wakeProvider = null
        wakeMessage = "Deteniendo sesión…"
        worker.execute {
            val outcome = runCatching { provider?.close() }
            runOnUiThread {
                wakeTransition = false
                wakeMessage = if (outcome.isSuccess) reason ?: "Sesión detenida. Activaciones: $wakeDetections."
                else "La sesión terminó con error: ${outcome.exceptionOrNull()?.message}"
            }
        }
    }

    override fun onDestroy() {
        if (standaloneFromPanel) cancelVoiceTest()
        weatherController.destroy()
        if (testReadyCueLazy.isInitialized()) testReadyCue.cancel()
        mainHandler.removeCallbacks(obdTimeoutTask)
        obdPermissionPendingAction = null
        obdPermissionPendingFailure = null
        if (obdRuntime.reading) {
            obdReadGeneration++
            obdReadAbortFailure = ObdFailure.CANCELLED
            runCatching { obdReadLink?.close() }
            obdReadLink = null
        }
        presentationGeneration++
        presentationWorker.shutdown()
        if (buttonProbeActive) buttonProbe.stop()
        releaseVoiceAppOpener()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        mainHandler.removeCallbacks(refreshDevicesTask)
        wakeResumeTask?.let(mainHandler::removeCallbacks)
        wakeResumeTask = null
        wakeCycle++
        pendingSpeechStart?.let(mainHandler::removeCallbacks)
        pendingSpeechStart = null
        if (listening) speech.cancel()
        wakeEnabled = false
        val provider = wakeProvider
        wakeProvider = null
        if (provider != null) worker.execute { runCatching { provider.close() } }
        worker.shutdown()
        super.onDestroy()
    }
}



