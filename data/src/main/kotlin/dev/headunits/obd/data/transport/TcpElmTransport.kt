package dev.headunits.obd.data.transport

import dev.headunits.obd.core.obd.ElmTransport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** ELM327 over Wi-Fi/TCP. Reads until the adapter prompt (`>`). */
class TcpElmTransport(
    private val host: String,
    private val port: Int = 35000,
    private val connectTimeoutMs: Int = 8_000,
) : ElmTransport {
    private var socket: Socket? = null
    private var reader: BufferedReader? = null
    private var writer: OutputStreamWriter? = null

    override suspend fun exchange(command: String, timeout: Duration): String = withContext(Dispatchers.IO) {
        ensureOpen()
        writer?.write(command + "\r")
        writer?.flush()
        val sb = StringBuilder()
        val deadline = System.currentTimeMillis() + timeout.inWholeMilliseconds
        while (System.currentTimeMillis() < deadline) {
            val available = reader?.ready() == true
            if (available) {
                val c = reader?.read()?.toChar() ?: break
                sb.append(c)
                if (c == '>') return@withContext sb.toString()
            } else {
                Thread.sleep(10)
            }
        }
        if (sb.isEmpty()) error("ELM327 timeout after $timeout") else sb.toString()
    }

    private fun ensureOpen() {
        if (socket?.isConnected == true) return
        val s = Socket()
        s.connect(InetSocketAddress(host, port), connectTimeoutMs)
        socket = s
        reader = BufferedReader(InputStreamReader(s.getInputStream()))
        writer = OutputStreamWriter(s.getOutputStream())
    }

    override suspend fun close() {
        runCatching { writer?.close() }
        runCatching { reader?.close() }
        runCatching { socket?.close() }
        socket = null
        reader = null
        writer = null
    }
}
