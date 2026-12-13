package dev.headunits.obd.data.trip

import dev.headunits.obd.core.model.DiagnosticTroubleCode
import dev.headunits.obd.core.model.ProductLine
import dev.headunits.obd.core.model.Severity
import dev.headunits.obd.core.model.TripReceipt
import dev.headunits.obd.core.model.VehicleKind
import kotlinx.serialization.Serializable

@Serializable
data class TripDto(
    val id: String,
    val line: String,
    val kind: String,
    val startedAt: Long,
    val endedAt: Long,
    val distanceKm: Double,
    val durationSeconds: Long,
    val idleSeconds: Long,
    val avgSpeedKph: Double,
    val maxSpeedKph: Int,
    val fuelUsedLiters: Double? = null,
    val fuelEconomyLp100km: Double? = null,
    val maxCoolantC: Int? = null,
    val maxEngineTempC: Int? = null,
    val startBatteryVolts: Double? = null,
    val endBatteryVolts: Double? = null,
    val maxLeanDeg: Double? = null,
    val dtcs: List<DtcDto> = emptyList(),
) {
    fun toModel(): TripReceipt = TripReceipt(
        id = id,
        line = runCatching { ProductLine.valueOf(line) }.getOrDefault(ProductLine.Auto),
        kind = runCatching { VehicleKind.valueOf(kind) }.getOrDefault(VehicleKind.FourWheeler),
        startedAt = java.time.Instant.ofEpochMilli(startedAt),
        endedAt = java.time.Instant.ofEpochMilli(endedAt),
        distanceKm = distanceKm,
        durationSeconds = durationSeconds,
        idleSeconds = idleSeconds,
        avgSpeedKph = avgSpeedKph,
        maxSpeedKph = maxSpeedKph,
        fuelUsedLiters = fuelUsedLiters,
        fuelEconomyLp100km = fuelEconomyLp100km,
        maxCoolantC = maxCoolantC,
        maxEngineTempC = maxEngineTempC,
        startBatteryVolts = startBatteryVolts,
        endBatteryVolts = endBatteryVolts,
        maxLeanDeg = maxLeanDeg,
        newDtcs = dtcs.map { it.toModel() },
    )

    companion object {
        fun from(t: TripReceipt) = TripDto(
            id = t.id,
            line = t.line.name,
            kind = t.kind.name,
            startedAt = t.startedAt.toEpochMilli(),
            endedAt = t.endedAt.toEpochMilli(),
            distanceKm = t.distanceKm,
            durationSeconds = t.durationSeconds,
            idleSeconds = t.idleSeconds,
            avgSpeedKph = t.avgSpeedKph,
            maxSpeedKph = t.maxSpeedKph,
            fuelUsedLiters = t.fuelUsedLiters,
            fuelEconomyLp100km = t.fuelEconomyLp100km,
            maxCoolantC = t.maxCoolantC,
            maxEngineTempC = t.maxEngineTempC,
            startBatteryVolts = t.startBatteryVolts,
            endBatteryVolts = t.endBatteryVolts,
            maxLeanDeg = t.maxLeanDeg,
            dtcs = t.newDtcs.map { DtcDto.from(it) },
        )
    }
}

@Serializable
data class DtcDto(
    val code: String,
    val description: String,
    val severity: String,
    val causes: List<String>,
) {
    fun toModel(): DiagnosticTroubleCode = DiagnosticTroubleCode(
        code = code,
        description = description,
        severity = runCatching { Severity.valueOf(severity) }.getOrDefault(Severity.Warning),
        likelyCauses = causes,
    )

    companion object {
        fun from(d: DiagnosticTroubleCode) = DtcDto(d.code, d.description, d.severity.name, d.likelyCauses)
    }
}
