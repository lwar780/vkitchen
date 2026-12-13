package dev.headunits.obd.core.sensor

import dev.headunits.obd.core.model.Metric
import dev.headunits.obd.core.model.VehicleSnapshot
import java.time.Instant

/**
 * One ESP32 sensor-kit sample. [values] is sparse: a key that is absent was not measured.
 * The wire format is intentionally small and debuggable:
 *
 * `VK1|1700000000000|42|speed=42|rpm=3200|engineTempC=78|batteryV=12.4|leanDeg=18`
 */
data class SensorFrame(
    val timestamp: Instant,
    val sequence: Long?,
    val values: Map<Metric, Double>,
) {
    fun toSnapshot(): VehicleSnapshot = VehicleSnapshot(
        timestamp = timestamp,
        speedKph = values[Metric.Speed]?.toInt(),
        rpm = values[Metric.Rpm]?.toInt(),
        coolantC = values[Metric.CoolantC]?.toInt(),
        engineTempC = values[Metric.EngineTempC]?.toInt(),
        intakeC = values[Metric.IntakeC]?.toInt(),
        throttlePct = values[Metric.ThrottlePct],
        batteryVolts = values[Metric.BatteryVolts],
        fuelRateLph = values[Metric.FuelRateLph],
        fuelLevelPct = values[Metric.FuelLevelPct],
        engineLoadPct = values[Metric.EngineLoadPct],
        mafGps = values[Metric.MafGps],
        shortFuelTrimPct = values[Metric.ShortFuelTrimPct],
        longFuelTrimPct = values[Metric.LongFuelTrimPct],
        leanAngleDeg = values[Metric.LeanAngleDeg],
        odometerKm = values[Metric.OdometerKm],
    )
}
