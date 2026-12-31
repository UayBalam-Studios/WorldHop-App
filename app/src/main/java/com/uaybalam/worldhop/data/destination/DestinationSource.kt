package com.uaybalam.worldhop.data.destination

import com.uaybalam.worldhop.core.destination.About
import com.uaybalam.worldhop.core.destination.Place
import com.uaybalam.worldhop.core.math.LatLon

enum class DestinationFailure(val code: String) {
    UNAUTHORIZED("http_401"),
    RATE_LIMITED("http_429"),
    HTTP("http"),
    TIMEOUT("timeout"),
    OFFLINE("offline"),
    PARSE("parse"),
    API("api_error"),
    REDIRECT("redirect"),
}

sealed interface DestinationResponse<out T> {
    data class Ok<T>(val value: T) : DestinationResponse<T>

    data class Failed(val failure: DestinationFailure, val detail: String? = null) : DestinationResponse<Nothing>
}

interface DestinationSource {
    val name: String

    val cached: Boolean

    val placesOn: Boolean get() = true

    fun about(iata: String, language: String, titles: List<String>): DestinationResponse<About?>

    fun places(iata: String, airport: LatLon, query: String, language: String): DestinationResponse<List<Place>>
}
