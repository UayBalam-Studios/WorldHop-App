package com.uaybalam.worldhop.core.finder

import com.uaybalam.worldhop.core.airports.Airport
import com.uaybalam.worldhop.core.airports.AirportIndex
import com.uaybalam.worldhop.core.config.FinderConfig
import com.uaybalam.worldhop.core.math.Geo
import java.time.Month
import kotlin.math.abs

data class Scored(val place: GuidePlace, val airport: Airport, val km: Double, val hours: Double, val score: Double, val bestMonth: Month)

data class Ranking(val places: List<Scored>, val limitH: Double?, val relaxed: Boolean) {
    fun page(n: Int): List<Scored> = places.drop(n * FinderConfig.PICKS).take(FinderConfig.PICKS)

    val pages: Int get() = (places.size + FinderConfig.PICKS - 1) / FinderConfig.PICKS

    companion object {
        val EMPTY = Ranking(emptyList(), null, false)
    }
}

object FinderScorer {
    fun rank(guide: Guide, airports: AirportIndex, answers: FinderAnswers): Ranking {
        val from = answers.from?.let(airports::get) ?: return Ranking.EMPTY
        val trips =
            guide.places.mapNotNull { place ->
                val airport = airports[place.iata] ?: return@mapNotNull null
                val km = Geo.distanceKm(from.latLon, airport.latLon)
                if (km < FinderConfig.MIN_TRIP_KM) null else Trip(place, airport, km, FlightTime.hours(km))
            }
        val reach = within(trips, answers.reach ?: Reach.ANYWHERE)
        val scored = reach.trips.map { score(it, answers) }.sortedWith(ORDER)
        return Ranking(scored, reach.limitH, reach.relaxed)
    }

    fun closer(ranking: Ranking, shown: Collection<Scored>): List<Scored> {
        val best = ranking.places.firstOrNull()?.score ?: return emptyList()
        val nearest = shown.minOfOrNull { it.km } ?: return emptyList()
        val ids = shown.map { it.place.id }.toSet()
        return ranking.places
            .filter { it.place.id !in ids && it.km < nearest && it.score >= best * FinderConfig.CLOSER_SHARE }
            .sortedWith(compareBy<Scored> { it.km }.thenByDescending { it.score })
            .take(FinderConfig.PICKS)
    }

    private val ORDER = compareByDescending<Scored> { it.score }.thenBy { it.km }.thenBy { it.place.id }

    private data class Trip(val place: GuidePlace, val airport: Airport, val km: Double, val hours: Double)

    private class Inside(val trips: List<Trip>, val limitH: Double?, val relaxed: Boolean)

    private fun within(trips: List<Trip>, reach: Reach): Inside {
        val steps: List<Pair<Double, Double?>> =
            when (reach) {
                Reach.SHORT ->
                    listOf(
                        0.0 to FinderConfig.SHORT_HOURS,
                        0.0 to FinderConfig.SHORT_HOURS + FinderConfig.RELAX_STEP_H,
                        0.0 to FinderConfig.MID_HOURS,
                        0.0 to null,
                    )
                Reach.MID ->
                    listOf(
                        FinderConfig.SHORT_HOURS to FinderConfig.MID_HOURS,
                        0.0 to FinderConfig.MID_HOURS,
                        0.0 to FinderConfig.WIDE_HOURS,
                        0.0 to null,
                    )
                Reach.ANYWHERE -> listOf(0.0 to null)
            }
        steps.forEachIndexed { i, (least, most) ->
            val inside = trips.filter { it.hours >= least && (most == null || it.hours <= most) }
            if (inside.size >= FinderConfig.PICKS || i == steps.lastIndex) return Inside(inside, most, i > 0)
        }
        error("no reach steps")
    }

    private fun score(trip: Trip, answers: FinderAnswers): Scored {
        val place = trip.place
        val company = answers.company?.let { place.company(it).toDouble() / FinderConfig.MAX_SCORE } ?: FinderConfig.NEUTRAL_SHARE
        val length = lengthFit(trip.hours, answers.length)
        var best = -1.0
        var bestMonth = Month.JANUARY
        for (month in Month.entries) {
            if (month !in answers.chosenMonths) continue
            val total =
                FinderConfig.WEIGHT_STYLE * style(place, answers, month) +
                    FinderConfig.WEIGHT_SEASON * season(place, answers, month) +
                    FinderConfig.WEIGHT_WEATHER * weather(place, answers, month) +
                    FinderConfig.WEIGHT_COMPANY * company +
                    FinderConfig.WEIGHT_LENGTH * length
            if (total > best) {
                best = total
                bestMonth = month
            }
        }
        return Scored(place, trip.airport, trip.km, trip.hours, best, bestMonth)
    }

    private fun style(place: GuidePlace, answers: FinderAnswers, month: Month): Double {
        if (answers.styles.isEmpty()) return FinderConfig.NEUTRAL_SHARE
        val values = answers.styles.map { (if (it == TripStyle.SNOW) snow(place, month) else place.style(it)).toDouble() / FinderConfig.MAX_SCORE }
        return FinderConfig.STYLE_BEST_SHARE * values.max() + (1 - FinderConfig.STYLE_BEST_SHARE) * values.average()
    }

    private fun snow(place: GuidePlace, month: Month): Int =
        place.snowMonths?.let { minOf(place.style(TripStyle.SNOW), it[month.ordinal]) } ?: place.style(TripStyle.SNOW)

    private fun season(place: GuidePlace, answers: FinderAnswers, month: Month): Double {
        val snowSeason = if (answers.snow) place.snowMonths?.get(month.ordinal) ?: 0 else 0
        return maxOf(place.season(month), snowSeason).toDouble() / FinderConfig.MAX_SCORE
    }

    private fun weather(place: GuidePlace, answers: FinderAnswers, month: Month): Double {
        val wish = answers.weather?.climate ?: return 1.0
        return when (abs(place.climate(month).ordinal - wish.ordinal)) {
            0 -> 1.0
            1 -> FinderConfig.WEATHER_NEAR_SHARE
            else -> 0.0
        }
    }

    private fun lengthFit(hours: Double, length: TripLength?): Double =
        when (length) {
            TripLength.LONG_WEEKEND -> ramp(hours, FinderConfig.LONG_WEEKEND_FULL_H, FinderConfig.LONG_WEEKEND_NONE_H)
            TripLength.WEEK -> ramp(hours, FinderConfig.WEEK_FULL_H, FinderConfig.WEEK_NONE_H)
            TripLength.TWO_WEEKS, null -> 1.0
        }

    private fun ramp(hours: Double, full: Double, none: Double): Double = ((none - hours) / (none - full)).coerceIn(0.0, 1.0)
}
