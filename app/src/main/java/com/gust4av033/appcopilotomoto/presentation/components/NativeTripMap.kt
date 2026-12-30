package com.gust4av033.appcopilotomoto.presentation.components

import android.content.Context
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.*
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.role
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import org.maplibre.android.style.layers.PropertyFactory.visibility
import org.maplibre.android.style.layers.Property
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.cos
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gust4av033.appcopilotomoto.*
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassMode
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel
import org.maplibre.android.MapLibre
import org.maplibre.android.RenderingEngine
import org.maplibre.android.WellKnownTileServer
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.*
import org.maplibre.android.module.http.HttpRequestUtil
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.tile.TileOperation
import java.util.Locale

/** Test hosts may supply an explicitly labelled renderer; production always uses MapLibre. */
fun interface TripMapRenderer {
    @Composable fun Render(session: TripMapSession, now: Long, online: Boolean)
}
val LocalTripMapTopInset = staticCompositionLocalOf<Dp> { 0.dp }
val LocalTripMapBottomInset = staticCompositionLocalOf<Dp> { 0.dp }
val LocalTripMapStopped = staticCompositionLocalOf { false }
val LocalTripMapNavigator = staticCompositionLocalOf<(() -> Unit)?> { null }
val LocalTripMapNavigatorLabel = staticCompositionLocalOf { "" }
val LocalTripMapCameraInsets = staticCompositionLocalOf { androidx.compose.foundation.layout.PaddingValues() }
val LocalTripMapActive = staticCompositionLocalOf { false }
val LocalOwnRoadRoute = staticCompositionLocalOf<com.gust4av033.appcopilotomoto.RoadRoutePlan?> { null }
val LocalTripMapDestination = staticCompositionLocalOf<com.gust4av033.appcopilotomoto.TargetDestination?> { null }
val LocalTripMapFocusDestination = staticCompositionLocalOf { false }
/** Vista previa sin controles de cámara ni capas; la atribución sigue visible. */
val LocalTripMapControls = staticCompositionLocalOf { true }
val LocalTripMapCaptureGestures = staticCompositionLocalOf { false }
val LocalTripMapPendingPoint = staticCompositionLocalOf<com.gust4av033.appcopilotomoto.RoutePoint?> { null }
val LocalTripMapLongPress = staticCompositionLocalOf<((Double, Double) -> Unit)?> { null }
val LocalTripMapRenderer = staticCompositionLocalOf<TripMapRenderer> { TripMapRenderer { session, now, online ->
    NativeTripMap(session, now, online)
} }

