package com.uaybalam.worldhop.core.finder

import com.uaybalam.worldhop.core.config.FinderConfig
import java.time.Month
import java.time.MonthDay

enum class TripStyle(val code: String) {
    BEACHES("beaches"),
    CITIES("cities"),
    NATURE("nature"),
    FOOD("food"),
    HISTORY("history"),
    SNOW("snow"),
    ;

    companion object {
        fun of(code: String?): TripStyle? = entries.firstOrNull { it.code == code }
    }
}

enum class Company(val code: String) {
    SOLO("solo"),
    COUPLE("couple"),
    FAMILY("family"),
    FRIENDS("friends"),
    ;

    companion object {
        fun of(code: String?): Company? = entries.firstOrNull { it.code == code }
    }
}

enum class Climate(val code: String) {
    WARM("warm"),
    MILD("mild"),
    COOL("cool"),
}

fun climateOf(highC: Double): Climate =
    when {
        highC >= FinderConfig.WARM_FROM_C -> Climate.WARM
        highC >= FinderConfig.MILD_FROM_C -> Climate.MILD
        else -> Climate.COOL
    }

data class Peak(val from: MonthDay, val to: MonthDay, val what: String) {
    fun contains(day: MonthDay): Boolean = if (from <= to) day >= from && day <= to else day >= from || day <= to
}

data class GuidePlace(
    val id: String,
    val name: String,
    val country: String,
    val iata: String,
    val shelf: String?,
    val styles: Map<TripStyle, Int>,
    val company: Map<Company, Int>,
    val months: List<Int>,
    val snowMonths: List<Int>?,
    val highs: List<Double>,
    val peaks: List<Peak>,
    val pitch: String,
) {
    fun style(style: TripStyle): Int = styles[style] ?: 0

    fun company(who: Company): Int = company[who] ?: 0

    fun season(month: Month, snow: Boolean = false): Int = (snowMonths.takeIf { snow } ?: months)[month.ordinal]

    fun climate(month: Month): Climate = climateOf(highs[month.ordinal])
}

class Guide(val places: List<GuidePlace>, val ideas: Map<String, List<Idea>> = emptyMap()) {
    private val byId = places.associateBy { it.id }
    private val byIata = places.associateBy { it.iata }

    fun place(id: String?): GuidePlace? = id?.let(byId::get)

    fun placeAt(iata: String?): GuidePlace? = iata?.let(byIata::get)

    fun ideasFor(place: GuidePlace): List<Idea> = ideas[place.id].orEmpty()

    fun withIdeas(ideas: Map<String, List<Idea>>): Guide = Guide(places, ideas)

    companion object {
        val EMPTY = Guide(emptyList())
    }
}
