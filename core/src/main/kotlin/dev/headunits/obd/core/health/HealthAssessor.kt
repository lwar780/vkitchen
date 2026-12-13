package dev.headunits.obd.core.health

import dev.headunits.obd.core.diagnostics.DtcCatalog
import dev.headunits.obd.core.model.DiagnosticTroubleCode
import dev.headunits.obd.core.model.HealthAssessment
import dev.headunits.obd.core.model.HealthReason
import dev.headunits.obd.core.model.HealthState
import dev.headunits.obd.core.model.Severity
import dev.headunits.obd.core.model.VehicleKind
import dev.headunits.obd.core.model.VehicleSnapshot

/** Rule-based, explainable health summary. No opaque score. */
class HealthAssessor(private val kind: VehicleKind) {
    fun assess(snapshot: VehicleSnapshot, dtcs: List<DiagnosticTroubleCode>): HealthAssessment {
        val reasons = mutableListOf<HealthReason>()
        var state = HealthState.Good

        snapshot.batteryVolts?.let { v ->
            when {
                v <= 11.8 -> {
                    state = worst(state, HealthState.Service)
                    reasons += HealthReason("Battery", "%.1f V — charging system needs attention".format(v), Severity.Critical)
                }
                v <= 12.2 -> {
                    state = worst(state, HealthState.Watch)
                    reasons += HealthReason("Battery", "%.1f V — check soon".format(v), Severity.Warning)
                }
            }
        }
        snapshot.coolantC?.let { c ->
            if (c >= 105) {
                state = worst(state, HealthState.Service)
                reasons += HealthReason("Coolant", "$c°C — too hot", Severity.Critical)
            } else if (c >= 100) {
                state = worst(state, HealthState.Watch)
                reasons += HealthReason("Coolant", "$c°C — running warm", Severity.Warning)
            }
        }
        snapshot.engineTempC?.let { t ->
            if (t >= 120) {
                state = worst(state, HealthState.Service)
                reasons += HealthReason("Engine temperature", "$t°C — too hot", Severity.Critical)
            } else if (t >= 110) {
                state = worst(state, HealthState.Watch)
                reasons += HealthReason("Engine temperature", "$t°C — running warm", Severity.Warning)
            }
        }
        val critical = dtcs.filter { it.severity == Severity.Critical }
        if (critical.isNotEmpty()) {
            state = worst(state, HealthState.Service)
            reasons += HealthReason("Trouble codes", critical.joinToString { it.code }, Severity.Critical)
        } else if (dtcs.isNotEmpty()) {
            state = worst(state, HealthState.Watch)
            reasons += HealthReason("Trouble codes", dtcs.joinToString { it.code }, Severity.Warning)
        }
        val headline = when (state) {
            HealthState.Good -> "All systems normal"
            HealthState.Watch -> "One thing to watch"
            HealthState.Service -> "Service recommended"
        }
        return HealthAssessment(state, headline, reasons)
    }

    private fun worst(a: HealthState, b: HealthState): HealthState =
        if (a.ordinal >= b.ordinal) a else b
}
