package com.gust4av033.appcopilotomoto

import org.junit.Assert.*
import org.junit.Test

class MotorcycleObdTest {
    private val mac = "00:11:22:33:44:55"

    private fun configuredSettings(
        enabled: Boolean = true,
        connector: ObdConnector = ObdConnector.OBD2_16_PIN,
        declared: Boolean = true,
        address: String? = mac,
        name: String? = "ELM327 v1.5"
    ) = ObdSettings(
        motorcycleId = 7L,
        enabled = enabled,
        adapterAddress = address,
        adapterName = name,
        connector = connector,
        compatibilityDeclared = declared,
        updatedAtMs = 1_000L
    )

    private class FakeObdLink(private val responder: (String) -> String) : ObdLink {
        val commands = mutableListOf<String>()
        var connectedAddress: String? = null
        var connectTimeout: Long? = null
        var closed = false
        var failure: Throwable? = null

        override fun connect(adapterAddress: String, timeoutMs: Long) {
            failure?.let { throw it }
            connectedAddress = adapterAddress
            connectTimeout = timeoutMs
        }

        override fun send(command: String, timeoutMs: Long): String {
            commands.add(command)
            failure?.let { throw it }
            return responder(command)
        }

        override fun close() {
            closed = true
        }
    }

    private fun bitmap(pids: List<Int>): String {
        val data = IntArray(4)
        for (pid in pids) {
            require(pid in 1..32)
            val index = (pid - 1) / 8
            val bit = 7 - ((pid - 1) % 8)
            data[index] = data[index] or (1 shl bit)
        }
        return data.joinToString(" ") { String.format("%02X", it) }
    }

    private inline fun <reified T : Throwable> expectFailure(block: () -> Unit): T {
        val failure = runCatching(block).exceptionOrNull()
        assertTrue("Expected ${T::class.simpleName} but got $failure", failure is T)
        return failure as T
    }

    @Test fun readOnlyPolicyAllowsOnlySetupAndReadCommands() {
        val allowed = listOf("ATZ", "ATE0", "ATH0", "ATL0", "ATSP0", "ATDPN", "ATRV",
            "0100", "010C", "011F", "0120", "03", "07", "0A")
        allowed.forEach { assertTrue(it, ObdReadOnlyPolicy.isAllowed(it)) }

        val forbidden = listOf("04", "0400", "02", "01FF", "01 0C", "ATMA", "ATSH7E0", "ATFCSH7E0", "ATPP",
            "ATZ0", "ate0", "03 04", "")
        forbidden.forEach {
            assertFalse(it, ObdReadOnlyPolicy.isAllowed(it))
            expectFailure<IllegalArgumentException> { ObdReadOnlyPolicy.requireAllowed(it) }
        }
    }

