package dev.headunits.obd.core.diagnostics

/**
 * Decodes the payload of mode 03/07/0A responses into P/B/C/U codes. The ELM client already
 * strips the service byte; this helper is also used by tests and the simulator.
 */
object DtcDecoder {
    private val prefixes = charArrayOf('P', 'C', 'B', 'U')

    fun decode(bytes: ByteArray): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        while (i + 1 < bytes.size) {
            val a = bytes[i].toInt() and 0xFF
            val b = bytes[i + 1].toInt() and 0xFF
            i += 2
            if (a == 0 && b == 0) continue
            val system = prefixes[(a shr 6) and 0x03]
            val digit = (a shr 4) and 0x03
            val rest = ((a and 0x0F) shl 8) or b
            out += "%c%d%03X".format(system, digit, rest)
        }
        return out.distinct()
    }
}
