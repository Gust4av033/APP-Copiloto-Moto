package com.gust4av033.appcopilotomoto.presentation.theme

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RadialGradient as AndroidRadialGradient
import android.graphics.LinearGradient as AndroidLinearGradient
import android.graphics.Shader
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Backdrop, tint and contrast tokens for both themes. */
internal object StormGlass {
    val DayBackdrop = Color(0xFFDCE9F7)
    val NightBackdrop = Color(CopilotPalette.Midnight)
    val DayTint = Color(0xFFE0F0FF)
    val NightTint = Color(CopilotPalette.Abyss)
    const val DayAlpha = .72f
    const val DayStrongAlpha = .78f
    const val NightAlpha = .66f
    const val NightStrongAlpha = .58f
    val DayGlows = listOf(Color(0xFF79B5E2), Color(0xFFA2DFFF), Color(0xFF82A9D4))
    val NightGlows = listOf(Color(0xFF1644C3), Color(0xFF126589), Color(0xFF183B8C))
    const val GlowAlpha = .48f
    val DayAction = Color(0xFF075BA8)
    val NightAction = Color(CopilotPalette.ActionBottom)
}

internal val LocalGlassDark = staticCompositionLocalOf { false }
/** Presentation only: never starts or stops a session. */
internal val LocalCockpitTravel = staticCompositionLocalOf { false }

/** Shared surface, button and geometry tokens. */
object Glass {
    val mapScrimTop = 120.dp
    val mapScrimBottom = 180.dp
    val mapScrimInk = Color(0xFF050C1D)
    const val mapScrimAlpha = .4f
    val mapGlyphStroke = 1.5.dp
    val mapCapsuleConditionWidth = 480.dp
    val mapTemperatureSize = 14.sp
    const val mapRainWarningPercent = 70
    val mapWeatherWidth = 188.dp
    val rideSurface = Color(0xFF050C1D)
    val rideInk = Color(0xFFF4F7FF)
    val rideMuted = Color(0xFFABB9D0)
    val rideWarning get() = NightColors.error
    const val rideSurfaceAlpha = .96f
    val rideListeningBorder = 2.dp
    const val rideStopHoldMs = 600

