package com.gust4av033.appcopilotomoto

import java.util.Locale
import java.util.UUID

/**
 * Diagnóstico OBD-II opcional y experimental.
 *
 * Contrato de seguridad:
 * - Solo lectura. La lista blanca [ObdReadOnlyPolicy] rechaza borrado de DTC, escritura en ECU,
 *   actuadores y cualquier comando AT no incluido en la inicialización de lectura.
 * - Solo se conecta por acción explícita del usuario en reposo; no hay sondeo periódico ni
 *   conexión en segundo plano. Cada lectura abre y cierra su propia conexión.
 * - La compatibilidad no se deduce por marca/modelo: el propietario declara conector y
 *   compatibilidad, y la ECU debe anunciar PIDs y un protocolo OBD-II genérico.
 * - Los datos son locales y cada instantánea conserva fuente, captura monotónica, vigencia y
 *   marca de simulación para pruebas.
 */

const val OBD_SNAPSHOT_TTL_MS = 300_000L

enum class ObdConnector { OBD2_16_PIN, OTHER }

enum class ObdSnapshotSource(val code: String) {
    BLUETOOTH_CLASSIC_SPP("BLUETOOTH_CLASSIC_SPP"),
    SIMULATOR("SIMULATOR");

    companion object {
        fun fromCode(code: String): ObdSnapshotSource =
            entries.firstOrNull { it.code == code } ?: BLUETOOTH_CLASSIC_SPP
    }
}

enum class ObdFailure {
    BLUETOOTH_UNAVAILABLE,
    BLUETOOTH_ERROR,
    PERMISSION_DENIED,
    ADAPTER_NOT_FOUND,
    CONNECT_FAILED,
    CONNECT_TIMEOUT,
    READ_TIMEOUT,
    ADAPTER_NO_RESPONSE,
    NO_OBD_RESPONSE,
    UNSUPPORTED_PROTOCOL,
    READ_ERROR,
    NOT_CONFIGURED,
    NOT_AT_REST,
    CANCELLED
}

class ObdException(
    val failure: ObdFailure,
    message: String? = null,
    cause: Throwable? = null
) : Exception(message ?: failure.name, cause)

data class ObdAdapterOption(val name: String, val address: String)

data class ObdSettings(
    val motorcycleId: Long,
    val enabled: Boolean,
    val adapterAddress: String?,
    val adapterName: String?,
    val connector: ObdConnector,
    val compatibilityDeclared: Boolean,
    val updatedAtMs: Long
) {
    fun canRead(): Boolean = enabled && connector == ObdConnector.OBD2_16_PIN &&
        compatibilityDeclared && !adapterAddress.isNullOrBlank() && !adapterName.isNullOrBlank()
}

data class ObdSettingsDraft(
    val enabled: Boolean = false,
    val adapterAddress: String? = null,
    val adapterName: String? = null,
    val connector: ObdConnector = ObdConnector.OBD2_16_PIN,
    val compatibilityDeclared: Boolean = false,
    val motorcycleId: Long? = null
) {
    fun normalizedAddress(): String? = adapterAddress?.trim()?.takeIf(String::isNotEmpty)
    fun normalizedName(): String? = adapterName?.trim()?.takeIf(String::isNotEmpty)

    fun isValid(): Boolean {
        if (motorcycleId != null && motorcycleId <= 0) return false
        val address = normalizedAddress()
        if (address != null && (!MAC_ADDRESS.matches(address) || normalizedName() == null)) return false
        if (!enabled) return true
        return connector == ObdConnector.OBD2_16_PIN && compatibilityDeclared &&
            address != null && normalizedName() != null
    }

    companion object {
        val MAC_ADDRESS = Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$")
    }
}

/** PIDs de motor consultados; todos pertenecen al bloque 0x01-0x20 anunciado por el servicio 0100. */
enum class ObdPid(val pid: Int, val labelRes: Int, val unit: String, val decimals: Int, val dataBytes: Int) {
    ENGINE_LOAD(0x04, R.string.obd_pid_engine_load, "%", 0, 1),
    COOLANT_TEMP(0x05, R.string.obd_pid_coolant, "°C", 0, 1),
    INTAKE_PRESSURE(0x0B, R.string.obd_pid_map, "kPa", 0, 1),
    ENGINE_RPM(0x0C, R.string.obd_pid_rpm, "rpm", 0, 2),
    VEHICLE_SPEED(0x0D, R.string.obd_pid_speed, "km/h", 0, 1),
    INTAKE_TEMP(0x0F, R.string.obd_pid_intake_air, "°C", 0, 1),
    MAF(0x10, R.string.obd_pid_maf, "g/s", 2, 2),
    THROTTLE(0x11, R.string.obd_pid_throttle, "%", 0, 1),
    RUN_TIME(0x1F, R.string.obd_pid_run_time, "s", 0, 2);

