package com.uaybalam.worldhop.core.itinerary

import com.uaybalam.worldhop.core.config.ItineraryConfig
import com.uaybalam.worldhop.core.saved.SavedTrip
import com.uaybalam.worldhop.core.trip.TripType
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object PlanDays {
    fun start(trip: SavedTrip): LocalDate = trip.fare?.arrival?.toLocalDate() ?: trip.query.link.departure

    fun returnDate(trip: SavedTrip): LocalDate? = trip.query.link.takeIf { it.tripType == TripType.ROUND_TRIP }?.returnDate

    fun default(trip: SavedTrip): Int {
        val returnDate = returnDate(trip) ?: return ItineraryConfig.DEFAULT_ONE_WAY_DAYS
        return clamp(ChronoUnit.DAYS.between(start(trip), returnDate).toInt() + 1)
    }

    fun clamp(days: Int): Int = days.coerceIn(ItineraryConfig.MIN_PLAN_DAYS, ItineraryConfig.MAX_PLAN_DAYS)
}
