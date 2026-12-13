package dev.headunits.obd.data.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import dev.headunits.obd.core.obd.ElmTransport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * ELM327 over Bluetooth Classic SPP (phone-only fallback; Wear OS cannot use it for
 * third-party apps). The default RFCOMM UUID is the serial-port profile.
 */
class SppElmTransport(
    private val address: String,
    private val uuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"),
) : ElmTransport {
    private var socket: BluetoothSocket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null

    @SuppressLint("MissingPermission")
    override suspend fun exchange(command: String, timeout: Duration): String = withContext(Dispatchers.IO) {
        ensureOpen()
        output?.write((command + "\r").toByteArray())
        output?.flush()
        val sb = StringBuilder()
        val deadline = System.currentTimeMillis() + timeout.inWholeMilliseconds
        while (System.currentTimeMillis() < deadline) {
            val available = input?.available() ?: 0
            if (available > 0) {
                val bytes = ByteArray(available)
                input?.read(bytes)
                sb.append(String(bytes))
                if (sb.contains('>')) return@withContext sb.toString()
            } else {
                Thread.sleep(10)
            }
        }
        if (sb.isEmpty()) error("SPP timeout after $timeout") else sb.toString()
    }

    @SuppressLint("MissingPermission")
    private fun ensureOpen() {
        if (socket?.isConnected == true) return
        val device = BluetoothAdapter.getDefaultAdapter().getRemoteDevice(address)
        val s = device.createRfcommSocketToServiceRecord(uuid)
        BluetoothAdapter.getDefaultAdapter().cancelDiscovery()
        s.connect()
        socket = s
        input = s.inputStream
        output = s.outputStream
    }

    override suspend fun close() {
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { socket?.close() }
        socket = null
        input = null
        output = null
    }
}
