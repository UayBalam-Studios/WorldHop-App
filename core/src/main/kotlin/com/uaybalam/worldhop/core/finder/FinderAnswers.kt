package com.uaybalam.worldhop.core.finder

import com.uaybalam.worldhop.core.config.FinderConfig
import java.time.DayOfWeek
import java.time.Month

enum class Reach(val code: String) {
    SHORT("under_4h"),
    MID("4_to_8h"),
    ANYWHERE("anywhere"),
    ;

    companion object {
        fun of(code: String?): Reach? = entries.firstOrNull { it.code == code }
    }
}

enum class WeatherWish(val code: String, val climate: Climate?) {
    WARM("warm", Climate.WARM),
    MILD("mild", Climate.MILD),
    COOL("cool", Climate.COOL),
    ANY("any", null),
    ;

    companion object {
        fun of(code: String?): WeatherWish? = entries.firstOrNull { it.code == code }
    }
}

enum class TripLength(val code: String, val nights: Int, val startsOn: DayOfWeek) {
    LONG_WEEKEND("long_weekend", 3, DayOfWeek.FRIDAY),
    WEEK("week", 7, DayOfWeek.SATURDAY),
    TWO_WEEKS("two_weeks", 14, DayOfWeek.SATURDAY),
    ;

    companion object {
        fun of(code: String?): TripLength? = entries.firstOrNull { it.code == code }
    }
}

data class FinderAnswers(
    val from: String? = null,
    val company: Company? = null,
    val reach: Reach? = null,
    val styles: Set<TripStyle> = emptySet(),
    val weather: WeatherWish? = null,
    val months: Set<Month> = emptySet(),
    val anyTime: Boolean = false,
    val length: TripLength? = null,
) {
    val chosenMonths: Set<Month> get() = if (anyTime || months.isEmpty()) Month.entries.toSet() else months

    val snow: Boolean get() = TripStyle.SNOW in styles
}

object FlightTime {
    fun hours(km: Double): Double = km / FinderConfig.CRUISE_KMH + FinderConfig.GROUND_HOURS
}
