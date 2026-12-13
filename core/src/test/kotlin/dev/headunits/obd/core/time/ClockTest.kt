package dev.headunits.obd.core.time

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class ClockTest {

    private val base = Instant.parse("2026-01-02T03:04:05Z")

    @Test
    fun `fake clock starts at epoch by default`() {
        assertThat(FakeClock().now()).isEqualTo(Instant.EPOCH)
    }

    @Test
    fun `fake clock does not move on its own`() {
        val clock = FakeClock(base)

        assertThat(clock.now()).isEqualTo(base)
        assertThat(clock.now()).isEqualTo(base)
    }

    @Test
    fun `advance moves the fake clock by the given duration`() {
        val clock = FakeClock(base)

        clock.advance(1500.milliseconds)

        assertThat(clock.now()).isEqualTo(base.plusMillis(1500))
    }

    @Test
    fun `advance accumulates`() {
        val clock = FakeClock(base)

        clock.advance(2.seconds)
        clock.advance(500.milliseconds)

        assertThat(clock.now()).isEqualTo(base.plusMillis(2500))
    }

    @Test
    fun `set pins the fake clock to an instant`() {
        val clock = FakeClock(base)
        val other = Instant.parse("2026-12-31T23:59:59Z")

        clock.set(other)

        assertThat(clock.now()).isEqualTo(other)
    }

    @Test
    fun `system clock tracks wall time`() {
        val before = Instant.now()
        val now = SystemClock.now()
        val after = Instant.now()

        assertThat(now).isAtLeast(before)
        assertThat(now).isAtMost(after)
    }
}
