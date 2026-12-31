package com.uaybalam.worldhop.core.terrain

import com.uaybalam.worldhop.core.config.ReliefConfig
import kotlin.math.roundToInt
import kotlin.math.sqrt

object TerrainCode {
    const val SEA_LEVEL = 128
    const val SHORE = 127
    private const val STEPS = 127.0

    fun isWater(code: Int): Boolean = code < SEA_LEVEL

    fun landMeters(code: Int): Double = if (code < SEA_LEVEL) 0.0 else square((code - SEA_LEVEL) / STEPS) * ReliefConfig.LAND_MAX_M

    fun depthMeters(code: Int): Double = if (code >= SEA_LEVEL) 0.0 else square((SHORE - code) / STEPS) * ReliefConfig.SEA_MAX_M

    fun meters(code: Int): Double = if (isWater(code)) -depthMeters(code) else landMeters(code)

    fun encode(meters: Double): Int =
        if (meters >= 0) {
            SEA_LEVEL + (sqrt((meters / ReliefConfig.LAND_MAX_M).coerceAtMost(1.0)) * STEPS).roundToInt()
        } else {
            SHORE - (sqrt((-meters / ReliefConfig.SEA_MAX_M).coerceAtMost(1.0)) * STEPS).roundToInt()
        }

    val LAND_METERS: FloatArray = FloatArray(256) { landMeters(it).toFloat() }

    private fun square(x: Double) = x * x
}
