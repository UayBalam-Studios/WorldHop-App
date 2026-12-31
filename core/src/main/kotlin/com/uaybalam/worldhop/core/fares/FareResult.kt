package com.uaybalam.worldhop.core.fares

import java.time.LocalDateTime

enum class PriceLevel { LOW, TYPICAL, HIGH }

data class FareSegment(
    val from: String?,
    val to: String?,
    val departure: LocalDateTime?,
    val carrier: String?,
    val number: String?,
)

data class FareOption(
    val price: Int?,
    val minutes: Int,
    val stops: Int,
    val airlines: List<String>,
    val departure: LocalDateTime?,
    val arrival: LocalDateTime?,
    val segments: List<FareSegment>,
    val logoUrl: String? = null,
) {
    val flightNumbers: List<String>
        get() = segments.mapNotNull { segment -> segment.carrier?.let { carrier -> segment.number?.let { "$carrier $it" } } }
}

data class FareDestination(val city: String?, val country: String?, val countryCode: String?, val imageUrl: String?)

data class FareResult(
    val lowestPrice: Int?,
    val priceLevel: PriceLevel?,
    val typicalRange: IntRange?,
    val options: List<FareOption>,
    val error: String? = null,
    val destination: FareDestination? = null,
) {
    val cheapest: Int? get() = lowestPrice ?: options.mapNotNull { it.price }.minOrNull()
}
