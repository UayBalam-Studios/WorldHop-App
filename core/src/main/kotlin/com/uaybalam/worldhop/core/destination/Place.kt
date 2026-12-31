package com.uaybalam.worldhop.core.destination

import com.uaybalam.worldhop.core.config.DestinationConfig
import com.uaybalam.worldhop.core.math.LatLon

data class Place(
    val title: String,
    val type: String?,
    val typeIds: List<String>,
    val lat: Double?,
    val lon: Double?,
    val rating: Double?,
    val reviews: Int?,
    val placeId: String?,
    val photoUrl: String?,
) {
    val categories: Set<PlaceCategory> by lazy { PlaceCategory.of(typeIds) }

    val location: LatLon? get() = if (lat != null && lon != null) LatLon(lat, lon) else null
}

data class CategoryRule(val ids: List<String>, val tokens: List<String> = emptyList(), val excludes: List<String> = emptyList()) {
    fun matches(typeId: String): Boolean {
        if (excludes.any(typeId::contains)) return false
        return ids.any(typeId::contains) || (tokens.isNotEmpty() && typeId.split('_').any { it in tokens })
    }
}

enum class PlaceCategory(val code: String, private val rule: CategoryRule, private val amenity: Boolean = false) {
    FOOD("food", DestinationConfig.FOOD, amenity = true),
    MUSEUMS("museums", DestinationConfig.MUSEUMS),
    LANDMARKS("landmarks", DestinationConfig.LANDMARKS),
    PARKS("parks", DestinationConfig.PARKS),
    BEACHES("beaches", DestinationConfig.BEACHES),
    TOURS("tours", DestinationConfig.TOURS),
    SHOPPING("shopping", DestinationConfig.SHOPPING, amenity = true),
    NIGHTLIFE("nightlife", DestinationConfig.NIGHTLIFE, amenity = true),
    ENTERTAINMENT("entertainment", DestinationConfig.ENTERTAINMENT),
    HOTELS("hotels", DestinationConfig.HOTELS),
    TRANSIT("transit", DestinationConfig.TRANSIT),
    ;

    fun matches(typeIds: List<String>): Boolean = typeIds.any(rule::matches)

    companion object {
        fun of(typeIds: List<String>): Set<PlaceCategory> {
            val matched = entries.filter { it.matches(typeIds) }
            val main = matched.filterNot { it.amenity }
            return LinkedHashSet(main.ifEmpty { matched })
        }

        fun fromCode(code: String?): PlaceCategory? = entries.firstOrNull { it.code == code }

        fun ranked(places: List<Place>): List<RankedCategory> =
            entries
                .map { category -> RankedCategory(category, places.count { category in it.categories }) }
                .filter { it.count > 0 }
                .sortedByDescending { it.count }
    }
}

data class RankedCategory(val category: PlaceCategory, val count: Int)

data class PlaceFilter(val category: PlaceCategory?) {
    val code: String get() = category?.code ?: ALL_CODE

    fun matches(place: Place): Boolean = category == null || category in place.categories

    fun apply(places: List<Place>): List<Place> = if (category == null) places else places.filter(::matches)

    companion object {
        private const val ALL_CODE = "all"

        val ALL = PlaceFilter(null)

        fun of(code: String?): PlaceFilter? = if (code == ALL_CODE) ALL else PlaceCategory.fromCode(code)?.let(::PlaceFilter)
    }
}
