package dev.headunits.obd.core.model

enum class Severity { Info, Warning, Critical }

/** A decoded trouble code plus the human context the UI shows. */
data class DiagnosticTroubleCode(
    val code: String,
    val description: String,
    val severity: Severity = Severity.Warning,
    val likelyCauses: List<String> = emptyList(),
)

/** A transient notification surfaced by the health/alert pipeline. */
data class Alert(
    val id: String,
    val severity: Severity,
    val title: String,
    val detail: String,
)
