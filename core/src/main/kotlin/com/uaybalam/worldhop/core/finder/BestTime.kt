package com.uaybalam.worldhop.core.finder

import com.uaybalam.worldhop.core.config.FinderConfig
import com.uaybalam.worldhop.core.l10n.UiLanguage
import java.time.Month
import java.time.MonthDay
import java.time.format.TextStyle
import java.util.Locale

object BestTime {
    fun runs(months: List<Int>, level: Int = FinderConfig.MAX_SCORE): List<Pair<Month, Month>> {
        val great = Month.entries.filter { months.getOrNull(it.ordinal) == level }
        if (great.isEmpty()) return emptyList()
        if (great.size == Month.entries.size) return listOf(Month.JANUARY to Month.DECEMBER)
        val start = Month.entries.first { it in great && it.minus(1) !in great }
        val runs = mutableListOf<Pair<Month, Month>>()
        var month = start
        repeat(Month.entries.size) {
            if (month in great && month.minus(1) !in great) {
                var end = month
                while (end.plus(1) in great) end = end.plus(1)
                runs += month to end
            }
            month = month.plus(1)
        }
        return runs.sortedBy { it.first }
    }

    fun text(months: List<Int>, locale: Locale, style: RangeStyle = RangeStyle.EN): String =
        runs(months).joinToString(style.gap) { (from, to) ->
            if (from == to) short(from, locale) else short(from, locale) + style.range + short(to, locale)
        }

    private fun short(month: Month, locale: Locale): String = month.getDisplayName(TextStyle.SHORT, locale)
}

data class RangeStyle(val range: String, val gap: String) {
    companion object {
        val EN = RangeStyle(" – ", ", ")
        val ZH = RangeStyle("–", "、")

        fun of(language: UiLanguage): RangeStyle = if (language.cjk) ZH else EN
    }
}

enum class MonthPart {
    EARLY,
    MID,
    LATE,
    ;

    companion object {
        fun of(day: MonthDay): MonthPart =
            when {
                day.dayOfMonth <= EARLY_LAST_DAY -> EARLY
                day.dayOfMonth <= MID_LAST_DAY -> MID
                else -> LATE
            }

        private const val EARLY_LAST_DAY = 10
        private const val MID_LAST_DAY = 20
    }
}

enum class Season {
    SPRING,
    SUMMER,
    AUTUMN,
    WINTER,
    ;

    companion object {
        fun of(months: Set<Month>, northern: Boolean): Season? {
            if (months.isEmpty() || months.size == Month.entries.size) return null
            val seasons = months.map { northernSeason(it) }.toSet()
            val season = seasons.singleOrNull() ?: return null
            return if (northern) season else season.opposite()
        }

        private fun northernSeason(month: Month): Season =
            when (month) {
                Month.MARCH, Month.APRIL, Month.MAY -> SPRING
                Month.JUNE, Month.JULY, Month.AUGUST -> SUMMER
                Month.SEPTEMBER, Month.OCTOBER, Month.NOVEMBER -> AUTUMN
                Month.DECEMBER, Month.JANUARY, Month.FEBRUARY -> WINTER
            }
    }

    fun opposite(): Season =
        when (this) {
            SPRING -> AUTUMN
            SUMMER -> WINTER
            AUTUMN -> SPRING
            WINTER -> SUMMER
        }
}
