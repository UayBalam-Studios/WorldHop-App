package com.uaybalam.worldhop.core.math

object Easing {
    fun easeInOutCubic(t: Double): Double {
        val x = t.coerceIn(0.0, 1.0)
        return if (x < 0.5) 4 * x * x * x else 1 - Math.pow(-2 * x + 2, 3.0) / 2
    }
}
