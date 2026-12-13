package dev.headunits.obd.core.health

import dev.headunits.obd.core.model.CheckItem
import dev.headunits.obd.core.model.DiagnosticTroubleCode
import dev.headunits.obd.core.model.HealthState
import dev.headunits.obd.core.model.PreDriveCheck
import dev.headunits.obd.core.model.VehicleKind
import dev.headunits.obd.core.model.VehicleSnapshot
import dev.headunits.obd.core.time.Clock
import dev.headunits.obd.core.time.SystemClock

/** The 10-second "is it okay to go?" check, tailored to the product line. */
class PreDriveChecker(
    private val kind: VehicleKind,
    private val clock: Clock = SystemClock,
) {
    fun check(snapshot: VehicleSnapshot, dtcs: List<DiagnosticTroubleCode>): PreDriveCheck {
        val items = if (kind == VehicleKind.FourWheeler) {
            listOf(
                battery(snapshot),
                coolant(snapshot),
                codes(dtcs),
            )
        } else {
            listOf(
                battery(snapshot),
                sensorLink(snapshot),
                engineTemp(snapshot),
            )
        }
        val overall = items.maxByOrNull { it.state.ordinal }?.state ?: HealthState.Good
        return PreDriveCheck(kind, clock.now(), overall, items)
    }

    private fun battery(s: VehicleSnapshot): CheckItem {
        val v = s.batteryVolts
        return when {
            v == null -> CheckItem("Battery", "Not measured", HealthState.Good, "Connect an adapter to read voltage")
            v <= 11.8 -> CheckItem("Battery", "%.1f V".format(v), HealthState.Service, "Charging system needs attention")
            v <= 12.2 -> CheckItem("Battery", "%.1f V".format(v), HealthState.Watch, "Check the battery soon")
            else -> CheckItem("Battery", "%.1f V resting".format(v), HealthState.Good, "OK")
        }
    }

    private fun coolant(s: VehicleSnapshot): CheckItem {
        val c = s.coolantC
        return when {
            c == null -> CheckItem("Coolant", "Not measured", HealthState.Good, "PID not supported")
            c >= 105 -> CheckItem("Coolant", "$c°C", HealthState.Service, "Too hot")
            c >= 100 -> CheckItem("Coolant", "$c°C", HealthState.Watch, "Running warm")
            else -> CheckItem("Coolant", "$c°C", HealthState.Good, "Normal")
        }
    }

    private fun engineTemp(s: VehicleSnapshot): CheckItem {
        val t = s.engineTempC
        return when {
            t == null -> CheckItem("Engine temp", "Not measured", HealthState.Good, "Sensor not connected")
            t >= 120 -> CheckItem("Engine temp", "$t°C", HealthState.Service, "Too hot")
            t >= 110 -> CheckItem("Engine temp", "$t°C", HealthState.Watch, "Running warm")
            else -> CheckItem("Engine temp", "$t°C", HealthState.Good, "Normal")
        }
    }

    private fun sensorLink(s: VehicleSnapshot): CheckItem =
        if (s.speedKph != null || s.rpm != null) {
            CheckItem("Sensor link", "Live", HealthState.Good, "ESP32 kit is reporting")
        } else {
            CheckItem("Sensor link", "No data", HealthState.Watch, "Check the ESP32 kit")
        }

    private fun codes(dtcs: List<DiagnosticTroubleCode>): CheckItem =
        if (dtcs.isEmpty()) CheckItem("Codes", "No stored codes", HealthState.Good, "Read-only check")
        else CheckItem("Codes", dtcs.joinToString { it.code }, HealthState.Watch, "Read the code details")
}