    @Test fun captureRunsSingleReadOnlySessionAndBuildsSnapshotWithSourcesAndMissingPids() {
        val supported = listOf(0x01, 0x04, 0x05, 0x0C, 0x0D, 0x1F)
        val responses = mapOf(
            "ATZ" to "ELM327 v1.5\r\r>",
            "ATE0" to "OK\r\r>",
            "ATH0" to "OK\r\r>",
            "ATL0" to "OK\r\r>",
            "ATSP0" to "OK\r\r>",
            "0100" to "41 00 ${bitmap(supported)}\r\r>",
            "ATDPN" to "A6\r\r>",
            "0104" to "41 04 80\r\r>",
            "0105" to "41 05 7B\r\r>",
            "010C" to "41 0C 1A F8\r\r>",
            "010D" to "41 0D 32\r\r>",
            "011F" to "NO DATA\r\r>",
            "ATRV" to "12.6V\r\r>",
            "03" to "43 02 04 20 01 33\r\r>",
            "07" to "47 00\r\r>",
            "0A" to "4A 01 01 33\r\r>"
        )
        val link = FakeObdLink { command -> responses[command] ?: "NO DATA\r\r>" }
        val snapshot = ObdSessionReader.capture(link, configuredSettings(), motorcycleId = 7L,
            nowMs = 50_000L, elapsedMs = 9_000L, source = ObdSnapshotSource.BLUETOOTH_CLASSIC_SPP)

        assertEquals(mac, link.connectedAddress)
        // capture no cierra el enlace: el llamador debe cerrarlo siempre (MainActivity lo hace en finally).
        assertFalse(link.closed)
        link.close()
        assertTrue(link.closed)
        assertTrue(link.commands.all { ObdReadOnlyPolicy.isAllowed(it) })
        assertFalse(link.commands.contains("04"))
        assertEquals(listOf("ATZ", "ATE0", "ATH0", "ATL0", "ATSP0", "0100", "ATDPN",
            "0104", "0105", "010C", "010D", "011F", "ATRV", "03", "07", "0A"), link.commands)

        assertEquals(7L, snapshot.motorcycleId)
        assertEquals(50_000L, snapshot.capturedAtMs)
        assertEquals(9_000L, snapshot.capturedAtElapsedMs)
        assertEquals(ObdSnapshotSource.BLUETOOTH_CLASSIC_SPP, snapshot.source)
        assertFalse(snapshot.simulated)
        assertEquals("ELM327 v1.5", snapshot.adapterName)
        assertEquals(mac, snapshot.adapterAddress)
        assertEquals("6", snapshot.protocolCode)
        assertTrue(snapshot.protocolLabel.contains("ISO 15765-4 CAN"))
        assertEquals(supported, snapshot.supportedPids)
        assertEquals(listOf(0x04, 0x05, 0x0C, 0x0D, 0x1F).map { ObdPid.fromPid(it)!! },
            snapshot.supportedTargetPids())
        assertEquals(1, snapshot.otherSupportedPidCount())
        assertEquals(listOf(ObdPid.RUN_TIME), snapshot.missingTargetPids())
        assertEquals(OBD_SNAPSHOT_TTL_MS, snapshot.ttlMs)

        val readings = snapshot.readings.associateBy { it.pid }
        assertEquals(0x80 * 100.0 / 255.0, readings.getValue(0x04).value, 1e-9)
        assertEquals(83.0, readings.getValue(0x05).value, 1e-9)
        assertEquals(1726.0, readings.getValue(0x0C).value, 1e-9)
        assertEquals("1A F8", readings.getValue(0x0C).rawHex)
        assertEquals(50.0, readings.getValue(0x0D).value, 1e-9)
        assertNull(readings[0x1F])
        assertEquals(12.6, snapshot.adapterVoltage!!, 1e-9)
        assertEquals(ObdDtcReport(true, listOf("P0420", "P0133")), snapshot.storedDtcs)
        assertEquals(ObdDtcReport(true, emptyList()), snapshot.pendingDtcs)
        assertEquals(ObdDtcReport(true, listOf("P0133")), snapshot.permanentDtcs)
    }

    @Test fun captureRejectsUnconfiguredOrIncompleteSettingsBeforeOpeningTheLink() {
        val cases = listOf(
            configuredSettings(enabled = false),
            configuredSettings(connector = ObdConnector.OTHER),
            configuredSettings(declared = false),
            configuredSettings(address = null),
            configuredSettings(name = null)
        )
        cases.forEach { settings ->
            val link = FakeObdLink { error("No debe enviar comandos") }
            val failure = expectFailure<ObdException> {
                ObdSessionReader.capture(link, settings, 7L, 1000L, 2000L)
            }
            assertEquals(ObdFailure.NOT_CONFIGURED, failure.failure)
            assertNull(link.connectedAddress)
            assertTrue(link.commands.isEmpty())
        }
    }

    @Test fun captureMapsHandshakeProtocolAndNoResponseFailuresExplicitly() {
        fun responder(overrides: Map<String, String>): (String) -> String = { command ->
            overrides[command] ?: when (command) {
                "ATZ" -> "ELM327 v1.5\r>"
                "ATE0", "ATH0", "ATL0", "ATSP0" -> "OK\r>"
                "0100" -> "41 00 ${bitmap(listOf(0x0C))}\r>"
                "ATDPN" -> "A6\r>"
                "010C" -> "41 0C 0C 80\r>"
                "ATRV" -> "12.6V\r>"
                "03", "07", "0A" -> "43 00\r>"
                else -> "NO DATA\r>"
            }
        }

        fun failureFor(overrides: Map<String, String>): ObdFailure {
            val link = FakeObdLink(responder(overrides))
            val failure = expectFailure<ObdException> {
                ObdSessionReader.capture(link, configuredSettings(), 7L, 1L, 2L)
            }
            assertFalse(link.closed) // capture no cierra el enlace; lo hace el llamador.
            return failure.failure
        }

        assertEquals(ObdFailure.ADAPTER_NO_RESPONSE, failureFor(mapOf("ATE0" to "?")))
        assertEquals(ObdFailure.ADAPTER_NO_RESPONSE, failureFor(mapOf("ATZ" to "")))
        assertEquals(ObdFailure.NO_OBD_RESPONSE, failureFor(mapOf("0100" to "UNABLE TO CONNECT\r>")))
        assertEquals(ObdFailure.NO_OBD_RESPONSE, failureFor(mapOf("0100" to "NO DATA\r>")))
        assertEquals(ObdFailure.NO_OBD_RESPONSE, failureFor(mapOf("0100" to "7F 01 12\r>")))
        assertEquals(ObdFailure.UNSUPPORTED_PROTOCOL, failureFor(mapOf("ATDPN" to "A0\r>")))
        assertEquals(ObdFailure.NO_OBD_RESPONSE, failureFor(mapOf("ATRV" to "UNABLE TO CONNECT\r>")))

        val linkedFailure = FakeObdLink { command ->
            if (command == "ATZ") throw ObdException(ObdFailure.READ_TIMEOUT)
            "OK\r>"
        }
        val timeout = expectFailure<ObdException> {
            ObdSessionReader.capture(linkedFailure, configuredSettings(), 7L, 1L, 2L)
        }
        assertEquals(ObdFailure.READ_TIMEOUT, timeout.failure)
        assertFalse(linkedFailure.closed)
    }

