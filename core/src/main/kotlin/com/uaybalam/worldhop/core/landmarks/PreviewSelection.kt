package com.uaybalam.worldhop.core.landmarks

data class PreviewSelection(val cityId: String, val landmarkId: String, val airport: String) {
    fun withLandmark(id: String, catalog: ShelfCatalog): PreviewSelection? =
        catalog.city(cityId)?.takeIf { city -> city.landmarks.any { it.id == id } }?.let { copy(landmarkId = id) }

    fun withAirport(iata: String, catalog: ShelfCatalog): PreviewSelection? =
        catalog.city(cityId)?.takeIf { it.hasAirport(iata) }?.let { copy(airport = iata) }

    companion object {
        fun of(card: ShelfCard) = PreviewSelection(card.city.id, card.landmark.id, card.city.primary.iata)
    }
}
