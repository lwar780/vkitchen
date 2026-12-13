package dev.headunits.obd.data.source

import dev.headunits.obd.core.model.ConnectionState
import dev.headunits.obd.core.model.ConnectionStatus
import dev.headunits.obd.core.model.ConnectionTarget
import dev.headunits.obd.core.model.Metric
import dev.headunits.obd.core.model.MetricCapabilities
import dev.headunits.obd.core.model.ProductLineConfig
import dev.headunits.obd.core.model.SourceKind
import dev.headunits.obd.core.model.VehicleSnapshot
import dev.headunits.obd.core.sensor.SensorFrameParser
import dev.headunits.obd.core.source.TelemetrySource
import dev.headunits.obd.data.transport.LineTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** ESP32 sensor-kit source. Parses VK1 lines and ignores malformed ones. */
class Esp32SensorTelemetrySource(
    private val lineTransport: LineTransport,
    private val config: ProductLineConfig,
) : TelemetrySource {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val _status = MutableStateFlow(ConnectionStatus(ConnectionState.Disconnected))
    private val _samples = MutableSharedFlow<VehicleSnapshot>(replay = 1, extraBufferCapacity = 16)
    private val _capabilities = MutableStateFlow(MetricCapabilities(config.metrics, SourceKind.Esp32Sensor))

    override val status: StateFlow<ConnectionStatus> = _status.asStateFlow()
    override val samples: Flow<VehicleSnapshot> = _samples.asSharedFlow()
    override val capabilities: StateFlow<MetricCapabilities> = _capabilities.asStateFlow()

    override suspend fun connect(target: ConnectionTarget): Result<Unit> {
        val sensor = target as? ConnectionTarget.SensorBle
            ?: return Result.failure(IllegalArgumentException("SensorBle target required"))
        return runCatching {
            _status.value = ConnectionStatus(ConnectionState.Connecting, sensor.name.ifBlank { sensor.address })
            lineTransport.connect(sensor.address)
            _status.value = ConnectionStatus(ConnectionState.Connected, sensor.name.ifBlank { sensor.address })
            job?.cancel()
            job = scope.launch {
                val seen = mutableSetOf<Metric>()
                lineTransport.lines.collect { line ->
                    SensorFrameParser.parse(line).getOrNull()?.let { frame ->
                        seen += frame.values.keys
                        _capabilities.value = MetricCapabilities(seen.toSet() + Metric.Speed, SourceKind.Esp32Sensor)
                        _samples.emit(frame.toSnapshot())
                    }
                }
            }
            Unit
        }.onFailure {
            _status.value = ConnectionStatus(ConnectionState.Error, sensor.address, it.message)
        }
    }

    override suspend fun disconnect() {
        job?.cancel()
        job = null
        runCatching { lineTransport.close() }
        _status.value = ConnectionStatus(ConnectionState.Disconnected)
    }
}