    @Test fun capturePropagatesCancellationAndConnectFailuresWithoutRetryingOrWriting() {
        val connectFailure = FakeObdLink { error("No debe enviar comandos") }
        connectFailure.failure = ObdException(ObdFailure.PERMISSION_DENIED)
        val denied = expectFailure<ObdException> {
            ObdSessionReader.capture(connectFailure, configuredSettings(), 7L, 1L, 2L)
        }
        assertEquals(ObdFailure.PERMISSION_DENIED, denied.failure)
        assertTrue(connectFailure.commands.isEmpty())

        val cancelled = FakeObdLink { command ->
            if (command == "ATE0") throw ObdException(ObdFailure.CANCELLED)
            "ELM327 v1.5\\r>"
        }
        val stopped = expectFailure<ObdException> {
            ObdSessionReader.capture(cancelled, configuredSettings(), 7L, 1L, 2L)
        }
        assertEquals(ObdFailure.CANCELLED, stopped.failure)
        assertEquals(listOf("ATZ", "ATE0"), cancelled.commands)
        assertFalse(cancelled.commands.any { it == "04" || it == "ATMA" })
    }

    @Test fun pidFormulasAndMissingDataFollowStandardMode01Definitions() {
        assertEquals(100.0, ObdPid.ENGINE_LOAD.decode(listOf(0xFF))!!, 1e-9)
        assertEquals(0.0, ObdPid.ENGINE_LOAD.decode(listOf(0x00))!!, 1e-9)
        assertEquals(-40.0, ObdPid.COOLANT_TEMP.decode(listOf(0x00))!!, 1e-9)
        assertEquals(83.0, ObdPid.COOLANT_TEMP.decode(listOf(0x7B))!!, 1e-9)
        assertEquals(100.0, ObdPid.INTAKE_PRESSURE.decode(listOf(0x64))!!, 1e-9)
        assertEquals(800.0, ObdPid.ENGINE_RPM.decode(listOf(0x0C, 0x80))!!, 1e-9)
        assertEquals(16383.75, ObdPid.ENGINE_RPM.decode(listOf(0xFF, 0xFF))!!, 1e-9)
        assertEquals(100.0, ObdPid.VEHICLE_SPEED.decode(listOf(0x64))!!, 1e-9)
        assertEquals(10.0, ObdPid.INTAKE_TEMP.decode(listOf(0x32))!!, 1e-9)
        assertEquals(66.56, ObdPid.MAF.decode(listOf(0x1A, 0x00))!!, 1e-9)
        assertEquals(0x80 * 100.0 / 255.0, ObdPid.THROTTLE.decode(listOf(0x80))!!, 1e-9)
        assertEquals(300.0, ObdPid.RUN_TIME.decode(listOf(0x01, 0x2C))!!, 1e-9)
        assertNull(ObdPid.ENGINE_RPM.decode(listOf(0x0C)))
        assertNull(ObdPid.fromPid(0x42))
    }