    const val mapOverlayOpacity = .96f
    val cockpitGap = 8.dp
    val cockpitSideWidth = 60.dp
    val cockpitButtonHeight = 64.dp
    const val cockpitBorderAlpha = .38f
    const val routeGlowOpacity = .18f
    const val routeGlowWidth = 11f
    const val modelDisplayLength = 76
    const val nightRoute = "#26D3F2"
    const val treeNight = "#285648"
    const val treeNightTop = "#397464"
    const val treeDay = "#398657"
    const val treeDayTop = "#6CAE72"
    const val treeTrunk = "#4B5346"
    object MapNight {
        const val background = "#050C1D"
        const val land = "#101D33"
        const val park = "#112D36"
        const val water = "#09172E"
        const val building = "#314F70"
        const val road = "#38546F"
        const val mainRoad = "#6486A6"
        const val edge = "#182D46"
        const val label = "#D5E6F5"
        const val waterLabel = "#83BEDC"
        const val minorLabel = "#A4BACF"
    }
    val rideMarkerSize = 76.dp
    const val rideMapPitch = 52.0
    const val rideStreetZoom = 18.0
    const val motoBlue = "#2F6BFF"
    const val motoTrim = "#79DDFF"
    const val motoRubber = "#101B2D"
    const val motoMetal = "#A7BDD2"
    const val motoLight = "#F2E6AD"
    const val motoTail = "#E65A69"
    val mapHeight = 280.dp
    val mapStatusHeight = 48.dp
    val mapStatusHorizontalPadding = 12.dp
    val mapStatusVerticalPadding = 8.dp
    val mapStatusAvatarSize = 24.dp
    val mapStatusIconSize = 18.dp
    val mapStatusGap = 8.dp
    val mapRouteStatusMaxWidth = 240.dp
    val mapRouteStatusWideMaxWidth = 360.dp
    val mapStatusIconGap = 4.dp
    val mapScreenInset = 12.dp
    val mapControlGap = 8.dp
    val mapCameraControlsWidth = 48.dp
    val mapAttributionGap = 76.dp
    val mapAttributionTextSize = 11.sp
    val mapDockRadius = 28.dp
    val mapDockHeight = 80.dp
    val mapDockButtonHeight = 56.dp
    val mapDockPadding = 8.dp
    val mapDockVerticalPadding = 8.dp
    val mapDockOuterInset = 12.dp
    val mapDockGap = 8.dp
    val mapDockButtonHorizontalPadding = 12.dp
    val mapDockIconSize = 20.dp
    val mapLandscapeDockWidth = 240.dp
    val mapActiveLandscapeDockMaxWidth = 336.dp
    val mapCompactStopProgressSize = 32.dp
    val mapDetailsGap = 12.dp
    const val mapRouteWidth = 4f
    const val ownRoadRouteWidth = 6f
    const val ownRoadRouteColor = "#2F6BFF"
    const val ownRoadRouteRim = "#D4F3FF"
    const val ownRoadRouteRimWidth = 9f
    const val roadDialogHeightFraction = .9f
    val roadDialogMaxWidth = 480.dp
    const val mapPointRadius = 7f
    const val mapPointRimWidth = 2f
    const val mapFitPadding = 40
    const val mapNightBrightness = .82f
    // Mi Moto illustration tokens only; shared controls and the native overlay are unchanged.
    // Compose-only parsing; no android.graphics.Color so plain JUnit can load Glass.
    private fun motoColor(hex: String): Color = Color(0xFF000000L or hex.removePrefix("#").toLong(16))
    val motorcycleRubber = motoColor(motoRubber)
    val motorcycleMetal = motoColor(motoMetal)
    val motorcycleLight = motoColor(motoLight)
    val motorcycleRed = motoColor(motoTail)
    val motorcycleSwatchSize = 32.dp
    val motorcycleSelectionWidth = 2.dp
    val motorcyclePhotoHeight = 224.dp
    val motorcycleEditorPreviewHeight = 220.dp
    val motorcycleEditorCompactPreviewHeight = 160.dp
    val motorcycleEditorLandscapeBreakpoint = 600.dp
    val motorcyclePickerHeight = 144.dp
    val motorcycleSelectionOuterWidth = 5.dp
    val motorcycleSelectionInk = Color(0xFF050C1D)
    val motorcycleSelectionLight = Color(0xFFF4F7FF)
    val motorcyclePickerWhite = Color.White
    val motorcyclePickerBlack = Color.Black
    val motorcyclePickerHues = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
    val signalSize = 60.dp
    val signalCoreSize = 24.dp
    val signalStroke = 2.dp
    const val signalTrackAlpha = .22f
    const val signalFillAlpha = .12f
    val sectionInset = 16.dp
    val sectionGap = 8.dp
    val tripInlineStopMinWidth = 520.dp
    val tripInlineStopMaxWidth = 208.dp
    val heroRadius = 28.dp
    val cardRadius = 20.dp
    val controlRadius = 16.dp
    val rimWidth = 1.dp
    val iconTileSize = 44.dp
    val iconSize = 24.dp
    val iconButtonSize = 48.dp
    val actionHeight = 52.dp
    val pageDot = 8.dp
    val pageActiveWidth = 24.dp
    // Midnight Cockpit geometry. Multiples of 4 dp, shared by every screen.
    val contentMaxWidth = 680.dp
    val screenPadding = 20.dp
    val dashboardGap = 12.dp
    val dashboardMapHeight = 236.dp
    val prepareMapHeight = 260.dp
    const val destinationPreviewZoom = 13.0
    val metricTileHeight = 92.dp
    val listRowMinHeight = 64.dp
    val chipHeight = 48.dp
    val chipHorizontalPadding = 16.dp
    val segmentedHeight = 48.dp
    val noticeIconSize = 20.dp
    val emptyStateIconSize = 56.dp
    val minTouchTarget = 48.dp
    val panelPadding = 20.dp
    val homeDockInset = 12.dp
    val homeDockHeight = 56.dp
    val voiceHaloSize = 144.dp
    val voiceHaloCore = 40.dp
    val themeSwatchSize = 16.dp
    const val voiceHaloDots = 72
    const val voiceHaloInnerRadius = .73f
    const val voiceHaloMiddleRadius = .84f
    const val voiceHaloOuterRadius = .95f
    const val selectedSurfaceAlpha = .72f
    const val chipUnselectedAlpha = .52f
    const val pageGlowAlpha = .30f
    const val pressScale = .98f
    const val secondaryButtonAlpha = .72f
    val primaryTop = Color(CopilotPalette.ActionTop)
    val primaryBottom = Color(CopilotPalette.ActionBottom)
    val destructiveTop = Color(0xFF81394F)
    val destructiveBottom = Color(0xFF4E203A)

