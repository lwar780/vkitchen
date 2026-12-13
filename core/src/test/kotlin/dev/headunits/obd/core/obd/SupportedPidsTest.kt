package dev.headunits.obd.core.obd

import com.google.common.truth.Truth.assertThat
import dev.headunits.obd.core.model.Metric
import dev.headunits.obd.core.model.MetricCapabilities
import dev.headunits.obd.core.model.SourceKind
import org.junit.Test

class SupportedPidsTest {

    private fun bytes(vararg values: Int): ByteArray =
        ByteArray(values.size) { values[it].toByte() }

    @Test
    fun `decodes a known PID 00 bitmap`() {
        val supported = SupportedPids.parse(0x00, bytes(0xBE, 0x3F, 0xA8, 0x13))

        assertThat(supported).containsExactly(
            0x01, 0x03, 0x04, 0x05, 0x06, 0x07,
            0x0B, 0x0C, 0x0D, 0x0E, 0x0F, 0x10,
            0x11, 0x13, 0x15,
            0x1C, 0x1F, 0x20,
        )
    }

    @Test
    fun `maps the highest bit of a page to base plus one`() {
        assertThat(SupportedPids.parse(0x20, bytes(0x80, 0x00, 0x00, 0x00)))
            .containsExactly(0x21)
        assertThat(SupportedPids.parse(0x40, bytes(0x40, 0x00, 0x00, 0x00)))
            .containsExactly(0x42)
    }

    @Test
    fun `maps the lowest bit of a page to base plus 32`() {
        assertThat(SupportedPids.parse(0x00, bytes(0x00, 0x00, 0x00, 0x01)))
            .containsExactly(0x20)
        assertThat(SupportedPids.parse(0x20, bytes(0x00, 0x00, 0x00, 0x01)))
            .containsExactly(0x40)
    }

    @Test
    fun `an all-zero bitmap supports nothing`() {
        assertThat(SupportedPids.parse(0x00, bytes(0x00, 0x00, 0x00, 0x00))).isEmpty()
    }

    @Test
    fun `an all-ones bitmap supports the whole page`() {
        val supported = SupportedPids.parse(0x00, bytes(0xFF, 0xFF, 0xFF, 0xFF))
        assertThat(supported).isEqualTo((1..32).toSet())
    }

    @Test
    fun `short bitmaps decode to an empty set`() {
        assertThat(SupportedPids.parse(0x00, bytes())).isEmpty()
        assertThat(SupportedPids.parse(0x00, bytes(0xBE))).isEmpty()
        assertThat(SupportedPids.parse(0x00, bytes(0xBE, 0x3F, 0xA8))).isEmpty()
    }

    @Test
    fun `extra bytes are ignored`() {
        val supported = SupportedPids.parse(0x00, bytes(0xBE, 0x3F, 0xA8, 0x13, 0xFF))
        assertThat(supported).doesNotContain(0x1D)
        assertThat(supported).contains(0x20)
    }

    @Test
    fun `hasNextRange reports page continuation`() {
        assertThat(SupportedPids.hasNextRange(0x00, bytes(0xBE, 0x3F, 0xA8, 0x13))).isTrue()
        assertThat(SupportedPids.hasNextRange(0x00, bytes(0xBE, 0x3F, 0xA8, 0x10))).isFalse()
    }

    @Test
    fun `capabilities map supported PIDs onto metrics`() {
        val capabilities = MetricCapabilities.fromSupportedPids(
            setOf(0x0C, 0x0D, 0x05, 0x42, 0x99),
        )

        assertThat(capabilities.supported).containsExactly(
            Metric.Rpm,
            Metric.Speed,
            Metric.CoolantC,
            Metric.BatteryVolts,
        )
        assertThat(capabilities.source).isEqualTo(SourceKind.Elm327Ble)
        assertThat(capabilities.supports(Metric.Rpm)).isTrue()
        assertThat(capabilities.supports(Metric.FuelRateLph)).isFalse()
    }

    @Test
    fun `capabilities keep the requested source`() {
        val capabilities = MetricCapabilities.fromSupportedPids(
            setOf(0x0D),
            source = SourceKind.Esp32Sensor,
        )
        assertThat(capabilities.source).isEqualTo(SourceKind.Esp32Sensor)
        assertThat(capabilities.supported).containsExactly(Metric.Speed)
    }

    @Test
    fun `capabilities of an empty bitmap are empty`() {
        assertThat(MetricCapabilities.fromSupportedPids(emptySet()).supported).isEmpty()
    }
}
