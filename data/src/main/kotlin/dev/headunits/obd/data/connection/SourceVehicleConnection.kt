package dev.headunits.obd.data.connection

import dev.headunits.obd.core.connection.VehicleConnection
import dev.headunits.obd.core.health.AlertEngine
import dev.headunits.obd.core.health.HealthAssessor
import dev.headunits.obd.core.health.PreDriveChecker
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
import dev.headunits.obd.core.model.SourceKind
import dev.headunits.obd.core.model.TripReceipt
import dev.headunits.obd.core.model.VehicleSnapshot
import dev.headunits.obd.core.source.TelemetrySource
import dev.headunits.obd.core.time.Clock
import dev.headunits.obd.core.time.SystemClock
import dev.headunits.obd.core.trip.TripStore
import dev.headunits.obd.core.trip.TripTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Shared facade over a TelemetrySource: health, alerts, pre-drive, and trip receipts. */
class SourceVehicleConnection(
    private val source: TelemetrySource,
    private val config: ProductLineConfig,
    private val tripStore: TripStore,
    private val dtcReader: (suspend () -> Result<List<DiagnosticTroubleCode>>)? = null,
    private val clock: Clock = SystemClock,
) : VehicleConnection {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val alertEngine = AlertEngine(config.kind)
    private val assessor = HealthAssessor(config.kind)
    private val preDriveChecker = PreDriveChecker(config.kind, clock)
    private val tracker = TripTracker(config.line, config.kind, clock)
    private var tripActive = false

    private val _status = MutableStateFlow(ConnectionStatus())
    private val _snapshot = MutableStateFlow(VehicleSnapshot())
    private val _capabilities = MutableStateFlow(MetricCapabilities(config.metrics, SourceKind.Elm327Ble))
    private val _alerts = MutableStateFlow<List<Alert>>(emptyList())
    private val _health = MutableStateFlow(assessor.assess(VehicleSnapshot(), emptyList()))
    private val _preDrive = MutableStateFlow<PreDriveCheck?>(null)
    private val _history = MutableStateFlow<List<TripReceipt>>(emptyList())
    private val _lastTrip = MutableStateFlow<TripReceipt?>(null)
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

    init {
        scope.launch {
            source.status.collect { st ->
                _status.value = st
                when (st.state) {
                    ConnectionState.Connected -> if (!tripActive) {
                        tracker.start(clock.now())
                        tripActive = true
                    }
                    ConnectionState.Disconnected, ConnectionState.Error -> if (tripActive) finishTrip()
                    else -> Unit
                }
            }
        }
        scope.launch {
            source.capabilities.collect { _capabilities.value = it }
        }
        scope.launch {
            source.samples.collect { sample ->
                _snapshot.value = sample
                _alerts.value = alertEngine.evaluate(sample)
                _health.value = assessor.assess(sample, _dtcs.value)
                if (tripActive) tracker.onSnapshot(sample)
                if (_preDrive.value == null) _preDrive.value = preDriveChecker.check(sample, _dtcs.value)
            }
        }
        scope.launch { loadHistory() }
    }

    override suspend fun connect(target: ConnectionTarget): Result<Unit> {
        val result = source.connect(target)
        result.onFailure { e ->
            _status.value = ConnectionStatus(ConnectionState.Error, target.toString(), e.message)
        }
        return result
    }

    override suspend fun disconnect() {
        source.disconnect()
        finishTrip()
        _status.value = ConnectionStatus(ConnectionState.Disconnected)
    }

    override suspend fun runPreDriveCheck(): Result<PreDriveCheck> {
        val check = preDriveChecker.check(_snapshot.value, _dtcs.value)
        _preDrive.value = check
        return Result.success(check)
    }

    override suspend fun refreshDtcs(): Result<List<DiagnosticTroubleCode>> {
        val result = dtcReader?.invoke() ?: Result.success(emptyList())
        result.onSuccess {
            _dtcs.value = it
            _health.value = assessor.assess(_snapshot.value, it)
        }
        return result
    }

    private suspend fun finishTrip() {
        if (!tripActive) return
        tripActive = false
        val receipt = tracker.finish(clock.now(), _dtcs.value) ?: return
        runCatching { tripStore.append(receipt) }
        _lastTrip.value = receipt
        loadHistory()
    }

    private suspend fun loadHistory() {
        _history.value = runCatching { tripStore.recent(30) }.getOrDefault(emptyList())
        if (_lastTrip.value == null) _lastTrip.value = _history.value.firstOrNull()
    }

    fun close() {
        scope.cancel()
    }
}
