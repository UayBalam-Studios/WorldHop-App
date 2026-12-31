package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.config.GlobeConfig
import kotlin.math.abs
import kotlin.math.roundToLong

class DotsVeil(var outMs: Long = GlobeConfig.DOTS_FADE_OUT_MS, var inMs: Long = GlobeConfig.DOTS_FADE_IN_MS) {
    var hidden = false
        private set

    private var from = 1.0
    private var to = 1.0
    private var startMs = 0L
    private var durationMs = 0L

    fun set(hide: Boolean, nowMs: Long, instant: Boolean = false): Boolean {
        if (hide == hidden) return false
        val current = alphaAt(nowMs)
        hidden = hide
        from = current
        to = if (hide) 0.0 else 1.0
        startMs = nowMs
        durationMs = if (instant) 0L else ((if (hide) outMs else inMs) * abs(to - current)).roundToLong()
        return true
    }

    fun alphaAt(nowMs: Long): Double {
        if (durationMs <= 0L || nowMs >= startMs + durationMs) return to
        val t = ((nowMs - startMs).toDouble() / durationMs).coerceIn(0.0, 1.0)
        val eased = t * t * (3 - 2 * t)
        return from + (to - from) * eased
    }

    fun fading(nowMs: Long): Boolean = durationMs > 0L && nowMs < startMs + durationMs
}
