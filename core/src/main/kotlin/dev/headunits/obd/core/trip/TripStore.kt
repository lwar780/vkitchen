package dev.headunits.obd.core.trip

import dev.headunits.obd.core.model.TripReceipt

/** Persistence for completed trips. Implementations are local-only. */
interface TripStore {
    suspend fun append(receipt: TripReceipt)
    suspend fun recent(limit: Int = 30): List<TripReceipt>
    suspend fun clear()
}
