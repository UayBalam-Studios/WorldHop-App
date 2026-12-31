package com.uaybalam.worldhop.core.saved

import com.uaybalam.worldhop.core.config.SavedTripsConfig
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

sealed interface PriceLine {
    data object DatesPassed : PriceLine

    data object NoPrice : PriceLine

    data class NotListed(val checkDate: LocalDate) : PriceLine

    data object JustSaved : PriceLine

    data class SavedOn(val saveDate: LocalDate) : PriceLine

    data class Down(val amount: Int, val since: LocalDate) : PriceLine

    data class Up(val amount: Int, val since: LocalDate) : PriceLine

    data class Same(val since: LocalDate) : PriceLine

    companion object {
        fun of(trip: SavedTrip, nowMs: Long, today: LocalDate, zone: ZoneId): PriceLine {
            if (trip.query.link.departure < today) return DatesPassed
            val saveDate = dateOf(trip.savedAtEpochMs, zone)
            val justSaved = nowMs - trip.savedAtEpochMs < SavedTripsConfig.JUST_SAVED_MS
            if (trip.isPlan) return if (justSaved) JustSaved else SavedOn(saveDate)
            val prices = trip.prices
            if (prices.isEmpty()) return NoPrice
            val check = trip.lastCheck
            if (check != null && !check.listed) return NotListed(dateOf(check.epochMs, zone))
            if (prices.size == 1) return if (justSaved) JustSaved else SavedOn(saveDate)
            val first = prices.first().price
            val last = prices.last().price
            return when {
                last < first -> Down(first - last, saveDate)
                last > first -> Up(last - first, saveDate)
                else -> Same(saveDate)
            }
        }

        private fun dateOf(epochMs: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()
    }
}
