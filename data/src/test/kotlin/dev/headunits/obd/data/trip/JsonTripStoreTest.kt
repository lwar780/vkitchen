package dev.headunits.obd.data.trip

import com.google.common.truth.Truth.assertThat
import dev.headunits.obd.core.model.ProductLine
import dev.headunits.obd.core.model.TripReceipt
import dev.headunits.obd.core.model.VehicleKind
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.nio.file.Files
import java.time.Instant

class JsonTripStoreTest {
    private fun receipt(id: String, distance: Double) = TripReceipt(
        id = id,
        line = ProductLine.Auto,
        kind = VehicleKind.FourWheeler,
        startedAt = Instant.ofEpochMilli(1_000),
        endedAt = Instant.ofEpochMilli(61_000),
        distanceKm = distance,
        durationSeconds = 60,
        idleSeconds = 0,
        avgSpeedKph = 30.0,
        maxSpeedKph = 50,
        maxCoolantC = 90,
        startBatteryVolts = 12.4,
        endBatteryVolts = 13.8,
    )

    @Test
    fun `append and recent return newest first with a limit`() = runTest {
        val file = Files.createTempFile("vkitchen-trips", ".jsonl").toFile()
        file.delete()
        val store = JsonTripStore(file)
        store.append(receipt("a", 1.0))
        store.append(receipt("b", 2.0))
        store.append(receipt("c", 3.0))

        val recent = store.recent(2)
        assertThat(recent.map { it.id }).containsExactly("c", "b").inOrder()
        assertThat(recent.first().distanceKm).isEqualTo(3.0)
        store.clear()
        assertThat(store.recent()).isEmpty()
        file.delete()
    }

    @Test
    fun `corrupt lines are skipped`() = runTest {
        val file = Files.createTempFile("vkitchen-trips", ".jsonl").toFile()
        file.writeText("not json\n")
        val store = JsonTripStore(file)
        store.append(receipt("ok", 4.0))
        assertThat(store.recent().map { it.id }).containsExactly("ok")
        file.delete()
    }
}
