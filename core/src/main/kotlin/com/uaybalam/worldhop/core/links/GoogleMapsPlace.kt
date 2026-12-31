package com.uaybalam.worldhop.core.links

import com.uaybalam.worldhop.core.config.LinkConfig
import com.uaybalam.worldhop.core.destination.Place
import java.net.URLEncoder
import java.util.Locale

enum class MapsLink(val code: String) {
    PLACE("place"),
    LOCATION("location"),
    NAME("name"),
}

object GoogleMapsPlace {
    fun kind(place: Place): MapsLink =
        when {
            place.placeId != null -> MapsLink.PLACE
            place.location != null -> MapsLink.LOCATION
            else -> MapsLink.NAME
        }

    fun url(place: Place): String {
        val location = place.location
        val params =
            when (kind(place)) {
                MapsLink.PLACE -> listOf("query" to place.title, "query_place_id" to checkNotNull(place.placeId))
                MapsLink.LOCATION ->
                    listOf("query" to String.format(Locale.ROOT, COORDINATES, checkNotNull(location).lat, location.lon))
                MapsLink.NAME -> listOf("query" to place.title)
            }
        return LinkConfig.GOOGLE_MAPS_SEARCH_BASE +
            params.joinToString("") { (name, value) -> "&" + name + "=" + URLEncoder.encode(value, Charsets.UTF_8) }
    }

    private const val COORDINATES = "%.6f,%.6f"
}
