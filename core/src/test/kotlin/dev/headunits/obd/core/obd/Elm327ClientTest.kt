package dev.headunits.obd.core.obd

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class Elm327ClientTest {

    private class FakeTransport(
        private val responses: Map<String, String> = emptyMap(),
        private val handler: ((String) -> String)? = null,
    ) : ElmTransport {
        val commands = mutableListOf<String>()
        val timeouts = mutableListOf<Duration>()
        var closed = false

        override suspend fun exchange(command: String, timeout: Duration): String {
            commands += command
            timeouts += timeout
            handler?.let { return it(command) }
            return responses[command]
                ?: throw IllegalStateException("unexpected command: $command")
        }

        override suspend fun close() {
            closed = true
        }
    }

    private fun bytes(vararg values: Int): ByteArray =
        ByteArray(values.size) { values[it].toByte() }

    private fun ByteArray.ints(): List<Int> = map { it.toInt() and 0xFF }

    private fun initResponses(
        version: String = "ATZ\r\rELM327 v1.5\r\r>",
    ): Map<String, String> = mapOf(
        "ATZ" to version,
        "ATE0" to "ATE0\r\rOK\r\r>",
        "ATL0" to "OK",
        "ATS0" to "OK",
        "ATH0" to "OK",
        "ATSP0" to "OK",
    )

    @Test
    fun `initialize configures the adapter and returns the version`() = runBlocking<Unit> {
        val transport = FakeTransport(initResponses())
        val sleeps = mutableListOf<Duration>()
        val client = Elm327Client(transport) { sleeps += it }

        val result = client.initialize()

        assertThat(result.isSuccess).isTrue()
        assertThat(result.getOrNull()).isEqualTo("ELM327 v1.5")
        assertThat(transport.commands)
            .containsExactly("ATZ", "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0")
            .inOrder()
        assertThat(transport.timeouts).containsExactly(
            Elm327Client.INIT_TIMEOUT,
            Elm327Client.INIT_TIMEOUT,
            Elm327Client.INIT_TIMEOUT,
            Elm327Client.INIT_TIMEOUT,
            Elm327Client.INIT_TIMEOUT,
            Elm327Client.INIT_TIMEOUT,
        )
        assertThat(sleeps).containsExactly(100.milliseconds)
    }

    @Test
    fun `initialize accepts a plain OK from ATZ`() = runBlocking<Unit> {
        val transport = FakeTransport(initResponses(version = "OK\r\r>"))
        val client = Elm327Client(transport) { }

        val result = client.initialize()

        assertThat(result.getOrNull()).isEqualTo("OK")
    }

    @Test
    fun `initialize fails when a configuration command is rejected`() = runBlocking<Unit> {
        val responses = initResponses().toMutableMap().apply { put("ATE0", "?") }
        val transport = FakeTransport(responses)
        val client = Elm327Client(transport) { }

        val result = client.initialize()

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).hasMessageThat().contains("ATE0")
    }

    @Test
    fun `initialize aborts at the first failure`() = runBlocking<Unit> {
        val responses = initResponses().toMutableMap().apply { put("ATL0", "NO DATA") }
        val transport = FakeTransport(responses)
        val client = Elm327Client(transport) { }

        val result = client.initialize()

        assertThat(result.isFailure).isTrue()
        assertThat(transport.commands).containsExactly("ATZ", "ATE0", "ATL0").inOrder()
    }

    @Test
    fun `initialize fails when ATZ is unintelligible`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("ATZ" to "garbage"))
        val client = Elm327Client(transport) { }

        val result = client.initialize()

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).hasMessageThat().contains("ATZ")
    }

    @Test
    fun `query formats the PID command and returns the payload`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("010C" to "010C\r\r41 0C 1A F8\r\r>"))
        val client = Elm327Client(transport) { }

        val result = client.query(Pids.RPM)

        assertThat(transport.commands).containsExactly("010C")
        assertThat(result.isSuccess).isTrue()
        assertThat(result.getOrThrow().ints()).containsExactly(0x1A, 0xF8).inOrder()
        assertThat(PidDecoders.rpm(result.getOrThrow())).isEqualTo(1726)
    }

    @Test
    fun `query trims CAN padding to the PID payload size`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("010C" to "7E8 06 41 0C 1A F8 00 00\r>"))
        val client = Elm327Client(transport) { }

        val payload = client.query(Pids.RPM).getOrThrow()

        assertThat(payload.ints()).containsExactly(0x1A, 0xF8).inOrder()
    }

    @Test
    fun `query picks the first matching ECU response`() = runBlocking<Unit> {
        val transport = FakeTransport(
            mapOf("010C" to "41 0C 1A F8\r41 0C 0C 80\r>"),
        )
        val client = Elm327Client(transport) { }

        val payload = client.query(Pids.RPM).getOrThrow()

        assertThat(payload.ints()).containsExactly(0x1A, 0xF8).inOrder()
    }

    @Test
    fun `query decodes a single-byte speed payload`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("010D" to "41 0D 2A\r>"))
        val client = Elm327Client(transport) { }

        val payload = client.query(Pids.Speed).getOrThrow()

        assertThat(payload.ints()).containsExactly(0x2A)
        assertThat(PidDecoders.speedKph(payload)).isEqualTo(42)
    }

    @Test
    fun `query supports frame indexed payloads`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("0100" to "0: 41 00 BE 3F A8 13\r>"))
        val client = Elm327Client(transport) { }

        val payload = client.query(Pids.SupportedPids01).getOrThrow()

        assertThat(SupportedPids.parse(0x00, payload)).contains(0x0C)
        assertThat(SupportedPids.parse(0x00, payload)).contains(0x20)
    }

    @Test
    fun `query fails on NO DATA`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("010C" to "NO DATA\r>"))
        val client = Elm327Client(transport) { }

        val result = client.query(Pids.RPM)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).hasMessageThat().contains("no data")
    }

    @Test
    fun `query fails on a negative response`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("010C" to "7F 01 12\r>"))
        val client = Elm327Client(transport) { }

        val result = client.query(Pids.RPM)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).hasMessageThat().contains("negative response")
    }

    @Test
    fun `query fails on a short payload`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("010C" to "41 0C 1A\r>"))
        val client = Elm327Client(transport) { }

        val result = client.query(Pids.RPM)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).hasMessageThat().contains("short payload")
    }

    @Test
    fun `query refuses clear and actuation modes`() = runBlocking<Unit> {
        val transport = FakeTransport(handler = { error("must not be called") })
        val client = Elm327Client(transport) { }

        val result = client.query(Pid(4, 0x00, "Clear DTCs", 0, 1.seconds))

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).hasMessageThat().contains("refusing non-mode-01")
        assertThat(transport.commands).isEmpty()
    }

    @Test
    fun `query wraps transport exceptions in a failure`() = runBlocking<Unit> {
        val transport = FakeTransport(handler = { error("link dropped") })
        val client = Elm327Client(transport) { }

        val result = client.query(Pids.RPM)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).hasMessageThat().contains("link dropped")
    }

    @Test
    fun `query strips CAN headers end to end`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("010D" to "7E8 03 41 0D 37\r>"))
        val client = Elm327Client(transport) { }

        val payload = client.query(Pids.Speed).getOrThrow()

        assertThat(payload.ints()).containsExactly(0x37)
        assertThat(PidDecoders.speedKph(payload)).isEqualTo(55)
    }

    @Test
    fun `readDtcs decodes P codes and skips padding`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("03" to "03\r\r43 01 33 00 00 00 00\r\r>"))
        val client = Elm327Client(transport) { }

        val result = client.readDtcs()

        assertThat(transport.commands).containsExactly("03")
        assertThat(result.getOrThrow()).containsExactly("P0133")
    }

    @Test
    fun `readDtcs matches the test plan DTC vectors`() = runBlocking<Unit> {
        suspend fun codes(response: String): List<String> =
            Elm327Client(FakeTransport(mapOf("03" to response))) { }.readDtcs().getOrThrow()

        assertThat(codes("43 01 18 00 00 00 00")).containsExactly("P0118")
        assertThat(codes("43 03 00 00 00 00 00")).containsExactly("P0300")
        assertThat(codes("43 52 34 00 00 00 00")).containsExactly("C1234")
        assertThat(codes("43 81 00 00 00 00 00")).containsExactly("B0100")
        assertThat(codes("43 C1 00 00 00 00 00")).containsExactly("U0100")
        assertThat(codes("43 01 18 03 00 00 00 00"))
            .containsExactly("P0118", "P0300")
            .inOrder()
        assertThat(codes("43 00 00 00 00 00 00")).isEmpty()
    }

    @Test
    fun `readDtcs decodes pending and permanent code services`() = runBlocking<Unit> {
        val pending = FakeTransport(mapOf("03" to "47 01 18 00 00 00 00\r>"))
        val permanent = FakeTransport(mapOf("03" to "4A 01 18 00 00 00 00\r>"))

        assertThat(Elm327Client(pending) { }.readDtcs().getOrThrow()).containsExactly("P0118")
        assertThat(Elm327Client(permanent) { }.readDtcs().getOrThrow()).containsExactly("P0118")
    }

    @Test
    fun `readDtcs assembles continuation frames before decoding`() = runBlocking<Unit> {
        val transport = FakeTransport(
            mapOf("03" to "0: 43 01 18\r1: 03 00 00 00 00 00\r>"),
        )
        val client = Elm327Client(transport) { }

        val codes = client.readDtcs().getOrThrow()

        assertThat(codes).containsExactly("P0118", "P0300").inOrder()
    }

    @Test
    fun `readDtcs fails on a truncated payload`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("03" to "43 01\r>"))
        val client = Elm327Client(transport) { }

        val result = client.readDtcs()

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).hasMessageThat().contains("malformed DTC")
    }

    @Test
    fun `readDtcs decodes P B C and U systems`() = runBlocking<Unit> {
        val transport = FakeTransport(
            mapOf("03" to "43 01 33 81 23 C1 00 42 00 00 00\r>"),
        )
        val client = Elm327Client(transport) { }

        val codes = client.readDtcs().getOrThrow()

        assertThat(codes).containsExactly("P0133", "B0123", "U0100", "C0200").inOrder()
    }

    @Test
    fun `readDtcs returns an empty list for NO DATA`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("03" to "NO DATA\r>"))
        val client = Elm327Client(transport) { }

        val result = client.readDtcs()

        assertThat(result.isSuccess).isTrue()
        assertThat(result.getOrThrow()).isEmpty()
    }

    @Test
    fun `readDtcs fails on an adapter error`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("03" to "CAN ERROR\r>"))
        val client = Elm327Client(transport) { }

        val result = client.readDtcs()

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).hasMessageThat().contains("DTC read failed")
    }

    @Test
    fun `batteryVoltage parses AT RV output`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("AT RV" to "AT RV\r\r12.6V\r\r>"))
        val client = Elm327Client(transport) { }

        val result = client.batteryVoltage()

        assertThat(transport.commands).containsExactly("AT RV")
        assertThat(result.getOrThrow()).isWithin(1e-9).of(12.6)
    }

    @Test
    fun `batteryVoltage decodes a mode 01 control module voltage response`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("AT RV" to "41 42 30 39\r>"))
        val client = Elm327Client(transport) { }

        assertThat(client.batteryVoltage().getOrThrow()).isWithin(1e-9).of(12.345)
    }

    @Test
    fun `batteryVoltage parses a bare number`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("AT RV" to "12.6\r>"))
        val client = Elm327Client(transport) { }

        assertThat(client.batteryVoltage().getOrThrow()).isWithin(1e-9).of(12.6)
    }

    @Test
    fun `batteryVoltage rejects unintelligible output`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("AT RV" to "?\r>"))
        val client = Elm327Client(transport) { }

        val result = client.batteryVoltage()

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).hasMessageThat().contains("battery voltage")
    }

    @Test
    fun `batteryVoltage rejects implausible values`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("AT RV" to "0.0V\r>"))
        val client = Elm327Client(transport) { }

        assertThat(client.batteryVoltage().isFailure).isTrue()
    }

    @Test
    fun `query uses the standard timeout`() = runBlocking<Unit> {
        val transport = FakeTransport(mapOf("010C" to "41 0C 1A F8\r>"))
        val client = Elm327Client(transport) { }

        client.query(Pids.RPM)

        assertThat(transport.timeouts).containsExactly(Elm327Client.QUERY_TIMEOUT)
        assertThat(Elm327Client.QUERY_TIMEOUT).isEqualTo(3.seconds)
    }
}
