package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.airports.DefaultFocus
import com.uaybalam.worldhop.core.math.LatLon

data class FlyTarget(val focus: LatLon, val reason: FocusReason)

data class Transition(val level: Int, val focus: LatLon, val focusReason: FocusReason?)

data class GlobeViewState(
    val level: Int = 0,
    val focus: LatLon = DefaultFocus.FALLBACK,
    val candidates: CandidateList? = null,
    val transition: Transition? = null,
    val flight: FlyTarget? = null,
    val dragStart: LatLon? = null,
    val lastInteractionMs: Long = 0L,
    val reduceMotion: Boolean = false,
    val autoRotate: Boolean = true,
    val spinStartMs: Long? = null,
    val route: Route? = null,
    val spinHeld: Boolean = false,
    val coast: Coast? = null,
) {
    val animating: Boolean get() = flight != null

    val transitioning: Boolean get() = transition != null

    val spinning: Boolean get() = spinStartMs != null

    val coasting: Boolean get() = coast != null

    val turning: Boolean get() = dragStart != null || coast != null

    val routeShown: Boolean get() = route != null
}
