package com.uaybalam.worldhop.core.destination

import com.uaybalam.worldhop.core.config.DestinationConfig
import com.uaybalam.worldhop.core.math.Geo
import com.uaybalam.worldhop.core.math.LatLon
import java.util.concurrent.TimeUnit

data class Destination(
    val iata: String,
    val language: String,
    val about: About? = null,
    val aboutFetchedAtEpochMs: Long? = null,
    val places: List<Place> = emptyList(),
    val placesFetchedAtEpochMs: Long? = null,
)

object DestinationFreshness {
    private val TTL_MS = TimeUnit.DAYS.toMillis(DestinationConfig.DESTINATION_TTL_DAYS)

    fun isFresh(fetchedAtEpochMs: Long?, nowEpochMs: Long): Boolean =
        fetchedAtEpochMs != null && nowEpochMs - fetchedAtEpochMs <= TTL_MS
}

object FromAirport {
    fun km(airport: LatLon, about: About): Double? {
        val lat = about.lat ?: return null
        val lon = about.lon ?: return null
        return Geo.distanceKm(airport, LatLon(lat, lon)).takeIf { it >= MIN_KM }
    }

    private const val MIN_KM = 1.0
}
