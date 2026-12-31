package com.uaybalam.worldhop.core.finder

import com.uaybalam.worldhop.core.config.FinderConfig
import com.uaybalam.worldhop.core.config.TripConfig
import java.time.LocalDate
import java.time.MonthDay
import java.time.temporal.TemporalAdjusters

data class DateOption(val departure: LocalDate, val returnDate: LocalDate, val peak: Peak?, val outsideMonths: Boolean)

object TripDates {
    fun suggest(place: GuidePlace, answers: FinderAnswers, today: LocalDate): List<DateOption> {
        val length = answers.length ?: TripLength.WEEK
        val first = today.plusDays(FinderConfig.LEAD_DAYS).with(TemporalAdjusters.nextOrSame(length.startsOn))
        val last = today.plusDays(TripConfig.MAX_DAYS_AHEAD - length.nights)
        val stays =
            generateSequence(first) { it.plusWeeks(1) }
                .takeWhile { !it.isAfter(last) }
                .map { stay(place, answers, it, length.nights.toLong()) }
                .toList()
        val inMonths = stays.filter { !it.outsideMonths }
        val ordered = inMonths.ifEmpty { stays }.sortedWith(ORDER)
        val picked = mutableListOf<Stay>()
        for (stay in ordered) {
            if (picked.size == FinderConfig.DATE_OPTIONS) break
            if (picked.none { it.overlaps(stay) }) picked += stay
        }
        return picked.map { DateOption(it.departure, it.returnDate, it.peak, it.outsideMonths) }
    }

    private val ORDER = compareByDescending<Stay> { it.peakDays }.thenByDescending { it.season }.thenBy { it.departure }

    private class Stay(
        val departure: LocalDate,
        val returnDate: LocalDate,
        val peak: Peak?,
        val peakDays: Int,
        val season: Int,
        val outsideMonths: Boolean,
    ) {
        fun overlaps(other: Stay): Boolean = departure < other.returnDate && other.departure < returnDate
    }

    private fun stay(place: GuidePlace, answers: FinderAnswers, departure: LocalDate, nights: Long): Stay {
        val returnDate = departure.plusDays(nights)
        val days = generateSequence(departure) { it.plusDays(1) }.takeWhile { it < returnDate }.map(MonthDay::from).toList()
        val best = place.peaks.map { peak -> peak to days.count(peak::contains) }.maxByOrNull { it.second }
        val month = departure.month
        val snowSeason = if (answers.snow) place.snowMonths?.get(month.ordinal) ?: 0 else 0
        return Stay(
            departure = departure,
            returnDate = returnDate,
            peak = best?.takeIf { it.second > 0 }?.first,
            peakDays = best?.second ?: 0,
            season = maxOf(place.season(month), snowSeason),
            outsideMonths = month !in answers.chosenMonths,
        )
    }
}
