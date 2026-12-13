package dev.headunits.obd.core.obd

/**
 * SAE J1979 mode-01 decoders. Every function returns `null` when the payload is too short
 * or cannot represent a value; callers must not treat a null as zero.
 */
object PidDecoders {

    private fun unsigned(bytes: ByteArray, index: Int): Int? {
        if (index !in bytes.indices) return null
        return bytes[index].toInt() and 0xFF
    }

    private fun unsigned16(bytes: ByteArray, index: Int): Int? {
        val a = unsigned(bytes, index) ?: return null
        val b = unsigned(bytes, index + 1) ?: return null
        return (a shl 8) or b
    }

    fun rpm(bytes: ByteArray): Int? = unsigned16(bytes, 0)?.let { it / 4 }

    fun speedKph(bytes: ByteArray): Int? = unsigned(bytes, 0)

    fun coolantC(bytes: ByteArray): Int? = unsigned(bytes, 0)?.minus(40)

    fun intakeC(bytes: ByteArray): Int? = unsigned(bytes, 0)?.minus(40)

    fun throttlePct(bytes: ByteArray): Double? = unsigned(bytes, 0)?.times(100.0)?.div(255.0)

    fun controlModuleVolts(bytes: ByteArray): Double? = unsigned16(bytes, 0)?.div(1000.0)

    fun fuelRateLph(bytes: ByteArray): Double? = unsigned16(bytes, 0)?.div(20.0)

    fun fuelLevelPct(bytes: ByteArray): Double? = unsigned(bytes, 0)?.times(100.0)?.div(255.0)

    fun engineLoadPct(bytes: ByteArray): Double? = unsigned(bytes, 0)?.times(100.0)?.div(255.0)

    fun mafGps(bytes: ByteArray): Double? = unsigned16(bytes, 0)?.div(100.0)

    fun shortFuelTrimPct(bytes: ByteArray): Double? = trimPct(bytes)

    fun longFuelTrimPct(bytes: ByteArray): Double? = trimPct(bytes)

    /** Trim is 0x80 = 0 %, 0x00 = -100 %, 0xFF = +99.2 %. */
    private fun trimPct(bytes: ByteArray): Double? =
        unsigned(bytes, 0)?.let { (it - 128) * 100.0 / 128.0 }
}
