package dev.headunits.obd.data.ble

import android.Manifest
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BlePermissionsTest {
    @Test
    fun `pre-31 needs location`() {
        assertThat(BlePermissions.requiredForSdk(30)).containsExactly(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    @Test
    fun `31 plus needs nearby device permissions`() {
        assertThat(BlePermissions.requiredForSdk(31)).containsExactly(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
        )
    }
}
