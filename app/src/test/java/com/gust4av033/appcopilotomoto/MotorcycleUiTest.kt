package com.gust4av033.appcopilotomoto

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.gust4av033.appcopilotomoto.presentation.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowDialog
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-night")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class MotorcycleUiTest {
    private val compose = createComposeRule()
    @get:Rule val host = org.junit.rules.TestRule { base, description ->
        object : org.junit.runners.model.Statement() {
            override fun evaluate() { assumeTrue(BuildConfig.DEBUG); compose.apply(base, description).evaluate() }
        }
    }
    private val saved = MotorcycleUiState(loaded = true,
        data = MotorcycleData(MotorcycleProfile("Moto de prueba", "Modelo de prueba", 12_000_000, null)))

    private fun reveal(text: String): SemanticsNodeInteraction {
        val node = compose.onNodeWithText(text)
        if (!node.isDisplayed()) {
            compose.onNodeWithTag("settings_content").performScrollToIndex(0)
            repeat(30) {
                if (!node.isDisplayed()) compose.onNodeWithTag("settings_content").performTouchInput {
                    swipeUp(startY = height * .8f, endY = height * .35f, durationMillis = 250)
                }
            }
        }
        node.assertIsDisplayed()
        return node
    }

    private fun revealModule(tag: String): SemanticsNodeInteraction {
        compose.onNodeWithTag("settings_content").performScrollToNode(hasTestTag(tag))
        return compose.onNodeWithTag(tag).assertIsDisplayed()
    }

    private fun sheetRoot(): SemanticsNodeInteraction =
        compose.onAllNodesWithTag("moto_sheet_content").onLast()

    /** The editor and module sheets scroll as a single column; scroll the requested control into view. */
    private fun sheetNode(text: String): SemanticsNodeInteraction {
        sheetRoot().performScrollToNode(hasText(text))
        return compose.onAllNodesWithText(text).onLast().assertIsDisplayed()
    }

    private fun sheetScroll(matcher: SemanticsMatcher) {
        sheetRoot().performScrollToNode(matcher)
    }

    /** Close the topmost sheet, scrolling its header back into view first. */
    private fun closeSheet() {
        val close = hasContentDescription("Cerrar y volver a Mi Moto")
        sheetRoot().performScrollToNode(close)
        compose.onAllNodes(close).onLast().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("moto_sheet_content").fetchSemanticsNodes().isEmpty() }
    }

    private fun catalogNode(text: String): SemanticsNodeInteraction {
        compose.onNodeWithTag("moto_catalog_content").performScrollToNode(hasText(text))
        return compose.onNodeWithText(text).assertIsDisplayed()
    }

    @Test fun editingProfileEmitsValidatedDraftWithoutStartingAnyAudio() {
        var draft: MotorcycleDraft? = null
        var audio = 0
        compose.setContent {
            CopilotApp(CopilotUiState(motorcycle = saved), CopilotScreen.MOTORCYCLE, {},
                CopilotActions(onSaveMotorcycle = { draft = it }, onToggleTrip = { audio++ },
                    onToggleWake = { audio++ }, onToggleListening = { audio++ }, onManualTripCommand = { audio++ }))
        }
        reveal("Editar Mi Moto").performClick()
        sheetNode("Nombre de tu moto").performTextReplacement("Tormenta")
        sheetNode("Kilometraje del tablero en km (opcional)").performTextReplacement("12450,5")
        sheetNode("Guardar Mi Moto").performClick()
        assertEquals(MotorcycleDraft("Tormenta", "Modelo de prueba", "12450,5", targetId = saved.data.profile!!.id), draft)
        assertEquals(0, audio)
    }

    @Test fun fuelRegistrationIsAvailableAtRestAndLockedDuringTravel() {
        val ui = mutableStateOf(CopilotUiState(motorcycle = saved))
        var draft: FuelDraft? = null
        compose.setContent {
            CopilotApp(ui.value, CopilotScreen.MOTORCYCLE, {}, CopilotActions(onSaveFuel = { draft = it }))
        }
        revealModule("moto_module_FUEL").performClick()
        sheetNode("Registrar recarga").performClick()
        sheetNode("Cantidad (L)").performTextReplacement("2.5")
        sheetNode("Total pagado (USD, opcional)").performTextReplacement("4.75")
        sheetNode("Guardar recarga").performClick()
        assertEquals("2.5", draft?.volume)
        assertEquals("4.75", draft?.paidUsd)
        assertEquals(saved.data.profile!!.id, draft?.motorcycleId)
        compose.runOnIdle { ui.value = ui.value.copy(tripActive = true) }
        sheetNode("Guardar recarga").assertIsNotEnabled()
    }

    @Test fun logbookAddsManualEntryAndStatisticsCombineSourcesWithoutDoubleCounting() {
        val data = saved.data.copy(
            fuel = MotorcycleFuelData(records = listOf(FuelRecord(1L, java.time.LocalDate.of(2026, 12, 10),
                12_000_000L, 2500L, 500L, true))),
            maintenance = listOf(MaintenanceRecord("m1", "Aceite", java.time.LocalDate.of(2026, 12, 5),
                12_000_000L, "", null, null, partsCents = 1000L))
        )
        val ui = mutableStateOf(CopilotUiState(motorcycle = saved.copy(loaded = true, data = data)))
        var draft: LogEntryDraft? = null
        compose.setContent {
            CopilotApp(ui.value, CopilotScreen.MOTORCYCLE, {}, CopilotActions(onSaveLogEntry = { draft = it }))
        }
        revealModule("moto_module_LOG").performClick()
        sheetNode("Agregar anotación manual").performClick()
        sheetNode("Título (por ejemplo, seguro anual)").performTextReplacement("Seguro")
        sheetNode("Costo (USD, opcional)").performTextReplacement("30")
        sheetNode("Guardar anotación").performClick()
        assertEquals("Seguro", draft?.title)
        assertEquals(LogCategory.OTHER, draft?.category)
        assertEquals(saved.data.profile!!.id, draft?.motorcycleId)
        compose.runOnIdle { ui.value = ui.value.copy(tripActive = true) }
        sheetNode("Guardar anotación").assertIsNotEnabled()
        compose.runOnIdle { ui.value = ui.value.copy(tripActive = false) }
        closeSheet()
        revealModule("moto_module_STATISTICS").performClick()
        sheetNode("Gastos registrados")
        sheetNode("Total histórico registrado")
        compose.onAllNodesWithText("\$15.00").onFirst().assertIsDisplayed()
        sheetNode("Gastos por categoría")
        sheetNode("\$5.00")
        sheetNode("\$10.00")
    }

    @Test fun mileageRequiresExplicitConfirmationAndLocksDuringTravel() {
        val reading = OdometerReading(1L, 1000L, null, 12_000_000L, OdometerSource.MANUAL)
        val trip = StoredTrip("trip-a", 2000L, 1234.0, 60_000L, 20, false, saved.data.profile!!.id)
        val ui = mutableStateOf(CopilotUiState(motorcycle = saved.copy(
            data = saved.data.copy(odometerReadings = listOf(reading)), associatedTrips = listOf(trip))))
        var confirmed: Triple<Long, String, Long>? = null
        compose.setContent {
            CopilotApp(ui.value, CopilotScreen.MOTORCYCLE, {}, CopilotActions(
                onApplyMotorcycleTrip = { id, tripId, base -> confirmed = Triple(id, tripId, base) }))
        }
        revealModule("moto_module_MILEAGE").performClick()
        sheetNode("Revisar suma al kilometraje").performClick()
        assertNull(confirmed)
        compose.onNodeWithText("Confirmar suma").assertIsDisplayed().performClick()
        assertEquals(Triple(requireNotNull(saved.data.profile).id, "trip-a", 12_000_000L), confirmed)
        compose.runOnIdle { ui.value = ui.value.copy(tripActive = true) }
        sheetNode("Revisar suma al kilometraje").assertIsNotEnabled()
        sheetNode("Actualizar tablero").assertIsNotEnabled()
    }

    @Test fun activeTripLocksEditingButAllowsReadingAndGoingBack() {
        var back: CopilotScreen? = null
        compose.setContent {
            CopilotApp(CopilotUiState(motorcycle = saved, tripActive = true), CopilotScreen.MOTORCYCLE,
                { back = it }, CopilotActions())
        }
        reveal("Editar Mi Moto").assertIsNotEnabled()
        revealModule("moto_module_SPECS").performClick()
        sheetNode("Capacidad del tanque (L)").assertIsDisplayed()
        compose.onNode(hasText("Capacidad del tanque (L)") and hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithContentDescription("Cerrar y volver a Mi Moto").performClick()
        compose.onNodeWithTag("settings_content").performScrollToIndex(0)
        compose.onNodeWithText("Inicio").performClick()
        assertEquals(CopilotScreen.HOME, back)
    }

    @Test fun aNewBikeIsChosenFromTheCatalogueAndSavedWithoutPhotoAccess() {
        var draft: MotorcycleDraft? = null
        compose.setContent {
            CopilotApp(CopilotUiState(motorcycle = MotorcycleUiState(loaded = true)), CopilotScreen.MOTORCYCLE, {},
                CopilotActions(onSaveMotorcycle = { draft = it }))
        }
        reveal("Elegir moto del catálogo").performClick()
        catalogNode("Buscar marca, modelo o cilindrada").performTextReplacement("Ignitor")
        catalogNode("Hero Ignitor 125").performClick()
        sheetNode("Nombre de tu moto").performTextReplacement("Ignitor azul")
        sheetNode("Guardar Mi Moto").performClick()
        assertEquals("hero_ignitor125", draft?.catalogId)
        assertEquals("Hero Ignitor 125", draft?.model)
        sheetNode("Elegir foto").assertIsNotEnabled()
    }

    @Test fun r3SearchInCatalogueSelectsItAndShowsItsOwnIllustration() {
        var draft: MotorcycleDraft? = null
        compose.setContent {
            CopilotApp(CopilotUiState(motorcycle = MotorcycleUiState(loaded = true)), CopilotScreen.MOTORCYCLE, {},
                CopilotActions(onSaveMotorcycle = { draft = it }))
        }
        reveal("Elegir moto del catálogo").performClick()
        catalogNode("Buscar marca, modelo o cilindrada").performTextReplacement("R3")
        catalogNode("YZF-R3").performClick()
        // El borrador enseña el SVG propio; el fondo sin perfil guardado conserva su marcador genérico.
        compose.onNodeWithTag("motorcycle_art_yamaha_yzf_r3").assertExists()
        sheetNode("Guardar Mi Moto").performClick()
        assertEquals("yamaha_yzf_r3", draft?.catalogId)
        assertEquals("YZF-R3", draft?.model)
    }

    @Test fun catalogueClosesWithItsOwnButtonWithoutChangingTheBike() {
        compose.setContent {
            CopilotApp(CopilotUiState(motorcycle = MotorcycleUiState(loaded = true)), CopilotScreen.MOTORCYCLE, {},
                CopilotActions())
        }
        reveal("Elegir moto del catálogo").performClick()
        catalogNode("Buscar marca, modelo o cilindrada").assertIsDisplayed()
        compose.onNodeWithContentDescription("Cerrar catálogo").performClick()
        compose.onNodeWithText("Buscar marca, modelo o cilindrada").assertDoesNotExist()
        compose.onNodeWithText("Hero Ignitor 125").assertDoesNotExist()
        sheetNode("Guardar Mi Moto").assertIsNotEnabled()
    }

    @Test fun manualRecordAcceptsABikeMissingFromTheCatalogue() {
        var draft: MotorcycleDraft? = null
        compose.setContent {
            CopilotApp(CopilotUiState(motorcycle = MotorcycleUiState(loaded = true)), CopilotScreen.MOTORCYCLE, {},
                CopilotActions(onSaveMotorcycle = { draft = it }))
        }
        reveal("Elegir moto del catálogo").performClick()
        catalogNode("Mi moto no está en el catálogo").performClick()
        sheetNode("Nombre de tu moto").performTextReplacement("Mi moto de trabajo")
        sheetNode("Marca y modelo escritos manualmente").performTextReplacement("Marca X 150")
        sheetNode("Año, versión y datos personales").performClick()
        sheetNode("Año (opcional, 4 dígitos)").performTextReplacement("2023")
        sheetNode("Color real de tu moto (opcional)").performTextReplacement("Azul")
        sheetNode("Placa (opcional)").performTextReplacement("P123456")
        sheetNode("Guardar Mi Moto").performClick()
        assertNull(draft?.catalogId)
        assertEquals("Marca X 150", draft?.model)
        assertEquals("2023", draft?.year)
        assertEquals("P123456", draft?.plate)
    }

    @Test fun catalogueSpecificationsAreReadOnlyUntilExplicitEditAndEmitOnlyOverrides() {
        var draft: MotorcycleDraft? = null
        val selected = saved.copy(data = MotorcycleData(saved.data.profile!!.copy(catalogId = "hero_ignitor_125")))
        compose.setContent {
            CopilotApp(CopilotUiState(motorcycle = selected), CopilotScreen.MOTORCYCLE, {},
                CopilotActions(onSaveMotorcycle = { draft = it }))
        }
        reveal("Editar Mi Moto").performClick()
        sheetNode("Capacidad del tanque (L)").assertIsDisplayed()
        compose.onNodeWithText("10").assertExists()
        compose.onNode(hasText("Capacidad del tanque (L)") and hasSetTextAction()).assertDoesNotExist()
        sheetNode("Personalizar datos").performClick()
        val exactFuel = hasText("Valor exacto") and hasAnyAncestor(hasTestTag("moto_spec_FUEL"))
        sheetScroll(exactFuel)
        compose.onNode(exactFuel).performClick()
        val fuelField = hasText("Capacidad del tanque (L)") and hasSetTextAction()
        sheetScroll(fuelField)
        compose.onNode(fuelField).performTextReplacement("9.8")
        sheetNode("Guardar Mi Moto").performClick()
        assertEquals(mapOf("FUEL" to "9.8"), draft!!.specificationOverrides)
        assertEquals("10", MotorcycleCatalog.find("hero_ignitor_125")!!.specifications["FUEL"])
    }

    @Test fun loadFailureShowsRetryAndNeverAnEditableEmptyProfile() {
        var retries = 0
        compose.setContent {
            CopilotApp(CopilotUiState(motorcycle = MotorcycleUiState(error = true,
                messageRes = R.string.motorcycle_load_error)), CopilotScreen.MOTORCYCLE, {},
                CopilotActions(onRefreshMotorcycle = { retries++ }))
        }
        compose.onNodeWithText("Guardar Mi Moto").assertDoesNotExist()
        reveal("Volver a leer los datos").performClick()
        assertEquals(1, retries)
    }

    @Test fun maintenanceControlsSaveEditAndDeleteARealLocalRecord() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase("motorcycles.db")
        MotorcycleRepository(context).use { it.saveProfile(MotorcycleDraft("Moto", "", "12000")) }
        val ui = mutableStateOf(saved)
        fun reload() {
            val data = MotorcycleRepository(context).use { it.load() }
            ui.value = ui.value.copy(data = data, revision = ui.value.revision + 1)
        }
        reload()
        compose.setContent {
            CopilotApp(CopilotUiState(motorcycle = ui.value), CopilotScreen.MOTORCYCLE, {}, CopilotActions(
                onSaveMaintenance = { draft ->
                    MotorcycleRepository(context).use { it.saveMaintenance(draft) }; reload()
                },
                onDeleteMaintenance = { id ->
                    MotorcycleRepository(context).use { it.deleteMaintenance(id) }; reload()
                }
            ))
        }
        revealModule("moto_module_MAINTENANCE").performClick()
        sheetNode("Registrar mantenimiento").performClick()
        sheetNode("Trabajo realizado (por ejemplo, aceite)").performTextReplacement("Aceite de prueba")
        sheetNode("Guardar mantenimiento").performClick()
        sheetNode("Aceite de prueba").assertIsDisplayed()
        sheetNode("Editar registro").performClick()
        sheetNode("Trabajo realizado (por ejemplo, aceite)").performTextReplacement("Aceite y filtro")
        sheetNode("Guardar mantenimiento").performClick()
        MotorcycleRepository(context).use { assertEquals("Aceite y filtro", it.load().maintenance.single().title) }
        sheetNode("Eliminar registro").performClick()
        val confirmDialog = isDialog() and hasAnyDescendant(hasText("¿Eliminar", substring = true))
        compose.onNode(hasText("Eliminar registro") and hasClickAction() and hasAnyAncestor(confirmDialog)).performClick()
        MotorcycleRepository(context).use { assertTrue(it.load().maintenance.isEmpty()) }
    }

    @Test fun garageSelectionAndArchiveAreBlockedDuringTrip() {
        val first = saved.data.profile!!
        val other = MotorcycleProfile("Segunda moto", "YZF-R3", 1000L, null, id = 2L)
        var activations = 0
        compose.setContent {
            CopilotApp(CopilotUiState(tripActive = true, motorcycle = saved.copy(
                data = MotorcycleData(first, garage = listOf(first, other)))), CopilotScreen.MOTORCYCLE, {},
                CopilotActions(onActivateMotorcycle = { activations++ }, onArchiveMotorcycle = { activations++ }))
        }
        compose.onNodeWithTag("moto_module_GARAGE").assertIsDisplayed().performClick()
        sheetScroll(hasTestTag("moto_garage_add"))
        compose.onNodeWithTag("moto_garage_add").assertIsNotEnabled()
        sheetScroll(hasTestTag("moto_garage_activate_2"))
        compose.onNodeWithTag("moto_garage_activate_2").assertIsNotEnabled()
        sheetScroll(hasTestTag("moto_garage_archive_2"))
        compose.onNodeWithTag("moto_garage_archive_2").assertIsNotEnabled()
        assertEquals(0, activations)
    }

    @Test fun selectingAnotherGarageBikeUsesExplicitIdWithoutStartingAudio() {
        val first = saved.data.profile!!
        val other = MotorcycleProfile("Segunda moto", "YZF-R3", 1000L, null, id = 2L)
        val ui = mutableStateOf(saved.copy(data = MotorcycleData(first, garage = listOf(first, other))))
        var chosen: Long? = null
        var audio = 0
        compose.setContent {
            CopilotApp(CopilotUiState(motorcycle = ui.value), CopilotScreen.MOTORCYCLE, {},
                CopilotActions(onActivateMotorcycle = {
                    chosen = it
                    ui.value = ui.value.copy(data = ui.value.data.copy(profile = other), revision = 1)
                }, onToggleTrip = { audio++ }, onToggleListening = { audio++ }))
        }
        compose.onNodeWithTag("moto_module_GARAGE").assertIsDisplayed().performClick()
        sheetScroll(hasTestTag("moto_garage_activate_2"))
        compose.onNodeWithTag("moto_garage_activate_2").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("moto_sheet_content").fetchSemanticsNodes().isEmpty() }
        assertEquals(2L, chosen)
        assertEquals(0, audio)
        compose.onNodeWithText("YZF-R3").assertExists()
    }

    @Test fun addingGarageBikeDoesNotSeedFromExistingProfile() {
        var newDraft: MotorcycleDraft? = null
        compose.setContent {
            CopilotApp(CopilotUiState(motorcycle = saved), CopilotScreen.MOTORCYCLE, {},
                CopilotActions(onSaveMotorcycle = { newDraft = it }))
        }
        compose.onNodeWithTag("moto_module_GARAGE").assertIsDisplayed().performClick()
        sheetScroll(hasTestTag("moto_garage_add"))
        compose.onNodeWithTag("moto_garage_add").performClick()
        catalogNode("Buscar marca, modelo o cilindrada").performTextReplacement("R3")
        catalogNode("YZF-R3").performClick()
        sheetNode("Guardar Mi Moto").performClick()
        assertTrue(newDraft?.createNew == true)
        assertEquals("yamaha_yzf_r3", newDraft?.catalogId)
        assertNull(newDraft?.targetId)
        assertEquals("", newDraft?.odometerKm)
    }

    @Test fun obdConfigurationRequiresOptInDeclarationAndBondedAdapterWithoutTouchingAudio() {
        val ui = mutableStateOf(CopilotUiState(motorcycle = saved))
        val bikeId = saved.data.profile!!.id
        var settingsDraft: ObdSettingsDraft? = null
        var listCalls = 0
        var audio = 0
        compose.setContent {
            CopilotApp(ui.value, CopilotScreen.MOTORCYCLE, {}, CopilotActions(
                onSaveObdSettings = { settingsDraft = it },
                onListObdAdapters = {
                    listCalls++
                    ui.value = ui.value.copy(obd = ui.value.obd.copy(adapters = listOf(
                        ObdAdapterOption("ELM327", "00:11:22:33:44:55"))))
                },
                onToggleTrip = { audio++ }, onToggleListening = { audio++ }, onManualTripCommand = { audio++ }
            ))
        }
        revealModule("moto_module_OBD").performClick()
        sheetNode("Experimental · solo lectura")
        sheetNode("Validado con simulador de ELM327 en pruebas automáticas; la compatibilidad con adaptadores y motos reales está pendiente de prueba física.")
        // Con OBD desactivado se puede guardar la configuración vacía; activarlo exige declaración y adaptador.
        sheetNode("Guardar configuración OBD").assertIsEnabled()
        sheetNode("Desactivado").performClick()
        // Activado pero sin compatibilidad declarada ni adaptador: sigue sin poder guardarse.
        sheetNode("Guardar configuración OBD").assertIsNotEnabled()
        sheetNode("Declaro compatibilidad OBD-II").performClick()
        sheetNode("Guardar configuración OBD").assertIsNotEnabled()
        sheetNode("Ver adaptadores emparejados").performClick()
        assertEquals(1, listCalls)
        sheetNode("ELM327 (00:11:22:33:44:55)").performClick()
        sheetNode("Seleccionado: ELM327 (00:11:22:33:44:55)")
        sheetNode("Guardar configuración OBD").assertIsEnabled().performClick()
        assertEquals(ObdSettingsDraft(enabled = true, adapterAddress = "00:11:22:33:44:55",
            adapterName = "ELM327", connector = ObdConnector.OBD2_16_PIN, compatibilityDeclared = true,
            motorcycleId = bikeId), settingsDraft)
        sheetNode("Otro conector o propietario").performClick()
        sheetNode("Solo se intenta lectura con conector OBD-II estándar de 16 pines. Con otro conector APP no se conecta ni asume compatibilidad.")
        sheetNode("Conector seleccionado: Otro conector o propietario")
        sheetNode("Guardar configuración OBD").assertIsNotEnabled()
        compose.runOnIdle { ui.value = ui.value.copy(obd = ObdRuntimeUiState(adapterError = ObdFailure.PERMISSION_DENIED)) }
        sheetNode("Sin permiso de Bluetooth no se pueden listar ni conectar adaptadores.")
        assertEquals(0, audio)
    }

    @Test fun obdReadingLocksDuringTravelAndShowsSimulatedSnapshotHistoryAndErrors() {
        val bikeId = saved.data.profile!!.id
        val configured = ObdSettings(motorcycleId = bikeId, enabled = true,
            adapterAddress = "00:11:22:33:44:55", adapterName = "ELM327 v1.5",
            connector = ObdConnector.OBD2_16_PIN, compatibilityDeclared = true, updatedAtMs = 1L)
        val latest = ObdSnapshot(
            id = "sim-1", motorcycleId = bikeId, capturedAtMs = 1_700_000_000_000L,
            capturedAtElapsedMs = 5_000L, source = ObdSnapshotSource.SIMULATOR,
            adapterName = "Simulador", adapterAddress = "SIM", protocolCode = "6",
            supportedPids = listOf(0x04, 0x05, 0x0C),
            readings = listOf(ObdPidReading(0x05, 83.0, "7B"), ObdPidReading(0x0C, 1726.0, "1A F8")),
            adapterVoltage = 12.6,
            storedDtcs = ObdDtcReport(true, listOf("P0420")),
            pendingDtcs = ObdDtcReport(true, emptyList()),
            permanentDtcs = ObdDtcReport(false, emptyList())
        )
        val older = ObdSnapshot(
            id = "real-1", motorcycleId = bikeId, capturedAtMs = 1_600_000_000_000L,
            capturedAtElapsedMs = 1_000L, source = ObdSnapshotSource.BLUETOOTH_CLASSIC_SPP,
            adapterName = "ELM327 anterior", adapterAddress = "00:11:22:33:44:55", protocolCode = "3",
            supportedPids = listOf(0x0D), readings = listOf(ObdPidReading(0x0D, 50.0, "32")),
            adapterVoltage = 12.4, storedDtcs = ObdDtcReport(true, listOf("P0300")),
            pendingDtcs = ObdDtcReport(true, emptyList()),
            permanentDtcs = ObdDtcReport(true, emptyList())
        )
        val data = saved.data.copy(obdSettings = configured, obdSessions = listOf(latest, older))
        val ui = mutableStateOf(CopilotUiState(motorcycle = saved.copy(data = data), tripActive = true))
        var reads = 0
        var cancels = 0
        compose.setContent {
            CopilotApp(ui.value, CopilotScreen.MOTORCYCLE, {}, CopilotActions(
                onRunObdRead = { reads++ },
                onCancelObdRead = { cancels++ }
            ))
        }
        revealModule("moto_module_OBD").performClick()
        sheetNode("Diagnóstico pausado durante el viaje")
        sheetNode("No se conecta ni consulta la ECU mientras conduces ni durante una sesión de voz. Al terminar el viaje puedes volver a leer en reposo.")
        sheetNode("Conectar y leer").assertIsNotEnabled()
        sheetNode("Guardar configuración OBD").assertIsNotEnabled()
        // La instantánea de prueba se marca explícitamente como simulador y muestra fuente/unidades.
        sheetNode("Sesión de simulador (solo prueba; no corresponde a hardware real).")
        sheetNode("1726 rpm")
        sheetNode("Códigos DTC guardados (modo 03)")
        sheetNode("P0420")
        sheetNode("No disponible: la ECU no respondió a esta consulta.")
        sheetNode("PIDs anunciados sin dato en esta lectura")
        sheetNode("Carga del motor calculada (0x04)")

        compose.runOnIdle { ui.value = ui.value.copy(tripActive = false) }
        sheetNode("Conectar y leer").assertIsEnabled().performClick()
        assertEquals(1, reads)
        sheetNode("Historial local de lecturas")
        sheetNode("Ver detalle").performClick()
        sheetNode("Velocidad del vehículo")
        sheetNode("50 km/h")

        compose.runOnIdle { ui.value = ui.value.copy(obd = ObdRuntimeUiState(reading = true)) }
        sheetNode("Conectando y leyendo la ECU…")
        sheetNode("Conectar y leer").assertIsNotEnabled()
        sheetNode("Cancelar lectura").assertIsEnabled().performClick()
        assertEquals(1, cancels)

        compose.runOnIdle { ui.value = ui.value.copy(obd = ObdRuntimeUiState(error = ObdFailure.NO_OBD_RESPONSE)) }
        sheetNode("No se completó la lectura")
        sheetNode("La moto no respondió a OBD-II genérico. No se asume compatibilidad.")
        sheetNode("Reintentar lectura").assertIsEnabled()
    }

    @Test fun logbookFiltersAssociatedGpsTripsByInclusiveDateAndStatisticsShowGps() {
        val bike = saved.data.profile!!
        val trip = StoredTrip("mine", 1_700_000_000_000L, 2400.0, 90_000, 5, false, bike.id)
        val state = saved.copy(associatedTrips = listOf(trip))
        compose.setContent { CopilotApp(CopilotUiState(motorcycle = state), CopilotScreen.MOTORCYCLE, {}, CopilotActions()) }
        revealModule("moto_module_LOG").performClick()
        sheetNode("Fuente: historial GPS asociado a esta moto.")
        sheetNode("Desde (AAAA-MM-DD)").performTextReplacement(dateOf(trip.startedAtEpochMs).plusDays(1).toString())
        compose.onNodeWithText("Fuente: historial GPS asociado a esta moto.").assertDoesNotExist()
        sheetNode("Desde (AAAA-MM-DD)").performTextReplacement(dateOf(trip.startedAtEpochMs).toString())
        sheetNode("Fuente: historial GPS asociado a esta moto.")
        closeSheet()
        revealModule("moto_module_STATISTICS").performClick()
        sheetNode("Viajes GPS registrados: 1")
        sheetNode("Comparación de los últimos 6 meses")
    }

    private fun capture(theme: String, scale: Float) {
        RuntimeEnvironment.setQualifiers("w360dp-h800dp-${if (theme == "night") "night" else "notnight"}")
        RuntimeEnvironment.setFontScale(scale)
        var starts = 0
        val screen = mutableStateOf(CopilotScreen.MAP)
        val hero = saved.data.profile!!.copy(catalogId = "hero_ignitor_125")
        val r3 = MotorcycleProfile("Mi R3", "YZF-R3", 830_000L, null, catalogId = "yamaha_yzf_r3", id = 2L)
        val trip = StoredTrip("capture-gps", System.currentTimeMillis(), 2400.0, 90_000, 5, false, hero.id)
        val garageState = saved.copy(data = MotorcycleData(hero, garage = listOf(hero, r3)),
            associatedTrips = listOf(trip))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                CopilotApp(CopilotUiState(motorcycle = garageState), screen.value, { screen.value = it },
                    CopilotActions(onToggleTrip = { starts++ }, onManualTripCommand = { starts++ }))
            }
        }
        compose.onNodeWithTag("map_motorcycle").performClick()
        assertEquals(CopilotScreen.MOTORCYCLE, screen.value)
        assertEquals(0, starts)
        fun screenshot(suffix: String) {
            compose.runOnIdle {
                val dialog = ShadowDialog.getLatestDialog()
                val view = if (dialog?.isShowing == true) dialog.window!!.decorView
                    else (compose as AndroidComposeTestRule<*, *>).activity.window.decorView
                val image = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
                view.draw(android.graphics.Canvas(image))
                val path = File("build/reports/mi-moto/mi-moto-$theme-${if (scale == 2f) "200" else "100"}-$suffix.png")
                path.parentFile?.mkdirs()
                path.outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                assertTrue(path.length() > 1000)
            }
        }
        screenshot("top")
        revealModule("moto_module_GARAGE").performClick()
        sheetScroll(hasTestTag("moto_garage_add"))
        compose.onNodeWithTag("moto_garage_add").assertIsDisplayed()
        screenshot("garage")
        closeSheet()
        revealModule("moto_module_SPECS").performClick()
        sheetNode("Capacidad del tanque (L)").assertIsDisplayed()
        compose.onNode(hasText("Capacidad del tanque (L)") and hasSetTextAction()).assertDoesNotExist()
        screenshot("specs")
        closeSheet()
        reveal("Editar Mi Moto").performClick()
        sheetNode("Guardar Mi Moto")
        screenshot("profile")
        closeSheet()
        revealModule("moto_module_MAINTENANCE").performClick()
        sheetNode("Registrar mantenimiento")
        screenshot("maintenance")
        closeSheet()
        revealModule("moto_module_OBD").performClick()
        sheetNode("Experimental · solo lectura")
        screenshot("obd")
        closeSheet()
        revealModule("moto_module_LOG").performClick()
        sheetNode("Desde (AAAA-MM-DD)")
        screenshot("log")
        closeSheet()
        revealModule("moto_module_STATISTICS").performClick()
        sheetNode("Viajes y consumo registrados")
        screenshot("statistics")
    }
    @Test fun nightNormal() = capture("night", 1f)
    @Test fun dayNormal() = capture("day", 1f)
    @Test fun nightLarge() = capture("night", 2f)
    @Test fun dayLarge() = capture("day", 2f)
}
