package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.config.GlobeConfig
import com.uaybalam.worldhop.core.math.GlobeMath
import com.uaybalam.worldhop.core.math.LatLon
import kotlin.math.max

object AutoSpin {
    fun eligible(state: GlobeViewState): Boolean =
        state.level == 0 &&
            state.autoRotate &&
            !state.spinHeld &&
            !state.reduceMotion &&
            state.route == null &&
            state.candidates == null &&
            state.flight == null &&
            state.transition == null &&
            state.dragStart == null &&
            state.coast == null

    fun shouldStart(state: GlobeViewState, nowMs: Long): Boolean =
        eligible(state) && !state.spinning && nowMs - state.lastInteractionMs >= GlobeConfig.IDLE_BEFORE_SPIN_MS

    fun startAtMs(state: GlobeViewState, sinceMs: Long): Long? =
        if (!eligible(state) || state.spinning) null else max(state.lastInteractionMs, sinceMs) + GlobeConfig.IDLE_BEFORE_SPIN_MS

    fun lonAt(startLon: Double, startMs: Long, nowMs: Long): Double =
        GlobeMath.wrap180(startLon + GlobeConfig.SPIN_DEG_PER_S * (nowMs - startMs) / MS_PER_S)

    fun focusAt(state: GlobeViewState, nowMs: Long): LatLon {
        state.coast?.let { return LatLon(state.focus.lat, it.lonAt(state.focus.lon, nowMs)) }
        val startMs = state.spinStartMs ?: return state.focus
        return LatLon(state.focus.lat, lonAt(state.focus.lon, startMs, nowMs))
    }

    private const val MS_PER_S = 1000.0
}
