package dev.headunits.obd.data.ble

import java.util.UUID

/** UUIDs used by common transparent UART bridges and the ESP32 sensor kit. */
object BleUartProfile {
    val NORDIC_SERVICE: UUID = UUID.fromString("6E400001-B5A3-F393-E0A9-E050B0223C4E")
    val NORDIC_RX: UUID = UUID.fromString("6E400002-B5A3-F393-E0A9-E050B0223C4E")
    val NORDIC_TX: UUID = UUID.fromString("6E400003-B5A3-F393-E0A9-E050B0223C4E")

    /** Same layout, separate service for an ESP32 sensor kit. */
    val ESP32_SERVICE: UUID = UUID.fromString("7E400001-B5A3-F393-E0A9-E050B0223C4E")
    val ESP32_RX: UUID = UUID.fromString("7E400002-B5A3-F393-E0A9-E050B0223C4E")
    val ESP32_TX: UUID = UUID.fromString("7E400003-B5A3-F393-E0A9-E050B0223C4E")
}
