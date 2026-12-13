package dev.headunits.obd.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.headunits.obd.core.model.ConnectionTarget
import dev.headunits.obd.core.model.FuelType
import dev.headunits.obd.core.model.ProductLine
import dev.headunits.obd.core.model.SourceKind
import dev.headunits.obd.core.model.UnitSystem
import dev.headunits.obd.core.model.VehicleKind
import dev.headunits.obd.core.model.VehicleProfile
import dev.headunits.obd.core.settings.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val Context.settingsDataStore by preferencesDataStore(name = "vkitchen_settings")

/** DataStore-backed settings. Defaults are demo-first so a fresh install is explorable. */
class DataStoreSettingsRepository(
    private val context: Context,
    private val defaultLine: ProductLine = ProductLine.Auto,
    private val defaultKind: VehicleKind = VehicleKind.FourWheeler,
) : SettingsRepository {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val profileKey = stringPreferencesKey("profile_json")
    private val targetKey = stringPreferencesKey("last_target")
    private val demoKey = booleanPreferencesKey("demo_mode")

    override val profile: Flow<VehicleProfile> = context.settingsDataStore.data.map { prefs ->
        prefs[profileKey]?.let { raw ->
            runCatching { json.decodeFromString<ProfileDto>(raw).toModel() }.getOrNull()
        } ?: VehicleProfile(line = defaultLine, kind = defaultKind)
    }

    override val lastTarget: Flow<ConnectionTarget?> = context.settingsDataStore.data.map { prefs ->
        prefs[targetKey]?.let(::decodeTarget)
    }

    override val demoMode: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[demoKey] ?: true
    }

    override suspend fun saveProfile(profile: VehicleProfile) {
        context.settingsDataStore.edit { it[profileKey] = json.encodeToString(ProfileDto.from(profile)) }
    }

    override suspend fun saveTarget(target: ConnectionTarget?) {
        context.settingsDataStore.edit { prefs ->
            if (target == null) prefs.remove(targetKey) else prefs[targetKey] = encodeTarget(target)
        }
    }

    override suspend fun setDemoMode(enabled: Boolean) {
        context.settingsDataStore.edit { it[demoKey] = enabled }
    }

    @Serializable
    private data class ProfileDto(
        val line: String,
        val kind: String,
        val displayName: String,
        val make: String,
        val model: String,
        val year: Int?,
        val fuelType: String,
        val tankCapacityLiters: Double?,
        val units: String,
    ) {
        fun toModel(): VehicleProfile = VehicleProfile(
            line = runCatching { ProductLine.valueOf(line) }.getOrDefault(ProductLine.Auto),
            kind = runCatching { VehicleKind.valueOf(kind) }.getOrDefault(VehicleKind.FourWheeler),
            displayName = displayName,
            make = make,
            model = model,
            year = year,
            fuelType = runCatching { FuelType.valueOf(fuelType) }.getOrDefault(FuelType.Petrol),
            tankCapacityLiters = tankCapacityLiters,
            units = runCatching { UnitSystem.valueOf(units) }.getOrDefault(UnitSystem.Metric),
        )

        companion object {
            fun from(p: VehicleProfile) = ProfileDto(
                p.line.name, p.kind.name, p.displayName, p.make, p.model, p.year,
                p.fuelType.name, p.tankCapacityLiters, p.units.name,
            )
        }
    }

    private fun encodeTarget(target: ConnectionTarget): String = when (target) {
        is ConnectionTarget.Ble -> "ble|${target.address}|${target.name}|${target.source.name}"
        is ConnectionTarget.Tcp -> "tcp|${target.host}|${target.port}"
        is ConnectionTarget.Spp -> "spp|${target.address}|${target.name}"
        is ConnectionTarget.SensorBle -> "sensor|${target.address}|${target.name}"
        ConnectionTarget.Demo -> "demo"
    }

    private fun decodeTarget(raw: String): ConnectionTarget? {
        val parts = raw.split('|')
        return when (parts.firstOrNull()) {
            "ble" -> parts.getOrNull(1)?.let {
                ConnectionTarget.Ble(it, parts.getOrNull(2).orEmpty(), runCatching {
                    SourceKind.valueOf(parts.getOrNull(3).orEmpty())
                }.getOrDefault(SourceKind.Elm327Ble))
            }
            "tcp" -> parts.getOrNull(1)?.let { ConnectionTarget.Tcp(it, parts.getOrNull(2)?.toIntOrNull() ?: 35000) }
            "spp" -> parts.getOrNull(1)?.let { ConnectionTarget.Spp(it, parts.getOrNull(2).orEmpty()) }
            "sensor" -> parts.getOrNull(1)?.let { ConnectionTarget.SensorBle(it, parts.getOrNull(2).orEmpty()) }
            "demo" -> ConnectionTarget.Demo
            else -> null
        }
    }
}