    fun decode(data: List<Int>): Double? {
        if (data.size < dataBytes) return null
        val a = data[0]
        val b = if (data.size > 1) data[1] else 0
        return when (this) {
            ENGINE_LOAD -> a * 100.0 / 255.0
            COOLANT_TEMP -> (a - 40).toDouble()
            INTAKE_PRESSURE -> a.toDouble()
            ENGINE_RPM -> ((a * 256) + b) / 4.0
            VEHICLE_SPEED -> a.toDouble()
            INTAKE_TEMP -> (a - 40).toDouble()
            MAF -> ((a * 256) + b) / 100.0
            THROTTLE -> a * 100.0 / 255.0
            RUN_TIME -> ((a * 256) + b).toDouble()
        }
    }

    companion object {
        fun fromPid(pid: Int): ObdPid? = entries.firstOrNull { it.pid == pid }
    }
}

data class ObdPidReading(
    val pid: Int,
    val value: Double,
    val rawHex: String = ""
)

data class ObdDtcReport(
    val available: Boolean,
    val codes: List<String>
) {
    val hasCodes: Boolean get() = available && codes.isNotEmpty()
}

data class ObdSnapshot(
    val id: String,
    val motorcycleId: Long,
    val capturedAtMs: Long,
    val capturedAtElapsedMs: Long,
    val source: ObdSnapshotSource,
    val adapterName: String,
    val adapterAddress: String,
    val protocolCode: String?,
    val supportedPids: List<Int>,
    val readings: List<ObdPidReading>,
    val adapterVoltage: Double?,
    val storedDtcs: ObdDtcReport,
    val pendingDtcs: ObdDtcReport,
    val permanentDtcs: ObdDtcReport,
    val ttlMs: Long = OBD_SNAPSHOT_TTL_MS
) {
    val simulated: Boolean get() = source == ObdSnapshotSource.SIMULATOR
    val protocolLabel: String get() = obdProtocolLabel(protocolCode)

    /** PIDs consultables que la ECU anunció como soportados en el bloque 0100. */
    fun supportedTargetPids(): List<ObdPid> = ObdPid.entries.filter { it.pid in supportedPids }

    /** PIDs anunciados fuera de la lista consultable de esta entrega. */
    fun otherSupportedPidCount(): Int = supportedPids.count { ObdPid.fromPid(it) == null }

    /** PIDs objetivo anunciados por la ECU que no entregaron dato en esta lectura. */
    fun missingTargetPids(): List<ObdPid> = supportedTargetPids()
        .filter { target -> readings.none { reading -> reading.pid == target.pid } }
}

/** Lista blanca estricta: solo lectura de ECU y ajustes mínimos del adaptador para leer. */
object ObdReadOnlyPolicy {
    private val adapterSetup = setOf("ATZ", "ATE0", "ATH0", "ATL0", "ATSP0", "ATDPN", "ATRV")
    private val dtcReads = setOf("03", "07", "0A")
    private val pidBlock01To20 = Regex("^01(0[0-9A-F]|1[0-9A-F]|20)$")

    fun isAllowed(command: String): Boolean = command in adapterSetup ||
        command in dtcReads || pidBlock01To20.matches(command)

    fun requireAllowed(command: String) {
        if (!isAllowed(command)) throw IllegalArgumentException("Comando OBD no permitido: $command")
    }
}

fun obdProtocolLabel(code: String?): String = when (code?.uppercase(Locale.ROOT)) {
    "1" -> "SAE J1850 PWM (41.6 kbaud)"
    "2" -> "SAE J1850 VPW (10.4 kbaud)"
    "3" -> "ISO 9141-2"
    "4" -> "ISO 14230-4 KWP (inicio lento)"
    "5" -> "ISO 14230-4 KWP (inicio rápido)"
    "6" -> "ISO 15765-4 CAN (11 bits, 500 kbaud)"
    "7" -> "ISO 15765-4 CAN (29 bits, 500 kbaud)"
    "8" -> "ISO 15765-4 CAN (11 bits, 250 kbaud)"
    "9" -> "ISO 15765-4 CAN (29 bits, 250 kbaud)"
    else -> "No disponible"
}

