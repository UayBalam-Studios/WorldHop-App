package com.uaybalam.worldhop.core.finder

import com.uaybalam.worldhop.core.config.FinderConfig
import com.uaybalam.worldhop.core.config.ItineraryConfig
import com.uaybalam.worldhop.core.itinerary.Meal
import com.uaybalam.worldhop.core.itinerary.TimeOfDay
import com.uaybalam.worldhop.core.landmarks.codePointLength
import com.uaybalam.worldhop.core.trip.Decoded
import com.uaybalam.worldhop.core.trip.StoreJson
import kotlinx.serialization.Serializable
import java.time.Month

data class Idea(
    val title: String,
    val note: String?,
    val slot: TimeOfDay,
    val style: TripStyle?,
    val months: Set<Month>?,
    val area: String? = null,
    val meal: Meal? = null,
    val dayTrip: Boolean = false,
    val key: String = title,
    val areaLabel: String? = null,
) {
    fun inSeason(month: Month): Boolean = months == null || month in months

    val shownArea: String? get() = areaLabel ?: area

    fun isTitled(text: String): Boolean = text == title || text == key
}

sealed interface IdeasFile {
    data class Ok(val ideas: Map<String, List<Idea>>) : IdeasFile

    data class Invalid(val errors: List<String>) : IdeasFile
}

object IdeasCodec {
    fun decode(text: String, guide: Guide? = null): IdeasFile =
        when (val decoded = StoreJson.decode(text, IdeasRecord.serializer()) { it }) {
            is Decoded.Corrupt -> IdeasFile.Invalid(listOf(decoded.reason))
            is Decoded.Ok -> validate(decoded.value, guide)
        }

    private fun validate(file: IdeasRecord, guide: Guide?): IdeasFile {
        val errors = mutableListOf<String>()
        if (file.version != FinderConfig.IDEAS_VERSION) errors += "version: must be ${FinderConfig.IDEAS_VERSION}"
        if (file.ideas.isEmpty()) errors += "ideas: none"
        val decoded = LinkedHashMap<String, List<Idea>>()
        for ((id, records) in file.ideas) {
            val at = "ideas.$id"
            if (guide != null && guide.place(id) == null) errors += "$at: not a guide place"
            val areas = file.areas[id].orEmpty()
            errors += areaProblems("areas.$id", areas)
            val titles = HashSet<String>()
            val ideas = ArrayList<Idea>(records.size)
            records.forEachIndexed { index, record ->
                val problems = record.problems("$at[$index]", areas)
                if (!titles.add(record.title.trim().lowercase())) problems += "$at[$index].title: \"${record.title}\" twice"
                errors += problems
                if (problems.isEmpty()) ideas += record.toIdea()
            }
            errors += countProblems(at, records)
            for (area in areas) {
                if (records.none { it.meal == null && it.area == area }) errors += "areas.$id: \"$area\" has no sight"
            }
            decoded[id] = ideas
        }
        for (id in file.areas.keys - file.ideas.keys) errors += "areas.$id: no ideas"
        return if (errors.isEmpty()) IdeasFile.Ok(decoded) else IdeasFile.Invalid(errors)
    }

    private fun areaProblems(at: String, areas: List<String>): List<String> {
        val problems = mutableListOf<String>()
        if (areas.size !in FinderConfig.MIN_AREAS..FinderConfig.MAX_AREAS) {
            problems += "$at: ${areas.size} areas, not ${FinderConfig.MIN_AREAS}–${FinderConfig.MAX_AREAS}"
        }
        val seen = HashSet<String>()
        areas.forEachIndexed { index, area ->
            when {
                area.isBlank() -> problems += "$at[$index]: blank"
                '\n' in area -> problems += "$at[$index]: not one line"
                area.codePointLength() > FinderConfig.MAX_AREA -> problems += "$at[$index]: over ${FinderConfig.MAX_AREA}"
            }
            if (!seen.add(area.trim().lowercase())) problems += "$at[$index]: \"$area\" twice"
        }
        return problems
    }

