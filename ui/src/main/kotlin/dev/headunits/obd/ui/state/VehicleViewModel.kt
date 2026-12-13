package dev.headunits.obd.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.headunits.obd.core.connection.VehicleConnection
import dev.headunits.obd.core.model.Alert
import dev.headunits.obd.core.model.ConnectionStatus
import dev.headunits.obd.core.model.ConnectionTarget
import dev.headunits.obd.core.model.ConnectionTarget
import dev.headunits.obd.core.model.DiagnosticTroubleCode
import dev.headunits.obd.core.model.HealthAssessment
import dev.headunits.obd.core.model.HealthState
import dev.headunits.obd.core.model.MetricCapabilities
import dev.headunits.obd.core.model.PreDriveCheck
import dev.headunits.obd.core.model.SourceKind
import dev.headunits.obd.core.model.TripReceipt
import dev.headunits.obd.core.model.VehicleProfile
import dev.headunits.obd.core.model.VehicleSnapshot
import dev.headunits.obd.core.settings.SettingsRepository
import dev.headunits.obd.core.trip.TripStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VehicleUiState(
    val profile: VehicleProfile = VehicleProfile(),
    val connection: ConnectionStatus = ConnectionStatus(),
    val snapshot: VehicleSnapshot = VehicleSnapshot(),
    val capabilities: MetricCapabilities = MetricCapabilities(emptySet(), SourceKind.Demo),
    val health: HealthAssessment = HealthAssessment(HealthState.Good, "All systems normal"),
    val preDrive: PreDriveCheck? = null,
    val lastTrip: TripReceipt? = null,
    val history: List<TripReceipt> = emptyList(),
    val alerts: List<Alert> = emptyList(),
    val dtcs: List<DiagnosticTroubleCode> = emptyList(),
    val demoMode: Boolean = true,
    val lastTarget: ConnectionTarget? = null,
    val busy: Boolean = false,
)

sealed interface VehicleAction {
    data class Connect(val target: ConnectionTarget) : VehicleAction
    data object Disconnect : VehicleAction
    data object RunPreDrive : VehicleAction
    data object RefreshDtcs : VehicleAction
    data object StartDemo : VehicleAction
    data class SaveProfile(val profile: VehicleProfile) : VehicleAction
    data object ClearTrips : VehicleAction
}

class VehicleViewModel(
    private val connection: VehicleConnection,
    private val settings: SettingsRepository,
    private val tripStore: TripStore,
) : ViewModel() {
    private val _state = MutableStateFlow(VehicleUiState())
    val state: StateFlow<VehicleUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            connection.status.collect { v -> _state.update { it.copy(connection = v) } }
        }
        viewModelScope.launch {
            connection.snapshot.collect { v -> _state.update { it.copy(snapshot = v) } }
        }
        viewModelScope.launch {
            connection.capabilities.collect { v -> _state.update { it.copy(capabilities = v) } }
        }
        viewModelScope.launch {
            connection.health.collect { v -> _state.update { it.copy(health = v) } }
        }
        viewModelScope.launch {
            connection.preDrive.collect { v -> _state.update { it.copy(preDrive = v) } }
        }
        viewModelScope.launch {
            connection.lastTrip.collect { v -> _state.update { it.copy(lastTrip = v) } }
        }
        viewModelScope.launch {
            connection.history.collect { v -> _state.update { it.copy(history = v) } }
        }
        viewModelScope.launch {
            connection.alerts.collect { v -> _state.update { it.copy(alerts = v) } }
        }
        viewModelScope.launch {
            connection.dtcs.collect { v -> _state.update { it.copy(dtcs = v) } }
        }
        viewModelScope.launch {
            settings.profile.collect { v -> _state.update { it.copy(profile = v) } }
        }
        viewModelScope.launch {
            settings.demoMode.collect { v -> _state.update { it.copy(demoMode = v) } }
        }
        viewModelScope.launch {
            settings.lastTarget.collect { v -> _state.update { it.copy(lastTarget = v) } }
        }
    }

    fun onAction(action: VehicleAction) {
        when (action) {
            is VehicleAction.Connect -> viewModelScope.launch {
                _state.update { it.copy(busy = true) }
                settings.saveTarget(action.target)
                connection.connect(action.target)
                _state.update { it.copy(busy = false) }
            }
            VehicleAction.Disconnect -> viewModelScope.launch {
                connection.disconnect()
                settings.setDemoMode(false)
            }
            VehicleAction.RunPreDrive -> viewModelScope.launch {
                _state.update { it.copy(busy = true) }
                connection.runPreDriveCheck()
                _state.update { it.copy(busy = false) }
            }
            VehicleAction.RefreshDtcs -> viewModelScope.launch {
                _state.update { it.copy(busy = true) }
                connection.refreshDtcs()
                _state.update { it.copy(busy = false) }
            }
            VehicleAction.StartDemo -> viewModelScope.launch {
                settings.setDemoMode(true)
                connection.connect(ConnectionTarget.Demo)
            }
            is VehicleAction.SaveProfile -> viewModelScope.launch {
                settings.saveProfile(action.profile)
            }
            VehicleAction.ClearTrips -> viewModelScope.launch {
                tripStore.clear()
                _state.update { it.copy(history = emptyList(), lastTrip = null) }
            }
        }
    }
}
