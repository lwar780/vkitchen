package dev.headunits.obd.core.model

enum class ConnectionState { Disconnected, Scanning, Connecting, Initializing, Connected, Error }

data class ConnectionStatus(
    val state: ConnectionState = ConnectionState.Disconnected,
    val targetLabel: String? = null,
    val message: String? = null,
) {
    val isConnected: Boolean get() = state == ConnectionState.Connected
    val isBusy: Boolean
        get() = state == ConnectionState.Scanning ||
            state == ConnectionState.Connecting ||
            state == ConnectionState.Initializing
}

/** How to reach the adapter. SPP is a provisional phone-side fallback (ADR-0002). */
sealed interface ConnectionTarget {
    data class Ble(
        val address: String,
        val name: String = "",
        val source: SourceKind = SourceKind.Elm327Ble,
    ) : ConnectionTarget

    data class Tcp(val host: String, val port: Int = 35000) : ConnectionTarget

    data class Spp(val address: String, val name: String = "") : ConnectionTarget // provisional

    data class SensorBle(val address: String, val name: String = "") : ConnectionTarget

    data object Demo : ConnectionTarget
}
