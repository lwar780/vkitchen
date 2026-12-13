package dev.headunits.obd.data.connection

import android.content.Context
import dev.headunits.obd.core.connection.VehicleConnection
import dev.headunits.obd.core.model.ProductLineConfig
import dev.headunits.obd.core.trip.TripStore

/** Composition-root helper used by the three app shells. */
object ConnectionFactory {
    fun create(context: Context, config: ProductLineConfig, tripStore: TripStore): VehicleConnection =
        AppVehicleConnection(context, config, tripStore)
}
