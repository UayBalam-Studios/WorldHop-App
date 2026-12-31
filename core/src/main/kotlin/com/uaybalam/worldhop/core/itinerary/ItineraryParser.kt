package com.uaybalam.worldhop.core.itinerary

import com.uaybalam.worldhop.core.config.ItineraryConfig
import com.uaybalam.worldhop.core.destination.Place
import com.uaybalam.worldhop.core.destination.array
import com.uaybalam.worldhop.core.destination.string
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

object ItineraryParser {
    private val json = Json { ignoreUnknownKeys = true }
    private val SPACES = Regex("\\s+")

    fun parse(text: String, facts: PlanFacts, model: String, promptVersion: Int?, nowEpochMs: Long): Itinerary {
        val root =
            runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()
                ?: throw IllegalArgumentException("not a JSON object")
        val rawDays = root[ItinerarySchema.DAYS] as? JsonArray ?: throw IllegalArgumentException("no days")
        val places = facts.placeIds
        val arrival =
            facts.arrival?.let { ItineraryStop.arrival(it.toLocalTime(), facts.airport, facts.fromCity, facts.airlines) }
        val departureDay = facts.departureDay
        val days =
            (0 until facts.days).map { index ->
                val number = index + 1
                val pinned =
                    listOfNotNull(
                        arrival.takeIf { number == 1 },
                        ItineraryStop.departure(facts.airport, facts.fromCity).takeIf { number == departureDay },
                    )
                val earliest = facts.landing.takeIf { number == 1 }
                val suggested =
                    (rawDays.getOrNull(index) as? JsonObject)
                        ?.array(ItinerarySchema.STOPS)
                        .orEmpty()
                        .mapNotNull { stop(it, places) }
                        .filter { stop -> earliest == null || stop.timeOfDay!! >= earliest }
                        .take((ItineraryConfig.MAX_STOPS_PER_DAY - pinned.size).coerceAtLeast(0))
                ItineraryDay(number, facts.start.plusDays(index.toLong()), (pinned + suggested).sortedWith(ItineraryStop.ORDER))
            }
        return Itinerary(facts.tripId, nowEpochMs, facts.language, model, promptVersion, days)
    }

    private fun stop(element: JsonElement, places: Map<String, Place>): ItineraryStop? {
        val stop = element as? JsonObject ?: return null
        val timeOfDay = TimeOfDay.of(stop.string(ItinerarySchema.TIME_OF_DAY)) ?: return null
        val title = stop.string(ItinerarySchema.TITLE)?.let { clean(it, ItineraryConfig.MAX_TITLE) }?.takeIf { it.isNotEmpty() } ?: return null
        val note = stop.string(ItinerarySchema.NOTE)?.let { clean(it, ItineraryConfig.MAX_NOTE) }?.takeIf { it.isNotEmpty() }
        val place = stop.string(ItinerarySchema.PLACE_ID)?.trim()?.let(places::get)?.let(PlaceSnapshot::of)
        return ItineraryStop(StopKind.SUGGESTED, timeOfDay, title, note, place, meal = Meal.of(stop.string(ItinerarySchema.MEAL)))
    }

    internal fun clean(text: String, max: Int): String {
        val line = text.replace(SPACES, " ").trim()
        if (line.codePointCount(0, line.length) <= max) return line
        return line.substring(0, line.offsetByCodePoints(0, max - 1)).trimEnd() + ELLIPSIS
    }

    private const val ELLIPSIS = "…"
}