    @Test fun elmParserHandlesFramesPidResponsesAndNumericFormats() {
        assertEquals(1726.0, Elm327Parser.parsePidResponse("41 0C 1A F8\r\r>", 0x0C)!!.value, 1e-9)
        assertEquals(1726.0, Elm327Parser.parsePidResponse("0: 41 0C 1A\r1: F8\r>", 0x0C)!!.value, 1e-9)
        assertNull(Elm327Parser.parsePidResponse("NO DATA\r>", 0x0C))
        assertNull(Elm327Parser.parsePidResponse("UNABLE TO CONNECT\r>", 0x0C))
        assertNull(Elm327Parser.parsePidResponse("7F 01 12\r>", 0x0C))
        assertNull(Elm327Parser.parsePidResponse("41 0C 1A\r>", 0x0C))
        assertNull(Elm327Parser.parsePidResponse("41 0C 1A F8", 0x42))

        assertEquals(listOf(0x04, 0x05, 0x0C, 0x0D), Elm327Parser.parseSupportedPids(
            "41 00 ${bitmap(listOf(0x04, 0x05, 0x0C, 0x0D))}\r>"))
        assertNull(Elm327Parser.parseSupportedPids("7F 01 11\r>"))
        assertNull(Elm327Parser.parseSupportedPids("41 00 10 00\r>"))

        assertEquals("12.6", Elm327Parser.parseAdapterVoltage("12.6V\r>").toString())
        assertEquals(12.4, Elm327Parser.parseAdapterVoltage("12,4 V")!!, 1e-9)
        assertNull(Elm327Parser.parseAdapterVoltage("31 V"))
        assertNull(Elm327Parser.parseAdapterVoltage("NO DATA"))

        assertEquals("6", Elm327Parser.parseProtocolCode("A6\r\r>"))
        assertEquals("6", Elm327Parser.parseProtocolCode("6\r>"))
        assertEquals("0", Elm327Parser.parseProtocolCode("A0\r>"))
        assertNull(Elm327Parser.parseProtocolCode("NO DATA\r>"))
        assertNull(Elm327Parser.parseProtocolCode("AUTO, ISO 15765-4"))

        assertEquals(6.0, Elm327Parser.parseAdapterVoltage("6.0V")!!, 1e-9)
    }

    @Test fun dtcParsingDiffersBetweenCanCountByteAndLegacyZeroPaddedPairs() {
        assertEquals(ObdDtcReport(true, listOf("P0420", "P0133")),
            Elm327Parser.parseDtcResponse("43 02 04 20 01 33\r>", 0x03, "6"))
        assertEquals(ObdDtcReport(true, emptyList()),
            Elm327Parser.parseDtcResponse("43 00\r>", 0x03, "6"))
        assertEquals(ObdDtcReport(false, emptyList()),
            Elm327Parser.parseDtcResponse("7F 03 12\r>", 0x03, "6"))
        assertEquals(ObdDtcReport(false, emptyList()),
            Elm327Parser.parseDtcResponse("NO DATA\r>", 0x03, "6"))
        assertEquals(ObdDtcReport(false, emptyList()),
            Elm327Parser.parseDtcResponse("43 02 04 20 01\r>", 0x03, "6"))
        assertEquals(ObdDtcReport(true, listOf("P0133", "P0420")),
            Elm327Parser.parseDtcResponse("47 02 01 33 04 20\r>", 0x07, "A6"))
        assertEquals(ObdDtcReport(true, listOf("U0123")),
            Elm327Parser.parseDtcResponse("4A 01 C1 23\r>", 0x0A, "8"))

        // ISO 9141 / KWP / J1850: sin byte de cantidad y con relleno de ceros.
        assertEquals(ObdDtcReport(true, listOf("P0420", "P0133")),
            Elm327Parser.parseDtcResponse("43 04 20 01 33 00 00\r>", 0x03, "3"))
        assertEquals(ObdDtcReport(true, emptyList()),
            Elm327Parser.parseDtcResponse("43 00 00 00 00 00 00\r>", 0x03, "3"))
        assertEquals(ObdDtcReport(false, emptyList()),
            Elm327Parser.parseDtcResponse("7F 03 11\r>", 0x03, "3"))
        assertEquals(ObdDtcReport(false, emptyList()),
            Elm327Parser.parseDtcResponse("43 04 20 01 33 00 00\r>", 0x03, "6"))

        assertEquals("P0123", Elm327Parser.decodeDtc(0x01, 0x23))
        assertEquals("C0123", Elm327Parser.decodeDtc(0x41, 0x23))
        assertEquals("B0123", Elm327Parser.decodeDtc(0x81, 0x23))
        assertEquals("U0123", Elm327Parser.decodeDtc(0xC1, 0x23))
        assertNull(Elm327Parser.decodeDtc(0x00, 0x00))
    }