internal class NativeTripMapController(context: Context, first: TripMapSession, private val online: Boolean,
    private val paint: TripMapPaint, private var inclined: Boolean,
    private var cameraMode: TripMapCameraMode = TripMapCameraMode.FOLLOW_HEADING,
    private val onCameraModeChanged: (TripMapCameraMode) -> Unit = {},
    private val catalogChanged: (MapCatalogResult?, Boolean) -> Unit = { _, _ -> }, private val report: (Int) -> Unit) {
    private val appContext = context.applicationContext
    private val catalog = TripMapNetwork.catalog(appContext)
    private val catalogScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var catalogJob: Job? = null
    private var version = catalog.saved()
    private var treesEnabled = TripMapPreferences(appContext).vegetationEnabled()
    private val token = Any()
    private var destroyed = false
    private var visible = false
    private var lifecycle = Lifecycle.State.CREATED
    private var started = false
    private var resumed = false
    private var chromeInsets = intArrayOf(0, 0, 0, 0)
    private var modelKey: List<Double>? = null
    private var map: MapLibreMap? = null
    private var vegetation: NativeVegetation? = null
    private var data = first
    private var now = 0L
    private var lastApplied: TripMapSession? = null
    private var lastFresh: Boolean? = null
    private var ownRoute: com.gust4av033.appcopilotomoto.RoadRoutePlan? = null
    private var lastOwnRoute: com.gust4av033.appcopilotomoto.RoadRoutePlan? = null
    private var destination: TargetDestination? = null
    private var focusedDestination: TargetDestination? = null
    private var pendingDestinationFocus = false
    private var pendingPoint: RoutePoint? = null
    private var pendingRouteFit = false
    var onLongPress: ((Double, Double) -> Unit)? = null
    private val marker = ImageView(context).apply {
        setImageResource(R.drawable.ic_ignitor_vector)
        id = R.id.trip_map_motorcycle_marker
        visibility = View.INVISIBLE
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        isClickable = false
    }
    private val destinationMarker = ImageView(context).apply {
        setImageResource(R.drawable.ic_map_pin)
        visibility = View.INVISIBLE
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        isClickable = false
    }
    private val pendingMarker = ImageView(context).apply {
        setImageResource(R.drawable.ic_map_pin)
        visibility = View.INVISIBLE
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        isClickable = false
    }
    val view: MapView
    init {
        MapLibre.getInstance(context.applicationContext, null, WellKnownTileServer.MapLibre, RenderingEngine.Type.OPENGL)
        HttpRequestUtil.setOkHttpClient(TripMapNetwork.client(context))
        HttpRequestUtil.setLogEnabled(false)
        HttpRequestUtil.setPrintRequestUrlOnFailure(false)
        val fix = first.lastFix?.value
        val camera = if (fix == null) worldCamera() else CameraPosition.Builder()
            .target(LatLng(fix.latitude, fix.longitude)).zoom(Glass.rideStreetZoom).tilt(pitch()).build()
        view = MapView(context, MapLibreMapOptions().textureMode(true).actionJournalEnabled(false)
            .camera(camera)
            .setPrefetchesTiles(false).setPrefetchZoomDelta(0).minZoomPreference(0.0).maxZoomPreference(maxZoom(first))
            .tiltGesturesEnabled(false).rotateGesturesEnabled(false).compassEnabled(false)
            .logoEnabled(false).attributionEnabled(false)) // Compose draws the persistent linked attribution over the map.
        view.onCreate(null)
        val markerSize = (Glass.rideMarkerSize.value * context.resources.displayMetrics.density).roundToInt()
        view.addView(marker, FrameLayout.LayoutParams(markerSize, markerSize, Gravity.TOP or Gravity.LEFT))
        val pinWidth = markerSize
        val pinHeight = (markerSize * 1.25f).roundToInt()
        view.addView(destinationMarker, FrameLayout.LayoutParams(pinWidth, pinHeight, Gravity.TOP or Gravity.LEFT))
        view.addView(pendingMarker, FrameLayout.LayoutParams(pinWidth, pinHeight, Gravity.TOP or Gravity.LEFT))
        view.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> positionMarker() }
        view.setMaximumFps(30)
        view.addOnDidFailLoadingMapListener { if (!destroyed) report(R.string.trip_map_load_error) }
        view.addOnRenderErrorListener { if (!destroyed) report(R.string.trip_map_render_error) }
        view.addOnTileActionListener { operation, _, _, _, _, _, source ->
            if (!destroyed && online && source == TripMapStyle.VECTOR) when (operation) {
                TileOperation.Error -> { vegetation?.tileFailed(); report(R.string.trip_map_tile_error) }
                TileOperation.LoadFromCache, TileOperation.LoadFromNetwork -> report(R.string.trip_map_tiles_ready)
                else -> Unit
            }
        }
        view.getMapAsync { ready ->
            if (destroyed) return@getMapAsync
            map = ready
            ready.setPadding(chromeInsets[0], chromeInsets[1], chromeInsets[2], chromeInsets[3])
            if (pendingDestinationFocus) destination?.let(::focusCameraOn)
            ready.addOnMapLongClickListener { point ->
                val callback = onLongPress
                callback?.invoke(point.latitude, point.longitude)
                callback != null
            }
            // Tap also selects a point: simpler one-hand action on the bike mount.
            ready.addOnMapClickListener { point ->
                val callback = onLongPress
                callback?.invoke(point.latitude, point.longitude)
                callback != null
            }
            vegetation = NativeVegetation(ready, { view.width }, { view.height }, paint.brightness < 1f)
            ready.setPrefetchesTiles(false); ready.setPrefetchZoomDelta(0)
            ready.addOnCameraMoveStartedListener { reason ->
                vegetation?.invalidate()
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) setCameraMode(TripMapCameraMode.FREE)
            }
            ready.addOnCameraMoveListener { positionMarker() }
            ready.addOnCameraIdleListener { updateModel(); vegetation?.request() }
            view.addOnDidFinishRenderingMapListener { fully -> vegetation?.rendered(fully) }
            ready.uiSettings.isRotateGesturesEnabled = cameraMode == TripMapCameraMode.FREE
            loadStyle()
            refreshCatalog(false)
        }
    }
    private fun loadStyle() {
        val ready = map ?: return
        val camera = ready.cameraPosition
        vegetation?.resetCoverage()
        val vector = online && version != null
        val base = if (vector) appContext.assets.open("map/liberty.json").bufferedReader().use { it.readText() } else null
        val direction = android.graphics.Bitmap.createBitmap(28, 20, android.graphics.Bitmap.Config.ARGB_8888)
        appContext.getDrawable(R.drawable.ic_road_direction)?.apply {
            setBounds(0, 0, 28, 20); draw(android.graphics.Canvas(direction))
        }
        ready.setStyle(Style.Builder().fromJson(TripMapStyle.json(vector, paint, base, version))
            .withImage("app-road-direction", direction)) {
            if (!destroyed) {
                lastApplied = null; lastOwnRoute = null; modelKey = null; applyData()
                ready.moveCamera(CameraUpdateFactory.newCameraPosition(camera))
                // Un cambio de estilo no debe devolver la vista previa al mapa mundial.
                focusedDestination?.let(::focusCameraOn)
                updateModel(); syncVegetation()
                report(if (vector) R.string.trip_map_loading_tiles else R.string.trip_map_local_only)
            }
        }
    }
    fun refreshCatalog(force: Boolean) {
        if (!online || !resumed || destroyed || map == null || catalogJob?.isActive == true) return
        catalogChanged(null, true)
        catalogJob = catalogScope.launch {
            try {
                val result = catalog.resolve(force)
                if (!destroyed) {
                    val changed = version != result.version
                    version = result.version
                    if (changed || force && result.status in setOf(MapCatalogStatus.UPDATED, MapCatalogStatus.UNCHANGED)) loadStyle()
                    catalogChanged(result, false)
                }
            } finally { if (!destroyed) catalogChanged(null, false) }
        }
    }
    fun setVegetationEnabled(value: Boolean) {
        if (treesEnabled == value) return
        treesEnabled = value
        TripMapPreferences(appContext).setVegetationEnabled(value)
        syncVegetation()
    }
    private fun syncVegetation() {
        val show = treesEnabled && online && inclined && resumed
        map?.style?.getLayer(TripMapStyle.TREES)?.setProperties(visibility(if (show) Property.VISIBLE else Property.NONE))
        vegetation?.visible(show)
    }
    fun setChromeInsets(left: Int, top: Int, right: Int, bottom: Int) {
        val next = intArrayOf(left, top, right, bottom)
        if (next.contentEquals(chromeInsets)) return
        chromeInsets = next
        map?.setPadding(left, top, right, bottom)
        if (cameraMode != TripMapCameraMode.FREE) followPosition()
    }
    fun update(session: TripMapSession, elapsedMs: Long, plan: com.gust4av033.appcopilotomoto.RoadRoutePlan? = null) {
        data = session; now = elapsedMs
        val nextRoute = plan?.takeIf { !it.isSimulated && it.observation().freshness(elapsedMs) != com.gust4av033.appcopilotomoto.Freshness.EXPIRED }
        if (nextRoute != null && lastOwnRoute == null) pendingRouteFit = true
        ownRoute = nextRoute
        applyData()
    }
    private fun applyData() {
        val ready = map ?: return
        val style = ready.style?.takeIf { it.isFullyLoaded } ?: return
        if (lastOwnRoute != ownRoute || lastApplied == null) {
            style.getSourceAs<GeoJsonSource>(TripMapStyle.OWN_ROUTE)?.setGeoJson(TripMapStyle.ownRoute(ownRoute))
            lastOwnRoute = ownRoute
            // La ruta calculada se muestra completa una vez; el seguimiento GPS no la deshace.
            if (pendingRouteFit) { pendingRouteFit = false; fitOwnRoute() }
        }
        val fresh = data.currentFix(now) != null
        if (lastApplied != data || lastFresh != fresh) {
            if (ready.maxZoomLevel != maxZoom(data)) ready.setMaxZoomPreference(maxZoom(data))
            style.getSourceAs<GeoJsonSource>(TripMapStyle.ROUTE)?.setGeoJson(TripMapStyle.route(data))
            style.getSourceAs<GeoJsonSource>(TripMapStyle.FIX)?.setGeoJson(TripMapStyle.fix(data))
            style.getLayerAs<CircleLayer>(TripMapStyle.FIX)?.setProperties(circleColor(if (fresh) paint.current else paint.stale))
            marker.alpha = if (fresh) 1f else .74f
            if (data.lastFix == null && lastApplied?.lastFix != null) {
                ready.moveCamera(CameraUpdateFactory.newCameraPosition(worldCamera()))
                setCameraMode(TripMapCameraMode.FOLLOW_HEADING)
            } else if (cameraMode != TripMapCameraMode.FREE && (lastApplied?.lastFix != data.lastFix || lastFresh != fresh)) followPosition()
            positionMarker()
            updateModel()
            lastApplied = data; lastFresh = fresh
        }
    }
    fun setDestination(value: TargetDestination?, focus: Boolean = false) {
        val changed = destination != value
        destination = value
        if (value == null) {
            focusedDestination = null
            positionMarker()
            return
        }
        if (focus && (changed || value != focusedDestination)) {
            focusedDestination = value
            focusCameraOn(value)
        }
        positionMarker()
    }

    /** Solo la vista previa centra el destino; el mapa del viaje conserva el seguimiento GPS. */
    private fun focusCameraOn(target: TargetDestination) {
        val ready = map
        if (ready == null) {
            pendingDestinationFocus = true
            return
        }
        pendingDestinationFocus = false
        setCameraMode(TripMapCameraMode.FREE)
        ready.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder()
            .target(LatLng(target.latitude, target.longitude))
            .zoom(Glass.destinationPreviewZoom.coerceAtMost(maxZoom(data)))
            .bearing(0.0).tilt(0.0).build()))
    }
    fun setPendingPoint(value: RoutePoint?) {
        if (pendingPoint == value) return
        pendingPoint = value
        positionMarker()
    }
    fun setPinColors(destinationColor: Int, pendingColor: Int) {
        destinationMarker.imageTintList = android.content.res.ColorStateList.valueOf(destinationColor)
        pendingMarker.imageTintList = android.content.res.ColorStateList.valueOf(pendingColor)
    }
    // Pixel coordinates from MapLibre already include pan, zoom and pitch.
    // Updating a native child avoids a Compose pass for every gesture frame.
    private fun positionMarker() {
        val ready = map ?: return
        val fix = data.lastFix?.value
        if (destroyed) {
            marker.visibility = View.INVISIBLE
            destinationMarker.visibility = View.INVISIBLE
            pendingMarker.visibility = View.INVISIBLE
            return
        }
        if (fix == null || marker.width == 0 || inclined && ready.cameraPosition.zoom >= 14) {
            marker.visibility = View.INVISIBLE
        } else {
            val point = ready.projection.toScreenLocation(LatLng(fix.latitude, fix.longitude))
            marker.translationX = point.x - marker.width / 2f
            marker.translationY = point.y - marker.height / 2f
            marker.visibility = if (point.x in 0f..view.width.toFloat() && point.y in 0f..view.height.toFloat())
                View.VISIBLE else View.INVISIBLE
        }
        destination?.let { positionPin(destinationMarker, LatLng(it.latitude, it.longitude)) }
            ?: run { destinationMarker.visibility = View.INVISIBLE }
        pendingPoint?.let { positionPin(pendingMarker, LatLng(it.latitude, it.longitude)) }
            ?: run { pendingMarker.visibility = View.INVISIBLE }
    }
    private fun positionPin(pin: ImageView, target: LatLng) {
        val ready = map ?: return
        if (pin.width == 0) { pin.visibility = View.INVISIBLE; return }
        val point = ready.projection.toScreenLocation(target)
        pin.translationX = point.x - pin.width / 2f
        pin.translationY = point.y - pin.height
        pin.visibility = if (point.x in 0f..view.width.toFloat() && point.y in 0f..view.height.toFloat())
            View.VISIBLE else View.INVISIBLE
    }
    fun fitOwnRoute() {
        val route = ownRoute ?: return
        if (destroyed || route.shape.size < 2) return
        setCameraMode(TripMapCameraMode.FREE)
        val bounds = LatLngBounds.Builder().includes(route.shape.map { LatLng(it.latitude, it.longitude) }).build()
        map?.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 0.0, pitch(), Glass.mapFitPadding))
    }

    private fun maxZoom(session: TripMapSession) = if (!online && session.lastFix == null) 6.0 else 19.0

    private fun worldCamera() = CameraPosition.Builder().target(LatLng(0.0, 0.0)).zoom(0.0).tilt(0.0).build()
    private fun pitch() = if (inclined) Glass.rideMapPitch else 0.0

    fun setPerspective(value: Boolean) {
        if (inclined == value) return
        inclined = value
        val ready = map ?: return
        if (data.lastFix != null || ready.cameraPosition.zoom >= 12) ready.moveCamera(CameraUpdateFactory.newCameraPosition(
            CameraPosition.Builder(ready.cameraPosition).tilt(pitch()).build()))
        updateModel()
        syncVegetation()
    }
    fun setCameraMode(mode: TripMapCameraMode) {
        cameraMode = mode
        onCameraModeChanged(mode)
        map?.uiSettings?.isRotateGesturesEnabled = mode == TripMapCameraMode.FREE
        if (mode != TripMapCameraMode.FREE) followPosition()
    }
    fun center() = setCameraMode(TripMapCameraMode.FOLLOW_HEADING)
    private fun followPosition() {
        if (destroyed) return
        val ready = map ?: return
        val fix = data.lastFix?.value
        val position = ready.cameraPosition
        if (fix == null) {
            ready.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(position).bearing(0.0)
                .tilt(if (position.zoom >= 12) pitch() else 0.0).build()))
            return
        }
        val zoom = if (lastApplied?.lastFix == null || position.zoom < 8) Glass.rideStreetZoom else position.zoom
        val bearing = if (cameraMode == TripMapCameraMode.FOLLOW_HEADING)
            tripMapHeadingDegrees(data.currentFix(now)) ?: 0.0 else 0.0
        ready.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(position)
            .target(LatLng(fix.latitude, fix.longitude)).bearing(bearing).zoom(zoom).tilt(pitch()).build()))
    }
    private fun updateModel() {
        val ready = map ?: return
        val style = ready.style?.takeIf { it.isFullyLoaded } ?: return
        val wantedPitch = if (ready.cameraPosition.zoom >= 12) pitch() else 0.0
        if (kotlin.math.abs(ready.cameraPosition.tilt - wantedPitch) > .1)
            ready.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(ready.cameraPosition).tilt(wantedPitch).build()))
        val fix = data.lastFix?.value
        val show = inclined && fix != null && ready.cameraPosition.zoom >= 14
        style.getLayer(TripMapStyle.MOTO)?.setProperties(visibility(if (show) Property.VISIBLE else Property.NONE))
        positionMarker()
        if (!show) return
        // An avatar of readable size at street zoom. Do not regenerate during camera frames.
        val zoom = (ready.cameraPosition.zoom * 4).roundToInt() / 4.0
        val scale = (40075016.686 * cos(Math.toRadians(fix.latitude)) / (512 * 2.0.pow(zoom)) * Glass.modelDisplayLength / 2.1)
            .coerceIn(1.0, 80.0)
        val heading = tripMapHeadingDegrees(data.currentFix(now)) ?: 0.0
        val key = listOf(fix.latitude, fix.longitude, heading, scale)
        if (modelKey != key) {
            modelKey = key
            style.getSourceAs<GeoJsonSource>(TripMapStyle.MOTO)?.setGeoJson(
                MotorcycleMapModel.geoJson(fix.latitude, fix.longitude, heading, scale))
        }
    }
    fun fitTrace() {
        val points = data.segments.flatten()
        if (destroyed || points.size < 2) return
        setCameraMode(TripMapCameraMode.FREE)
        val bounds = LatLngBounds.Builder().includes(points.map { LatLng(it.latitude, it.longitude) }).build()
        map?.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 0.0, pitch(), Glass.mapFitPadding))
    }
    fun visible(value: Boolean) { visible = value; syncLifecycle() }
    fun lifecycle(state: Lifecycle.State) { lifecycle = state; syncLifecycle() }
    private fun syncLifecycle() {
        if (destroyed) return
        val wantStarted = visible && lifecycle.isAtLeast(Lifecycle.State.STARTED)
        val wantResumed = wantStarted && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
        TripMapNetwork.visible(token, online && wantResumed)
        if (!wantResumed) { catalogJob?.cancel(); vegetation?.visible(false) }
        if (resumed && !wantResumed) { view.onPause(); resumed = false }
        if (started && !wantStarted) { view.onStop(); started = false }
        if (!started && wantStarted) { view.onStart(); started = true }
        if (!resumed && wantResumed) { view.onResume(); resumed = true; refreshCatalog(false) }
        syncVegetation()
    }
    fun destroy() {
        if (destroyed) return
        visible(false)
        destroyed = true
        catalogScope.cancel()
        vegetation?.destroy(); vegetation = null
        view.onDestroy(); map = null
        TripMapNetwork.visible(token, false)
    }
}

