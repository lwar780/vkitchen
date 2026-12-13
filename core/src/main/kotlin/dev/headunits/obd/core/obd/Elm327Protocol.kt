package dev.headunits.obd.core.obd

import java.util.Locale

sealed interface ElmResponse {
    /** One entry per complete response; each entry is that response's decoded bytes. */
    data class Data(val bytes: List<ByteArray>) : ElmResponse
    data object NoData : ElmResponse
    data object Ok : ElmResponse
    data class Error(val message: String) : ElmResponse
}

/**
 * Parses the raw text an ELM327 emits for one command. Tolerates adapter echo, the
 * `SEARCHING...` notice, whitespace, prompt characters, CAN headers/length bytes, and
 * optional frame indices (`0:`, `1:`), assembling continuation frames into one payload.
 */
object Elm327Protocol {

    private val HEX = Regex("[0-9A-Fa-f]+")
    private val FRAME_INDEX = Regex("""^(\d+)\s*:\s*""")
    private val WHITESPACE = Regex("""\s+""")
    private val NEGATIVE_RESPONSE = Regex("""^7F[\s:]*([0-9A-Fa-f]{2})[\s:]*([0-9A-Fa-f]{2})""")

    private val ADAPTER_ERRORS = setOf(
        "CAN ERROR",
        "BUS BUSY",
        "BUS ERROR",
        "BUFFER FULL",
        "FB ERROR",
        "DATA ERROR",
        "<DATA ERROR",
        "ERR",
    )

    fun parse(raw: String): ElmResponse {
        val lines = raw
            .replace('\u0000', ' ')
            .split('\r', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { it.removeSuffix(">").trim() }
            .filter { it.isNotEmpty() }

        if (lines.isEmpty()) return ElmResponse.Error("empty response")

        val cleaned = dropEcho(lines)
        val frames = mutableListOf<Frame>()
        var sawOk = false

        for (line in cleaned) {
            val upper = line.uppercase(Locale.ROOT)

            // Adapter chatter that precedes a real response.
            if (upper.startsWith("SEARCHING")) continue
            if (upper.startsWith("BUS INIT")) {
                if (upper.contains("ERROR")) {
                    return ElmResponse.Error("bus initialization failed: $line")
                }
                continue
            }

            when (upper) {
                "NO DATA" -> return ElmResponse.NoData
                "OK" -> {
                    sawOk = true
                    continue
                }
                "STOPPED" -> return ElmResponse.Error("request stopped")
                "UNABLE TO CONNECT" -> return ElmResponse.Error("unable to connect to the vehicle")
                "?" -> return ElmResponse.Error("unrecognized command (?)")
                in ADAPTER_ERRORS -> return ElmResponse.Error("adapter error: $line")
            }

            NEGATIVE_RESPONSE.find(line)?.let { match ->
                val service = match.groupValues[1].toInt(16)
                val code = match.groupValues[2].toInt(16)
                return ElmResponse.Error(
                    String.format(
                        Locale.ROOT,
                        "negative response: service 0x%02X, code 0x%02X (%s)",
                        service,
                        code,
                        negativeResponseText(code),
                    ),
                )
            }

            if (upper.contains("ERROR")) {
                return ElmResponse.Error("adapter error: $line")
            }
            if (upper.startsWith("UNABLE TO CONNECT")) {
                return ElmResponse.Error("unable to connect to the vehicle")
            }

            val indexMatch = FRAME_INDEX.find(line)
            val frameIndex = indexMatch?.groupValues?.get(1)?.toIntOrNull()
            val payloadText = if (indexMatch != null) {
                line.removeRange(indexMatch.range)
            } else {
                line
            }

            val tokens = payloadText.trim()
                .split(WHITESPACE)
                .filter { it.isNotEmpty() }
            val dataTokens = stripCanHeader(tokens)
            val hex = dataTokens.joinToString("")

            if (hex.isEmpty() || hex.length % 2 != 0 || !HEX.matches(hex)) {
                return ElmResponse.Error("unrecognized response: $line")
            }

            frames += Frame(
                index = frameIndex,
                bytes = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray(),
            )
        }

        return when {
            frames.isNotEmpty() -> ElmResponse.Data(assembleFrames(frames))
            sawOk -> ElmResponse.Ok
            else -> ElmResponse.Error("no usable response")
        }
    }

    private data class Frame(val index: Int?, val bytes: ByteArray)

    /**
     * Drops the echoed request. ELM327 with echo on replays the command as its own line,
     * e.g. `010C`; real payloads carry a mode/PID header such as `41 0C ...`.
     */
    private fun dropEcho(lines: List<String>): List<String> {
        if (lines.size < 2) return lines
        val firstRaw = lines.first().trim()
        // Echo of an AT configuration command, e.g. `ATE0` before echo is disabled.
        if (firstRaw.uppercase(Locale.ROOT).startsWith("AT")) return lines.drop(1)

        val first = firstRaw.replace(" ", "").replace("\t", "")
        if (!HEX.matches(first)) return lines

        val isRequestEcho = (first.length == 2 || first.length == 4) &&
            (first.take(2).toInt(16) in 1..0x0A)
        if (!isRequestEcho) return lines

        val next = lines[1].replace(" ", "").replace("\t", "")
        return if (next != first) lines.drop(1) else lines
    }

    /**
     * Strips a CAN header and its DLC byte: `7E8 06 41 0C ...` and
     * `18DAF110 06 41 0D ...` both reduce to their data bytes.
     */
    private fun stripCanHeader(tokens: List<String>): List<String> {
        if (tokens.size < 3) return tokens
        val head = tokens[0]
        if (!HEX.matches(head)) return tokens
        if (head.length != 3 && head.length != 8) return tokens

        var rest = tokens.drop(1)
        val lengthToken = rest.firstOrNull() ?: return tokens
        if (!HEX.matches(lengthToken) || lengthToken.length !in 1..2) return tokens

        val dlc = lengthToken.toInt(16)
        rest = rest.drop(1)
        if (dlc in 0..8 && rest.size > dlc) {
            rest = rest.take(dlc)
        }
        return rest
    }

    /**
     * Concatenates ISO-TP continuation frames (`0:`, `1:`, ...) into one payload while
     * leaving independent responses in order.
     */
    private fun assembleFrames(frames: List<Frame>): List<ByteArray> {
        val assembled = mutableListOf<ByteArray>()
        var cursor = 0
        while (cursor < frames.size) {
            val frame = frames[cursor]
            if (frame.index == 0) {
                val buffer = frame.bytes.toMutableList()
                var expected = 1
                var next = cursor + 1
                while (next < frames.size && frames[next].index == expected) {
                    buffer.addAll(frames[next].bytes.toList())
                    expected += 1
                    next += 1
                }
                assembled += buffer.toByteArray()
                cursor = next
            } else {
                assembled += frame.bytes
                cursor += 1
            }
        }
        return assembled
    }

    private fun negativeResponseText(code: Int): String = when (code) {
        0x10 -> "general reject"
        0x11 -> "service not supported"
        0x12 -> "sub-function not supported"
        0x13 -> "incorrect message length"
        0x21 -> "busy, repeat request"
        0x22 -> "conditions not correct"
        0x31 -> "request out of range"
        0x33 -> "security access denied"
        0x78 -> "response pending"
        else -> "unknown error"
    }
}
