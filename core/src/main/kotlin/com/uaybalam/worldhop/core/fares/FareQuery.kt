package com.uaybalam.worldhop.core.fares

import com.uaybalam.worldhop.core.config.FareConfig
import com.uaybalam.worldhop.core.links.LinkQuery
import com.uaybalam.worldhop.core.trip.TripDraft
import java.util.Currency
import java.util.Locale

data class FareQuery(val link: LinkQuery, val currency: String, val language: String, val country: String) {
    val cacheKey: String
        get() =
            listOf(link.from, link.to, link.tripType, link.departure, link.returnDate, link.passengers)
                .plus(listOf(currency, language, country))
                .joinToString(KEY_SEPARATOR)

    companion object {
        private const val KEY_SEPARATOR = "|"

        fun of(draft: TripDraft, locale: Locale): FareQuery = of(draft, locale.language, locale.country)

        fun of(draft: TripDraft, language: String, region: String?): FareQuery {
            val country = region?.uppercase(Locale.ROOT)?.takeIf { it.length == REGION_LENGTH && it.all { c -> c in 'A'..'Z' } }
            val currency =
                country?.let { runCatching { Currency.getInstance(Locale.Builder().setRegion(it).build())?.currencyCode }.getOrNull() }
                    ?: FareConfig.FALLBACK_CURRENCY
            return FareQuery(
                link = LinkQuery.of(draft),
                currency = currency,
                language = language.ifEmpty { FareConfig.FALLBACK_LANGUAGE },
                country = country?.lowercase(Locale.ROOT).orEmpty(),
            )
        }

        private const val REGION_LENGTH = 2
    }
}
