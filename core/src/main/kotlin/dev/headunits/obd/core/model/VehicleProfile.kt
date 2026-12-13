package dev.headunits.obd.core.model

enum class FuelType { Petrol, Diesel, Hybrid, Electric, Other }

enum class UnitSystem { Metric, Imperial }

/**
 * The vehicle the user configured. Defaults describe a generic petrol car so the app
 * can render before onboarding completes.
 */
data class VehicleProfile(
    val line: ProductLine = ProductLine.Auto,
    val kind: VehicleKind = VehicleKind.FourWheeler,
    val displayName: String = "My vehicle",
    val make: String = "",
    val model: String = "",
    val year: Int? = null,
    val fuelType: FuelType = FuelType.Petrol,
    val tankCapacityLiters: Double? = null,
    val units: UnitSystem = UnitSystem.Metric,
)
