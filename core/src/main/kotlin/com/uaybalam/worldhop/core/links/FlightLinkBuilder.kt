package com.uaybalam.worldhop.core.links

import com.uaybalam.worldhop.core.config.LinkConfig
import com.uaybalam.worldhop.core.trip.TripType
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.format.DateTimeFormatter
import java.util.Locale

object FlightLinkBuilder {
    private val ISO = DateTimeFormatter.ISO_LOCAL_DATE
    private val SKYSCANNER_DATE = DateTimeFormatter.ofPattern("yyMMdd", Locale.ROOT)

    fun build(provider: FlightProvider, query: LinkQuery): String =
        when (provider) {
            FlightProvider.GOOGLE_FLIGHTS -> googleFlights(query)
            FlightProvider.KAYAK -> kayak(query)
            FlightProvider.SKYSCANNER -> skyscanner(query)
        }

    fun host(url: String): String? = runCatching { URI(url).host }.getOrNull()

    private fun googleFlights(q: LinkQuery): String {
        val text = StringBuilder("Flights from ${q.from} to ${q.to} on ${ISO.format(q.departure)}")
        if (q.tripType == TripType.ROUND_TRIP) {
            text.append(" returning ").append(ISO.format(checkNotNull(q.returnDate)))
        } else {
            text.append(" one way")
        }
        if (q.passengers >= 2) text.append(" ${q.passengers} adults")
        return LinkConfig.GOOGLE_FLIGHTS_BASE + URLEncoder.encode(text.toString(), StandardCharsets.UTF_8)
    }

    private fun kayak(q: LinkQuery): String {
        val url = StringBuilder(LinkConfig.KAYAK_BASE).append(q.from).append('-').append(q.to).append('/').append(ISO.format(q.departure))
        if (q.tripType == TripType.ROUND_TRIP) url.append('/').append(ISO.format(checkNotNull(q.returnDate)))
        if (q.passengers >= 2) url.append('/').append(q.passengers).append("adults")
        return url.toString()
    }

    private fun skyscanner(q: LinkQuery): String {
        val url =
            StringBuilder(LinkConfig.SKYSCANNER_BASE)
                .append(q.from.lowercase(Locale.ROOT)).append('/')
                .append(q.to.lowercase(Locale.ROOT)).append('/')
                .append(SKYSCANNER_DATE.format(q.departure)).append('/')
        if (q.tripType == TripType.ROUND_TRIP) url.append(SKYSCANNER_DATE.format(checkNotNull(q.returnDate))).append('/')
        return url.append("?adultsv2=").append(q.passengers).toString()
    }
}
