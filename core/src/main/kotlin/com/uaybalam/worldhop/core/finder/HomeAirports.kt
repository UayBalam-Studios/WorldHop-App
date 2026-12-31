package com.uaybalam.worldhop.core.finder

import com.uaybalam.worldhop.core.airports.Airport
import com.uaybalam.worldhop.core.airports.AirportIndex
import com.uaybalam.worldhop.core.airports.DefaultFocus
import com.uaybalam.worldhop.core.airports.TextNorm
import com.uaybalam.worldhop.core.airports.Tier
import com.uaybalam.worldhop.core.config.FinderConfig
import com.uaybalam.worldhop.core.landmarks.ShelfCatalog
import com.uaybalam.worldhop.core.math.Geo

data class HomeHints(
    val tripFrom: String? = null,
    val recentFroms: List<String> = emptyList(),
    val zoneCity: String? = null,
    val country: String? = null,
)

object HomeAirports {
    fun suggest(index: AirportIndex, hints: HomeHints, shelf: ShelfCatalog? = null): List<Airport> {
        val found = LinkedHashMap<String, Airport>()
        fun add(airport: Airport?) {
            if (airport != null && found.size < FinderConfig.HOME_SUGGESTIONS) found.putIfAbsent(airport.iata, airport)
        }
        add(hints.tripFrom?.let(index::get))
        hints.recentFroms.forEach { add(index[it]) }
        if (found.isEmpty()) add(cityAirport(index, hints.zoneCity, shelf))
        if (found.isEmpty()) add(countryAirport(index, hints.country))
        val first = found.values.firstOrNull() ?: return emptyList()
        add(nearestLarge(index, first, found.keys))
        return found.values.toList()
    }

    fun zoneCity(zoneId: String): String? {
        if ('/' !in zoneId || zoneId.startsWith("Etc/")) return null
        val city = zoneId.substringAfterLast('/')
        return city.takeIf { it.isNotBlank() && it.none(Char::isDigit) }?.replace('_', ' ')
    }

    private fun cityAirport(index: AirportIndex, city: String?, shelf: ShelfCatalog?): Airport? {
        val name = city?.let(TextNorm::normalize)?.takeIf { it.isNotEmpty() } ?: return null
        shelf?.cities?.firstOrNull { TextNorm.normalize(it.name) == name }?.let { index[it.primary.iata] }?.let { return it }
        return index.airports
            .filter { it.tier != Tier.T3 && TextNorm.normalize(it.city) == name }
            .minWithOrNull(compareBy<Airport> { it.tier }.thenBy { it.iata })
    }

    private fun countryAirport(index: AirportIndex, country: String?): Airport? {
        val code = country?.uppercase()?.takeIf { it.isNotBlank() } ?: return null
        val large = index.tier(Tier.T1).filter { it.countryCode == code }
        if (large.isEmpty()) return null
        val middle = DefaultFocus.forCountry(index, code)
        return large.minByOrNull { Geo.distanceKm(it.latLon, middle) }
    }

    private fun nearestLarge(index: AirportIndex, first: Airport, taken: Set<String>): Airport? =
        index.tier(Tier.T1)
            .filter { it.iata !in taken }
            .map { it to Geo.distanceKm(first.latLon, it.latLon) }
            .filter { it.second <= FinderConfig.HOME_NEAR_KM }
            .minByOrNull { it.second }
            ?.first
}
