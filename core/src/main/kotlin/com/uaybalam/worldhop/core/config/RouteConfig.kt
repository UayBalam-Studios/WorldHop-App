package com.uaybalam.worldhop.core.config

object RouteConfig {
    const val ARC_SEGMENTS = 96

    const val ARC_H_MIN_M = 0.015
    const val ARC_H_MAX_M = 0.030
    const val ARC_H_SLOPE_M = 0.030
    const val HALF_EARTH_KM = 20015.1

    const val ANTIPODAL_DEG = 179.5

    const val ARC_TUBE_R_M = 0.0012
    const val ARC_TUBE_SIDES = 6

    const val ARC_GROW_MS = 600L
    const val ARC_GROW_STEPS = 24

    const val PLANE_LEN_M = 0.035
    const val PLANE_MODEL_LEN = 38.0
    const val PLANE_LOOP_MS = 5000L
    const val PLANE_DWELL_MS = 800L

    const val PLANE_PARKED_T = 0.5

    val PLANE_MODEL_MIN = doubleArrayOf(-0.463, -0.083, -0.504)
    val PLANE_MODEL_MAX = doubleArrayOf(0.463, 0.223, 0.5)

    const val MID_LAT_LIMIT_DEG = 60.0
}
