package com.uaybalam.worldhop.core.saved

import com.uaybalam.worldhop.core.fares.FareDestination
import com.uaybalam.worldhop.core.fares.FareOption
import com.uaybalam.worldhop.core.fares.FareQuery

data class SavedTrip(
    val id: String,
    val query: FareQuery,
    val fare: FareOption?,
    val savedAtEpochMs: Long,
    val prices: List<PricePoint>,
    val lastCheck: PriceCheck?,
    val note: String,
    val noteEditedEpochMs: Long?,
    val destination: FareDestination? = null,
) {
    val price: Int? get() = prices.lastOrNull()?.price

    val isPlan: Boolean get() = fare == null

    companion object {
        fun of(id: String, query: FareQuery, fare: FareOption, nowMs: Long, destination: FareDestination? = null) =
            SavedTrip(
                id = id,
                query = query,
                fare = fare,
                savedAtEpochMs = nowMs,
                prices = listOfNotNull(fare.price?.let { PricePoint(nowMs, it) }),
                lastCheck = null,
                note = "",
                noteEditedEpochMs = null,
                destination = destination,
            )

        fun plan(id: String, query: FareQuery, nowMs: Long) =
            SavedTrip(
                id = id,
                query = query,
                fare = null,
                savedAtEpochMs = nowMs,
                prices = emptyList(),
                lastCheck = null,
                note = "",
                noteEditedEpochMs = null,
            )
    }
}

data class PricePoint(val epochMs: Long, val price: Int)

data class PriceCheck(val epochMs: Long, val listed: Boolean, val cheapest: Int?)
