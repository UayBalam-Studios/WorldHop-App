package com.uaybalam.worldhop.core.itinerary

import com.uaybalam.worldhop.core.config.ItineraryConfig
import com.uaybalam.worldhop.core.destination.Place
import java.time.LocalDate
import java.time.LocalTime

data class Itinerary(
    val tripId: String,
    val createdAtEpochMs: Long,
    val language: String,
    val model: String,
    val promptVersion: Int?,
    val days: List<ItineraryDay>,
    val editedAtEpochMs: Long? = null,
) {
    val stopCount: Int get() = days.sumOf { it.stops.size }
}

data class ItineraryDay(val number: Int, val date: LocalDate, val stops: List<ItineraryStop>)

data class ItineraryStop(
    val kind: StopKind,
    val timeOfDay: TimeOfDay?,
    val title: String,
    val note: String? = null,
    val place: PlaceSnapshot? = null,
    val flight: FlightFacts? = null,
    val meal: Meal? = null,
) {
    val pinned: Boolean get() = kind != StopKind.SUGGESTED

    val shownMeal: Meal? get() = meal?.takeIf { it.fits(timeOfDay) }

    companion object {
        val ORDER: Comparator<ItineraryStop> =
            compareBy<ItineraryStop> { it.timeOfDay?.ordinal ?: Int.MAX_VALUE }.thenBy { if (it.kind == StopKind.ARRIVAL) 0 else 1 }

        fun arrival(time: LocalTime, airport: String, fromCity: String?, airlines: List<String>) =
            ItineraryStop(StopKind.ARRIVAL, TimeOfDay.at(time), title = "", flight = FlightFacts(time, airport, fromCity, airlines))

        fun departure(airport: String, toCity: String?) =
            ItineraryStop(StopKind.DEPARTURE, timeOfDay = null, title = "", flight = FlightFacts(null, airport, toCity, emptyList()))
    }
}

enum class StopKind(val code: String) {
    ARRIVAL("arrival"),

    DEPARTURE("departure"),
    SUGGESTED("suggested"),
    ;

    companion object {
        fun of(code: String): StopKind = entries.firstOrNull { it.code == code } ?: throw IllegalArgumentException(code)
    }
}

enum class Meal(val code: String, val slot: TimeOfDay, private val shownIn: ClosedRange<TimeOfDay>) {
    BREAKFAST("breakfast", TimeOfDay.MORNING, TimeOfDay.EARLY_MORNING..TimeOfDay.LATE_MORNING),
    LUNCH("lunch", TimeOfDay.MIDDAY, TimeOfDay.MIDDAY..TimeOfDay.AFTERNOON),
    DINNER("dinner", TimeOfDay.EVENING, TimeOfDay.EVENING..TimeOfDay.NIGHT),
    ;

    fun fits(time: TimeOfDay?): Boolean = time != null && time in shownIn

    companion object {
        fun of(code: String?): Meal? = entries.firstOrNull { it.code == code }
    }
}

enum class TimeOfDay(val code: String, val fromHour: Int) {
    EARLY_MORNING("early_morning", ItineraryConfig.EARLY_MORNING_FROM_HOUR),
    MORNING("morning", ItineraryConfig.MORNING_FROM_HOUR),
    LATE_MORNING("late_morning", ItineraryConfig.LATE_MORNING_FROM_HOUR),
    MIDDAY("midday", ItineraryConfig.MIDDAY_FROM_HOUR),
    AFTERNOON("afternoon", ItineraryConfig.AFTERNOON_FROM_HOUR),
    EVENING("evening", ItineraryConfig.EVENING_FROM_HOUR),
    NIGHT("night", ItineraryConfig.NIGHT_FROM_HOUR),
    ;

    companion object {
        fun of(code: String?): TimeOfDay? = entries.firstOrNull { it.code == code }

        fun at(time: LocalTime): TimeOfDay = entries.last { time.hour >= it.fromHour }
    }
}

data class FlightFacts(val time: LocalTime?, val airport: String, val otherCity: String?, val airlines: List<String>)

data class PlaceSnapshot(
    val title: String,
    val type: String?,
    val placeId: String?,
    val photoUrl: String?,
    val lat: Double?,
    val lon: Double?,
) {
    fun toPlace(): Place =
        Place(title = title, type = type, typeIds = emptyList(), lat = lat, lon = lon, rating = null, reviews = null, placeId = placeId, photoUrl = photoUrl)

    companion object {
        fun of(place: Place) = PlaceSnapshot(place.title, place.type, place.placeId, place.photoUrl, place.lat, place.lon)
    }
}
