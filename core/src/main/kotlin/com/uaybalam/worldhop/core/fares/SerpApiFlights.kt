package com.uaybalam.worldhop.core.fares

import com.uaybalam.worldhop.core.config.FareConfig
import com.uaybalam.worldhop.core.config.L10nConfig
import com.uaybalam.worldhop.core.trip.TripType
import java.net.URLEncoder
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

object SerpApiFlights {
    private val json = Json { ignoreUnknownKeys = true }
    private val TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT)
    private val KEY_PARAM = Regex("([?&])api_key=[^&]*")
    private val FLIGHT_NUMBER = Regex("(\\S+)\\s+(\\S+)")

    fun url(query: FareQuery, apiKey: String): String {
        val trip = query.link
        val params =
            buildList {
                add("engine" to FareConfig.ENGINE)
                add("departure_id" to trip.from)
                add("arrival_id" to trip.to)
                add("outbound_date" to trip.departure.toString())
                trip.returnDate?.let { add("return_date" to it.toString()) }
                add("type" to if (trip.tripType == TripType.ROUND_TRIP) ROUND_TRIP else ONE_WAY)
                add("adults" to trip.passengers.toString())
                add("currency" to query.currency)
                add("hl" to L10nConfig.googleHl(query.language))
                if (query.country.isNotEmpty()) add("gl" to query.country)
                add("api_key" to apiKey)
            }
        val encoded = params.joinToString("&") { (name, value) -> name + "=" + URLEncoder.encode(value, Charsets.UTF_8) }
        return FareConfig.ENDPOINT + "?" + encoded
    }

    fun redacted(url: String): String = url.replace(KEY_PARAM, "$1api_key=REDACTED")

    fun parse(body: String): FareResult {
        val root =
            runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
                ?: throw IllegalArgumentException("not a JSON object")
        val insights = root.obj("price_insights")
        return FareResult(
            lowestPrice = insights?.int("lowest_price"),
            priceLevel = insights?.string("price_level")?.let(::level),
            typicalRange =
                insights?.array("typical_price_range")
                    ?.mapNotNull { (it as? JsonPrimitive)?.intOrNull }
                    ?.takeIf { it.size == RANGE_SIZE }
                    ?.let { (low, high) -> low..high },
            options =
                (root.array("best_flights") + root.array("other_flights"))
                    .take(FareConfig.MAX_OPTIONS)
                    .mapNotNull(::option),
            error = root.string("error"),
            destination = destination(root),
        )
    }

    private fun destination(root: JsonObject): FareDestination? {
        val airport = root.array("airports").firstOrNull() as? JsonObject ?: return null
        val arrival = airport.array("arrival").firstOrNull() as? JsonObject ?: return null
        return FareDestination(
            city = arrival.string("city"),
            country = arrival.string("country"),
            countryCode = arrival.string("country_code"),
            imageUrl = arrival.string("image"),
        )
    }

    private fun option(element: JsonElement): FareOption? {
        val itinerary = element as? JsonObject ?: return null
        val flights = itinerary.array("flights").mapNotNull { it as? JsonObject }
        if (flights.isEmpty()) return null
        val segments = flights.map(::segment)
        return FareOption(
            price = itinerary.int("price"),
            minutes = itinerary.int("total_duration") ?: flights.sumOf { it.int("duration") ?: 0 },
            stops = flights.size - 1,
            airlines = flights.mapNotNull { it.string("airline") }.distinct(),
            departure = segments.first().departure,
            arrival = flights.last().obj("arrival_airport")?.string("time")?.let(::time),
            segments = segments,
            logoUrl = itinerary.string("airline_logo"),
        )
    }

    private fun segment(flight: JsonObject): FareSegment {
        val departure = flight.obj("departure_airport")
        val number = flight.string("flight_number")?.let { FLIGHT_NUMBER.matchEntire(it.trim()) }
        return FareSegment(
            from = departure?.string("id"),
            to = flight.obj("arrival_airport")?.string("id"),
            departure = departure?.string("time")?.let(::time),
            carrier = number?.groupValues?.get(1),
            number = number?.groupValues?.get(2),
        )
    }

    private fun level(text: String): PriceLevel? = PriceLevel.entries.firstOrNull { it.name.equals(text, ignoreCase = true) }

    private fun time(text: String): LocalDateTime? =
        try {
            LocalDateTime.parse(text, TIME)
        } catch (e: DateTimeParseException) {
            null
        }

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

    private fun JsonObject.array(key: String): List<JsonElement> = this[key] as? JsonArray ?: emptyList()

    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private const val ROUND_TRIP = "1"
    private const val ONE_WAY = "2"
    private const val RANGE_SIZE = 2
}
