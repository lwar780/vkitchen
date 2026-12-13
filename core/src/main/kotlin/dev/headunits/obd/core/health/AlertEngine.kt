package dev.headunits.obd.core.health

import dev.headunits.obd.core.model.Alert
import dev.headunits.obd.core.model.Severity
import dev.headunits.obd.core.model.VehicleKind
import dev.headunits.obd.core.model.VehicleSnapshot

/**
 * Kind-aware threshold evaluation with a small debounce. A value must be out of range for
 * [confirmSamples] consecutive samples before it becomes an alert, which keeps a single
 * noisy PID sample from buzzing the watch.
 */
class AlertEngine(
    private val kind: VehicleKind,
    private val confirmSamples: Int = 3,
) {
    private val counts = mutableMapOf<String, Int>()

    fun evaluate(snapshot: VehicleSnapshot): List<Alert> {
        val candidates = buildList {
            val coolantLimit = if (kind == VehicleKind.FourWheeler) 100 else 110
            snapshot.coolantC?.let { c ->
                if (c >= coolantLimit + 5) add(triple("coolant.critical", Severity.Critical, "Coolant is hot", "$c°C — stop safely and let the engine cool."))
                else if (c >= coolantLimit) add(triple("coolant.watch", Severity.Warning, "Coolant is high", "$c°C — keep an eye on it."))
            }
            snapshot.engineTempC?.let { t ->
                if (t >= 120) add(triple("engine.critical", Severity.Critical, "Engine is hot", "$t°C — stop safely."))
                else if (t >= 110) add(triple("engine.watch", Severity.Warning, "Engine temperature high", "$t°C — ease off."))
            }
            snapshot.batteryVolts?.let { v ->
                if (v <= 11.8) add(triple("battery.critical", Severity.Critical, "Battery voltage low", "%.1f V — the battery or charging system needs attention.".format(v)))
                else if (v <= 12.2) add(triple("battery.watch", Severity.Warning, "Battery voltage low", "%.1f V — check the battery soon.".format(v)))
            }
            snapshot.rpm?.let { r ->
                if (r >= 6500) add(triple("rpm.high", Severity.Warning, "Engine near redline", "$r rpm"))
            }
        }
        val confirmed = mutableListOf<Alert>()
        for (a in candidates) {
            val n = (counts[a.id] ?: 0) + 1
            counts[a.id] = n
            if (n >= confirmSamples) confirmed += a
        }
        val activeIds = candidates.map { it.id }.toSet()
        counts.keys.filterNot { it in activeIds }.forEach { counts.remove(it) }
        return confirmed
    }

    private fun triple(id: String, severity: Severity, title: String, detail: String) =
        Alert(id, severity, title, detail)
}
