package dev.headunits.obd.data.transport

import android.content.Context
import dev.headunits.obd.core.model.ConnectionTarget
import dev.headunits.obd.core.obd.ElmTransport

/** Creates the right transport for a connection target. Demo is handled above this layer. */
object TransportFactory {
    fun createElm(context: Context, target: ConnectionTarget): ElmTransport = when (target) {
        is ConnectionTarget.Ble -> BleElmTransport(context, target.address)
        is ConnectionTarget.Tcp -> TcpElmTransport(target.host, target.port)
        is ConnectionTarget.Spp -> SppElmTransport(target.address)
        is ConnectionTarget.SensorBle -> error("SensorBle is a line transport, not an ELM transport")
        ConnectionTarget.Demo -> error("Demo is not a hardware transport")
    }

    fun createLine(context: Context): LineTransport = Esp32LineTransport(context)
}
