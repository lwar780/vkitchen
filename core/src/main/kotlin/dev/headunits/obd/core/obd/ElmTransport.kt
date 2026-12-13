package dev.headunits.obd.core.obd

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * A bidirectional ELM327 command channel. Implementations write [command] plus a line
 * terminator and return everything the adapter emitted until its prompt.
 */
interface ElmTransport {
    suspend fun exchange(command: String, timeout: Duration = 3.seconds): String

    suspend fun close()
}
