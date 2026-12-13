package dev.headunits.obd.core.model

import dev.headunits.obd.core.obd.PollingProfile
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Everything the pipeline can measure, regardless of which product line shows it. */
enum class Metric {
    Speed,
    Rpm,
    CoolantC,
    EngineTempC,
    IntakeC,
    ThrottlePct,
    BatteryVolts,
    FuelRateLph,
    FuelLevelPct,
    EngineLoadPct,
    MafGps,
    ShortFuelTrimPct,
    LongFuelTrimPct,
    LeanAngleDeg,
    OdometerKm,
}

/** Where telemetry came from. */
enum class SourceKind { Elm327Ble, Elm327Tcp, Elm327Spp, Esp32Sensor, Demo }

/**
 * The set of metrics the current source can actually provide. A metric that is absent is
 * unsupported, never zero.
 */
data class MetricCapabilities(
    val supported: Set<Metric>,
    val source: SourceKind,
) {
    fun supports(metric: Metric): Boolean = metric in supported

    companion object {
        val None: MetricCapabilities = MetricCapabilities(emptySet(), SourceKind.Elm327Ble)

        /**
         * Maps a J1979 supported-PID bitmap (as returned by
         * [dev.headunits.obd.core.obd.SupportedPids]) onto the metrics this app consumes.
         * PIDs that have no metric mapping are ignored.
         */
        fun fromSupportedPids(
            pids: Set<Int>,
            source: SourceKind = SourceKind.Elm327Ble,
        ): MetricCapabilities {
            val metrics = buildSet {
                if (0x0D in pids) add(Metric.Speed)
                if (0x0C in pids) add(Metric.Rpm)
                if (0x05 in pids) add(Metric.CoolantC)
                if (0x0F in pids) add(Metric.IntakeC)
                if (0x11 in pids) add(Metric.ThrottlePct)
                if (0x42 in pids) add(Metric.BatteryVolts)
                if (0x5E in pids) add(Metric.FuelRateLph)
                if (0x2F in pids) add(Metric.FuelLevelPct)
                if (0x04 in pids) add(Metric.EngineLoadPct)
                if (0x10 in pids) add(Metric.MafGps)
                if (0x06 in pids) add(Metric.ShortFuelTrimPct)
                if (0x07 in pids) add(Metric.LongFuelTrimPct)
            }
            return MetricCapabilities(metrics, source)
        }
    }
}

/** Capabilities that are not about individual PIDs. */
enum class Feature {
    FuelEconomy,
    FuelTrims,
    DtcCatalog,
    HealthTimeline,
    LeanAngle,
    HeadUnit,
    WatchTile,
    SensorKit,
    DtcRead,
}

/** The per-product-line surface: which metrics, features and polling cadence. */
data class ProductLineConfig(
    val line: ProductLine,
    val kind: VehicleKind,
    val metrics: Set<Metric>,
    val features: Set<Feature>,
    val pollProfile: PollingProfile,
)

object ProductLines {
    val Auto: ProductLineConfig = ProductLineConfig(
        line = ProductLine.Auto,
        kind = VehicleKind.FourWheeler,
        metrics = setOf(
            Metric.Speed,
            Metric.Rpm,
            Metric.CoolantC,
            Metric.IntakeC,
            Metric.ThrottlePct,
            Metric.BatteryVolts,
            Metric.FuelRateLph,
            Metric.FuelLevelPct,
            Metric.EngineLoadPct,
            Metric.MafGps,
            Metric.ShortFuelTrimPct,
            Metric.LongFuelTrimPct,
        ),
        features = setOf(
            Feature.FuelEconomy,
            Feature.FuelTrims,
            Feature.DtcCatalog,
            Feature.HealthTimeline,
            Feature.HeadUnit,
            Feature.WatchTile,
            Feature.DtcRead,
        ),
        pollProfile = PollingProfile(),
    )

    val Rider: ProductLineConfig = ProductLineConfig(
        line = ProductLine.Rider,
        kind = VehicleKind.TwoWheeler,
        metrics = setOf(
            Metric.Speed,
            Metric.Rpm,
            Metric.EngineTempC,
            Metric.BatteryVolts,
            Metric.LeanAngleDeg,
            Metric.OdometerKm,
        ),
        features = setOf(
            Feature.LeanAngle,
            Feature.WatchTile,
            Feature.SensorKit,
            Feature.DtcRead,
        ),
        // A motorcycle dash is smaller and the sensor kit pushes samples; poll slower to
        // leave BLE bandwidth for lean/odometer frames.
        pollProfile = PollingProfile(
            rpm = 200.milliseconds,
            speed = 300.milliseconds,
            temperature = 2.seconds,
            battery = 5.seconds,
            fuel = 5.seconds,
            trims = 5.seconds,
        ),
    )
}
