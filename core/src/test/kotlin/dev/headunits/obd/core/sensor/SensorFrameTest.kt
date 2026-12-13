package dev.headunits.obd.core.sensor

import com.google.common.truth.Truth.assertThat
import dev.headunits.obd.core.model.Metric
import org.junit.Test
import java.time.Instant

class SensorFrameTest {
    @Test
    fun `parses VK1 channels and timestamp`() {
        val frame = SensorFrameParser.parse(
            "VK1|1700000000000|42|speed=42|rpm=3200|engineTempC=78|batteryV=12.4|leanDeg=18",
            receivedAt = Instant.EPOCH,
        ).getOrThrow()

        assertThat(frame.timestamp.toEpochMilli()).isEqualTo(1_700_000_000_000)
        assertThat(frame.sequence).isEqualTo(42)
        assertThat(frame.values[Metric.Speed]).isEqualTo(42.0)
        assertThat(frame.values[Metric.Rpm]).isEqualTo(3200.0)
        assertThat(frame.values[Metric.EngineTempC]).isEqualTo(78.0)
        assertThat(frame.values[Metric.BatteryVolts]).isEqualTo(12.4)
        assertThat(frame.values[Metric.LeanAngleDeg]).isEqualTo(18.0)
        assertThat(frame.toSnapshot().speedKph).isEqualTo(42)
    }

    @Test
    fun `unknown keys are ignored and malformed lines fail`() {
        val frame = SensorFrameParser.parse("VK1|1|1|speed=10|futureChannel=99").getOrThrow()
        assertThat(frame.values.keys).containsExactly(Metric.Speed)
        assertThat(SensorFrameParser.parse("not-a-frame").isFailure).isTrue()
        assertThat(SensorFrameParser.parse("VK1|1|1|unknown=5").isFailure).isTrue()
    }

    @Test
    fun `encode and parse round trip`() {
        val original = SensorFrame(
            timestamp = Instant.ofEpochMilli(1234),
            sequence = 7,
            values = mapOf(Metric.Speed to 33.0, Metric.BatteryVolts to 12.6),
        )
        val parsed = SensorFrameParser.parse(SensorLineCodec.encode(original)).getOrThrow()
        assertThat(parsed.values).containsExactly(Metric.Speed, 33.0, Metric.BatteryVolts, 12.6)
    }
}
