package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.airports.Airport
import com.uaybalam.worldhop.core.math.LatLon

sealed interface GlobeAction {
    data class TapAt(val hit: LatLon, val nowMs: Long) : GlobeAction

    data class ChooseCandidate(val index: Int, val nowMs: Long) : GlobeAction

    data class DismissCandidates(val reason: String, val nowMs: Long) : GlobeAction

    data class ZoomInHere(val nowMs: Long) : GlobeAction

    data class ZoomIn(val nowMs: Long) : GlobeAction

    data class ZoomOut(val nowMs: Long) : GlobeAction

    data class ScaleEnd(val factor: Double, val nowMs: Long) : GlobeAction

    data class DragStart(val nowMs: Long) : GlobeAction

    data class DragUpdate(val dx: Double, val dy: Double) : GlobeAction

    data class DragEnd(val dx: Double, val dy: Double, val nowMs: Long, val speedX: Double = 0.0) : GlobeAction

    data class CoastDone(val nowMs: Long) : GlobeAction

    data class FlyTo(val target: LatLon, val reason: FocusReason, val nowMs: Long) : GlobeAction

    data class Reset(val target: LatLon, val nowMs: Long) : GlobeAction

    data object AnimationDone : GlobeAction

    data class TransitionDone(val level: Int, val focus: LatLon) : GlobeAction

    data class Settle(val focus: LatLon) : GlobeAction

    data class Pause(val nowMs: Long) : GlobeAction

    data class SetFocus(val focus: LatLon, val reason: FocusReason) : GlobeAction

    data class SetLevel(val level: Int, val reason: LevelReason, val nowMs: Long) : GlobeAction

    data class Tick(val nowMs: Long) : GlobeAction

    data class SetReduceMotion(val on: Boolean, val nowMs: Long) : GlobeAction

    data class SetAutoRotate(val on: Boolean, val nowMs: Long) : GlobeAction

    data class SetRoute(val from: Airport?, val to: Airport?, val nowMs: Long) : GlobeAction

    data class HoldSpin(val held: Boolean, val nowMs: Long) : GlobeAction
}