    @Composable fun primaryGradient(): List<Color> = LocalCopilotColorTheme.current.actionColors

    @Composable fun surface(strong: Boolean = false): Color {
        val dark = LocalGlassDark.current
        val alpha = if (dark) {
            if (strong) StormGlass.NightStrongAlpha else StormGlass.NightAlpha
        } else if (strong) StormGlass.DayStrongAlpha else StormGlass.DayAlpha
        return LocalCopilotColorTheme.current.tint(dark).copy(alpha = alpha)
    }

    const val heroGlowAlpha = .10f
    const val nightReflectionAlpha = .07f
    const val dayReflectionAlpha = .12f
    const val nightLowerReflectionAlpha = .025f
    const val reflectionFalloff = .30f
    const val iconTintAlpha = .18f

    @Composable fun outline(): Color = if (LocalGlassDark.current)
        accent().copy(alpha = .24f) else Color.White.copy(alpha = .62f)

    @Composable fun rim(): Brush = Brush.linearGradient(if (LocalGlassDark.current) listOf(
        accent().copy(alpha = .28f), Color.White.copy(alpha = .055f),
        accent().copy(alpha = .14f)
    ) else listOf(Color.White.copy(alpha = .85f), Color.White.copy(alpha = .22f),
        accent().copy(alpha = .18f)))

    @Composable fun iconTint(): Color = MaterialTheme.colorScheme.primary.copy(alpha = iconTintAlpha)

    @Composable fun accent(): Color = MaterialTheme.colorScheme.tertiary
}

enum class GlassMode { FULL, LITE }
internal data class GlassBackdrop(val bitmap: androidx.compose.ui.graphics.ImageBitmap, val size: IntSize, val origin: Offset)
internal val LocalGlassBackdrop = staticCompositionLocalOf<GlassBackdrop?> { null }

/** Draws only APP-owned artwork. The small copy is created once per size/theme. */
@Composable
fun CopilotBackdrop(modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    val dark = LocalGlassDark.current
    val theme = LocalCopilotColorTheme.current
    val travel = LocalCockpitTravel.current
    var sceneSize by remember { mutableStateOf(IntSize.Zero) }
    var sceneOrigin by remember { mutableStateOf(Offset.Zero) }
    val sharp = remember(sceneSize, dark, travel, theme) {
        if (travel || sceneSize.width == 0 || sceneSize.height == 0) null else {
            val bitmap = Bitmap.createBitmap(sceneSize.width, sceneSize.height, Bitmap.Config.ARGB_8888)
            paintScene(AndroidCanvas(bitmap), bitmap.width.toFloat(), bitmap.height.toFloat(), dark, theme)
            bitmap.asImageBitmap()
        }
    }
    val small = remember(sceneSize, dark, travel, theme) {
        if (travel || sceneSize.width == 0 || sceneSize.height == 0) null else {
            val bitmap = Bitmap.createBitmap((sceneSize.width / 8).coerceAtLeast(1),
                (sceneSize.height / 8).coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            paintScene(AndroidCanvas(bitmap), bitmap.width.toFloat(), bitmap.height.toFloat(), dark, theme)
            bitmap.asImageBitmap()
        }
    }
    Box(modifier.fillMaxSize().onSizeChanged { sceneSize = it }
        .onGloballyPositioned { sceneOrigin = it.positionInWindow() }) {
        Canvas(Modifier.fillMaxSize()) {
            if (sharp != null) drawImage(sharp)
            else drawRect(theme.backdrop(dark))
        }
        CompositionLocalProvider(LocalGlassBackdrop provides small?.let { GlassBackdrop(it, sceneSize, sceneOrigin) }) {
            content()
        }
    }
}

private fun paintScene(canvas: AndroidCanvas, w: Float, h: Float, dark: Boolean, theme: CopilotColorTheme) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    canvas.drawColor(theme.backdrop(dark).toArgb())
    val colors = theme.glows(dark)
    val glows = listOf(
        Triple(Offset(w * .82f, h * .12f), w * 1.22f, colors[0]),
        Triple(Offset(w * -.20f, h * .48f), w * .96f, colors[1]),
        Triple(Offset(w * .92f, h * .97f), w * 1.14f, colors[2])
    )
    glows.forEach { (center, radius, color) ->
        p.shader = AndroidRadialGradient(center.x, center.y, radius,
            intArrayOf(color.copy(alpha = StormGlass.GlowAlpha).toArgb(),
                color.copy(alpha = 0f).toArgb()), null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, p)
    }
    // A quiet vertical light falloff gives the scene depth without a decorative shape.
    p.shader = AndroidLinearGradient(0f, 0f, 0f, h, intArrayOf(
        Color.Transparent.toArgb(), (if (dark) theme.backdrop(true).copy(alpha = .36f)
            else Color.White.copy(alpha = .16f)).toArgb(), Color.Transparent.toArgb()
    ), floatArrayOf(0f, .64f, 1f), Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w, h, p)
    p.shader = null
}