@Composable
private fun NativeTripMap(session: TripMapSession, now: Long, online: Boolean) {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val colors = MaterialTheme.colorScheme
    fun Color.css() = String.format(Locale.ROOT, "#%06X", toArgb() and 0xFFFFFF)
    val paint = TripMapPaint(colors.background.css(), if (com.gust4av033.appcopilotomoto.presentation.theme.LocalGlassDark.current) Glass.nightRoute else colors.primary.css(), colors.tertiary.css(),
        colors.onSurfaceVariant.css(), colors.surface.css(), Glass.mapRouteWidth, Glass.mapPointRadius, Glass.mapPointRimWidth,
        if (com.gust4av033.appcopilotomoto.presentation.theme.LocalGlassDark.current) Glass.mapNightBrightness else 1f,
        colors.secondaryContainer.css(), colors.outline.css())
    var retry by remember { mutableIntStateOf(0) }
    val bottomInset = LocalTripMapBottomInset.current
    val topInset = LocalTripMapTopInset.current
    var cameraMode by rememberSaveable { mutableStateOf(TripMapCameraMode.NORTH_UP) }
    var previousFollowMode by rememberSaveable { mutableStateOf(TripMapCameraMode.NORTH_UP) }
    var attributionOpen by remember { mutableStateOf(false) }
    var inclined by rememberSaveable { mutableStateOf(true) }
    val tripActive = LocalTripMapActive.current
    val ownRoadRoute = LocalOwnRoadRoute.current
    val mapDestination = LocalTripMapDestination.current
    val focusDestination = LocalTripMapFocusDestination.current
    val mapControls = LocalTripMapControls.current
    val captureGestures = LocalTripMapCaptureGestures.current
    val pendingPoint = LocalTripMapPendingPoint.current
    val longPress = LocalTripMapLongPress.current
    val pinColor = colors.primary.toArgb()
    val pendingColor = colors.tertiary.toArgb()
    val stopped = LocalTripMapStopped.current
    val navigator = LocalTripMapNavigator.current
    val navigatorLabel = LocalTripMapNavigatorLabel.current
    val cameraInsets = LocalTripMapCameraInsets.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    var layersOpen by remember { mutableStateOf(false) }
    var trees by remember { mutableStateOf(TripMapPreferences(context).vegetationEnabled()) }
    LaunchedEffect(tripActive) { if (tripActive) layersOpen = false }
    val rememberCameraMode: (TripMapCameraMode) -> Unit = { mode ->
        if (mode != TripMapCameraMode.FREE) previousFollowMode = mode
        cameraMode = mode
    }
    key(online, retry, paint) {
        var status by remember { mutableIntStateOf(R.string.trip_map_initializing) }
        var catalogResult by remember { mutableStateOf(MapCatalogResult(TripMapNetwork.catalog(context).saved(), MapCatalogStatus.SAVED)) }
        var catalogBusy by remember { mutableStateOf(false) }
        val controller = remember {
            runCatching { NativeTripMapController(context, session, online, paint, inclined, cameraMode, rememberCameraMode,
                { result, busy -> if (result != null) catalogResult = result; catalogBusy = busy }) { status = it } }.getOrNull()
        }
        if (controller == null) {
            MapRecovery(R.string.trip_map_render_error) { retry++ }
        } else {
            DisposableEffect(controller, lifecycle) {
                val observer = LifecycleEventObserver { _, _ -> controller.lifecycle(lifecycle.currentState) }
                lifecycle.addObserver(observer)
                controller.lifecycle(lifecycle.currentState)
                onDispose { lifecycle.removeObserver(observer); controller.destroy() }
            }
            Box(Modifier.fillMaxSize()) {
                AndroidView(factory = { controller.view }, update = {
                    it.setOnTouchListener(if (captureGestures) android.view.View.OnTouchListener { view, event ->
                        when (event.actionMasked) {
                            android.view.MotionEvent.ACTION_DOWN -> view.parent?.requestDisallowInterceptTouchEvent(true)
                            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL ->
                                view.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                        false
                    } else null)
                    with(density) {
                        controller.setChromeInsets(cameraInsets.calculateLeftPadding(layoutDirection).roundToPx(),
                            cameraInsets.calculateTopPadding().roundToPx(), cameraInsets.calculateRightPadding(layoutDirection).roundToPx(),
                            cameraInsets.calculateBottomPadding().roundToPx())
                    }
                    controller.setPerspective(inclined)
                    controller.onLongPress = longPress
                    controller.setDestination(mapDestination, focusDestination)
                    controller.setPendingPoint(pendingPoint)
                    controller.setPinColors(pinColor, pendingColor)
                    controller.update(session, now, ownRoadRoute)
                }, modifier = Modifier.fillMaxSize().onGloballyPositioned {
                    val bounds = it.boundsInWindow()
                    controller.visible(bounds.width > 0 && bounds.height > 0)
                })
                MapEdgeScrims()
                val cameraControlsModifier = if (bottomInset > 0.dp) {
                    Modifier.align(Alignment.BottomEnd)
                        .padding(end = Glass.mapScreenInset, bottom = bottomInset + Glass.mapControlGap)
                } else {
                    Modifier.align(Alignment.TopEnd)
                        .padding(top = topInset + Glass.mapControlGap, end = Glass.mapScreenInset)
                }
                if (mapControls) {
                    TripMapCameraControls(
                        cameraMode = cameraMode, previousFollowMode = previousFollowMode, inclined = inclined,
                        onPerspectiveChanged = { inclined = it },
                        onCenter = { controller.setCameraMode(previousFollowMode) },
                        onOptions = { layersOpen = true }, riding = tripActive && !stopped,
                        allowLayers = !tripActive, onNavigator = navigator, navigatorLabel = navigatorLabel,
                        modifier = cameraControlsModifier
                    )
                    if (layersOpen && !tripActive) MapLayersDialog(online, trees, catalogResult, catalogBusy,
                        cameraMode, controller::setCameraMode, { trees = it; controller.setVegetationEnabled(it) }, { controller.refreshCatalog(true) },
                        if (session.segments.any { it.size >= 2 }) ({ controller.fitTrace(); layersOpen = false }) else null,
                        { layersOpen = false })
                }
                val link = "https://www.naturalearthdata.com/"
                MapAttributionButton(
                    online = online,
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = Glass.mapScreenInset,
                        bottom = bottomInset + Glass.mapControlGap),
                    onClick = {
                        if (online) attributionOpen = true
                        else runCatching { uri.openUri(link) }.onFailure { status = R.string.trip_map_link_error }
                    }
                )
                if (attributionOpen) AlertDialog(onDismissRequest = { attributionOpen = false },
                    title = { Text(stringResource(R.string.map_sources)) }, text = {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            listOf("OpenFreeMap" to "https://openfreemap.org/",
                                "© OpenMapTiles" to "https://openmaptiles.org/",
                                "© OpenStreetMap contributors" to "https://www.openstreetmap.org/copyright",
                                "Liberty · CC BY 4.0" to "https://github.com/maputnik/osm-liberty",
                                "Natural Earth" to "https://www.naturalearthdata.com/").forEach { (label, url) ->
                                ActionButton(label) { runCatching { uri.openUri(url) }.onFailure { status = R.string.trip_map_link_error } }
                            }
                        }
                    }, confirmButton = { TextButton(onClick = { attributionOpen = false }) { Text(stringResource(R.string.ride_done)) } })
                if (status == R.string.trip_map_load_error || status == R.string.trip_map_render_error ||
                    status == R.string.trip_map_tile_error || status == R.string.trip_map_link_error) {
                    Surface(modifier = Modifier.align(Alignment.Center).padding(12.dp), shape = MaterialTheme.shapes.medium) {
                        MapRecovery(status) { retry++ }
                    }
                }
            }
        }
    }
}

