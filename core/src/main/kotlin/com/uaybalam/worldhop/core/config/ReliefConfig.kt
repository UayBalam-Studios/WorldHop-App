package com.uaybalam.worldhop.core.config

object ReliefConfig {
    const val LAND_MAX_M = 6400.0
    const val SEA_MAX_M = 8000.0

    const val ENCODING = "sqrt"

    const val EARTH_RADIUS_M = 6_371_008.8

    const val RISE = 40.0

    const val GLOBE_SPACING_DEG = 1.0

    val SHADE_SHARP = doubleArrayOf(125.0, 62.5, 50.0, 50.0)

    const val SHADE_WORLD = 150.0

    const val GAIN = 1.0

    const val LIGHT_VIEW_X = -1.0
    const val LIGHT_VIEW_Y = 1.0
    const val LIGHT_VIEW_Z = 1.0

    const val SLOPE_MAX_WORLD = 0.1

    const val SLOPE_MAX_SHARP = 0.3

    const val POLAR_BIAS_FROM_DEG = 85.0
    const val POLAR_BIAS_MAX = 2.5

    const val DATA_SRGB = true

    const val LIFT_REACH = 1.5
}
