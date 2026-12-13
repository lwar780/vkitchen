package dev.headunits.obd.core.health

/** Fuel-economy helpers. All values are optional because not every ECU exposes fuel rate. */
object FuelEconomy {
    /** Litres per 100 km from litres/hour and km/h. Returns null when speed is zero. */
    fun lp100km(fuelRateLph: Double?, speedKph: Double?): Double? {
        if (fuelRateLph == null || speedKph == null || speedKph <= 1.0) return null
        return fuelRateLph * 100.0 / speedKph
    }

    /** Petrol/diesel cost for a trip, given a price per litre. */
    fun cost(fuelUsedLiters: Double?, pricePerLiter: Double?): Double? {
        if (fuelUsedLiters == null || pricePerLiter == null) return null
        return fuelUsedLiters * pricePerLiter
    }
}
