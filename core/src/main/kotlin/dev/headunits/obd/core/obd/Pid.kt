package dev.headunits.obd.core.obd

import java.util.Locale
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** A single OBD-II request. [responseBytes] is the payload size after the mode/PID header. */
data class Pid(
    val mode: Int,
    val code: Int,
    val name: String,
    val responseBytes: Int,
    val minInterval: Duration,
) {
    /** The ELM command for this PID, e.g. `010C` for RPM. */
    val command: String
        get() = String.format(Locale.ROOT, "%02X%02X", mode, code)
}

object Pids {
    val RPM = Pid(1, 0x0C, "Engine RPM", 2, 100.milliseconds)
    val Speed = Pid(1, 0x0D, "Vehicle speed", 1, 200.milliseconds)
    val Coolant = Pid(1, 0x05, "Engine coolant temperature", 1, 1.seconds)
    val Intake = Pid(1, 0x0F, "Intake air temperature", 1, 1.seconds)
    val Throttle = Pid(1, 0x11, "Throttle position", 1, 200.milliseconds)
    val ControlModuleVolts = Pid(1, 0x42, "Control module voltage", 2, 2.seconds)
    val FuelRate = Pid(1, 0x5E, "Engine fuel rate", 2, 1.seconds)
    val FuelLevel = Pid(1, 0x2F, "Fuel tank level", 1, 1.seconds)
    val EngineLoad = Pid(1, 0x04, "Calculated engine load", 1, 500.milliseconds)
    val Maf = Pid(1, 0x10, "MAF air flow rate", 2, 500.milliseconds)
    val ShortFuelTrim = Pid(1, 0x06, "Short term fuel trim (bank 1)", 1, 1.seconds)
    val LongFuelTrim = Pid(1, 0x07, "Long term fuel trim (bank 1)", 1, 1.seconds)

    val SupportedPids01 = Pid(1, 0x00, "Supported PIDs 01-20", 4, 1.seconds)
    val SupportedPids21 = Pid(1, 0x20, "Supported PIDs 21-40", 4, 1.seconds)
    val SupportedPids41 = Pid(1, 0x40, "Supported PIDs 41-60", 4, 1.seconds)

    /** Mode 03 carries stored DTCs rather than a PID payload. */
    val DtcRequest = Pid(3, 0x00, "Stored diagnostic trouble codes", 0, 1.seconds)

    /** All mode-01 PIDs the app polls, in a stable order. */
    val all: List<Pid> = listOf(
        RPM,
        Speed,
        Coolant,
        Intake,
        Throttle,
        ControlModuleVolts,
        FuelRate,
        FuelLevel,
        EngineLoad,
        Maf,
        ShortFuelTrim,
        LongFuelTrim,
    )
}

/**
 * How often each family of PID should be polled. The client schedules against these
 * intervals; [Pid.minInterval] is the floor for an individual PID.
 */
data class PollingProfile(
    val rpm: Duration = 100.milliseconds,
    val speed: Duration = 200.milliseconds,
    val temperature: Duration = 1.seconds,
    val battery: Duration = 2.seconds,
    val fuel: Duration = 1.seconds,
    val trims: Duration = 1.seconds,
)
