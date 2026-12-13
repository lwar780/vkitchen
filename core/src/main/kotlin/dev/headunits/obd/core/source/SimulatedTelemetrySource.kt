package dev.headunits.obd.core.source

import dev.headunits.obd.core.model.ConnectionState
import dev.headunits.obd.core.model.ConnectionStatus
import dev.headunits.obd.core.model.ConnectionTarget
import dev.headunits.obd.core.model.Metric
import dev.headunits.obd.core.model.MetricCapabilities
import dev.headunits.obd.core.model.ProductLineConfig
import dev.headunits.obd.core.model.ProductLines
import dev.headunits.obd.core.model.SourceKind
import dev.headunits.obd.core.model.VehicleKind
import dev.headunits.obd.core.model.VehicleSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import kotlin.math.sin
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Deterministic demo source. It is deliberately plausible, not a physics model: a warm
 * idle, a short pull, then a cruise. Scenarios inject the failure the UI needs to explain.
 */
class SimulatedTelemetrySource(
    private val config: ProductLineConfig = ProductLines.Auto,
    private val scenario: SimScenario = SimScenario.Normal,
    private val tick: Duration = 250.milliseconds,
) : TelemetrySource {
    private val _status = MutableStateFlow(ConnectionStatus(ConnectionState.Disconnected))
    private val _capabilities = MutableStateFlow(
        MetricCapabilities(config.metrics, SourceKind.Demo),
    )
    private val _samples = MutableSharedFlow<VehicleSnapshot>(replay = 1, extraBufferCapacity = 8)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var t = 0.0

    override val status: StateFlow<ConnectionStatus> = _status.asStateFlow()
    override val samples: Flow<VehicleSnapshot> = _samples.asSharedFlow()
    override val capabilities: StateFlow<MetricCapabilities> = _capabilities.asStateFlow()

    override suspend fun connect(target: ConnectionTarget): Result<Unit> {
        if (job?.isActive == true) return Result.success(Unit)
        _status.value = ConnectionStatus(ConnectionState.Connected, "Demo drive")
        job = scope.launch {
            while (isActive) {
                _samples.emit(nextSnapshot())
                delay(tick)
            }
        }
        return Result.success(Unit)
    }

    override suspend fun disconnect() {
        job?.cancel()
        job = null
        _status.value = ConnectionStatus(ConnectionState.Disconnected)
    }

    private fun nextSnapshot(): VehicleSnapshot {
        t += tick.inWholeMilliseconds / 1000.0
        val cycle = (t % 40.0) / 40.0
        val speed = if (config.kind == VehicleKind.TwoWheeler) {
            (18 + 22 * sin(t / 3.0)).coerceIn(0.0, 54.0)
        } else {
            (12 + 48 * (0.5 - 0.5 * kotlin.math.cos(cycle * 6.283))).coerceIn(0.0, 62.0)
        }
        val rpm = (750 + speed * 42).toInt()
        val hot = scenario == SimScenario.Overheat
        val low = scenario == SimScenario.LowBattery
        val coolant = if (config.kind == VehicleKind.FourWheeler) {
            (82 + (if (hot) 30 else 4) * cycle).toInt()
        } else null
        val engineTemp = if (config.kind == VehicleKind.TwoWheeler) {
            (72 + (if (hot) 45 else 6) * cycle).toInt()
        } else null
        val volts = if (low) 11.6 - 0.1 * cycle else 13.8 + 0.1 * sin(t)
        val lean = if (config.kind == VehicleKind.TwoWheeler) 12 + 9 * sin(t / 2.2) else null
        return VehicleSnapshot(
            timestamp = Instant.now(),
            speedKph = speed.toInt(),
            rpm = rpm,
            coolantC = coolant,
            engineTempC = engineTemp,
            intakeC = if (config.kind == VehicleKind.FourWheeler) 38 else null,
            throttlePct = (speed / 70.0 * 100).coerceIn(0.0, 100.0),
            batteryVolts = volts,
            fuelRateLph = if (config.kind == VehicleKind.FourWheeler) 2.2 + speed * 0.06 else null,
            fuelLevelPct = if (config.kind == VehicleKind.FourWheeler) 62.0 else null,
            engineLoadPct = if (config.kind == VehicleKind.FourWheeler) 20 + speed else null,
            mafGps = if (config.kind == VehicleKind.FourWheeler) 4.0 + speed * 0.15 else null,
            shortFuelTrimPct = if (config.kind == VehicleKind.FourWheeler) 1.5 else null,
            longFuelTrimPct = if (config.kind == VehicleKind.FourWheeler) -2.0 else null,
            leanAngleDeg = lean,
            odometerKm = if (config.kind == VehicleKind.TwoWheeler) 12_345.0 + t / 60 else null,
        )
    }
}
