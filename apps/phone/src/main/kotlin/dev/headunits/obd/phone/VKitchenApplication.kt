package dev.headunits.obd.phone

import android.app.Application
import android.content.Context
import dev.headunits.obd.core.connection.VehicleConnection
import dev.headunits.obd.core.model.ProductLineConfig
import dev.headunits.obd.core.model.ProductLines
import dev.headunits.obd.core.settings.SettingsRepository
import dev.headunits.obd.core.trip.TripStore
import dev.headunits.obd.data.connection.ConnectionFactory
import dev.headunits.obd.data.settings.DataStoreSettingsRepository
import dev.headunits.obd.data.trip.JsonTripStore

class VKitchenApplication : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
    }
}

class AppGraph(context: Context) {
    val config: ProductLineConfig =
        if (BuildConfig.FLAVOR == "rider") ProductLines.Rider else ProductLines.Auto
    val settings: SettingsRepository = DataStoreSettingsRepository(context, config.line, config.kind)
    val tripStore: TripStore = JsonTripStore(context)
    val connection: VehicleConnection = ConnectionFactory.create(context, config, tripStore)
}
