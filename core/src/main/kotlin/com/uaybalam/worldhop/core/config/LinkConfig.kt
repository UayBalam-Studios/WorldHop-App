package com.uaybalam.worldhop.core.config

import com.uaybalam.worldhop.core.links.FlightProvider

object LinkConfig {
    const val GOOGLE_FLIGHTS_BASE = "https://www.google.com/travel/flights?q="

    const val GOOGLE_FLIGHTS_ITINERARY_BASE = "https://www.google.com/travel/flights/search?tfs="
    const val GOOGLE_MAPS_SEARCH_BASE = "https://www.google.com/maps/search/?api=1"
    const val KAYAK_BASE = "https://www.kayak.com/flights/"
    const val SKYSCANNER_BASE = "https://www.skyscanner.com/transport/flights/"

    val ENABLED: Map<FlightProvider, Boolean> =
        mapOf(
            FlightProvider.GOOGLE_FLIGHTS to true,
            FlightProvider.KAYAK to true,
            FlightProvider.SKYSCANNER to true,
        )

    val DEFAULT_PROVIDER = FlightProvider.GOOGLE_FLIGHTS
}
