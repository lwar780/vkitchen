package dev.headunits.obd.core.source

import dev.headunits.obd.core.model.ConnectionStatus
import dev.headunits.obd.core.model.ConnectionTarget
import dev.headunits.obd.core.model.MetricCapabilities
import dev.headunits.obd.core.model.VehicleSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** A source of live vehicle samples: ELM327, ESP32 sensor kit, or a simulator. */
interface TelemetrySource {
    val status: StateFlow<ConnectionStatus>
    val samples: Flow<VehicleSnapshot>
    val capabilities: StateFlow<MetricCapabilities>

    suspend fun connect(target: ConnectionTarget): Result<Unit>
    suspend fun disconnect()
}
