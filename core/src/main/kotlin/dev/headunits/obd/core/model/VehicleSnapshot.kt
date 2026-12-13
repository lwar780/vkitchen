package dev.headunits.obd.core.model

import java.time.Instant

/**
 * One point-in-time view of the vehicle. `null` means "not measured", never zero, so the
 * UI can distinguish a genuine 0 km/h from a missing speed reading.
 */
data class VehicleSnapshot(
    val timestamp: Instant = Instant.now(),
    val speedKph: Int? = null,
    val rpm: Int? = null,
    val coolantC: Int? = null,
    val engineTempC: Int? = null,
    val intakeC: Int? = null,
    val throttlePct: Double? = null,
    val batteryVolts: Double? = null,
    val fuelRateLph: Double? = null,
    val fuelLevelPct: Double? = null,
    val engineLoadPct: Double? = null,
    val mafGps: Double? = null,
    val shortFuelTrimPct: Double? = null,
    val longFuelTrimPct: Double? = null,
    val leanAngleDeg: Double? = null,
    val odometerKm: Double? = null,
)