/** Draws the corresponding part of the shared blurred background. LITE omits it. */
@Composable
fun GlassPanel(modifier: Modifier = Modifier, strong: Boolean = false,
    shape: Shape = MaterialTheme.shapes.medium, onClick: (() -> Unit)? = null,
    mode: GlassMode = GlassMode.FULL, content: @Composable () -> Unit) {
    val dark = LocalGlassDark.current
    val travel = LocalCockpitTravel.current
    val backdrop = LocalGlassBackdrop.current
    val rim = Glass.rim()
    val tint = Glass.surface(strong)
    val accent = Glass.accent()
    var panelPosition by remember { mutableStateOf(Offset.Zero) }
    val decorated = modifier
        .onGloballyPositioned { panelPosition = it.positionInWindow() }
        .clip(shape)
        .drawWithContent {
            if (!travel && mode == GlassMode.FULL && backdrop != null && backdrop.size.width > 0 && backdrop.size.height > 0) {
                val relative = panelPosition - backdrop.origin
                val sourceX = (relative.x / backdrop.size.width * backdrop.bitmap.width).roundToInt().coerceIn(0, backdrop.bitmap.width - 1)
                val sourceY = (relative.y / backdrop.size.height * backdrop.bitmap.height).roundToInt().coerceIn(0, backdrop.bitmap.height - 1)
                val sourceW = (size.width / backdrop.size.width * backdrop.bitmap.width).roundToInt().coerceIn(1, backdrop.bitmap.width - sourceX)
                val sourceH = (size.height / backdrop.size.height * backdrop.bitmap.height).roundToInt().coerceIn(1, backdrop.bitmap.height - sourceY)
                drawImage(backdrop.bitmap, srcOffset = IntOffset(sourceX, sourceY), srcSize = IntSize(sourceW, sourceH),
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Medium)
            }
            drawRect(tint)
            if (strong && !travel) {
                val anchor = Offset(size.width * .84f, size.height * .12f)
                drawRect(Brush.radialGradient(
                    listOf(accent.copy(alpha = Glass.heroGlowAlpha), Color.Transparent),
                    center = anchor, radius = size.width.coerceAtLeast(1f)))
            }
            // Edge light, rather than a white oval reflected across the labels.
            drawRect(Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (dark) Glass.nightReflectionAlpha else Glass.dayReflectionAlpha),
                Glass.reflectionFalloff to Color.Transparent,
                1f to accent.copy(alpha = Glass.nightLowerReflectionAlpha)))
            drawContent()
        }
        .border(BorderStroke(Glass.rimWidth, rim), shape)
        .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(decorated) { content() }
    }
}

@Composable
fun glassTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    cursorColor = MaterialTheme.colorScheme.primary,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent
)
