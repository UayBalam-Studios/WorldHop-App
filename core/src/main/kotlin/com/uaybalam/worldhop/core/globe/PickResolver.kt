package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.airports.Airport
import com.uaybalam.worldhop.core.config.GlobeConfig
import com.uaybalam.worldhop.core.config.LevelSpecs
import com.uaybalam.worldhop.core.math.LatLon
import com.uaybalam.worldhop.core.trip.SelectSource

sealed interface PickResult {
    data class Select(val iata: String, val source: SelectSource) : PickResult

    data class ShowList(val list: CandidateList) : PickResult

    data object Zoom : PickResult

    data object None : PickResult
}

object PickResolver {
    fun resolve(hit: LatLon, candidates: List<Airport>, level: Int): PickResult {
        val zoomable = level < LevelSpecs.MAX_LEVEL
        return when (candidates.size) {
            0 -> if (zoomable) PickResult.Zoom else PickResult.None
            1 -> PickResult.Select(candidates.single().iata, SelectSource.GLOBE)
            else -> PickResult.ShowList(CandidateList(hit, candidates.take(GlobeConfig.LIST_MAX), candidates.size, zoomable))
        }
    }
}
