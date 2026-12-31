package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.config.GlobeConfig

class DragVelocity(private val windowMs: Long = GlobeConfig.FLING_WINDOW_MS) {
    private val times = LongArray(CAPACITY)
    private val xs = DoubleArray(CAPACITY)
    private var count = 0
    private var next = 0

    fun start(nowMs: Long) {
        count = 0
        next = 0
        add(nowMs, 0.0)
    }

    fun add(nowMs: Long, x: Double) {
        times[next] = nowMs
        xs[next] = x
        next = (next + 1) % CAPACITY
        if (count < CAPACITY) count++
    }

    fun speedAt(nowMs: Long, x: Double): Double {
        if (count == 0) return 0.0
        val from = nowMs - windowMs
        var refTime = Long.MIN_VALUE
        var refX = 0.0
        var oldestTime = Long.MAX_VALUE
        var oldestX = 0.0
        for (k in 0 until count) {
            val i = (next - 1 - k + CAPACITY) % CAPACITY
            val t = times[i]
            if (t <= from && t > refTime) {
                refTime = t
                refX = xs[i]
            }
            if (t < oldestTime) {
                oldestTime = t
                oldestX = xs[i]
            }
        }
        if (refTime == Long.MIN_VALUE) {
            refTime = oldestTime
            refX = oldestX
        }
        val dtMs = nowMs - refTime
        return if (dtMs <= 0L) 0.0 else (x - refX) / (dtMs / MS_PER_S)
    }

    private companion object {
        const val CAPACITY = 96
        const val MS_PER_S = 1000.0
    }
}
