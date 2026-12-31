package com.uaybalam.worldhop.core.links

import com.uaybalam.worldhop.core.config.L10nConfig
import com.uaybalam.worldhop.core.config.LinkConfig
import com.uaybalam.worldhop.core.fares.FareOption
import com.uaybalam.worldhop.core.fares.FareQuery
import com.uaybalam.worldhop.core.fares.FareSegment
import com.uaybalam.worldhop.core.trip.TripType
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.time.LocalDate
import java.util.Base64

object GoogleFlightsItinerary {
    fun itinerary(query: FareQuery, option: FareOption): String? {
        val chosen = option.segments.map { chosen(it) ?: return null }
        if (chosen.isEmpty()) return null
        val trip = query.link
        val legs =
            buildList {
                add(Leg(trip.departure, trip.from, trip.to, chosen))
                trip.returnDate?.takeIf { trip.tripType == TripType.ROUND_TRIP }?.let { add(Leg(it, trip.to, trip.from)) }
            }
        val params =
            buildList {
                add("hl" to L10nConfig.googleHl(query.language))
                if (query.country.isNotEmpty()) add("gl" to query.country)
                add("curr" to query.currency)
            }
        return LinkConfig.GOOGLE_FLIGHTS_ITINERARY_BASE + state(legs, trip.passengers, trip.tripType) +
            params.joinToString("") { (name, value) -> "&" + name + "=" + URLEncoder.encode(value, Charsets.UTF_8) }
    }

    internal data class Chosen(val from: String, val date: LocalDate, val to: String, val carrier: String, val number: String)

    internal data class Leg(val date: LocalDate, val from: String, val to: String, val chosen: List<Chosen> = emptyList())

    internal fun state(legs: List<Leg>, passengers: Int, tripType: TripType): String {
        val info = Proto()
        info.int(INFO_HEADER_A, HEADER_A)
        info.int(INFO_HEADER_B, HEADER_B)
        legs.forEach { info.message(INFO_LEG, leg(it)) }
        repeat(passengers) { info.int(INFO_PASSENGER, ADULT) }
        info.int(INFO_CABIN, ECONOMY)
        info.int(INFO_HEADER_C, HEADER_C)
        info.int(INFO_TRIP, if (tripType == TripType.ROUND_TRIP) ROUND_TRIP else ONE_WAY)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(info.toByteArray())
    }

    private fun chosen(segment: FareSegment): Chosen? {
        val from = segment.from ?: return null
        val date = segment.departure?.toLocalDate() ?: return null
        val to = segment.to ?: return null
        val carrier = segment.carrier ?: return null
        val number = segment.number ?: return null
        return Chosen(from, date, to, carrier, number)
    }

    private fun leg(leg: Leg): Proto {
        val out = Proto()
        out.string(LEG_DATE, leg.date.toString())
        for (flight in leg.chosen) {
            val chosen = Proto()
            chosen.string(CHOSEN_FROM, flight.from)
            chosen.string(CHOSEN_DATE, flight.date.toString())
            chosen.string(CHOSEN_TO, flight.to)
            chosen.string(CHOSEN_CARRIER, flight.carrier)
            chosen.string(CHOSEN_NUMBER, flight.number)
            out.message(LEG_CHOSEN, chosen)
        }
        out.message(LEG_FROM, airport(leg.from))
        out.message(LEG_TO, airport(leg.to))
        return out
    }

    private fun airport(code: String): Proto {
        val out = Proto()
        out.int(AIRPORT_KIND, AIRPORT)
        out.string(AIRPORT_CODE, code)
        return out
    }

    private class Proto {
        private val out = ByteArrayOutputStream()

        fun int(field: Int, value: Int) {
            varint(field shl TAG_SHIFT)
            varint(value)
        }

        fun string(field: Int, value: String) = bytes(field, value.toByteArray(Charsets.UTF_8))

        fun message(field: Int, value: Proto) = bytes(field, value.toByteArray())

        fun toByteArray(): ByteArray = out.toByteArray()

        private fun bytes(field: Int, value: ByteArray) {
            varint(field shl TAG_SHIFT or LENGTH_DELIMITED)
            varint(value.size)
            out.write(value)
        }

        private fun varint(value: Int) {
            var rest = value
            while (rest >= VARINT_CONTINUE) {
                out.write(rest and VARINT_BITS or VARINT_CONTINUE)
                rest = rest ushr VARINT_SHIFT
            }
            out.write(rest)
        }
    }

    private const val INFO_HEADER_A = 1
    private const val INFO_HEADER_B = 2
    private const val INFO_LEG = 3
    private const val INFO_PASSENGER = 8
    private const val INFO_CABIN = 9
    private const val INFO_HEADER_C = 14
    private const val INFO_TRIP = 19
    private const val HEADER_A = 28
    private const val HEADER_B = 2
    private const val HEADER_C = 1
    private const val ADULT = 1
    private const val ECONOMY = 1
    private const val ROUND_TRIP = 1
    private const val ONE_WAY = 2
    private const val LEG_DATE = 2
    private const val LEG_CHOSEN = 4
    private const val LEG_FROM = 13
    private const val LEG_TO = 14
    private const val CHOSEN_FROM = 1
    private const val CHOSEN_DATE = 2
    private const val CHOSEN_TO = 3
    private const val CHOSEN_CARRIER = 5
    private const val CHOSEN_NUMBER = 6
    private const val AIRPORT_KIND = 1
    private const val AIRPORT = 1
    private const val AIRPORT_CODE = 2

    private const val TAG_SHIFT = 3
    private const val LENGTH_DELIMITED = 2
    private const val VARINT_BITS = 0x7f
    private const val VARINT_CONTINUE = 0x80
    private const val VARINT_SHIFT = 7
}
