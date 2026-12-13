package dev.headunits.obd.core.trip

import dev.headunits.obd.core.model.DiagnosticTroubleCode
import dev.headunits.obd.core.model.ProductLine
import dev.headunits.obd.core.model.TripReceipt
import dev.headunits.obd.core.model.VehicleKind
import dev.headunits.obd.core.model.VehicleSnapshot
import dev.headunits.obd.core.time.Clock
import dev.headunits.obd.core.time.SystemClock
import java.time.Duration
import java.time.Instant
import java.util.UUID

/**
 * Accumulates a trip from snapshots. Speed is integrated with the trapezoidal rule; when
 * speed is missing the distance for that sample is not guessed.
 */
class TripTracker(
    private val line: ProductLine,
    private val kind: VehicleKind,
    private val clock: Clock = SystemClock,
) {
    private var startedAt: Instant? = null
    private var previousAt: Instant? = null
    private var previousSpeed: Double? = null
    private var distanceKm: Double = 0.0
    private var idleSeconds: Double = 0.0
    private var fuelLiters: Double = 0.0
    private var maxSpeed: Int = 0
    private var maxCoolant: Int? = null
    private var maxEngineTemp: Int? = null
    private var maxLean: Double? = null
    private var startBattery: Double? = null
    private var endBattery: Double? = null

    fun start(at: Instant = clock.now()) {
        if (startedAt != null) return
        startedAt = at
        previousAt = at
        previousSpeed = null
    }

    fun onSnapshot(snapshot: VehicleSnapshot) {
        if (startedAt == null) start(snapshot.timestamp)
        val now = snapshot.timestamp
        val prevAt = previousAt
        if (prevAt != null) {
            val hours = Duration.between(prevAt, now).toMillis().coerceAtLeast(0) / 3_600_000.0
            val speed = snapshot.speedKph?.toDouble()
            val prevSpeed = previousSpeed
            if (speed != null) {
                if (prevSpeed != null) {
                    distanceKm += (prevSpeed + speed) / 2.0 * hours
                }
                if (speed < 0.5 && (snapshot.rpm ?: 0) > 0) idleSeconds += hours * 3600.0
            }
            snapshot.fuelRateLph?.let { fuelLiters += it * hours }
        }
        snapshot.speedKph?.let { maxSpeed = maxOf(maxSpeed, it) }
        snapshot.coolantC?.let { maxCoolant = maxOf(maxCoolant ?: it, it) }
        snapshot.engineTempC?.let { maxEngineTemp = maxOf(maxEngineTemp ?: it, it) }
        snapshot.leanAngleDeg?.let { maxLean = maxOf(maxLean ?: it, it) }
        if (startBattery == null) startBattery = snapshot.batteryVolts
        snapshot.batteryVolts?.let { endBattery = it }
        previousAt = now
        previousSpeed = snapshot.speedKph?.toDouble()
    }

    fun finish(
        at: Instant = clock.now(),
        newDtcs: List<DiagnosticTroubleCode> = emptyList(),
    ): TripReceipt? {
        val start = startedAt ?: return null
        val end = if (at.isBefore(start)) start else at
        val seconds = Duration.between(start, end).seconds.coerceAtLeast(0)
        val hours = seconds / 3600.0
        val avg = if (hours > 0) distanceKm / hours else 0.0
        val receipt = TripReceipt(
            id = UUID.randomUUID().toString(),
            line = line,
            kind = kind,
            startedAt = start,
            endedAt = end,
            distanceKm = distanceKm,
            durationSeconds = seconds,
            idleSeconds = idleSeconds.toLong(),
            avgSpeedKph = avg,
            maxSpeedKph = maxSpeed,
            fuelUsedLiters = fuelLiters.takeIf { it > 0 },
            fuelEconomyLp100km = if (distanceKm > 0.01 && fuelLiters > 0) fuelLiters * 100 / distanceKm else null,
            maxCoolantC = maxCoolant,
            maxEngineTempC = maxEngineTemp,
            startBatteryVolts = startBattery,
            endBatteryVolts = endBattery,
            maxLeanDeg = maxLean,
            newDtcs = newDtcs,
        )
        reset()
        return receipt
    }

    private fun reset() {
        startedAt = null
        previousAt = null
        previousSpeed = null
        distanceKm = 0.0
        idleSeconds = 0.0
        fuelLiters = 0.0
        maxSpeed = 0
        maxCoolant = null
        maxEngineTemp = null
        maxLean = null
        startBattery = null
        endBattery = null
    }
}
