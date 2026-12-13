package dev.headunits.obd.data.source

import dev.headunits.obd.core.diagnostics.DtcCatalog
import dev.headunits.obd.core.model.ConnectionState
import dev.headunits.obd.core.model.ConnectionStatus
import dev.headunits.obd.core.model.ConnectionTarget
import dev.headunits.obd.core.model.DiagnosticTroubleCode
import dev.headunits.obd.core.model.MetricCapabilities
import dev.headunits.obd.core.model.ProductLineConfig
import dev.headunits.obd.core.model.SourceKind
import dev.headunits.obd.core.model.VehicleSnapshot
import dev.headunits.obd.core.obd.Elm327Client
import dev.headunits.obd.core.obd.ElmTransport
import dev.headunits.obd.core.obd.PidScheduler
import dev.headunits.obd.core.source.TelemetrySource
import dev.headunits.obd.core.time.Clock
import dev.headunits.obd.core.time.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel

/** ELM327 telemetry source. Owns the client and the PID polling loop. */
class Elm327TelemetrySource(
    private val transport: ElmTransport,
    private val config: ProductLineConfig,
    private val clock: Clock = SystemClock,
) : TelemetrySource {
    private val client = Elm327Client(transport)
    private val scheduler = PidScheduler(client, config, clock)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    private val _status = MutableStateFlow(ConnectionStatus(ConnectionState.Disconnected))
    private val _samples = MutableSharedFlow<VehicleSnapshot>(replay = 1, extraBufferCapacity = 16)
    private val _capabilities = MutableStateFlow(MetricCapabilities(config.metrics, SourceKind.Elm327Ble))

    override val status: StateFlow<ConnectionStatus> = _status.asStateFlow()
    override val samples: Flow<VehicleSnapshot> = _samples.asSharedFlow()
    override val capabilities: StateFlow<MetricCapabilities> = _capabilities.asStateFlow()

    override suspend fun connect(target: ConnectionTarget): Result<Unit> {
        _status.value = ConnectionStatus(ConnectionState.Initializing, target.toString())
        val init = client.initialize()
        if (init.isFailure) {
            _status.value = ConnectionStatus(ConnectionState.Error, target.toString(), init.exceptionOrNull()?.message)
            return Result.failure(init.exceptionOrNull() ?: IllegalStateException("ELM init failed"))
        }
        val source = when (target) {
            is ConnectionTarget.Tcp -> SourceKind.Elm327Tcp
            is ConnectionTarget.Spp -> SourceKind.Elm327Spp
            else -> SourceKind.Elm327Ble
        }
        _capabilities.value = MetricCapabilities(config.metrics, source)
        _status.value = ConnectionStatus(ConnectionState.Connected, target.toString())
        job?.cancel()
        job = scope.launch {
            scheduler.snapshots(scope).collect { _samples.emit(it) }
        }
        return Result.success(Unit)
    }

    override suspend fun disconnect() {
        job?.cancel()
        job = null
        runCatching { transport.close() }
        _status.value = ConnectionStatus(ConnectionState.Disconnected)
    }

    suspend fun readDtcs(): Result<List<DiagnosticTroubleCode>> =
        client.readDtcs().map { codes -> codes.map(DtcCatalog::describe) }

    suspend fun close() {
        job?.cancel()
        scope.cancel()
        runCatching { transport.close() }
    }
}
