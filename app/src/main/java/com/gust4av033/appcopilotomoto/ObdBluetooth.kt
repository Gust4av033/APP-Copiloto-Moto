package com.gust4av033.appcopilotomoto

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import java.util.UUID

/** Acceso Bluetooth Classic/SPP limitado a adaptadores ya emparejados por el usuario en Android. */
object ObdBluetooth {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun permissionName(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Manifest.permission.BLUETOOTH_CONNECT
        else Manifest.permission.BLUETOOTH

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(permissionName()) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun bondedAdapters(context: Context): List<ObdAdapterOption> {
        val adapter = runCatching {
            context.getSystemService(BluetoothManager::class.java)?.adapter
        }.getOrNull() ?: throw ObdException(ObdFailure.BLUETOOTH_UNAVAILABLE)
        if (!adapter.isEnabled) throw ObdException(ObdFailure.BLUETOOTH_UNAVAILABLE)
        val bonded = try {
            adapter.bondedDevices
        } catch (failure: SecurityException) {
            throw ObdException(ObdFailure.PERMISSION_DENIED, cause = failure)
        } catch (failure: Throwable) {
            throw ObdException(ObdFailure.BLUETOOTH_ERROR, cause = failure)
        }
        return bonded.mapNotNull { device ->
            val address = runCatching { device.address }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val name = runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: "Adaptador sin nombre"
            ObdAdapterOption(name, address)
        }.sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    @SuppressLint("MissingPermission")
    fun rfcSocket(context: Context, adapterAddress: String): BluetoothSocket {
        val adapter = runCatching {
            context.getSystemService(BluetoothManager::class.java)?.adapter
        }.getOrNull() ?: throw ObdException(ObdFailure.BLUETOOTH_UNAVAILABLE)
        if (!adapter.isEnabled) throw ObdException(ObdFailure.BLUETOOTH_UNAVAILABLE)
        val device = try {
            val bonded = adapter.bondedDevices
            if (bonded.none { it.address == adapterAddress }) {
                throw ObdException(ObdFailure.ADAPTER_NOT_FOUND)
            }
            adapter.getRemoteDevice(adapterAddress)
        } catch (failure: IllegalArgumentException) {
            throw ObdException(ObdFailure.ADAPTER_NOT_FOUND, cause = failure)
        } catch (failure: SecurityException) {
            throw ObdException(ObdFailure.PERMISSION_DENIED, cause = failure)
        }
        return try {
            device.createRfcommSocketToServiceRecord(SPP_UUID)
        } catch (failure: SecurityException) {
            throw ObdException(ObdFailure.PERMISSION_DENIED, cause = failure)
        } catch (failure: Throwable) {
            throw ObdException(ObdFailure.CONNECT_FAILED, cause = failure)
        }
    }
}

/** Socket RFCOMM SPP de una sola sesión de lectura; nunca se comparte ni queda abierto en reposo. */
class BluetoothSppObdLink(context: Context) : ObdLink {
    private val appContext = context.applicationContext
    private val lock = Object()
    private val buffer = StringBuilder()

    @Volatile private var socket: BluetoothSocket? = null
    @Volatile private var input: InputStream? = null
    @Volatile private var output: OutputStream? = null
    @Volatile private var readerThread: Thread? = null
    @Volatile private var closed = false
    @Volatile private var inputEnded = false

    @SuppressLint("MissingPermission")
    override fun connect(adapterAddress: String, timeoutMs: Long) {
        synchronized(lock) { if (closed) throw ObdException(ObdFailure.CANCELLED) }
        val candidate = ObdBluetooth.rfcSocket(appContext, adapterAddress)
        synchronized(lock) {
            if (closed) {
                runCatching { candidate.close() }
                throw ObdException(ObdFailure.CANCELLED)
            }
            // Se publica antes de conectar para que cancelar pueda abortar también el connect.
            socket = candidate
        }
        // No se llama a cancelDiscovery para no interferir con audio, intercomunicador ni ruta activa.
        var failure: Throwable? = null
        val connector = Thread {
            try {
                candidate.connect()
            } catch (error: Throwable) {
                failure = error
            }
        }
        connector.isDaemon = true
        try {
            connector.start()
            connector.join(timeoutMs)
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            runCatching { candidate.close() }
            socket = null
            throw ObdException(ObdFailure.CANCELLED, cause = error)
        }
        if (closed) {
            runCatching { candidate.close() }
            socket = null
            throw ObdException(ObdFailure.CANCELLED)
        }
        if (connector.isAlive) {
            runCatching { candidate.close() }
            socket = null
            throw ObdException(ObdFailure.CONNECT_TIMEOUT)
        }
        failure?.let { error ->
            runCatching { candidate.close() }
            socket = null
            throw when (error) {
                is ObdException -> error
                is SecurityException -> ObdException(ObdFailure.PERMISSION_DENIED, cause = error)
                else -> ObdException(ObdFailure.CONNECT_FAILED, cause = error)
            }
        }
        val streams = try {
            candidate.inputStream to candidate.outputStream
        } catch (error: Throwable) {
            runCatching { candidate.close() }
            socket = null
            if (closed) throw ObdException(ObdFailure.CANCELLED)
            throw ObdException(ObdFailure.CONNECT_FAILED, cause = error)
        }
        input = streams.first
        output = streams.second
        if (closed) {
            runCatching { streams.first.close() }
            runCatching { streams.second.close() }
            runCatching { candidate.close() }
            socket = null
            throw ObdException(ObdFailure.CANCELLED)
        }
        val reader = Thread { readerLoop(streams.first) }
        reader.isDaemon = true
        readerThread = reader
        reader.start()
    }

    private fun readerLoop(stream: InputStream) {
        val chunk = ByteArray(128)
        try {
            while (!closed) {
                val read = stream.read(chunk)
                if (read < 0) break
                if (read > 0) {
                    val text = String(chunk, 0, read, Charsets.US_ASCII)
                    synchronized(lock) {
                        buffer.append(text)
                        lock.notifyAll()
                    }
                }
            }
        } catch (_: Throwable) {
            // Cierre normal o desconexión; send()/connect() informan el fallo correspondiente.
        } finally {
            synchronized(lock) {
                inputEnded = true
                lock.notifyAll()
            }
        }
    }

    override fun send(command: String, timeoutMs: Long): String {
        synchronized(lock) {
            if (closed) throw ObdException(ObdFailure.CANCELLED)
            buffer.setLength(0)
        }
        val out = output ?: throw ObdException(ObdFailure.CONNECT_FAILED)
        try {
            out.write((command + "\r").toByteArray(Charsets.US_ASCII))
            out.flush()
        } catch (failure: Throwable) {
            if (closed) throw ObdException(ObdFailure.CANCELLED)
            throw ObdException(ObdFailure.READ_ERROR, cause = failure)
        }
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        synchronized(lock) {
            while (true) {
                if (closed) throw ObdException(ObdFailure.CANCELLED)
                val text = buffer.toString()
                if (text.contains('>')) return text
                if (inputEnded) throw ObdException(ObdFailure.READ_ERROR)
                val remaining = deadline - SystemClock.elapsedRealtime()
                if (remaining <= 0) throw ObdException(ObdFailure.READ_TIMEOUT)
                try {
                    lock.wait(remaining)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw ObdException(ObdFailure.CANCELLED)
                }
            }
        }
    }

    override fun close() {
        val shouldClose = synchronized(lock) {
            if (closed) false else {
                closed = true
                lock.notifyAll()
                true
            }
        }
        if (!shouldClose) return
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { socket?.close() }
        readerThread?.interrupt()
    }
}
