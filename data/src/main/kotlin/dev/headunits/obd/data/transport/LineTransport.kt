package dev.headunits.obd.data.transport

import kotlinx.coroutines.flow.Flow

/** Newline-delimited transport used by the ESP32 sensor kit (VK1 lines). */
interface LineTransport {
    val lines: Flow<String>
    suspend fun connect(address: String)
    suspend fun close()
}
