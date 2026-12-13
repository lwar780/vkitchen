package dev.headunits.obd.core.connection

import dev.headunits.obd.core.diagnostics.DtcCatalog
import dev.headunits.obd.core.health.AlertEngine
import dev.headunits.obd.core.health.HealthAssessor
import dev.headunits.obd.core.health.PreDriveChecker
import dev.headunits.obd.core.model.Alert
import dev.headunits.obd.core.model.ConnectionState
import dev.headunits.obd.core.model.ConnectionStatus
import dev.headunits.obd.core.model.ConnectionTarget
import dev.headunits.obd.core.model.DiagnosticTroubleCode
import dev.headunits.obd.core.model.HealthAssessment
import dev.headunits.obd.core.model.Metric
import dev.headunits.obd.core.model.MetricCapabilities
import dev.headunits.obd.core.model.PreDriveCheck
import dev.headunits.obd.core.model.ProductLine
import dev.headunits.obd.core.model.ProductLineConfig
import dev.headunits.obd.core.model.ProductLines
import dev.headunits.obd.core.model.SourceKind
import dev.headunits.obd.core.model.TripReceipt
import dev.headunits.obd.core.model.VehicleSnapshot
import dev.headunits.obd.core.source.SimScenario
import dev.headunits.obd.core.source.SimulatedTelemetrySource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID

/**
 * Offline demo for previews, first-run onboarding, and screenshots. It implements the same
 * facade as the real connection so no screen needs a demo-only branch.
 */
class DemoVehicleConnection(
    private val config: ProductLineConfig = ProductLines.Auto,
    private val scenario: SimScenario = SimScenario.Normal,
) : VehicleConnection {
    private val source = SimulatedTelemetrySource(config, scenario)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val alertEngine = AlertEngine(config.kind)
    private val assessor = HealthAssessor(config.kind)
    private val preDriveChecker = PreDriveChecker(config.kind)

    private val seededDtcs: List<DiagnosticTroubleCode> =
        if (scenario == SimScenario.Dtc) listOf(DtcCatalog.describe("P0133")) else emptyList()

    private val _status = MutableStateFlow(ConnectionStatus(ConnectionState.Connected, "Demo drive"))
    private val _snapshot = MutableStateFlow(VehicleSnapshot())
    private val _capabilities = MutableStateFlow(MetricCapabilities(config.metrics, SourceKind.Demo))
    private val _alerts = MutableStateFlow<List<Alert>>(emptyList())
    private val _health = MutableStateFlow(assessor.assess(VehicleSnapshot(), seededDtcs))
    private val _preDrive = MutableStateFlow<PreDriveCheck?>(null)
    private val _history = MutableStateFlow(seedTrips())
    private val _lastTrip = MutableStateFlow(_history.value.firstOrNull())
    private val _dtcs = MutableStateFlow(seededDtcs)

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
        _preDrive.value = preDriveChecker.check(_snapshot.value, seededDtcs)
        scope.launch { source.connect(ConnectionTarget.Demo) }
        scope.launch {
            source.status.collect { _status.value = it }
        }
        scope.launch {
            source.samples.collect { sample ->
                _snapshot.value = sample
                _capabilities.value = source.capabilities.value
                _alerts.value = alertEngine.evaluate(sample)
                _health.value = assessor.assess(sample, _dtcs.value)
                if (_preDrive.value == null) {
                    _preDrive.value = preDriveChecker.check(sample, _dtcs.value)
                }
            }
        }
    }

    override suspend fun connect(target: ConnectionTarget): Result<Unit> = source.connect(target)

    override suspend fun disconnect() {
        source.disconnect()
        _status.value = ConnectionStatus(ConnectionState.Disconnected)
    }

    override suspend fun runPreDriveCheck(): Result<PreDriveCheck> {
        val check = preDriveChecker.check(_snapshot.value, _dtcs.value)
        _preDrive.value = check
        return Result.success(check)
    }

    override suspend fun refreshDtcs(): Result<List<DiagnosticTroubleCode>> = Result.success(_dtcs.value)

    private fun seedTrips(): List<TripReceipt> {
        val now = Instant.now()
        val isRider = config.line == ProductLine.Rider
        return listOf(
            TripReceipt(
                id = UUID.randomUUID().toString(),
                line = config.line,
                kind = config.kind,
                startedAt = now.minusSeconds(3_600),
                endedAt = now.minusSeconds(1_200),
                distanceKm = if (isRider) 8.6 else 12.4,
                durationSeconds = 2_400,
                idleSeconds = 300,
                avgSpeedKph = if (isRider) 24.6 else 31.0,
                maxSpeedKph = if (isRider) 54 else 62,
                fuelUsedLiters = if (isRider) null else 0.77,
                fuelEconomyLp100km = if (isRider) null else 6.2,
                maxCoolantC = if (isRider) null else 91,
                maxEngineTempC = if (isRider) 88 else null,
                startBatteryVolts = 12.4,
                endBatteryVolts = 13.9,
                maxLeanDeg = if (isRider) 24.0 else null,
                newDtcs = emptyList(),
            ),
            TripReceipt(
                id = UUID.randomUUID().toString(),
                line = config.line,
                kind = config.kind,
                startedAt = now.minusSeconds(90_000),
                endedAt = now.minusSeconds(88_000),
                distanceKm = if (isRider) 6.1 else 18.2,
                durationSeconds = 1_800,
                idleSeconds = 220,
                avgSpeedKph = if (isRider) 22.0 else 36.4,
                maxSpeedKph = if (isRider) 48 else 74,
                fuelUsedLiters = if (isRider) null else 1.1,
                fuelEconomyLp100km = if (isRider) null else 6.0,
                maxCoolantC = if (isRider) null else 89,
                maxEngineTempC = if (isRider) 84 else null,
                startBatteryVolts = 12.5,
                endBatteryVolts = 13.8,
                maxLeanDeg = if (isRider) 19.0 else null,
            ),
        )
    }

    fun stop() {
        scope.cancel()
    }
}