fun obdProtocolNumber(code: String?): String? = code?.trim()?.uppercase(Locale.ROOT)
    ?.let { Regex("^A?([1-9A-C])$").matchEntire(it)?.groupValues?.get(1) }

fun isGenericObdProtocol(code: String?): Boolean = obdProtocolNumber(code)?.let { it in "1".."9" } == true

fun isCanObdProtocol(code: String?): Boolean = obdProtocolNumber(code)?.let { it in "6".."9" } == true

fun formatObdValue(value: Double, decimals: Int): String =
    String.format(Locale.US, "%.${decimals.coerceIn(0, 3)}f", value)

fun formatObdPidHex(pid: Int): String = String.format(Locale.ROOT, "%02X", pid)

object Elm327Parser {
    private val framePrefix = Regex("^([0-9A-Fa-f]):\\s*(.*)$")
    private val lengthPrefix = Regex("^[0-9A-Fa-f]{3}$")
    private val hexByte = Regex("^[0-9A-Fa-f]{2}$")
    private val contiguousHex = Regex("^[0-9A-Fa-f]+$")

    fun isNoData(raw: String): Boolean = raw.uppercase(Locale.ROOT).contains("NO DATA")
    fun isUnableToConnect(raw: String): Boolean = raw.uppercase(Locale.ROOT).contains("UNABLE TO CONNECT")

    fun looksLikeAdapterError(raw: String): Boolean {
        val upper = raw.uppercase(Locale.ROOT)
        return raw.isBlank() || upper.contains("ERROR") || upper.contains("UNABLE TO CONNECT") ||
            upper.contains("NO DATA") || upper.lines().any { it.trim() == "?" }
    }

    private fun bytesFromHexText(text: String): List<Int> {
        val cleaned = text.trim().removeSuffix(">").trim()
        if (cleaned.isEmpty()) return emptyList()
        val out = mutableListOf<Int>()
        for (token in cleaned.split(Regex("\\s+")).filter { it.isNotEmpty() }) {
            when {
                hexByte.matches(token) -> out.add(token.toInt(16))
                contiguousHex.matches(token) && token.length % 2 == 0 -> {
                    var index = 0
                    while (index < token.length) {
                        out.add(token.substring(index, index + 2).toInt(16))
                        index += 2
                    }
                }
                else -> return emptyList()
            }
        }
        return out
    }

    /** Bytes útiles con ATH0; ensambla marcos "0:"/"1:" si el adaptador entrega respuesta multi-línea. */
    fun responseBytes(raw: String): List<Int> {
        if (raw.isBlank()) return emptyList()
        val lines = raw.replace('\r', '\n').split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        val frames = sortedMapOf<Int, MutableList<Int>>()
        val plain = mutableListOf<Int>()
        for (line in lines) {
            if (line == ">") continue
            val frame = framePrefix.matchEntire(line)
            if (frame != null) {
                val index = frame.groupValues[1].toInt(16)
                val bytes = bytesFromHexText(frame.groupValues[2])
                if (bytes.isNotEmpty()) frames.getOrPut(index) { mutableListOf() }.addAll(bytes)
                continue
            }
            if (lengthPrefix.matches(line)) continue
            val bytes = bytesFromHexText(line)
            if (bytes.isNotEmpty()) plain.addAll(bytes)
        }
        return if (frames.isNotEmpty()) frames.values.flatten() else plain
    }

