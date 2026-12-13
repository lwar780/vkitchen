package dev.headunits.obd.data.transport

import android.content.Context
import dev.headunits.obd.data.ble.BleUart
import dev.headunits.obd.data.ble.BleUartProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** ESP32 sensor kit (VK1 lines) over a BLE UART bridge. */
class Esp32LineTransport(context: Context) : LineTransport {
    private val uart = BleUart(
        context,
        BleUartProfile.ESP32_SERVICE,
        BleUartProfile.ESP32_RX,
        BleUartProfile.ESP32_TX,
    )

    override val lines: Flow<String> = flow {
        val accumulator = LineAccumulator()
        uart.notifications.collect { chunk ->
            accumulator.append(String(chunk)).forEach { emit(it) }
        }
    }

    override suspend fun connect(address: String) {
        uart.connect(address).getOrThrow()
    }

    override suspend fun close() {
        uart.close()
    }
}
