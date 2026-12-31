package com.gust4av033.appcopilotomoto.presentation

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.gust4av033.appcopilotomoto.presentation.components.GlassIconButton
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.components.HomeShortcutBar
import com.gust4av033.appcopilotomoto.presentation.components.PageIndicator
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel
import com.gust4av033.appcopilotomoto.presentation.theme.GlassMode
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.TripCallPhase
import com.gust4av033.appcopilotomoto.MinimalIntentRouter
import com.gust4av033.appcopilotomoto.presentation.screens.BasicDiagnosticsScreen
import com.gust4av033.appcopilotomoto.presentation.screens.CommandsScreen
import com.gust4av033.appcopilotomoto.presentation.screens.HomeScreen
import com.gust4av033.appcopilotomoto.presentation.screens.MotorcycleScreen
import com.gust4av033.appcopilotomoto.presentation.screens.PrepareTripScreen
import com.gust4av033.appcopilotomoto.presentation.screens.SettingsScreen
import com.gust4av033.appcopilotomoto.presentation.screens.TestsScreen
import com.gust4av033.appcopilotomoto.presentation.screens.TripScreen
import com.gust4av033.appcopilotomoto.presentation.screens.WeatherScreen
import com.gust4av033.appcopilotomoto.presentation.theme.CopilotTheme
import com.gust4av033.appcopilotomoto.presentation.theme.CopilotBackdrop
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.LocalCockpitTravel