    private fun hexLines(raw: String): List<List<Int>> =
        raw.replace('\r', '\n').split('\n').mapNotNull { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed == ">" || lengthPrefix.matches(trimmed)) null
            else bytesFromHexText(trimmed).takeIf { it.isNotEmpty() }
        }

    fun parseSupportedPids(raw: String): List<Int>? {
        val bytes = responseBytes(raw)
        var index = 0
        while (index + 5 < bytes.size) {
            if (bytes[index] == 0x41 && bytes[index + 1] == 0x00) {
                val data = bytes.subList(index + 2, index + 6)
                val supported = mutableListOf<Int>()
                for (pid in 1..32) {
                    val value = data[(pid - 1) / 8]
                    val bit = 7 - ((pid - 1) % 8)
                    if (((value shr bit) and 1) != 0) supported.add(pid)
                }
                return supported
            }
            index++
        }
        return null
    }

    fun parsePidResponse(raw: String, pid: Int): ObdPidReading? {
        val definition = ObdPid.fromPid(pid) ?: return null
        if (isNoData(raw) || isUnableToConnect(raw)) return null
        val bytes = responseBytes(raw)
        var index = 0
        while (index + 1 < bytes.size) {
            if (bytes[index] == 0x41 && bytes[index + 1] == pid) {
                val start = index + 2
                if (start + definition.dataBytes <= bytes.size) {
                    val data = bytes.subList(start, start + definition.dataBytes)
                    val value = definition.decode(data) ?: return null
                    val hex = data.joinToString(" ") { String.format(Locale.ROOT, "%02X", it) }
                    return ObdPidReading(pid, value, hex)
                }
                return null
            }
            index++
        }
        return null
    }

    fun parseProtocolCode(raw: String): String? {
        val lines = raw.replace('\r', '\n').split('\n')
            .map { it.trim().removeSuffix(">").trim() }.filter { it.isNotEmpty() }
        for (line in lines.reversed()) {
            if (line.equals("ATDPN", ignoreCase = true)) continue
            val match = Regex("(?i)^A?([0-9A-C])$").matchEntire(line) ?: continue
            return match.groupValues[1].uppercase(Locale.ROOT)
        }
        return null
    }

    fun parseAdapterVoltage(raw: String): Double? {
        val match = Regex("(?i)([0-9]+(?:[.,][0-9]+)?)\\s*V").find(raw) ?: return null
        val value = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        return value.takeIf { it in 0.1..30.0 }
    }

    fun decodeDtc(high: Int, low: Int): String? {
        if (high == 0 && low == 0) return null
        val letter = when ((high shr 6) and 0x03) {
            0 -> 'P'
            1 -> 'C'
            2 -> 'B'
            else -> 'U'
        }
        val digit = (high shr 4) and 0x03
        val third = high and 0x0F
        return String.format(Locale.ROOT, "%c%d%X%02X", letter, digit, third, low)
    }

    fun parseDtcResponse(raw: String, service: Int, protocolCode: String?): ObdDtcReport {
        if (isNoData(raw) || isUnableToConnect(raw)) return ObdDtcReport(false, emptyList())
        val responseService = service + 0x40
        val unavailable = ObdDtcReport(false, emptyList())
        if (isCanObdProtocol(protocolCode)) {
            val bytes = responseBytes(raw)
            val codes = mutableListOf<String>()
            var found = false
            var index = 0
            while (index < bytes.size) {
                if (bytes[index] == responseService && index + 1 < bytes.size) {
                    found = true
                    val count = bytes[index + 1]
                    if (index + 2 + count * 2 > bytes.size) return unavailable
                    for (number in 0 until count) {
                        decodeDtc(bytes[index + 2 + number * 2], bytes[index + 3 + number * 2])?.let(codes::add)
                    }
                    index += 2 + count * 2
                } else {
                    index++
                }
            }
            if (!found) return unavailable
            return ObdDtcReport(true, codes.distinct())
        }
        // Protocolos anteriores a CAN no incluyen byte de cantidad: el servicio va seguido de
        // pares DTC (rellenados con ceros), por eso no se confunde el cero con un código.
        val codes = mutableListOf<String>()
        var found = false
        for (line in hexLines(raw)) {
            val start = line.indexOf(responseService)
            if (start < 0) continue
            found = true
            var index = start + 1
            while (index + 1 < line.size) {
                decodeDtc(line[index], line[index + 1])?.let(codes::add)
                index += 2
            }
        }
        if (!found) return unavailable
        return ObdDtcReport(true, codes.distinct())
    }
}

/** Enlace de transporte intercambiable. La implementación Bluetooth vive fuera de este dominio. */
interface ObdLink : AutoCloseable {
    fun connect(adapterAddress: String, timeoutMs: Long)
    fun send(command: String, timeoutMs: Long): String
    override fun close()
}

object ObdSessionReader {
    const val CONNECT_TIMEOUT_MS = 8_000L
    const val RESET_TIMEOUT_MS = 3_000L
    const val COMMAND_TIMEOUT_MS = 1_500L
    const val PROTOCOL_SEARCH_TIMEOUT_MS = 6_000L

