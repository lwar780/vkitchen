package dev.headunits.obd.core.settings

import dev.headunits.obd.core.model.ConnectionTarget
import dev.headunits.obd.core.model.VehicleProfile
import kotlinx.coroutines.flow.Flow

/** Local, user-owned settings. Implementations must never upload this data. */
interface SettingsRepository {
    val profile: Flow<VehicleProfile>
    val lastTarget: Flow<ConnectionTarget?>
    val demoMode: Flow<Boolean>

    suspend fun saveProfile(profile: VehicleProfile)
    suspend fun saveTarget(target: ConnectionTarget?)
    suspend fun setDemoMode(enabled: Boolean)
}
