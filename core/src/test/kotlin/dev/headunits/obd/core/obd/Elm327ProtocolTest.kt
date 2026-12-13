package dev.headunits.obd.core.obd

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class Elm327ProtocolTest {

    private fun bytes(vararg values: Int): ByteArray =
        ByteArray(values.size) { values[it].toByte() }

    private fun ByteArray.ints(): List<Int> = map { it.toInt() and 0xFF }

    private fun payloads(response: ElmResponse): List<ByteArray> {
        assertThat(response).isInstanceOf(ElmResponse.Data::class.java)
        return (response as ElmResponse.Data).bytes
    }

    private fun errorMessage(response: ElmResponse): String {
        assertThat(response).isInstanceOf(ElmResponse.Error::class.java)
        return (response as ElmResponse.Error).message
    }

    @Test
    fun `parses a single frame with echo searching notice and prompt`() {
        val response = Elm327Protocol.parse("010C\r\rSEARCHING...\r41 0C 1A F8\r\r>")

        val payload = payloads(response)
        assertThat(payload).hasSize(1)
        assertThat(payload.first().ints())
            .containsExactly(0x41, 0x0C, 0x1A, 0xF8)
            .inOrder()
    }

    @Test
    fun `tolerates surrounding whitespace and lowercase hex`() {
        val payload = payloads(Elm327Protocol.parse("   41 0c 1a f8   \r\n"))
        assertThat(payload.single().ints())
            .containsExactly(0x41, 0x0C, 0x1A, 0xF8)
            .inOrder()
    }

    @Test
    fun `parses glued hex without separators`() {
        val payload = payloads(Elm327Protocol.parse("410C1AF8\r>"))
        assertThat(payload.single().ints())
            .containsExactly(0x41, 0x0C, 0x1A, 0xF8)
            .inOrder()
    }

    @Test
    fun `parses tab separated bytes`() {
        val payload = payloads(Elm327Protocol.parse("41\t0C\t1A\tF8"))
        assertThat(payload.single().ints())
            .containsExactly(0x41, 0x0C, 0x1A, 0xF8)
            .inOrder()
    }

    @Test
    fun `keeps every line of a multiline response`() {
        val payload = payloads(Elm327Protocol.parse("41 0C 1A F8\r41 0D 2A\r>"))

        assertThat(payload).hasSize(2)
        assertThat(payload[0].ints()).containsExactly(0x41, 0x0C, 0x1A, 0xF8).inOrder()
        assertThat(payload[1].ints()).containsExactly(0x41, 0x0D, 0x2A).inOrder()
    }

    @Test
    fun `strips optional frame indices and assembles continuations`() {
        val payload = payloads(Elm327Protocol.parse("0: 41 0C 1A F8\r1: 41 0D 2A\r"))

        assertThat(payload).hasSize(1)
        assertThat(payload.single().ints())
            .containsExactly(0x41, 0x0C, 0x1A, 0xF8, 0x41, 0x0D, 0x2A)
            .inOrder()
    }

    @Test
    fun `keeps independent responses separate`() {
        val payload = payloads(Elm327Protocol.parse("0: 41 0C 1A F8\r0: 41 0D 2A\r"))

        assertThat(payload).hasSize(2)
        assertThat(payload[0].ints()).containsExactly(0x41, 0x0C, 0x1A, 0xF8).inOrder()
        assertThat(payload[1].ints()).containsExactly(0x41, 0x0D, 0x2A).inOrder()
    }

    @Test
    fun `strips an 11 bit CAN header and DLC`() {
        val payload = payloads(Elm327Protocol.parse("7E8 06 41 0C 1A F8 00 00\r>"))

        assertThat(payload).hasSize(1)
        assertThat(payload.single().ints())
            .containsExactly(0x41, 0x0C, 0x1A, 0xF8, 0x00, 0x00)
            .inOrder()
    }

    @Test
    fun `strips a 29 bit CAN header and DLC`() {
        val payload = payloads(Elm327Protocol.parse("18DAF110 06 41 0D 37 00 00 00\r>"))

        assertThat(payload).hasSize(1)
        assertThat(payload.single().ints())
            .containsExactly(0x41, 0x0D, 0x37, 0x00, 0x00, 0x00)
            .inOrder()
    }

    @Test
    fun `assembles multi frame ISO TP responses`() {
        val payload = payloads(
            Elm327Protocol.parse("0: 49 02 01 00 00 00 31\r1: 49 02 01 00 00 00 32\r>"),
        )

        assertThat(payload).hasSize(1)
        assertThat(payload.single().ints()).containsExactly(
            0x49, 0x02, 0x01, 0x00, 0x00, 0x00, 0x31,
            0x49, 0x02, 0x01, 0x00, 0x00, 0x00, 0x32,
        ).inOrder()
    }

    @Test
    fun `strips a prompt that is glued to the payload`() {
        val payload = payloads(Elm327Protocol.parse("41 0C 1A F8>"))
        assertThat(payload.single().ints()).containsExactly(0x41, 0x0C, 0x1A, 0xF8).inOrder()
    }

    @Test
    fun `does not mistake a header-only frame for an echo`() {
        val payload = payloads(Elm327Protocol.parse("41 0C\r>"))
        assertThat(payload.single().ints()).containsExactly(0x41, 0x0C).inOrder()
    }

    @Test
    fun `recognizes NO DATA`() {
        assertThat(Elm327Protocol.parse("010C\rNO DATA\r>")).isEqualTo(ElmResponse.NoData)
    }

    @Test
    fun `recognizes OK`() {
        assertThat(Elm327Protocol.parse("ATE0\r\rOK\r\r>")).isEqualTo(ElmResponse.Ok)
    }

    @Test
    fun `recognizes a question mark as an unsupported command`() {
        val message = errorMessage(Elm327Protocol.parse("?\r>"))
        assertThat(message).contains("unrecognized")
    }

    @Test
    fun `recognizes STOPPED`() {
        val message = errorMessage(Elm327Protocol.parse("STOPPED\r>"))
        assertThat(message).contains("stopped")
    }

    @Test
    fun `recognizes UNABLE TO CONNECT`() {
        val message = errorMessage(Elm327Protocol.parse("SEARCHING...\rUNABLE TO CONNECT\r>"))
        assertThat(message).contains("unable to connect")
    }

    @Test
    fun `recognizes a failed BUS INIT`() {
        val message = errorMessage(Elm327Protocol.parse("BUS INIT: ...ERROR\r>"))
        assertThat(message).contains("bus initialization failed")
    }

    @Test
    fun `ignores a successful BUS INIT and returns data`() {
        val payload = payloads(Elm327Protocol.parse("BUS INIT: OK\r41 0C 1A F8"))
        assertThat(payload.single().ints()).containsExactly(0x41, 0x0C, 0x1A, 0xF8).inOrder()
    }

    @Test
    fun `decodes a negative response with its service and NRC`() {
        val message = errorMessage(Elm327Protocol.parse("7F 01 12\r>"))

        assertThat(message).contains("negative response")
        assertThat(message).contains("0x01")
        assertThat(message).contains("0x12")
        assertThat(message).contains("sub-function not supported")
    }

    @Test
    fun `negative response wins even when other lines look valid`() {
        val message = errorMessage(Elm327Protocol.parse("41 0C 1A F8\r7F 01 11\r"))
        assertThat(message).contains("service not supported")
    }

    @Test
    fun `recognizes adapter error strings`() {
        assertThat(errorMessage(Elm327Protocol.parse("CAN ERROR"))).contains("adapter error")
        assertThat(errorMessage(Elm327Protocol.parse("BUFFER FULL"))).contains("adapter error")
        assertThat(errorMessage(Elm327Protocol.parse("BUS BUSY"))).contains("adapter error")
    }

    @Test
    fun `returns an error for an empty response`() {
        assertThat(errorMessage(Elm327Protocol.parse(""))).contains("empty")
        assertThat(errorMessage(Elm327Protocol.parse("\r\n\r\n>"))).contains("empty")
    }

    @Test
    fun `returns an error for adapter banners and other text`() {
        assertThat(errorMessage(Elm327Protocol.parse("ELM327 v1.5"))).contains("unrecognized")
    }

    @Test
    fun `returns an error when only SEARCHING is emitted`() {
        assertThat(errorMessage(Elm327Protocol.parse("SEARCHING...\r>"))).contains("no usable")
    }
}
