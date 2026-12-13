package dev.headunits.obd.core.obd

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PidDecodersTest {

    private fun bytes(vararg values: Int): ByteArray =
        ByteArray(values.size) { values[it].toByte() }

    @Test
    fun `decodes RPM at quarter resolution`() {
        assertThat(PidDecoders.rpm(bytes(0x1A, 0xF8))).isEqualTo(1726)
        assertThat(PidDecoders.rpm(bytes(0x0C, 0x80))).isEqualTo(800)
        assertThat(PidDecoders.rpm(bytes(0x00, 0x00))).isEqualTo(0)
        assertThat(PidDecoders.rpm(bytes(0xFF, 0xFF))).isEqualTo(16383)
        assertThat(PidDecoders.rpm(bytes(0x00, 0x03))).isEqualTo(0)
    }

    @Test
    fun `decodes vehicle speed in km per hour`() {
        assertThat(PidDecoders.speedKph(bytes(0x2A))).isEqualTo(42)
        assertThat(PidDecoders.speedKph(bytes(0x00))).isEqualTo(0)
        assertThat(PidDecoders.speedKph(bytes(0xFF))).isEqualTo(255)
    }

    @Test
    fun `decodes coolant and intake temperature with the -40 offset`() {
        assertThat(PidDecoders.coolantC(bytes(0x7B))).isEqualTo(83)
        assertThat(PidDecoders.coolantC(bytes(0x00))).isEqualTo(-40)
        assertThat(PidDecoders.coolantC(bytes(0xFF))).isEqualTo(215)

        assertThat(PidDecoders.intakeC(bytes(0x5A))).isEqualTo(50)
        assertThat(PidDecoders.intakeC(bytes(0x28))).isEqualTo(0)
    }

    @Test
    fun `decodes throttle percentage`() {
        assertThat(PidDecoders.throttlePct(bytes(0x00))).isWithin(1e-9).of(0.0)
        assertThat(PidDecoders.throttlePct(bytes(0xFF))).isWithin(1e-9).of(100.0)
        assertThat(PidDecoders.throttlePct(bytes(0x80))).isWithin(1e-6).of(50.196078431)
    }

    @Test
    fun `decodes control module voltage in volts`() {
        assertThat(PidDecoders.controlModuleVolts(bytes(0x31, 0x38))).isWithin(1e-9).of(12.6)
        assertThat(PidDecoders.controlModuleVolts(bytes(0x0C, 0x1A))).isWithin(1e-9).of(3.098)
        assertThat(PidDecoders.controlModuleVolts(bytes(0x30, 0x39))).isWithin(1e-9).of(12.345)
        assertThat(PidDecoders.controlModuleVolts(bytes(0x00, 0x00))).isWithin(1e-9).of(0.0)
    }

    @Test
    fun `decodes fuel rate in litres per hour`() {
        assertThat(PidDecoders.fuelRateLph(bytes(0x00, 0x64))).isWithin(1e-9).of(5.0)
        assertThat(PidDecoders.fuelRateLph(bytes(0x0A, 0x00))).isWithin(1e-9).of(128.0)
        assertThat(PidDecoders.fuelRateLph(bytes(0x00, 0xFA))).isWithin(1e-9).of(12.5)
    }

    @Test
    fun `decodes fuel level percentage`() {
        assertThat(PidDecoders.fuelLevelPct(bytes(0x00))).isWithin(1e-9).of(0.0)
        assertThat(PidDecoders.fuelLevelPct(bytes(0xFF))).isWithin(1e-9).of(100.0)
        assertThat(PidDecoders.fuelLevelPct(bytes(0x80))).isWithin(1e-6).of(50.196078431)
    }

    @Test
    fun `decodes engine load percentage`() {
        assertThat(PidDecoders.engineLoadPct(bytes(0x00))).isWithin(1e-9).of(0.0)
        assertThat(PidDecoders.engineLoadPct(bytes(0xFF))).isWithin(1e-9).of(100.0)
        assertThat(PidDecoders.engineLoadPct(bytes(0x80))).isWithin(1e-6).of(50.196078431)
    }

    @Test
    fun `decodes MAF in grams per second`() {
        assertThat(PidDecoders.mafGps(bytes(0x01, 0x90))).isWithin(1e-9).of(4.0)
        assertThat(PidDecoders.mafGps(bytes(0x00, 0x64))).isWithin(1e-9).of(1.0)
        assertThat(PidDecoders.mafGps(bytes(0x01, 0x00))).isWithin(1e-9).of(2.56)
    }

    @Test
    fun `decodes short term fuel trim around 128`() {
        assertThat(PidDecoders.shortFuelTrimPct(bytes(0x80))).isWithin(1e-9).of(0.0)
        assertThat(PidDecoders.shortFuelTrimPct(bytes(0xA0))).isWithin(1e-9).of(25.0)
        assertThat(PidDecoders.shortFuelTrimPct(bytes(0x60))).isWithin(1e-9).of(-25.0)
        assertThat(PidDecoders.shortFuelTrimPct(bytes(0xFF))).isWithin(1e-9).of(99.21875)
        assertThat(PidDecoders.shortFuelTrimPct(bytes(0x00))).isWithin(1e-9).of(-100.0)
    }

    @Test
    fun `decodes long term fuel trim around 128`() {
        assertThat(PidDecoders.longFuelTrimPct(bytes(0x80))).isWithin(1e-9).of(0.0)
        assertThat(PidDecoders.longFuelTrimPct(bytes(0x90))).isWithin(1e-9).of(12.5)
        assertThat(PidDecoders.longFuelTrimPct(bytes(0x70))).isWithin(1e-9).of(-12.5)
        assertThat(PidDecoders.longFuelTrimPct(bytes(0xFF))).isWithin(1e-9).of(99.21875)
    }

    @Test
    fun `two byte decoders return null on a short payload`() {
        assertThat(PidDecoders.rpm(bytes(0x1A))).isNull()
        assertThat(PidDecoders.controlModuleVolts(bytes(0x31))).isNull()
        assertThat(PidDecoders.fuelRateLph(bytes(0x00))).isNull()
        assertThat(PidDecoders.mafGps(bytes(0x01))).isNull()
    }

    @Test
    fun `one byte decoders return null on an empty payload`() {
        assertThat(PidDecoders.speedKph(bytes())).isNull()
        assertThat(PidDecoders.coolantC(bytes())).isNull()
        assertThat(PidDecoders.intakeC(bytes())).isNull()
        assertThat(PidDecoders.throttlePct(bytes())).isNull()
        assertThat(PidDecoders.fuelLevelPct(bytes())).isNull()
        assertThat(PidDecoders.engineLoadPct(bytes())).isNull()
        assertThat(PidDecoders.shortFuelTrimPct(bytes())).isNull()
        assertThat(PidDecoders.longFuelTrimPct(bytes())).isNull()
    }

    @Test
    fun `ignores trailing bytes`() {
        assertThat(PidDecoders.speedKph(bytes(0x2A, 0x99, 0x99))).isEqualTo(42)
        assertThat(PidDecoders.rpm(bytes(0x1A, 0xF8, 0xFF))).isEqualTo(1726)
    }
}