    private fun countProblems(at: String, records: List<IdeaRecord>): List<String> {
        val problems = mutableListOf<String>()
        val sights = records.filter { it.meal == null }
        if (sights.size !in FinderConfig.MIN_SIGHTS..FinderConfig.MAX_SIGHTS) {
            problems += "$at: ${sights.size} sights, not ${FinderConfig.MIN_SIGHTS}–${FinderConfig.MAX_SIGHTS}"
        }
        val trips = sights.count { it.dayTrip }
        if (trips > FinderConfig.MAX_DAY_TRIPS) problems += "$at: $trips day trips, over ${FinderConfig.MAX_DAY_TRIPS}"
        for (meal in Meal.entries) {
            val picks = records.filter { it.meal == meal.code }
            if (picks.size !in FinderConfig.MIN_MEALS..FinderConfig.MAX_MEALS) {
                problems += "$at: ${picks.size} ${meal.code} picks, not ${FinderConfig.MIN_MEALS}–${FinderConfig.MAX_MEALS}"
            }
            val anywhere = picks.count { it.area == null && it.months == null }
            if (anywhere < FinderConfig.MIN_ANYWHERE_MEALS) {
                problems += "$at: $anywhere year-round ${meal.code} picks with no area, not ${FinderConfig.MIN_ANYWHERE_MEALS} or more"
            }
        }
        return problems
    }
}

@Serializable
private data class IdeasRecord(
    val version: Int = 0,
    val areas: Map<String, List<String>> = emptyMap(),
    val ideas: Map<String, List<IdeaRecord>> = emptyMap(),
)

@Serializable
private data class IdeaRecord(
    val title: String = "",
    val note: String? = null,
    val slot: String = "",
    val style: String? = null,
    val months: List<Int>? = null,
    val area: String? = null,
    val meal: String? = null,
    val dayTrip: Boolean = false,
) {
    fun problems(at: String, areas: List<String>): MutableList<String> {
        val problems = mutableListOf<String>()
        when {
            title.isBlank() -> problems += "$at.title: blank"
            '\n' in title -> problems += "$at.title: not one line"
            title.codePointLength() > ItineraryConfig.MAX_TITLE -> problems += "$at.title: over ${ItineraryConfig.MAX_TITLE}"
        }
        if (note != null) {
            when {
                note.isBlank() -> problems += "$at.note: blank"
                note.codePointLength() > ItineraryConfig.MAX_NOTE -> problems += "$at.note: over ${ItineraryConfig.MAX_NOTE}"
            }
        }
        val time = TimeOfDay.of(slot)
        if (time == null) problems += "$at.slot: \"$slot\" isn't a time of day"
        if (style != null && TripStyle.of(style) == null) problems += "$at.style: \"$style\" isn't a trip style"
        if (months != null) {
            when {
                months.isEmpty() -> problems += "$at.months: empty"
                months.any { it !in 1..MONTHS } -> problems += "$at.months: not 1–$MONTHS"
                months.zipWithNext().any { (a, b) -> b <= a } -> problems += "$at.months: not ascending"
            }
        }
        if (area != null && area !in areas) problems += "$at.area: \"$area\" isn't one of the place's areas"
        if (meal == null) {
            if (area == null) problems += "$at.area: a sight needs one"
            if (dayTrip && time != null && time > TimeOfDay.LATE_MORNING) problems += "$at.dayTrip: a day trip starts in the morning"
        } else {
            val kind = Meal.of(meal)
            when {
                kind == null -> problems += "$at.meal: \"$meal\" isn't a meal"
                time != null && time != kind.slot -> problems += "$at.slot: a $meal is at ${kind.slot.code}"
            }
            if (dayTrip) problems += "$at.dayTrip: a meal isn't a day trip"
        }
        return problems
    }

    fun toIdea() =
        Idea(
            title = title.trim(),
            note = note?.trim(),
            slot = checkNotNull(TimeOfDay.of(slot)),
            style = TripStyle.of(style),
            months = months?.map(Month::of)?.toSet(),
            area = area,
            meal = Meal.of(meal),
            dayTrip = dayTrip,
        )

    private companion object {
        const val MONTHS = 12
    }
}
