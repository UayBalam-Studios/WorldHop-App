package com.uaybalam.worldhop.core.saved

import com.uaybalam.worldhop.core.config.SavedTripsConfig
import com.uaybalam.worldhop.core.fares.FareOption
import com.uaybalam.worldhop.core.links.LinkQuery
import com.uaybalam.worldhop.core.trip.TripType
import java.time.Duration
import java.time.temporal.ChronoUnit
import java.util.Currency
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object ArrivalClock {
    fun offsetMinutes(fare: FareOption): Int? {
        val departure = fare.departure ?: return null
        val arrival = fare.arrival ?: return null
        if (fare.minutes <= 0) return null
        val raw = Duration.between(departure, arrival).toMinutes() - fare.minutes
        val step = SavedTripsConfig.LOCAL_TIME_STEP_MIN
        val rounded = (raw.toDouble() / step).roundToInt() * step
        return rounded.takeIf { abs(it) <= SavedTripsConfig.MAX_LOCAL_OFFSET_MIN }
    }
}

object CountryCurrency {
    fun code(countryCode: String): String? =
        runCatching { Currency.getInstance(Locale.Builder().setRegion(countryCode).build())?.currencyCode }.getOrNull()
}

object TripNights {
    fun of(link: LinkQuery): Int? {
        if (link.tripType != TripType.ROUND_TRIP) return null
        val returnDate = link.returnDate ?: return null
        return ChronoUnit.DAYS.between(link.departure, returnDate).toInt()
    }
}
