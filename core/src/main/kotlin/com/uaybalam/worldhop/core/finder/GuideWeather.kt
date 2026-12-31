package com.uaybalam.worldhop.core.finder

import java.time.LocalDate
import java.time.Month
import java.time.MonthDay

object GuideWeather {
    fun highs(place: GuidePlace, start: LocalDate, end: LocalDate): ClosedFloatingPointRange<Double> {
        val values = months(start, end).map { place.highs[it.ordinal] }
        return values.min()..values.max()
    }

    fun peaks(place: GuidePlace, start: LocalDate, end: LocalDate): List<Peak> =
        place.peaks.filter { peak -> days(start, end).any { peak.contains(MonthDay.from(it)) } }

    private fun months(start: LocalDate, end: LocalDate): List<Month> =
        generateSequence(start.withDayOfMonth(1)) { it.plusMonths(1) }.takeWhile { !it.isAfter(end) }.map { it.month }.toList()

    private fun days(start: LocalDate, end: LocalDate): Sequence<LocalDate> =
        generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }
}