@Composable
fun FullScreenTripMap(session: TripMapSession, now: Long, online: Boolean, modifier: Modifier = Modifier) {
    Box(modifier) {
        NativeTripMap(session, now, online)
    }
}

@Composable
internal fun TripMapCameraControls(
    cameraMode: TripMapCameraMode, previousFollowMode: TripMapCameraMode, inclined: Boolean,
    onPerspectiveChanged: (Boolean) -> Unit, onCenter: () -> Unit, onOptions: () -> Unit,
    modifier: Modifier = Modifier, riding: Boolean = false, allowLayers: Boolean = !riding,
    onNavigator: (() -> Unit)? = null, navigatorLabel: String = ""
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Glass.mapControlGap)) {
        if (allowLayers) MapRoundControl(R.drawable.ic_map_layers, stringResource(R.string.map_layers_title),
            Modifier.testTag("map_layers"), onClick = onOptions)
        if (!riding) MapRoundControl(R.drawable.ic_map_3d,
            stringResource(R.string.map_perspective_description,
                stringResource(if (inclined) R.string.map_mode_3d else R.string.map_mode_2d),
                stringResource(if (inclined) R.string.map_switch_2d else R.string.map_switch_3d)),
            Modifier.testTag("map_perspective"), perspective = inclined, onClick = { onPerspectiveChanged(!inclined) })
        onNavigator?.let { action -> MapRoundControl(R.drawable.ic_trip, navigatorLabel,
            Modifier.testTag("map_navigator"), onClick = action) }
        if (cameraMode == TripMapCameraMode.FREE) MapRoundControl(R.drawable.ic_center_fix,
            stringResource(R.string.map_center_follow_mode, stringResource(if (previousFollowMode == TripMapCameraMode.NORTH_UP)
                R.string.trip_map_camera_north else R.string.trip_map_camera_heading)), Modifier.testTag("map_center"), onClick = onCenter)
    }
}

@Composable
internal fun MapAttributionButton(online: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(if (online) R.string.trip_map_attribution else R.string.map_atlas)
    GlassPanel(
        modifier = modifier
            .heightIn(min = Glass.iconButtonSize)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = description
            }
            .testTag("map_attribution"),
        shape = RoundedCornerShape(Glass.controlRadius),
        mode = GlassMode.LITE
    ) {
        Text(
            stringResource(if (online) R.string.trip_map_overlay_attribution else R.string.map_atlas),
            Modifier.padding(horizontal = Glass.mapStatusHorizontalPadding, vertical = Glass.mapStatusVerticalPadding),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = Glass.mapAttributionTextSize)
        )
    }
}

@Composable
private fun MapRecovery(message: Int, onRetry: () -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
        SupportingText(stringResource(message))
        ActionButton(stringResource(R.string.trip_map_retry), onClick = onRetry)
    }
}