@Composable
fun CopilotApp(
    state: CopilotUiState,
    selectedScreen: CopilotScreen,
    onScreenChange: (CopilotScreen) -> Unit,
    actions: CopilotActions,
    initialSettingsSection: SettingsSection = SettingsSection.OVERVIEW,
    modalContent: @Composable ((CopilotScreen) -> Unit) -> Unit = {}
) {
    val visibleScreen = selectedScreen.visibleFor(state)
    // Las rutas secundarias conservan su origen; navegar no toca el runtime.
    var settingsSectionName by rememberSaveable { mutableStateOf(initialSettingsSection.name) }
    val settingsSection = runCatching { SettingsSection.valueOf(settingsSectionName) }.getOrDefault(SettingsSection.OVERVIEW).visibleFor(state)
    val settingsDetail = visibleScreen == CopilotScreen.SETTINGS && settingsSection != SettingsSection.OVERVIEW
    var settingsParentName by rememberSaveable { mutableStateOf(SettingsSection.OVERVIEW.name) }
    var settingsGrandparentName by rememberSaveable { mutableStateOf(SettingsSection.OVERVIEW.name) }
    val settingsParent = runCatching { SettingsSection.valueOf(settingsParentName) }.getOrDefault(SettingsSection.OVERVIEW).visibleFor(state)
    val settingsBack: () -> Unit = {
        settingsSectionName = settingsParent.name
        settingsParentName = settingsGrandparentName
        settingsGrandparentName = SettingsSection.OVERVIEW.name
    }
    val openSettingsSection: (SettingsSection) -> Unit = { next ->
        settingsGrandparentName = if (settingsSection == SettingsSection.OVERVIEW) SettingsSection.OVERVIEW.name
            else settingsParentName
        settingsParentName = settingsSection.name
        settingsSectionName = next.visibleFor(state).name
    }
    var secondaryParentName by rememberSaveable { mutableStateOf(CopilotScreen.HOME.name) }
    val secondaryParent = runCatching { CopilotScreen.valueOf(secondaryParentName) }.getOrDefault(CopilotScreen.HOME)
    val navigate: (CopilotScreen) -> Unit = { screen ->
        if (!screen.inMainNavigation && visibleScreen.inMainNavigation) {
            secondaryParentName = visibleScreen.name
        }
        // Acceder desde una pestaña principal abre la lista; volver desde Pruebas conserva su origen.
        if (screen == CopilotScreen.SETTINGS && visibleScreen.inMainNavigation) {
            settingsSectionName = SettingsSection.OVERVIEW.name
            settingsParentName = SettingsSection.OVERVIEW.name
            settingsGrandparentName = SettingsSection.OVERVIEW.name
        }
        onScreenChange(screen.visibleFor(state))
    }
    val navigateBack: () -> Unit = {
        if (settingsDetail) settingsBack()
        else navigate(if (!visibleScreen.inMainNavigation) secondaryParent else CopilotScreen.HOME)
    }
    val mainSelection = if (!visibleScreen.inMainNavigation) secondaryParent else visibleScreen
    if (!LocalInspectionMode.current) {
        BackHandler(enabled = visibleScreen != CopilotScreen.HOME, onBack = navigateBack)
    }
    CopilotTheme(colorTheme = state.colorTheme) {
        if (state.developerConfirmationRequested) AlertDialog(
            onDismissRequest = actions.onCancelDeveloper,
            title = { Text(stringResource(R.string.settings_developer_confirm_title)) },
            text = { Text(stringResource(if (state.developerAccess.debugBuild) R.string.settings_developer_debug else R.string.settings_developer_read_only)) },
            confirmButton = { TextButton(onClick = actions.onConfirmDeveloper, enabled = !state.busy) { Text(stringResource(R.string.settings_developer_confirm)) } },
            dismissButton = { TextButton(onClick = actions.onCancelDeveloper) { Text(stringResource(R.string.settings_developer_cancel)) } }
        )
        if (state.firstRunGuideVisible) FirstRunGuide(state, actions.onFinishFirstRunGuide)
        CompositionLocalProvider(LocalCockpitTravel provides state.tripActive) {
        modalContent(navigate)
        CopilotBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = {
                if (settingsDetail) GlassPanel(modifier = Modifier.fillMaxWidth(), mode = GlassMode.LITE,
                    shape = RoundedCornerShape(bottomStart = Glass.cardRadius, bottomEnd = Glass.cardRadius)) {
                    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val label = stringResource(R.string.back_to_screen, stringResource(settingsParent.titleRes))
                        GlassIconButton(R.drawable.ic_arrow_back, label, onClick = settingsBack)
                        Text(label, style = MaterialTheme.typography.titleSmall)
                    }
                }
            },
            bottomBar = {
                if (visibleScreen != CopilotScreen.MAP) Column {
                    if (state.tripActive && visibleScreen != CopilotScreen.TRIP && visibleScreen != CopilotScreen.MAP) {
                        Surface(color = Glass.surface(strong = true),
                            contentColor = MaterialTheme.colorScheme.onSurface) {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(stringResource(when (state.callPhase) {
                                    TripCallPhase.CALL -> R.string.session_call
                                    TripCallPhase.RECOVERING -> R.string.session_call_recovering
                                    TripCallPhase.NONE -> R.string.trip_active
                                }), modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelLarge)
                                TextButton(onClick = { navigate(CopilotScreen.TRIP) }) {
                                    Text(stringResource(R.string.home_open_trip))
                                }
                            }
                        }
                    }
                    if (visibleScreen == CopilotScreen.HOME) HomeShortcutBar(navigate)
                    else GlassPanel(modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth(), mode = GlassMode.LITE,
                        shape = MaterialTheme.shapes.large) {
                    val density = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(density.density,
                        density.fontScale.coerceAtMost(1.3f))) {
                    NavigationBar(containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurface) {
                        CopilotScreen.entries.filter { it.inMainNavigation }.forEach { screen ->
                            NavigationBarItem(
                                selected = mainSelection == screen,
                                onClick = { navigate(screen) },
                                modifier = Modifier.testTag("nav_${screen.name.lowercase()}"),
                                icon = { Icon(painterResource(screen.iconRes), contentDescription = null, modifier = Modifier.size(24.dp)) },
                                label = { Text(stringResource(if (screen == CopilotScreen.MOTORCYCLE)
                                    R.string.nav_moto_short else screen.titleRes),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                        }
                    }
                    }
                    }
                }
            }
        ) { padding ->
            val screenState = rememberSaveableStateHolder()
            screenState.SaveableStateProvider(if (visibleScreen == CopilotScreen.SETTINGS)
                "${visibleScreen.name}/${settingsSection.name}" else visibleScreen.name) {
                if (visibleScreen == CopilotScreen.MAP) {
                    com.gust4av033.appcopilotomoto.presentation.screens.RideMapScreen(state, actions, navigate, Modifier.fillMaxSize().padding(padding))
                    return@SaveableStateProvider
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding).wrapContentSize(Alignment.TopCenter)
                        .widthIn(max = Glass.contentMaxWidth).fillMaxWidth().testTag("settings_content"),
                    contentPadding = PaddingValues(horizontal = Glass.screenPadding, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item(key = "header") {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!visibleScreen.inMainNavigation) {
                                val label = stringResource(R.string.back_to_screen, stringResource(
                                    if (secondaryParent == CopilotScreen.SETTINGS && settingsSection != SettingsSection.OVERVIEW)
                                        settingsSection.titleRes else secondaryParent.titleRes))
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassIconButton(R.drawable.ic_arrow_back, label, onClick = navigateBack)
                                    Text(label, style = MaterialTheme.typography.titleSmall)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (visibleScreen == CopilotScreen.HOME) Text(stringResource(R.string.ui_brand),
                                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(stringResource(if (settingsDetail) settingsSection.titleRes else visibleScreen.titleRes),
                                        style = MaterialTheme.typography.headlineLarge,
                                        modifier = Modifier.semantics { heading() })
                                }
                                if (visibleScreen == CopilotScreen.HOME) {
                                    Image(painterResource(R.drawable.ic_ignitor_vector), null, Modifier.size(32.dp))
                                } else {
                                    Icon(painterResource(visibleScreen.iconRes), contentDescription = null,
                                        modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(stringResource(if (settingsDetail) settingsSection.hintRes else when (visibleScreen) {
                                CopilotScreen.MAP -> R.string.nav_map
                                CopilotScreen.HOME -> R.string.home_subtitle
                                CopilotScreen.MOTORCYCLE -> R.string.motorcycle_subtitle
                                CopilotScreen.TRIP -> R.string.trip_subtitle
                                CopilotScreen.SETTINGS -> R.string.settings_subtitle
                                CopilotScreen.WEATHER -> R.string.weather_screen_subtitle
                                CopilotScreen.PREPARE_TRIP -> R.string.prepare_trip_subtitle
                                CopilotScreen.COMMANDS -> R.string.commands_subtitle
                                CopilotScreen.DIAGNOSTICS -> R.string.settings_basic_help_hint
                                CopilotScreen.TESTS -> R.string.tests_subtitle
                            }), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                        when (visibleScreen) {
                            CopilotScreen.MAP -> Unit // The map uses the full viewport above.
                            CopilotScreen.HOME -> item(key = "home_dashboard") {
                                HomeScreen(state, actions, navigate)
                            }
                            CopilotScreen.TRIP -> TripScreen(state, actions,
                                onOpenCommands = { navigate(CopilotScreen.COMMANDS) },
                                onOpenTests = { navigate(CopilotScreen.TESTS) },
                                onViewMap = { navigate(CopilotScreen.MAP) })
                            CopilotScreen.COMMANDS -> CommandsScreen(state, actions)
                            CopilotScreen.WEATHER -> WeatherScreen(state, actions)
                            CopilotScreen.PREPARE_TRIP -> PrepareTripScreen(state, actions) { navigate(it) }
                            CopilotScreen.DIAGNOSTICS -> BasicDiagnosticsScreen(state, actions)
                            CopilotScreen.TESTS -> TestsScreen(state, actions)
                            CopilotScreen.MOTORCYCLE -> MotorcycleScreen(state, actions)
                            CopilotScreen.SETTINGS -> SettingsScreen(state, actions,
                                section = settingsSection,
                                onOpenSection = openSettingsSection,
                                onOpenCommands = { navigate(CopilotScreen.COMMANDS) },
                                onOpenTests = { navigate(CopilotScreen.TESTS) })
                        }
                    if (state.developerEnabled) item(key = "version") {
                        Text(stringResource(R.string.settings_installed_version, state.installedVersion),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        }
        }
    }
}

@Composable
private fun FirstRunGuide(state: CopilotUiState, onFinish: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val input = state.inputs.firstOrNull { it.id == state.inputId }?.let { stringResource(it.titleRes) }
        ?: stringResource(R.string.first_run_unknown_mode)
    val activation = stringResource(if (state.manualActivationOnly)
        R.string.first_run_activation_manual else R.string.first_run_activation_selected)
    val audio = stringResource(when {
        !state.audioDevices.supported -> R.string.first_run_audio_unsupported
        state.audioDevices.permissionGranted -> R.string.first_run_audio_ready
        else -> R.string.first_run_audio_missing
    })
    val map = stringResource(if (state.mapOnlineEnabled) R.string.first_run_enabled else R.string.first_run_disabled)
    val gps = stringResource(if (state.tripLocationEnabled) R.string.first_run_enabled else R.string.first_run_disabled)
    val title = stringResource(when (page) {
        0 -> R.string.first_run_map_title
        1 -> R.string.first_run_activation_title
        2 -> R.string.first_run_audio_title
        else -> R.string.first_run_privacy_title
    })
    val detail = when (page) {
        0 -> stringResource(R.string.first_run_map_body)
        1 -> stringResource(R.string.first_run_activation_body, input, activation)
        2 -> stringResource(R.string.first_run_audio_body, audio)
        else -> stringResource(R.string.first_run_privacy_body, map, gps)
    }
    AlertDialog(
        onDismissRequest = onFinish,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(Glass.mapDetailsGap)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (page > 0) GlassIconButton(R.drawable.ic_arrow_back,
                        stringResource(R.string.first_run_back), onClick = { page-- })
                    Text(stringResource(R.string.first_run_step_counter, page + 1, 4),
                        Modifier.weight(1f).padding(horizontal = Glass.mapStatusGap),
                        style = MaterialTheme.typography.labelLarge)
                    GlassIconButton(R.drawable.ic_overlay_close,
                        stringResource(R.string.first_run_close), onClick = onFinish)
                }
                Text(title, style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() })
                PageIndicator(page, 4)
            }
        },
        text = { Text(detail, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            ActionButton(stringResource(if (page == 3) R.string.first_run_done else R.string.first_run_next)) {
                if (page == 3) onFinish() else page++
            }
        }
    )
}

// Datos exclusivamente de preview: nunca se invocan servicios o proveedores de audio.
private val PreviewState = CopilotUiState(
    tripStatus = "Iniciá la sesión con el casco conectado.",
    lastCommandResult = "Todavía no se ha enviado una orden.",
    audioDiagnostic = "Actualizá los niveles antes y después de iniciar el viaje.",
    audioBefore = "Modo normal · música 10/15",
    audioDuring = "Modo comunicación · comunicación 8/15",
    audioAfter = "Modo normal · música 10/15",
    voiceMessage = "Listo para escuchar una orden corta.",
    probeMessage = "La prueba dura cinco segundos.",
    wakeMessage = "Detector detenido.",
    assistantMessage = "Elegí APP como asistente para probar el botón del casco.",
    callMessage = "Las llamadas necesitan permisos de teléfono y contactos."
)

private val PreviewDevices = AudioDevicesUi(
    supported = true, permissionGranted = true,
    headsets = listOf(AudioDeviceUi(11, "Y12 Pro · SCO clásico · ID 11"),
        AudioDeviceUi(22, "Skullcandy · SCO clásico · ID 22")),
    selectedId = 11, selectedLabel = "Y12 Pro · SCO clásico · ID 11",
    musicOutput = "Y12 Pro · A2DP · ID 12",
    musicVolume = "7/15", communicationVolume = "10/15"
)

@Preview(name = "Dispositivos: dos cascos", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Preview(name = "Dispositivos: texto grande", showBackground = true, widthDp = 360, heightDp = 800, locale = "es", fontScale = 1.5f)
@Composable
private fun DevicesPreview() { DeviceCardPreview(PreviewDevices) }

@Preview(name = "Dispositivos: sesión activa", showBackground = true, widthDp = 360, heightDp = 800, locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ActiveDevicesPreview() {
    DeviceCardPreview(PreviewDevices.copy(communicationRoute = "Y12 Pro · SCO clásico · ID 11"), active = true)
}

@Preview(name = "Dispositivos: casco desconectado", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Composable
private fun MissingDevicesPreview() {
    DeviceCardPreview(PreviewDevices.copy(selectionMissing = true,
        headsets = PreviewDevices.headsets.filter { it.id == 22 }))
}

@Composable
private fun DeviceCardPreview(devices: AudioDevicesUi, active: Boolean = false) {
    CopilotTheme {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            com.gust4av033.appcopilotomoto.presentation.components.AudioDevicesCard(
                PreviewState.copy(tripActive = active, audioDevices = devices), CopilotActions()
            )
        }
    }
}

@Preview(name = "Inicio día", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Preview(name = "Inicio noche", showBackground = true, widthDp = 360, heightDp = 800, locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Inicio texto grande", showBackground = true, widthDp = 360, heightDp = 800, locale = "es", fontScale = 1.5f)
@Composable
private fun HomePreview() {
    CopilotApp(PreviewState, CopilotScreen.HOME, {}, CopilotActions())
}

@Preview(name = "Inicio sesión activa", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Composable
private fun ActiveHomePreview() {
    CopilotApp(PreviewState.copy(tripActive = true, tripStatus = "Esperando Alexa."), CopilotScreen.HOME, {}, CopilotActions())
}

@Preview(name = "Viaje día", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Preview(name = "Viaje noche", showBackground = true, widthDp = 360, heightDp = 800, locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Viaje texto grande", showBackground = true, widthDp = 360, heightDp = 800, locale = "es", fontScale = 1.5f)
@Composable
private fun TripPreview() {
    CopilotApp(PreviewState, CopilotScreen.TRIP, {}, CopilotActions())
}

@Preview(name = "Viaje activo", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Composable
private fun ActiveTripPreview() {
    CopilotApp(
        PreviewState.copy(tripActive = true, tripStatus = "Esperando Alexa.", metrics = TripMetricsUi(4, 1, 5, 5, 0)),
        CopilotScreen.TRIP, {}, CopilotActions()
    )
}

@Preview(name = "Pruebas", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Composable
private fun TestsPreview() {
    CopilotApp(PreviewState, CopilotScreen.TESTS, {}, CopilotActions())
}

@Preview(name = "Ajustes", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Preview(name = "Ajustes texto grande", showBackground = true, widthDp = 360, heightDp = 800, locale = "es", fontScale = 1.5f)
@Composable
private fun SettingsPreview() {
    CopilotApp(PreviewState, CopilotScreen.SETTINGS, {}, CopilotActions())
}

@Preview(name = "Botón: Inicio", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Composable
private fun ButtonHomePreview() {
    CopilotApp(PreviewState.copy(inputId = "BUTTON", audioDevices = PreviewDevices), CopilotScreen.HOME, {}, CopilotActions())
}

@Preview(name = "Botón: Viaje noche", showBackground = true, widthDp = 360, heightDp = 800,
    locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Botón: Viaje texto grande", showBackground = true, widthDp = 360, heightDp = 800,
    locale = "es", fontScale = 1.5f)
@Composable
private fun ButtonTripPreview() {
    CopilotApp(PreviewState.copy(inputId = "BUTTON", tripActive = true, commandReady = true,
        tripStatus = "Esperando el botón del casco. Música por la salida normal; micrófono cerrado.",
        audioDevices = PreviewDevices), CopilotScreen.TRIP, {}, CopilotActions())
}

@Preview(name = "Restaurando audio", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Composable
private fun RestoringPreview() {
    CopilotApp(PreviewState.copy(inputId = "BUTTON", restoringAudio = true,
        tripStatus = "Restaurando música…", audioDevices = PreviewDevices), CopilotScreen.HOME, {}, CopilotActions())
}

@Preview(name = "Botón: Ajustes", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Composable
private fun ButtonSettingsPreview() {
    CopilotApp(PreviewState.copy(inputId = "BUTTON", audioDevices = PreviewDevices), CopilotScreen.SETTINGS, {}, CopilotActions())
}

@Preview(name = "Fase 1: aplicación preparada", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Preview(name = "Fase 1: aplicación texto grande", showBackground = true, widthDp = 360, heightDp = 800,
    locale = "es", fontScale = 1.5f)
@Composable
private fun PreparedAppPreview() {
    CopilotApp(PreviewState.copy(inputId = "BUTTON", tripActive = true, commandReady = true,
        pendingAppName = "Spotify", pendingAppToken = "preview", lastTripCommand = MinimalIntentRouter.route("abre Spotify").toCommandUi(),
        lastCommandResult = "Encontré Spotify. Tocá la acción de la notificación para abrirla.",
        audioDevices = PreviewDevices), CopilotScreen.TRIP, {}, CopilotActions())
}


@Preview(name = "Comandos: aplicaciones", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Preview(name = "Comandos: texto grande", showBackground = true, widthDp = 360, heightDp = 800,
    locale = "es", fontScale = 1.5f)
@Composable
private fun CommandsPreview() {
    CopilotApp(PreviewState.copy(inputId = "BUTTON", appCatalogMessage = "3 accesos disponibles.",
        appCommands = listOf("abre Spotify", "abre Waze", "abre YouTube Music")),
        CopilotScreen.COMMANDS, {}, CopilotActions())
}

@Preview(name = "Viaje: llamada", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Composable
private fun CallPreview() {
    CopilotApp(PreviewState.copy(tripActive = true, inputId = "BUTTON", callPhase = TripCallPhase.CALL,
        tripStatus = "Viaje en espera durante la llamada."), CopilotScreen.TRIP, {}, CopilotActions())
}

@Preview(name = "Inicio: recuperar llamada", showBackground = true, widthDp = 360, heightDp = 800,
    locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CallRecoveryPreview() {
    CopilotApp(PreviewState.copy(tripActive = true, inputId = "BUTTON", callPhase = TripCallPhase.RECOVERING,
        tripStatus = "Llamada terminada; recuperando modo viaje…"), CopilotScreen.HOME, {}, CopilotActions())
}

@Preview(name = "Burbuja: permiso pendiente", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Preview(name = "Burbuja: texto grande", showBackground = true, widthDp = 360, heightDp = 800, locale = "es", fontScale = 1.5f)
@Composable
private fun OverlaySettingsPreview() {
    CopilotApp(PreviewState.copy(overlayEnabled = true), CopilotScreen.SETTINGS, {}, CopilotActions(), SettingsSection.APPEARANCE)
}

@Preview(name = "Cambio de modo: controles bloqueados", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Composable
private fun SwitchingModePreview() {
    CopilotApp(PreviewState.copy(tripActive = true, switchingMode = true, inputId = "BUTTON",
        overlayEnabled = true, overlayPermissionGranted = true,
        tripStatus = "Cambiando al modo 1; liberando audio…"), CopilotScreen.SETTINGS, {}, CopilotActions(), SettingsSection.ACTIVATION)
}

@Preview(name = "Borrador WhatsApp: revisar antes de abrir", showBackground = true, widthDp = 360, heightDp = 800, locale = "es", fontScale = 1.5f)
@Composable
private fun WhatsAppDraftPreview() {
    CopilotApp(PreviewState.copy(tripActive = true, commandReady = false,
        pendingAppName = "WhatsApp · borrador para Ana", pendingAppToken = "draft-preview",
        pendingDraftText = "Voy llegando. Te aviso cuando llegue.",
        tripStatus = "Confirmación: uno abre el borrador, dos lo descarta."),
        CopilotScreen.TRIP, {}, CopilotActions())
}

@Preview(name = "Continuo: activación manual", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Preview(name = "Continuo manual: texto grande", showBackground = true, widthDp = 360, heightDp = 800, locale = "es", fontScale = 1.5f)
@Composable
private fun ManualContinuousTripPreview() {
    CopilotApp(PreviewState.copy(inputId = "BLUETOOTH", manualActivationOnly = true,
        tripActive = true, commandReady = true, audioDevices = PreviewDevices,
        tripStatus = "Esperando activación manual; micrófono cerrado."),
        CopilotScreen.TRIP, {}, CopilotActions())
}

@Preview(name = "Prueba Y12: evento recibido", showBackground = true, widthDp = 360, heightDp = 800, locale = "es")
@Composable
private fun HeadsetButtonTestPreview() {
    CopilotApp(PreviewState.copy(buttonProbeActive = true,
        buttonProbeMessage = "Prueba activa; micrófono cerrado.",
        buttonProbeLog = listOf("3400 ms · MediaSession · KEYCODE_MEDIA_PLAY_PAUSE · DOWN · repeticiones=0")),
        CopilotScreen.TESTS, {}, CopilotActions())
}

@Preview(name = "Ajustes: lista ordenada", widthDp = 360, heightDp = 800, showBackground = true, locale = "es")
@Preview(name = "Ajustes: lista nocturna", widthDp = 360, heightDp = 800, showBackground = true, locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Ajustes: lista con texto grande", widthDp = 360, heightDp = 800, showBackground = true, locale = "es", fontScale = 1.5f)
@Composable
private fun SettingsMenuPreview() { CopilotApp(PreviewState, CopilotScreen.SETTINGS, {}, CopilotActions()) }

@Preview(name = "Ajustes: audio", widthDp = 360, heightDp = 800, showBackground = true, locale = "es")
@Composable
private fun SettingsAudioPreview() {
    CopilotApp(PreviewState.copy(audioDevices = PreviewDevices), CopilotScreen.SETTINGS, {}, CopilotActions(), SettingsSection.AUDIO)
}
