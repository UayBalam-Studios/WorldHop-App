package com.uaybalam.worldhop.core.destination

import com.uaybalam.worldhop.core.config.DestinationConfig
import com.uaybalam.worldhop.core.config.FareConfig
import com.uaybalam.worldhop.core.math.Geo
import com.uaybalam.worldhop.core.math.LatLon
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.net.URLEncoder
import java.util.Locale

data class PlacesResult(val places: List<Place>, val error: String? = null)

object SerpApiPlaces {
    private val json = Json { ignoreUnknownKeys = true }
    private val KEY_PARAM = Regex("([?&])api_key=[^&]*")
    private val NOT_ID = Regex("[^a-z0-9]+")

    fun url(airport: LatLon, query: String, language: String, apiKey: String): String {
        val zoom = DestinationConfig.PLACES_ZOOM
        val center = String.format(Locale.ROOT, "@%.4f,%.4f,%dz", airport.lat, airport.lon, zoom)
        val params =
            listOf(
                "engine" to DestinationConfig.PLACES_ENGINE,
                "type" to DestinationConfig.PLACES_SEARCH_TYPE,
                "q" to query,
                "ll" to center,
                "hl" to language,
                "api_key" to apiKey,
            )
        val encoded = params.joinToString("&") { (name, value) -> name + "=" + URLEncoder.encode(value, Charsets.UTF_8) }
        return FareConfig.ENDPOINT + "?" + encoded
    }

    fun redacted(url: String): String = url.replace(KEY_PARAM, "$1api_key=REDACTED")

    fun parse(body: String): PlacesResult {
        val root =
            runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
                ?: throw IllegalArgumentException("not a JSON object")
        return PlacesResult(places = root.array("local_results").mapNotNull(::place), error = root.string("error"))
    }

    fun nearby(places: List<Place>, airport: LatLon): List<Place> =
        places
            .filter { place ->
                val location = place.location
                location != null && Geo.distanceKm(airport, location) <= DestinationConfig.PLACES_MAX_KM
            }.take(DestinationConfig.PLACES_MAX)

    fun typeId(type: String): String = type.lowercase(Locale.ROOT).replace(NOT_ID, "_").trim('_')

    private fun place(element: JsonElement): Place? {
        val result = element as? JsonObject ?: return null
        val title = result.string("title")?.takeIf { it.isNotBlank() } ?: return null
        val coordinates = result.obj("gps_coordinates")
        val ids = result.strings("type_ids").ifEmpty { result.strings("types").map(::typeId) }
        val photos = listOfNotNull(result.string("serpapi_thumbnail"), result.string("thumbnail"))
        return Place(
            title = title,
            type = result.string("type"),
            typeIds = ids,
            lat = coordinates?.double("latitude"),
            lon = coordinates?.double("longitude"),
            rating = result.double("rating"),
            reviews = result.int("reviews"),
            placeId = result.string("place_id"),
            photoUrl = photos.firstOrNull(PhotoUrls::allowed),
        )
    }
}
