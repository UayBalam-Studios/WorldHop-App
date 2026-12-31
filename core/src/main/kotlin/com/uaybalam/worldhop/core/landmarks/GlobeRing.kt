package com.uaybalam.worldhop.core.landmarks

data class GlobeRing(val iata: String, val city: String, val airports: Int) {
    companion object {
        fun of(selection: PreviewSelection?, catalog: ShelfCatalog?, from: String?, to: String?): GlobeRing? {
            val shown = selection ?: return null
            if (shown.airport == from || shown.airport == to) return null
            val city = catalog?.city(shown.cityId) ?: return null
            return GlobeRing(shown.airport, city.shownName, city.airports.size)
        }
    }
}
