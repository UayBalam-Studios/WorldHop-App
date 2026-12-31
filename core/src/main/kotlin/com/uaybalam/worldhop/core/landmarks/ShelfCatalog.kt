package com.uaybalam.worldhop.core.landmarks

import com.uaybalam.worldhop.core.config.ShelfConfig

enum class ShelfRegion(val code: String) {
    AMERICAS("americas"),
    EUROPE("europe"),
    ASIA("asia"),
    MIDDLE_EAST("middle_east"),
    AFRICA("africa"),
    OCEANIA("oceania"),
    ;

    companion object {
        fun of(code: String?): ShelfRegion? = entries.firstOrNull { it.code == code }
    }
}

fun thumbFor(model: String): String = ShelfConfig.THUMB_DIR + "/" + model.substringAfterLast('/').removeSuffix(".glb") + ".png"

data class CityAirport(val iata: String, val label: String, val labelZh: String? = null) {
    val shownLabel: String get() = labelZh ?: label
}

data class ShelfCity(
    val id: String,
    val name: String,
    val place: String,
    val region: ShelfRegion,
    val airports: List<CityAirport>,
    val landmarks: List<Landmark>,
    val nameZh: String? = null,
    val placeZh: String? = null,
) {
    val shownName: String get() = nameZh ?: name
    val shownPlace: String get() = placeZh ?: place

    val primary: CityAirport get() = airports.first()
    val lead: Landmark get() = landmarks.first()

    fun hasAirport(iata: String?): Boolean = airports.any { it.iata == iata }
}

data class ShelfCatalog(val cities: List<ShelfCity>, val facts: Map<String, String>) {
    val landmarkCount: Int get() = cities.sumOf { it.landmarks.size }

    fun cityOf(iata: String?): ShelfCity? = iata?.let { code -> cities.firstOrNull { it.hasAirport(code) } }

    fun city(id: String?): ShelfCity? = cities.firstOrNull { it.id == id }

    fun cityOfLandmark(id: String?): ShelfCity? = cities.firstOrNull { city -> city.landmarks.any { it.id == id } }

    fun landmark(id: String?): Landmark? = cityOfLandmark(id)?.landmarks?.firstOrNull { it.id == id }

    fun fact(id: String?): String? = id?.let(facts::get)

    companion object {
        val EMPTY = ShelfCatalog(emptyList(), emptyMap())
    }
}
