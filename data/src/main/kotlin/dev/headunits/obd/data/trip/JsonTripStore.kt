package dev.headunits.obd.data.trip

import android.content.Context
import dev.headunits.obd.core.model.TripReceipt
import dev.headunits.obd.core.trip.TripStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/** Local JSONL trip log. Small, append-only, and easy to export; Room is phase 2. */
class JsonTripStore(
    context: Context,
    private val file: File = File(context.filesDir, "trips.jsonl"),
) : TripStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    override suspend fun append(receipt: TripReceipt) = withContext(Dispatchers.IO) {
        mutex.withLock {
            file.parentFile?.mkdirs()
            file.appendText(json.encodeToString(TripDto.from(receipt)) + "\n")
        }
    }

    override suspend fun recent(limit: Int): List<TripReceipt> = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!file.exists()) return@withLock emptyList()
            file.readLines()
                .asSequence()
                .mapNotNull { line -> runCatching { json.decodeFromString<TripDto>(line).toModel() }.getOrNull() }
                .toList()
                .takeLast(limit)
                .reversed()
        }
    }

    override suspend fun clear() = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (file.exists()) file.delete()
        }
    }
}
