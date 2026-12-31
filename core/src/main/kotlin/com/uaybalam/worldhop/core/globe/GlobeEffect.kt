package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.log.Evt
import com.uaybalam.worldhop.core.math.LatLon
import com.uaybalam.worldhop.core.trip.SelectSource

enum class GlobeMessage { NO_AIRPORTS_HERE }

sealed interface GlobeEffect {
    data class SelectAirport(val iata: String, val source: SelectSource) : GlobeEffect

    data class Animate(val from: LatLon, val to: LatLon, val durationMs: Long) : GlobeEffect

    data object StopAnimation : GlobeEffect

    data class Rebuild(val level: Int, val focus: LatLon, val instant: Boolean) : GlobeEffect

    data class ShowMessage(val message: GlobeMessage) : GlobeEffect

    data class Emit(val evt: Evt) : GlobeEffect
}

data class GlobeResult(val state: GlobeViewState, val effects: List<GlobeEffect>)
