package com.uaybalam.worldhop.core.ocean

import com.uaybalam.worldhop.core.config.OceanConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class OceanClock(look: OceanLook = OceanConfig.TODAY) {
    private var omegas = look.trains.map { it.omega }.toDoubleArray()
    private val phases = look.trains.map { it.phase0 }.toDoubleArray()
    private var warpTheta = 0.0
    private var lastMs = NONE

    fun use(look: OceanLook) {
        omegas = look.trains.map { it.omega }.toDoubleArray()
    }

    fun advance(nowMs: Long) {
        val dtMs = if (lastMs == NONE) 0L else (nowMs - lastMs).coerceIn(0L, OceanConfig.MAX_STEP_MS)
        lastMs = nowMs
        if (dtMs > 0) {
            val dt = dtMs / MS_PER_S
            for (i in phases.indices) phases[i] = wrap(phases[i] - omegas[i] * dt)
            warpTheta = wrap(warpTheta + TAU * dt / OceanConfig.WARP_DRIFT_PERIOD_S)
        }
    }

    fun pause() {
        lastMs = NONE
    }

    fun phasesInto(out: DoubleArray) = phases.copyInto(out)

    fun warpOffsetInto(out: DoubleArray) {
        out[0] = OceanConfig.WARP_DRIFT_RADIUS * cos(warpTheta)
        out[1] = OceanConfig.WARP_DRIFT_RADIUS * sin(warpTheta)
        out[2] = 0.0
    }

    private companion object {
        const val NONE = Long.MIN_VALUE
        const val MS_PER_S = 1000.0
        const val TAU = 2 * PI

        fun wrap(a: Double): Double {
            val r = a % TAU
            return if (r < 0) r + TAU else r
        }
    }
}