    @Test fun protocolCodesAndLabelsRejectNonGenericOrUnknownProtocols() {
        assertTrue(isGenericObdProtocol("A6"))
        assertTrue(isGenericObdProtocol("6"))
        assertTrue(isGenericObdProtocol("1"))
        assertTrue(isGenericObdProtocol("9"))
        assertFalse(isGenericObdProtocol("A0"))
        assertFalse(isGenericObdProtocol("0"))
        assertFalse(isGenericObdProtocol("10"))
        assertFalse(isGenericObdProtocol("A"))
        assertFalse(isGenericObdProtocol(null))
        assertTrue(isCanObdProtocol("6"))
        assertTrue(isCanObdProtocol("9"))
        assertFalse(isCanObdProtocol("3"))
        assertEquals("6", obdProtocolNumber("A6"))
        assertEquals("ISO 15765-4 CAN (11 bits, 500 kbaud)", obdProtocolLabel("6"))
        assertEquals("ISO 9141-2", obdProtocolLabel("3"))
        assertEquals("No disponible", obdProtocolLabel("A0"))
        assertEquals("No disponible", obdProtocolLabel(null))
    }

    @Test fun settingsDraftValidatesOptInConnectorDeclarationAndAdapter() {
        assertTrue(ObdSettingsDraft().isValid())
        assertTrue(ObdSettingsDraft(enabled = true, adapterAddress = mac, adapterName = "ELM327",
            compatibilityDeclared = true, motorcycleId = 7L).isValid())
        assertFalse(ObdSettingsDraft(enabled = true, adapterAddress = mac, adapterName = "ELM327").isValid())
        assertFalse(ObdSettingsDraft(enabled = true, adapterAddress = mac, adapterName = "ELM327",
            compatibilityDeclared = true, connector = ObdConnector.OTHER).isValid())
        assertFalse(ObdSettingsDraft(enabled = true, adapterName = "ELM327",
            compatibilityDeclared = true).isValid())
        assertFalse(ObdSettingsDraft(enabled = true, adapterAddress = "not-a-mac", adapterName = "ELM327",
            compatibilityDeclared = true).isValid())
        assertFalse(ObdSettingsDraft(enabled = true, adapterAddress = "00:11:22:33:44:55",
            adapterName = " ", compatibilityDeclared = true).isValid())
        assertFalse(ObdSettingsDraft(enabled = true, adapterAddress = mac, adapterName = "ELM327",
            compatibilityDeclared = true, motorcycleId = 0L).isValid())
        assertFalse(ObdSettingsDraft(adapterAddress = "bad", adapterName = "ELM327").isValid())
        assertTrue(ObdSettingsDraft(adapterAddress = "  ", adapterName = " ").isValid())
        assertTrue(ObdSettingsDraft(enabled = true, adapterAddress = "  $mac  ", adapterName = " ELM327 ",
            compatibilityDeclared = true).isValid())
    }

    @Test fun snapshotReportsSimulatedSourceAndValueFormatting() {
        val simulated = ObdSnapshot(
            id = "sim-1", motorcycleId = 7L, capturedAtMs = 1000L, capturedAtElapsedMs = 500L,
            source = ObdSnapshotSource.SIMULATOR, adapterName = "Simulador", adapterAddress = "SIM",
            protocolCode = "6", supportedPids = listOf(0x04, 0x0C, 0x0D, 0x22),
            readings = listOf(ObdPidReading(0x04, 31.0), ObdPidReading(0x0C, 1726.0)),
            adapterVoltage = 12.6, storedDtcs = ObdDtcReport(true, emptyList()),
            pendingDtcs = ObdDtcReport(false, emptyList()),
            permanentDtcs = ObdDtcReport(true, listOf("P0133"))
        )
        assertTrue(simulated.simulated)
        assertEquals(ObdSnapshotSource.SIMULATOR, ObdSnapshotSource.fromCode("SIMULATOR"))
        assertEquals(ObdSnapshotSource.BLUETOOTH_CLASSIC_SPP, ObdSnapshotSource.fromCode("desconocido"))
        assertEquals(listOf(0x04, 0x0C, 0x0D).map { ObdPid.fromPid(it)!! }, simulated.supportedTargetPids())
        assertEquals(1, simulated.otherSupportedPidCount())
        assertEquals(listOf(ObdPid.VEHICLE_SPEED), simulated.missingTargetPids())
        assertEquals("31", formatObdValue(31.0, 0))
        assertEquals("66.56", formatObdValue(66.56, 2))
        assertEquals("0C", formatObdPidHex(0x0C))
    }
}
