package dev.headunits.obd.core.obd

/**
 * Decodes the 32-bit bitmaps returned by mode-01 PIDs 00, 20 and 40. Bit 7 of the first
 * byte represents `base + 1`; bit 0 of the last byte represents `base + 32`.
 */
object SupportedPids {
    private const val BITMAP_BYTES = 4
    private const val PIDS_PER_RANGE = 32

    /**
     * @param baseCode the PID that was queried: 0x00, 0x20 or 0x40.
     * @param bytes the four payload bytes, with any `41 XX` header already removed.
     * @return the set of supported PID codes, including the next-range marker
     *   (e.g. 0x20) when it is set.
     */
    fun parse(baseCode: Int, bytes: ByteArray): Set<Int> {
        if (bytes.size < BITMAP_BYTES) return emptySet()

        val supported = mutableSetOf<Int>()
        for (index in 0 until BITMAP_BYTES) {
            val value = bytes[index].toInt() and 0xFF
            for (bit in 0 until 8) {
                val isSet = (value shr (7 - bit)) and 0x1 == 1
                if (isSet) {
                    supported += baseCode + index * 8 + bit + 1
                }
            }
        }
        return supported
    }

    /** True when the bitmap announces another supported-PID page after this one. */
    fun hasNextRange(baseCode: Int, bytes: ByteArray): Boolean =
        (baseCode + PIDS_PER_RANGE) in parse(baseCode, bytes)
}
