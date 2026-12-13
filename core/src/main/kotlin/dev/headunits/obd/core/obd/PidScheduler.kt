package dev.headunits.obd.core.obd

import dev.headunits.obd.core.model.Metric
import dev.headunits.obd.core.model.ProductLineConfig
import dev.headunits.obd.core.model.VehicleSnapshot
import dev.headunits.obd.core.time.Clock
import dev.headunits.obd.core.time.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds

/**
 * Polls the PIDs the product line cares about, respecting per-PID intervals. A failed PID
 * is skipped for this sample instead of failing the whole loop; the next sample retries.
 */
class PidScheduler(
    private val client: Elm327Client,
    private val config: ProductLineConfig,
    private val clock: Clock = SystemClock,
) {
    private val pids: List<Pid> = Pids.all.filter { it.metric in config.metrics }
    private val lastPolled = mutableMapOf<String, Long>()

    fun snapshots(scope: CoroutineScope): Flow<VehicleSnapshot> = flow {
        while (currentCoroutineContext().isActive) {
            val now = clock.now().toEpochMilli()
            val values = mutableMapOf<Metric, Double>()
            for (pid in pids) {
                val min = maxOf(pid.minInterval, intervalFor(pid)).inWholeMilliseconds
                val last = lastPolled[pid.name] ?: 0L
                if (now - last < min) continue
                lastPolled[pid.name] = now
                client.query(pid).getOrNull()?.let { bytes ->
                    decode(pid, bytes)?.let { values[pid.metric] = it }
                }
            }
            emit(values.toSnapshot())
            delay(50.milliseconds)
        }
    }.flowOn(Dispatchers.IO)

    private fun intervalFor(pid: Pid): kotlin.time.Duration = when (pid) {
        Pids.RPM -> config.pollProfile.rpm
        Pids.Speed -> config.pollProfile.speed
        Pids.Coolant, Pids.Intake -> config.pollProfile.temperature
        Pids.ControlModuleVolts -> config.pollProfile.battery
        Pids.FuelRate, Pids.FuelLevel -> config.pollProfile.fuel
        Pids.ShortFuelTrim, Pids.LongFuelTrim -> config.pollProfile.trims
        else -> pid.minInterval
    }

    private fun decode(pid: Pid, bytes: ByteArray): Double? = when (pid) {
        Pids.RPM -> PidDecoders.rpm(bytes)?.toDouble()
        Pids.Speed -> PidDecoders.speedKph(bytes)?.toDouble()
        Pids.Coolant -> PidDecoders.coolantC(bytes)?.toDouble()
        Pids.Intake -> PidDecoders.intakeC(bytes)?.toDouble()
        Pids.Throttle -> PidDecoders.throttlePct(bytes)
        Pids.ControlModuleVolts -> PidDecoders.controlModuleVolts(bytes)
        Pids.FuelRate -> PidDecoders.fuelRateLph(bytes)
        Pids.FuelLevel -> PidDecoders.fuelLevelPct(bytes)
        Pids.EngineLoad -> PidDecoders.engineLoadPct(bytes)
        Pids.Maf -> PidDecoders.mafGps(bytes)
        Pids.ShortFuelTrim -> PidDecoders.shortFuelTrimPct(bytes)
        Pids.LongFuelTrim -> PidDecoders.longFuelTrimPct(bytes)
        else -> null
    }

    private fun Map<Metric, Double>.toSnapshot(): VehicleSnapshot = VehicleSnapshot(
        timestamp = clock.now(),
        speedKph = get(Metric.Speed)?.toInt(),
        rpm = get(Metric.Rpm)?.toInt(),
        coolantC = get(Metric.CoolantC)?.toInt(),
        engineTempC = get(Metric.EngineTempC)?.toInt(),
        intakeC = get(Metric.IntakeC)?.toInt(),
        throttlePct = get(Metric.ThrottlePct),
        batteryVolts = get(Metric.BatteryVolts),
        fuelRateLph = get(Metric.FuelRateLph),
        fuelLevelPct = get(Metric.FuelLevelPct),
        engineLoadPct = get(Metric.EngineLoadPct),
        mafGps = get(Metric.MafGps),
        shortFuelTrimPct = get(Metric.ShortFuelTrimPct),
        longFuelTrimPct = get(Metric.LongFuelTrimPct),
        leanAngleDeg = get(Metric.LeanAngleDeg),
        odometerKm = get(Metric.OdometerKm),
    )
}

private val Pid.metric: Metric
    get() = when (code) {
        0x0D -> Metric.Speed
        0x0C -> Metric.Rpm
        0x05 -> Metric.CoolantC
        0x0F -> Metric.IntakeC
        0x11 -> Metric.ThrottlePct
        0x42 -> Metric.BatteryVolts
        0x5E -> Metric.FuelRateLph
        0x2F -> Metric.FuelLevelPct
        0x04 -> Metric.EngineLoadPct
        0x10 -> Metric.MafGps
        0x06 -> Metric.ShortFuelTrimPct
        0x07 -> Metric.LongFuelTrimPct
        else -> Metric.Speed
    }
