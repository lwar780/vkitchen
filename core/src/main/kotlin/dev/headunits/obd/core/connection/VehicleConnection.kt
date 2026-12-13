package dev.headunits.obd.core.connection

import dev.headunits.obd.core.model.Alert
import dev.headunits.obd.core.model.ConnectionStatus
import dev.headunits.obd.core.model.ConnectionTarget
import dev.headunits.obd.core.model.DiagnosticTroubleCode
import dev.headunits.obd.core.model.HealthAssessment
import dev.headunits.obd.core.model.MetricCapabilities
import dev.headunits.obd.core.model.PreDriveCheck
import dev.headunits.obd.core.model.ProductLine
import dev.headunits.obd.core.model.TripReceipt
import dev.headunits.obd.core.model.VehicleSnapshot
import kotlinx.coroutines.flow.StateFlow

/**
 * The app-facing facade. One instance can survive target changes; see AppVehicleConnection.
 * All data is read-only in v0.1: there is deliberately no clear-codes or actuation method.
 */
interface VehicleConnection {
    val line: ProductLine
    val status: StateFlow<ConnectionStatus>
    val snapshot: StateFlow<VehicleSnapshot>
    val capabilities: StateFlow<MetricCapabilities>
    val alerts: StateFlow<List<Alert>>
    val health: StateFlow<HealthAssessment>
    val preDrive: StateFlow<PreDriveCheck?>
    val lastTrip: StateFlow<TripReceipt?>
    val history: StateFlow<List<TripReceipt>>
    val dtcs: StateFlow<List<DiagnosticTroubleCode>>

    suspend fun connect(target: ConnectionTarget): Result<Unit>
    suspend fun disconnect()
    suspend fun runPreDriveCheck(): Result<PreDriveCheck>
    suspend fun refreshDtcs(): Result<List<DiagnosticTroubleCode>>
}
