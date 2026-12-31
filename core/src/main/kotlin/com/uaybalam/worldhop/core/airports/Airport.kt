package com.uaybalam.worldhop.core.airports

import com.uaybalam.worldhop.core.l10n.CountryNames
import com.uaybalam.worldhop.core.l10n.UiLanguage
import com.uaybalam.worldhop.core.math.LatLon

data class Airport(
    val iata: String,
    val icao: String,
    val tier: Tier,
    val kind: AirportKind,
    val lat: Double,
    val lon: Double,
    val name: String,
    val city: String,
    val countryCode: String,
    val countryName: String,
    val region: String,
    val local: LocalName? = null,
) {
    val displayCity: String get() = city.ifBlank { name }

    fun cityIn(language: UiLanguage): String = (if (language.cjk) local?.displayCity else null) ?: displayCity

    fun nameIn(language: UiLanguage): String = (if (language.cjk) local?.name else null) ?: name

    fun countryIn(language: UiLanguage): String = (if (language.cjk) CountryNames.zh(countryCode) else null) ?: countryName

    val latLon: LatLon get() = LatLon(lat, lon)
}
