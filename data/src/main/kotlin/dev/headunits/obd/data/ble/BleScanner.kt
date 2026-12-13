package dev.headunits.obd.data.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import dev.headunits.obd.core.model.SourceKind
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.concurrent.ConcurrentHashMap

data class DiscoveredDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val source: SourceKind,
)

/** Platform BLE scan. Discovery is intentionally separate from the GATT transport. */
class BleScanner(context: Context) {
    private val appContext = context.applicationContext

    @SuppressLint("MissingPermission")
    fun scan(): Flow<List<DiscoveredDevice>> = callbackFlow {
        val adapter = BluetoothAdapter.getDefaultAdapter()
        val scanner = adapter?.bluetoothLeScanner
            ?: run {
                close(IllegalStateException("BLE is not available"))
                return@callbackFlow
            }
        val found = ConcurrentHashMap<String, DiscoveredDevice>()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device ?: return
                val address = device.address ?: return
                val name = runCatching { device.name }.getOrNull().orEmpty()
                val kind = if (name.contains("VK", ignoreCase = true) || name.contains("ESP", ignoreCase = true)) {
                    SourceKind.Esp32Sensor
                } else {
                    SourceKind.Elm327Ble
                }
                found[address] = DiscoveredDevice(address, name.ifBlank { address }, result.rssi, kind)
                trySend(found.values.sortedByDescending { it.rssi })
            }
        }
        scanner.startScan(null, ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), callback)
        awaitClose { runCatching { scanner.stopScan(callback) } }
    }
}
