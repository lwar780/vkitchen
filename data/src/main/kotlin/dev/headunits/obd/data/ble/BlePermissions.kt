package dev.headunits.obd.data.ble

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** Runtime BLE permission matrix. API 31+ uses the nearby-devices permissions. */
object BlePermissions {
    fun requiredForSdk(sdk: Int = Build.VERSION.SDK_INT): List<String> = if (sdk >= Build.VERSION_CODES.S) {
        listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        listOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun hasPermissions(context: Context): Boolean = requiredForSdk().all {
        context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
    }
}
