package dev.headunits.obd.core.time

import java.time.Instant
import kotlin.time.Duration
import kotlin.time.toJavaDuration

/** Injectable time source so tests and the simulator are deterministic. */
interface Clock {
    fun now(): Instant
}

object SystemClock : Clock {
    override fun now(): Instant = Instant.now()
}

/**
 * A clock that only moves when the test tells it to. Starts at [initial] (default epoch).
 */
class FakeClock(
    initial: Instant = Instant.EPOCH,
) : Clock {
    private var current: Instant = initial

    override fun now(): Instant = current

    fun advance(duration: Duration) {
        current = current.plus(duration.toJavaDuration())
    }

    fun set(instant: Instant) {
        current = instant
    }
}
