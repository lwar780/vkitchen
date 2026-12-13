package dev.headunits.obd.core.model

import java.time.Instant

enum class HealthState { Good, Watch, Service }

data class HealthReason(
    val label: String,
    val detail: String,
    val severity: Severity,
)

data class HealthAssessment(
    val state: HealthState,
    val headline: String,
    val reasons: List<HealthReason> = emptyList(),
)

/** One line of the pre-drive checklist. */
data class CheckItem(
    val label: String,
    val value: String,
    val state: HealthState,
    val detail: String = "",
)

data class PreDriveCheck(
    val kind: VehicleKind,
    val checkedAt: Instant,
    val overall: HealthState,
    val items: List<CheckItem>,
)
