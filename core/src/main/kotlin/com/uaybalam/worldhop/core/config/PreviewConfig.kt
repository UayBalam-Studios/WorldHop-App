package com.uaybalam.worldhop.core.config

import kotlin.math.min

object PreviewConfig {
    const val VOLUME_W_M = 0.48f
    const val VOLUME_H_M = 0.54f
    const val VOLUME_D_M = 0.48f

    const val STAND_CLEAR_M = 0.03
    const val SIDE_CLEAR_M = 0.03
    const val TOP_CLEAR_M = 0.06

    const val STAND_MARGIN_M = 0.02
    const val STAND_HEIGHT_M = 0.008

    const val FLOOR_Y_M = -VOLUME_H_M / 2.0 + STAND_CLEAR_M

    val FIT_RADIUS_M: Double = min(VOLUME_W_M, VOLUME_D_M) / 2.0 - SIDE_CLEAR_M
    const val FIT_HEIGHT_M = VOLUME_H_M - STAND_CLEAR_M - TOP_CLEAR_M

    const val START_YAW_DEG = -30.0
    const val TURN_DEG_PER_M = 360.0

    const val KEPT_MODELS = 3
}
