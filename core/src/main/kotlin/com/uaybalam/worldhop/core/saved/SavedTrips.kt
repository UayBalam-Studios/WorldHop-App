package com.uaybalam.worldhop.core.saved

import com.uaybalam.worldhop.core.config.SavedTripsConfig
import com.uaybalam.worldhop.core.fares.FareOption
import com.uaybalam.worldhop.core.fares.FareQuery

object SavedTrips {
    sealed interface AddResult {
        data class Added(val items: List<SavedTrip>) : AddResult

        data class Duplicate(val existingId: String) : AddResult

        data object Full : AddResult
    }

    data class Removal(val items: List<SavedTrip>, val trip: SavedTrip, val index: Int)

    fun sameFare(a: FareOption, b: FareOption): Boolean {
        val numbers = a.flightNumbers
        val others = b.flightNumbers
        return if (numbers.isNotEmpty() && others.isNotEmpty()) {
            numbers == others
        } else {
            a.airlines == b.airlines && a.departure == b.departure && a.arrival == b.arrival
        }
    }

    fun find(items: List<SavedTrip>, query: FareQuery, fare: FareOption): SavedTrip? =
        items.firstOrNull { trip -> trip.query.link == query.link && trip.fare?.let { sameFare(it, fare) } == true }

    fun findPlan(items: List<SavedTrip>, query: FareQuery): SavedTrip? = items.firstOrNull { it.isPlan && it.query.link == query.link }

    fun add(items: List<SavedTrip>, trip: SavedTrip, max: Int = SavedTripsConfig.MAX_SAVED_TRIPS): AddResult {
        val existing = trip.fare?.let { find(items, trip.query, it) } ?: if (trip.isPlan) findPlan(items, trip.query) else null
        existing?.let { return AddResult.Duplicate(it.id) }
        if (items.size >= max) return AddResult.Full
        return AddResult.Added(listOf(trip) + items)
    }

    fun remove(items: List<SavedTrip>, id: String): Removal? {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return null
        return Removal(items.take(index) + items.drop(index + 1), items[index], index)
    }

    fun restore(items: List<SavedTrip>, removal: Removal): List<SavedTrip> {
        val index = removal.index.coerceAtMost(items.size)
        return items.take(index) + removal.trip + items.drop(index)
    }

    fun withNote(items: List<SavedTrip>, id: String, text: String, nowMs: Long): List<SavedTrip> =
        items.map { trip ->
            if (trip.id != id) trip else trip.copy(note = text.take(SavedTripsConfig.NOTE_MAX_CHARS), noteEditedEpochMs = nowMs)
        }

    fun withCheck(items: List<SavedTrip>, id: String, check: PriceCheck, price: Int?): List<SavedTrip> =
        items.map { trip ->
            if (trip.id != id) {
                trip
            } else {
                val prices = if (check.listed && price != null) capped(trip.prices + PricePoint(check.epochMs, price)) else trip.prices
                trip.copy(prices = prices, lastCheck = check)
            }
        }

    private fun capped(prices: List<PricePoint>): List<PricePoint> =
        if (prices.size <= SavedTripsConfig.MAX_PRICE_POINTS) {
            prices
        } else {
            listOf(prices.first()) + prices.takeLast(SavedTripsConfig.MAX_PRICE_POINTS - 1)
        }
}
