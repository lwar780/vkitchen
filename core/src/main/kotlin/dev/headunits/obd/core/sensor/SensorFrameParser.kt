package dev.headunits.obd.core.sensor

import dev.headunits.obd.core.model.Metric
import java.time.Instant

/**
 * Parses the versioned VK1 line protocol. Unknown keys are ignored so a newer sensor kit
 * can add channels without breaking an older app. A malformed header is a failure.
 */
object SensorFrameParser {
    private val metricByKey: Map<String, Metric> = mapOf(
        "speed" to Metric.Speed,
        "rpm" to Metric.Rpm,
        "coolantC" to Metric.CoolantC,
        "engineTempC" to Metric.EngineTempC,
        "intakeC" to Metric.IntakeC,
        "throttlePct" to Metric.ThrottlePct,
        "batteryV" to Metric.BatteryVolts,
        "fuelRateLph" to Metric.FuelRateLph,
        "fuelLevelPct" to Metric.FuelLevelPct,
        "loadPct" to Metric.EngineLoadPct,
        "mafGps" to Metric.MafGps,
        "stftPct" to Metric.ShortFuelTrimPct,
        "ltftPct" to Metric.LongFuelTrimPct,
        "leanDeg" to Metric.LeanAngleDeg,
        "odometerKm" to Metric.OdometerKm,
    )

    fun parse(line: String, receivedAt: Instant = Instant.now()): Result<SensorFrame> {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("empty frame"))
        val parts = trimmed.split('|')
        if (parts.size < 3 || parts[0] != "VK1") {
            return Result.failure(IllegalArgumentException("not a VK1 frame"))
        }
        val timestamp = parts[1].toLongOrNull()?.let(Instant::ofEpochMilli) ?: receivedAt
        val sequence = parts[2].toLongOrNull()
        val values = buildMap<Metric, Double> {
            parts.drop(3).forEach { token ->
                val eq = token.indexOf('=')
                if (eq <= 0) return@forEach
                val metric = metricByKey[token.substring(0, eq)] ?: return@forEach
                val value = token.substring(eq + 1).toDoubleOrNull() ?: return@forEach
                put(metric, value)
            }
        }
        if (values.isEmpty()) return Result.failure(IllegalArgumentException("no known channels"))
        return Result.success(SensorFrame(timestamp, sequence, values))
    }
}

/** Encodes a frame for the simulator and firmware tests. Keys are stable wire names. */
object SensorLineCodec {
    private val wireNames: Map<Metric, String> = mapOf(
        Metric.Speed to "speed",
        Metric.Rpm to "rpm",
        Metric.CoolantC to "coolantC",
        Metric.EngineTempC to "engineTempC",
        Metric.IntakeC to "intakeC",
        Metric.ThrottlePct to "throttlePct",
        Metric.BatteryVolts to "batteryV",
        Metric.FuelRateLph to "fuelRateLph",
        Metric.FuelLevelPct to "fuelLevelPct",
        Metric.EngineLoadPct to "loadPct",
        Metric.MafGps to "mafGps",
        Metric.ShortFuelTrimPct to "stftPct",
        Metric.LongFuelTrimPct to "ltftPct",
        Metric.LeanAngleDeg to "leanDeg",
        Metric.OdometerKm to "odometerKm",
    )

    fun encode(frame: SensorFrame): String = buildString {
        append("VK1|")
        append(frame.timestamp.toEpochMilli())
        append('|')
        append(frame.sequence ?: 0)
        frame.values.forEach { (metric, value) ->
            val name = wireNames[metric] ?: return@forEach
            append('|').append(name).append('=').append(value)
        }
    }
}
