package dev.headunits.obd.data.connection

import android.content.Context
import dev.headunits.obd.core.connection.DemoVehicleConnection
import dev.headunits.obd.core.connection.VehicleConnection
import dev.headunits.obd.core.model.Alert
import dev.headunits.obd.core.model.ConnectionState
import dev.headunits.obd.core.model.ConnectionStatus
import dev.headunits.obd.core.model.ConnectionTarget
import dev.headunits.obd.core.model.DiagnosticTroubleCode
import dev.headunits.obd.core.model.HealthAssessment
import dev.headunits.obd.core.model.MetricCapabilities
import dev.headunits.obd.core.model.PreDriveCheck
import dev.headunits.obd.core.model.ProductLine
import dev.headunits.obd.core.model.ProductLineConfig
import dev.headunits.obd.core.model.TripReceipt
import dev.headunits.obd.core.model.VehicleSnapshot
import dev.headunits.obd.core.trip.TripStore
import dev.headunits.obd.data.source.Elm327TelemetrySource
import dev.headunits.obd.data.source.Esp32SensorTelemetrySource
import dev.headunits.obd.data.transport.TransportFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * One long-lived facade for the app. It starts in demo mode and swaps to a real source on
 * connect; the ViewModel never has to be recreated when the target changes.
 */
class AppVehicleConnection(
    context: Context,
    private val config: ProductLineConfig,
    private val tripStore: TripStore,
) : VehicleConnection {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var delegate: VehicleConnection? = null
    private var jobs: List<Job> = emptyList()

    private val _status = MutableStateFlow(ConnectionStatus())
    private val _snapshot = MutableStateFlow(VehicleSnapshot())
    private val _capabilities = MutableStateFlow(MetricCapabilities(config.metrics, dev.headunits.obd.core.model.SourceKind.Demo))
    private val _alerts = MutableStateFlow<List<Alert>>(emptyList())
    private val _health = MutableStateFlow(HealthAssessment(dev.headunits.obd.core.model.HealthState.Good, "All systems normal"))
    private val _preDrive = MutableStateFlow<PreDriveCheck?>(null)
    private val _lastTrip = MutableStateFlow<TripReceipt?>(null)
    private val _history = MutableStateFlow<List<TripReceipt>>(emptyList())
    private val _dtcs = MutableStateFlow<List<DiagnosticTroubleCode>>(emptyList())

    override val line: ProductLine = config.line
    override val status: StateFlow<ConnectionStatus> = _status.asStateFlow()
    override val snapshot: StateFlow<VehicleSnapshot> = _snapshot.asStateFlow()
    override val capabilities: StateFlow<MetricCapabilities> = _capabilities.asStateFlow()
    override val alerts: StateFlow<List<Alert>> = _alerts.asStateFlow()
    override val health: StateFlow<HealthAssessment> = _health.asStateFlow()
    override val preDrive: StateFlow<PreDriveCheck?> = _preDrive.asStateFlow()
    override val lastTrip: StateFlow<TripReceipt?> = _lastTrip.asStateFlow()
    override val history: StateFlow<List<TripReceipt>> = _history.asStateFlow()
    override val dtcs: StateFlow<List<DiagnosticTroubleCode>> = _dtcs.asStateFlow()

    override suspend fun connect(target: ConnectionTarget): Result<Unit> {
        (delegate as? DemoVehicleConnection)?.stop()
        delegate = when (target) {
            ConnectionTarget.Demo -> DemoVehicleConnection(config)
            is ConnectionTarget.SensorBle -> SourceVehicleConnection(
                source = Esp32SensorTelemetrySource(TransportFactory.createLine(appContext), config),
                config = config,
                tripStore = tripStore,
            )
            else -> {
                val source = Elm327TelemetrySource(TransportFactory.createElm(appContext, target), config)
                SourceVehicleConnection(
                    source = source,
                    config = config,
                    tripStore = tripStore,
                    dtcReader = { source.readDtcs() },
                )
            }
        }
        bind()
        val active = delegate ?: return Result.failure(IllegalStateException("No connection"))
        val result = active.connect(target)
        result.onFailure { e ->
            _status.value = ConnectionStatus(ConnectionState.Error, target.toString(), e.message)
        }
        return result
    }

    override suspend fun disconnect() {
        delegate?.disconnect()
        _status.value = ConnectionStatus(ConnectionState.Disconnected)
    }

    override suspend fun runPreDriveCheck(): Result<PreDriveCheck> =
        delegate?.runPreDriveCheck() ?: Result.failure(IllegalStateException("Not connected"))

    override suspend fun refreshDtcs(): Result<List<DiagnosticTroubleCode>> =
        delegate?.refreshDtcs() ?: Result.success(emptyList())

    private fun bind() {
        val active = delegate ?: return
        jobs.forEach { it.cancel() }
        jobs = listOf(
            scope.launch { active.status.collect { _status.value = it } },
            scope.launch { active.snapshot.collect { _snapshot.value = it } },
            scope.launch { active.capabilities.collect { _capabilities.value = it } },
            scope.launch { active.alerts.collect { _alerts.value = it } },
            scope.launch { active.health.collect { _health.value = it } },
            scope.launch { active.preDrive.collect { _preDrive.value = it } },
            scope.launch { active.lastTrip.collect { _lastTrip.value = it } },
            scope.launch { active.history.collect { _history.value = it } },
            scope.launch { active.dtcs.collect { _dtcs.value = it } },
        )
    }
}
