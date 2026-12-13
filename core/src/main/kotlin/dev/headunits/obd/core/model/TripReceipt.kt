package dev.headunits.obd.core.model

import java.time.Instant

/** Summary of a completed drive, persisted for history. */
data class TripReceipt(
    val id: String,
    val line: ProductLine,
    val kind: VehicleKind,
    val startedAt: Instant,
    val endedAt: Instant,
    val distanceKm: Double,
    val durationSeconds: Long,
    val idleSeconds: Long,
    val avgSpeedKph: Double,
    val maxSpeedKph: Int,
    val fuelUsedLiters: Double? = null,
    val fuelEconomyLp100km: Double? = null,
    val maxCoolantC: Int? = null,
    val maxEngineTempC: Int? = null,
    val startBatteryVolts: Double? = null,
    val endBatteryVolts: Double? = null,
    val maxLeanDeg: Double? = null,
    val newDtcs: List<DiagnosticTroubleCode> = emptyList(),
)
