package dev.headunits.obd.data.transport

/** Splits arbitrary notification chunks into newline-delimited lines. Thread-confined. */
class LineAccumulator {
    private val buffer = StringBuilder()

    fun append(chunk: String): List<String> {
        buffer.append(chunk)
        val out = mutableListOf<String>()
        var index = buffer.indexOf('\n')
        while (index >= 0) {
            val line = buffer.substring(0, index).trimEnd('\r')
            if (line.isNotEmpty()) out += line
            buffer.delete(0, index + 1)
            index = buffer.indexOf('\n')
        }
        return out
    }

    fun clear() {
        buffer.setLength(0)
    }
}
