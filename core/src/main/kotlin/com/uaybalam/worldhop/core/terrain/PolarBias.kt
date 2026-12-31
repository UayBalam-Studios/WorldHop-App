package com.uaybalam.worldhop.core.terrain

import kotlin.math.cos
import kotlin.math.ln

object PolarBias {
    fun offset(fromDeg: Double): Double = -ln(cos(Math.toRadians(fromDeg))) / LN2

    fun min(maxMips: Double): Double = -maxMips

    fun at(latDeg: Double, fromDeg: Double, maxMips: Double): Double {
        val sin = kotlin.math.sin(Math.toRadians(latDeg))
        val cos2 = (1 - sin * sin).coerceAtLeast(MIN_COS2)
        return (ln(cos2) * HALF_OVER_LN2 + offset(fromDeg)).coerceIn(min(maxMips), 0.0)
    }

    const val MIN_COS2 = 1e-8

    const val HALF_OVER_LN2 = 0.7213475

    private val LN2 = ln(2.0)
}
