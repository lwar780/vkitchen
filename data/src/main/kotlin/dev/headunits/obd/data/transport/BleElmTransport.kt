package dev.headunits.obd.data.transport

import android.content.Context
import dev.headunits.obd.core.obd.ElmTransport
import dev.headunits.obd.data.ble.BleUart
import dev.headunits.obd.data.ble.BleUartProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** ELM327 over a Nordic-style BLE UART bridge. */
class BleElmTransport(
    context: Context,
    private val address: String,
) : ElmTransport {
    private val uart = BleUart(
        context,
        BleUartProfile.NORDIC_SERVICE,
        BleUartProfile.NORDIC_RX,
        BleUartProfile.NORDIC_TX,
    )
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    override suspend fun exchange(command: String, timeout: Duration): String = mutex.withLock {
        connectIfNeeded()
        val sb = StringBuilder()
        val job = scope.launch {
            uart.notifications.collect { chunk -> sb.append(String(chunk)) }
        }
        try {
            yield()
            uart.write((command + "\r").toByteArray()).getOrThrow()
            withTimeout(timeout.inWholeMilliseconds.coerceAtLeast(1_000)) {
                while (!sb.contains('>')) delay(10)
            }
            sb.toString()
        } finally {
            job.cancel()
        }
    }

    private suspend fun connectIfNeeded() {
        uart.connect(address).getOrThrow()
    }

    override suspend fun close() {
        uart.close()
        scope.cancel()
    }
}
