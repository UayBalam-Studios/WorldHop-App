package com.uaybalam.worldhop.core.landmarks

import com.uaybalam.worldhop.core.airports.TextNorm
import com.uaybalam.worldhop.core.l10n.TextColumns

data class ShelfCard(val city: ShelfCity, val landmark: Landmark) {
    val moreAirports: Int get() = city.airports.size - 1

    val others: List<Landmark> = city.landmarks.filter { it.id != landmark.id }
}

object LandmarkShelf {
    fun regions(catalog: ShelfCatalog): List<ShelfRegion> {
        val present = catalog.cities.map { it.region }.toSet()
        return ShelfRegion.entries.filter { it in present }
    }

    fun cards(catalog: ShelfCatalog, region: ShelfRegion?, query: String): List<ShelfCard> {
        val words = TextNorm.normalize(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) {
            return catalog.cities.filter { region == null || it.region == region }.map { ShelfCard(it, it.lead) }
        }
        val han = TextColumns.hasHan(query)
        val compact = TextNorm.compact(query)
        return catalog.cities.flatMap { city ->
            city.landmarks.filter { if (han) matchesHan(compact, city, it) else matches(words, city, it) }.map { ShelfCard(city, it) }
        }
    }

    private fun matchesHan(query: String, city: ShelfCity, landmark: Landmark): Boolean =
        listOfNotNull(landmark.nameZh, city.nameZh, city.placeZh)
            .plus(city.airports.mapNotNull { it.labelZh })
            .any { TextNorm.compact(it).contains(query) }

    private fun matches(words: List<String>, city: ShelfCity, landmark: Landmark): Boolean {
        val haystack =
            TextNorm.normalize(
                listOf(landmark.name, city.name, city.place)
                    .plus(city.airports.flatMap { listOf(it.iata, it.label) })
                    .joinToString(" "),
            ).split(' ')
        return words.all { word -> haystack.any { it.startsWith(word) } }
    }
}
