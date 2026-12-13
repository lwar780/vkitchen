package dev.headunits.obd.data.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.UUID

/**
 * Minimal GATT UART client. It connects, discovers the configured service, enables
 * notifications and exposes raw notification chunks. ELM and VK1 framing live above it.
 */
class BleUart(
    context: Context,
    private val serviceUuid: UUID,
    private val rxUuid: UUID,
    private val txUuid: UUID,
) {
    private val appContext = context.applicationContext
    private val _notifications = MutableSharedFlow<ByteArray>(extraBufferCapacity = 64)
    val notifications: SharedFlow<ByteArray> = _notifications.asSharedFlow()

    private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var pending: CompletableDeferred<Result<Unit>>? = null

    @SuppressLint("MissingPermission")
    suspend fun connect(address: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (gatt != null) return@withContext Result.success(Unit)
        val adapter = BluetoothAdapter.getDefaultAdapter()
            ?: return@withContext Result.failure(IllegalStateException("Bluetooth is not available"))
        val device: BluetoothDevice = adapter.getRemoteDevice(address)
        val deferred = CompletableDeferred<Result<Unit>>()
        pending = deferred
        val callback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    pending?.complete(Result.failure(IllegalStateException("GATT disconnected")))
                    pending = null
                    if (gatt === g) gatt = null
                }
            }

            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    pending?.complete(Result.failure(IllegalStateException("Service discovery failed: $status")))
                    pending = null
                    return
                }
                val service = g.getService(serviceUuid)
                if (service == null) {
                    pending?.complete(Result.failure(IllegalStateException("UART service not found")))
                    pending = null
                    return
                }
                writeChar = service.getCharacteristic(rxUuid)
                val notifyChar = service.getCharacteristic(txUuid)
                if (writeChar == null || notifyChar == null) {
                    pending?.complete(Result.failure(IllegalStateException("UART characteristics not found")))
                    pending = null
                    return
                }
                g.setCharacteristicNotification(notifyChar, true)
                val descriptor = notifyChar.getDescriptor(DESCRIPTOR_UUID)
                if (descriptor != null) {
                    @Suppress("DEPRECATION")
                    descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION")
                    g.writeDescriptor(descriptor)
                }
                pending?.complete(Result.success(Unit))
                pending = null
            }

            @Deprecated("Deprecated in Java")
            override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                @Suppress("DEPRECATION")
                characteristic.value?.let { _notifications.tryEmit(it) }
            }

            override fun onCharacteristicChanged(
                g: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray,
            ) {
                _notifications.tryEmit(value)
            }
        }
        gatt = device.connectGatt(appContext, false, callback, BluetoothDevice.TRANSPORT_LE)
        if (gatt == null) {
            pending = null
            return@withContext Result.failure(IllegalStateException("Could not open GATT"))
        }
        try {
            withTimeout(12_000) { deferred.await() }
        } catch (t: Throwable) {
            close()
            Result.failure(t)
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun write(bytes: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        val g = gatt ?: return@withContext Result.failure(IllegalStateException("Not connected"))
        val c = writeChar ?: return@withContext Result.failure(IllegalStateException("UART write characteristic missing"))
        c.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        @Suppress("DEPRECATION")
        c.value = bytes
        @Suppress("DEPRECATION")
        if (g.writeCharacteristic(c)) Result.success(Unit) else Result.failure(IllegalStateException("writeCharacteristic failed"))
    }

    @SuppressLint("MissingPermission")
    fun close() {
        runCatching { gatt?.disconnect() }
        runCatching { gatt?.close() }
        gatt = null
        writeChar = null
        pending?.cancel()
        pending = null
    }

    private companion object {
        val DESCRIPTOR_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
