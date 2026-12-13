package dev.headunits.obd.core.obd

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Raised for adapter-level failures; wrapped in a failed [Result] by [Elm327Client]. */
class Elm327Exception(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * High-level ELM327 client: initialization, PID polling, DTC reads, and the `AT RV`
 * battery measurement. All public calls report failures as a failed [Result] rather than
 * throwing.
 */
class Elm327Client(
    private val transport: ElmTransport,
    private val sleep: suspend (Duration) -> Unit = { delay(it) },
) {
    suspend fun initialize(): Result<String> = resultOf {
        val raw = transport.exchange("ATZ", INIT_TIMEOUT)
        val version = extractVersion(raw)
            ?: when (val parsed = Elm327Protocol.parse(raw)) {
                is ElmResponse.Ok -> "OK"
                is ElmResponse.Error -> throw Elm327Exception("ATZ failed: ${parsed.message}")
                else -> "ELM327"
            }

        // The adapter reboots on ATZ; give it a moment before configuration.
        sleep(100.milliseconds)

        for (command in INIT_COMMANDS) {
            val response = Elm327Protocol.parse(transport.exchange(command, INIT_TIMEOUT))
            when (response) {
                is ElmResponse.Error ->
                    throw Elm327Exception("$command failed: ${response.message}")
                is ElmResponse.NoData ->
                    throw Elm327Exception("$command returned NO DATA")
                else -> Unit
            }
        }
        version
    }

    suspend fun query(pid: Pid): Result<ByteArray> = resultOf {
        // Only mode 01 reads are allowed; clear/actuation modes must never reach the bus.
        if (pid.mode != 1) {
            throw Elm327Exception("refusing non-mode-01 request: ${pid.command}")
        }
        val response = Elm327Protocol.parse(transport.exchange(pid.command, QUERY_TIMEOUT))
        when (response) {
            is ElmResponse.Data -> extractPayload(pid, response.bytes)
            is ElmResponse.NoData ->
                throw Elm327Exception("${pid.name}: no data (${pid.command})")
            is ElmResponse.Ok ->
                throw Elm327Exception("${pid.name}: adapter acknowledged but returned no payload")
            is ElmResponse.Error ->
                throw Elm327Exception("${pid.name}: ${response.message}")
        }
    }

    /** Reads stored emissions DTCs (mode 03) and formats them as P/C/B/U codes. */
    suspend fun readDtcs(): Result<List<String>> = resultOf {
        when (val response = Elm327Protocol.parse(transport.exchange(DTC_COMMAND, QUERY_TIMEOUT))) {
            is ElmResponse.Data -> response.bytes.flatMap(::decodeDtcLine).distinct()
            is ElmResponse.NoData -> emptyList()
            is ElmResponse.Ok -> emptyList()
            is ElmResponse.Error -> throw Elm327Exception("DTC read failed: ${response.message}")
        }
    }

    /** Reads the adapter's measured battery voltage (`AT RV`), e.g. `12.6V`. */
    suspend fun batteryVoltage(): Result<Double> = resultOf {
        val raw = transport.exchange("AT RV", QUERY_TIMEOUT)
        val volts = parseVoltage(raw)
            ?: throw Elm327Exception("could not parse battery voltage from: $raw")
        if (volts <= 0.0 || volts > MAX_VOLTS) {
            throw Elm327Exception("implausible battery voltage: $volts V")
        }
        volts
    }

    private fun parseVoltage(raw: String): Double? {
        VOLTAGE.find(raw)?.let { match ->
            return match.groupValues[1].toDoubleOrNull()
        }

        // Some adapters answer AT RV with a mode-01 voltage response (`41 42 xx yy`).
        val parsed = Elm327Protocol.parse(raw)
        if (parsed is ElmResponse.Data) {
            parsed.bytes.forEach { line ->
                if (line.size >= 4 &&
                    (line[0].toInt() and 0xFF) == 0x41 &&
                    (line[1].toInt() and 0xFF) == 0x42
                ) {
                    return PidDecoders.controlModuleVolts(line.copyOfRange(2, line.size))
                }
            }
        }

        return raw
            .split('\r', '\n')
            .map { it.trim().removeSuffix(">").trim() }
            .filter { it.isNotEmpty() }
            .filterNot { it.uppercase(Locale.ROOT).startsWith("AT") }
            .firstNotNullOfOrNull { line ->
                BARE_VOLTAGE.matchEntire(line)?.groupValues?.get(1)?.toDoubleOrNull()
            }
    }

    private fun extractPayload(pid: Pid, lines: List<ByteArray>): ByteArray {
        val responseMode = 0x40 + pid.mode
        val matching = lines.firstOrNull { line ->
            line.size >= 2 &&
                (line[0].toInt() and 0xFF) == responseMode &&
                (line[1].toInt() and 0xFF) == pid.code
        }
        val payload = when {
            matching != null -> matching.copyOfRange(2, matching.size)
            lines.isNotEmpty() -> lines.first()
            else -> throw Elm327Exception("${pid.name}: empty response")
        }
        if (payload.size < pid.responseBytes) {
            throw Elm327Exception(
                "${pid.name}: short payload (${payload.size} < ${pid.responseBytes} bytes)",
            )
        }
        // CAN replies are often padded to the frame size; keep only the PID's payload.
        return if (pid.responseBytes > 0 && payload.size > pid.responseBytes) {
            payload.copyOfRange(0, pid.responseBytes)
        } else {
            payload
        }
    }

    private fun decodeDtcLine(raw: ByteArray): List<String> {
        if (raw.isEmpty()) return emptyList()
        val modeByte = raw[0].toInt() and 0xFF
        val payload = if (modeByte in DTC_RESPONSE_MODES) {
            raw.copyOfRange(1, raw.size)
        } else {
            raw
        }
        var pairs = payload
        if (pairs.size % 2 != 0) {
            // A trailing zero is CAN padding; anything else is a truncated code.
            if (pairs.last().toInt() != 0) {
                throw Elm327Exception("malformed DTC payload: ${payload.size} bytes")
            }
            pairs = pairs.copyOfRange(0, pairs.size - 1)
        }
        val codes = mutableListOf<String>()
        var index = 0
        while (index + 1 < pairs.size) {
            val first = pairs[index].toInt() and 0xFF
            val second = pairs[index + 1].toInt() and 0xFF
            index += 2
            if (first == 0 && second == 0) continue // padding
            codes += formatDtc(first, second)
        }
        return codes
    }

    private fun formatDtc(first: Int, second: Int): String {
        val system = when ((first shr 6) and 0x3) {
            0 -> "P"
            1 -> "C"
            2 -> "B"
            else -> "U"
        }
        val firstDigit = (first shr 4) and 0x3
        val secondDigit = first and 0x0F
        return String.format(
            Locale.ROOT,
            "%s%d%X%02X",
            system,
            firstDigit,
            secondDigit,
            second,
        )
    }

    private fun extractVersion(raw: String): String? = raw
        .split('\r', '\n')
        .map { it.trim().removeSuffix(">").trim() }
        .firstOrNull { line ->
            val upper = line.uppercase(Locale.ROOT)
            upper.contains("ELM") || upper.contains("STN") || upper.contains("OBDLINK")
        }

    private suspend fun <T> resultOf(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Throwable) {
        Result.failure(failure)
    }

    companion object {
        val INIT_TIMEOUT: Duration = 3.seconds
        val QUERY_TIMEOUT: Duration = 3.seconds
        private const val DTC_COMMAND = "03"
        private const val MAX_VOLTS = 30.0

        /** Mode 03 (stored), 07 (pending) and 0A (permanent) response service bytes. */
        private val DTC_RESPONSE_MODES = setOf(0x43, 0x47, 0x4A)

        /** Configuration commands sent after ATZ, in order. */
        val INIT_COMMANDS: List<String> = listOf("ATE0", "ATL0", "ATS0", "ATH0", "ATSP0")

        private val VOLTAGE = Regex("""(\d+(?:\.\d+)?)\s*V""", RegexOption.IGNORE_CASE)
        private val BARE_VOLTAGE = Regex("""^\s*(\d+(?:\.\d+)?)\s*$""")
    }
}
