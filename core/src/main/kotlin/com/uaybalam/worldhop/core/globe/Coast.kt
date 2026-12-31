package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.config.GlobeConfig
import com.uaybalam.worldhop.core.config.GlobeGeometry
import com.uaybalam.worldhop.core.config.LevelSpecs
import com.uaybalam.worldhop.core.math.GlobeMath
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToLong
import kotlin.math.sign

data class Coast(val startMs: Long, val degPerS: Double) {
    private val speed = abs(degPerS)
    private val direction = sign(degPerS)
    private val tau = GlobeConfig.COAST_TAU_S
    private val drag = GlobeConfig.COAST_DECEL_DEG_PER_S2 * tau

    val durationMs: Long = (tau * ln(1 + speed / drag) * MS_PER_S).roundToLong()

    val endMs: Long get() = startMs + durationMs

    fun turnedDeg(nowMs: Long): Double {
        val t = ((nowMs - startMs).coerceIn(0L, durationMs)) / MS_PER_S
        return direction * ((speed + drag) * tau * (1 - exp(-t / tau)) - drag * t)
    }

    fun speedAt(nowMs: Long): Double {
        if (nowMs >= endMs) return 0.0
        val t = ((nowMs - startMs).coerceAtLeast(0L)) / MS_PER_S
        return direction * ((speed + drag) * exp(-t / tau) - drag).coerceAtLeast(0.0)
    }

    fun lonAt(startLon: Double, nowMs: Long): Double = GlobeMath.wrap180(startLon + turnedDeg(nowMs))

    fun done(nowMs: Long): Boolean = nowMs >= endMs

    companion object {
        fun fromRelease(handMps: Double, level: Int, geometry: GlobeGeometry, nowMs: Long): Coast? {
            val degPerS = -Math.toDegrees(handMps / LevelSpecs[level].surfaceRadiusM(geometry))
            if (!degPerS.isFinite() || abs(degPerS) < GlobeConfig.COAST_MIN_DEG_PER_S) return null
            val capped = degPerS.coerceIn(-GlobeConfig.COAST_MAX_DEG_PER_S, GlobeConfig.COAST_MAX_DEG_PER_S)
            return Coast(nowMs, capped)
        }

        fun handSpeedFor(degPerS: Double, level: Int, geometry: GlobeGeometry): Double =
            -Math.toRadians(degPerS) * LevelSpecs[level].surfaceRadiusM(geometry)

        private const val MS_PER_S = 1000.0
    }
}