    private fun send(link: ObdLink, command: String, timeoutMs: Long): String {
        ObdReadOnlyPolicy.requireAllowed(command)
        return link.send(command, timeoutMs)
    }

    /**
     * Sesión única de solo lectura. Conecta, inicializa el adaptador, descubre protocolo/PIDs y
     * lee DTC; el llamador debe cerrar [link] en `finally` para no retener el socket.
     */
    fun capture(
        link: ObdLink,
        settings: ObdSettings,
        motorcycleId: Long,
        nowMs: Long,
        elapsedMs: Long,
        source: ObdSnapshotSource = ObdSnapshotSource.BLUETOOTH_CLASSIC_SPP
    ): ObdSnapshot {
        val address = settings.adapterAddress ?: throw ObdException(ObdFailure.NOT_CONFIGURED)
        val adapterName = settings.adapterName ?: throw ObdException(ObdFailure.NOT_CONFIGURED)
        if (!settings.canRead()) throw ObdException(ObdFailure.NOT_CONFIGURED)

        link.connect(address, CONNECT_TIMEOUT_MS)

        val reset = send(link, "ATZ", RESET_TIMEOUT_MS)
        if (Elm327Parser.looksLikeAdapterError(reset)) throw ObdException(ObdFailure.ADAPTER_NO_RESPONSE)
        for (command in listOf("ATE0", "ATH0", "ATL0", "ATSP0")) {
            val response = send(link, command, COMMAND_TIMEOUT_MS)
            if (Elm327Parser.looksLikeAdapterError(response) || !response.uppercase(Locale.ROOT).contains("OK")) {
                throw ObdException(ObdFailure.ADAPTER_NO_RESPONSE)
            }
        }

        val supportRaw = send(link, "0100", PROTOCOL_SEARCH_TIMEOUT_MS)
        if (Elm327Parser.isUnableToConnect(supportRaw)) throw ObdException(ObdFailure.NO_OBD_RESPONSE)
        val supported = Elm327Parser.parseSupportedPids(supportRaw)
            ?: throw ObdException(ObdFailure.NO_OBD_RESPONSE)

        val protocolRaw = send(link, "ATDPN", COMMAND_TIMEOUT_MS)
        val protocolCode = Elm327Parser.parseProtocolCode(protocolRaw)
        if (!isGenericObdProtocol(protocolCode)) throw ObdException(ObdFailure.UNSUPPORTED_PROTOCOL)

        val readings = mutableListOf<ObdPidReading>()
        val targetPids = ObdPid.entries.filter { it.pid in supported }
        for (pid in targetPids) {
            val command = "01" + formatObdPidHex(pid.pid)
            val raw = send(link, command, COMMAND_TIMEOUT_MS)
            if (Elm327Parser.isUnableToConnect(raw)) throw ObdException(ObdFailure.NO_OBD_RESPONSE)
            Elm327Parser.parsePidResponse(raw, pid.pid)?.let(readings::add)
        }

        val voltageRaw = send(link, "ATRV", COMMAND_TIMEOUT_MS)
        val voltage = if (Elm327Parser.isUnableToConnect(voltageRaw)) {
            throw ObdException(ObdFailure.NO_OBD_RESPONSE)
        } else Elm327Parser.parseAdapterVoltage(voltageRaw)

        val stored = readDtcs(link, "03", 0x03, protocolCode)
        val pending = readDtcs(link, "07", 0x07, protocolCode)
        val permanent = readDtcs(link, "0A", 0x0A, protocolCode)

        return ObdSnapshot(
            id = UUID.randomUUID().toString(),
            motorcycleId = motorcycleId,
            capturedAtMs = nowMs,
            capturedAtElapsedMs = elapsedMs,
            source = source,
            adapterName = adapterName,
            adapterAddress = address,
            protocolCode = obdProtocolNumber(protocolCode),
            supportedPids = supported,
            readings = readings,
            adapterVoltage = voltage,
            storedDtcs = stored,
            pendingDtcs = pending,
            permanentDtcs = permanent
        )
    }

    private fun readDtcs(link: ObdLink, command: String, service: Int, protocolCode: String?): ObdDtcReport {
        val raw = send(link, command, COMMAND_TIMEOUT_MS)
        if (Elm327Parser.isUnableToConnect(raw)) throw ObdException(ObdFailure.NO_OBD_RESPONSE)
        return Elm327Parser.parseDtcResponse(raw, service, protocolCode)
    }
}
