package com.uaybalam.worldhop.core.config

import com.uaybalam.worldhop.core.math.Vec3
import com.uaybalam.worldhop.core.ocean.OceanLook

object OceanConfig {
    const val MODE_OFF = 0
    const val MODE_ON = 1

    val PROBES = 2..5

    const val WET_LOW = 126.5
    const val WET_HIGH = 128.5

    const val DARK_LOW = 0.012
    const val DARK_HIGH = 0.03

    const val TRAINS_PER_SET = 4

    val SPREAD = doubleArrayOf(-0.55, -0.18, 0.2, 0.62)

    const val WAVELENGTH_STEP = 0.16
    const val WAVELENGTH_JITTER = 0.07
    const val AMP_STEP = 0.35

    const val PHASE_STEP = 1.913

    const val SPEED_SCALE = 1.6

    const val SLOPE_SCALE = 3.0

    const val WESTERLY_FROM = 0.3894
    const val WESTERLY_TO = 0.581

    const val WARP_FREQ = 3.0
    const val WARP = 1.3

    const val WARP_DRIFT_RADIUS = 2.0
    const val WARP_DRIFT_PERIOD_S = 500.0

    const val LIMB_COS_INNER = 0.45
    const val LIMB_COS_OUTER = 0.12

    const val AA_WAVELENGTH = 0.8

    const val GLINT_POWER_MIN = 8.0
    const val GLINT_POWER_RANGE = 400.0

    const val MAX_STEP_MS = 100L

    const val MAX_TWINKLE_HZ = 3.0

    const val MIN_MARKER_CONTRAST = 1.3

    const val MAX_EAST_STRETCH = 2.0

    val TONE_CURVE_SRGB = intArrayOf(0, 59, 98, 126, 150, 168, 181, 191, 195, 201)

    const val TONE_CURVE_STEP = 0.1

    private val SUN = Vec3(1.0, 0.96, 0.88)

    val TODAY =
        OceanLook(
            waveSizeM = 0.035,
            waveSpeed = 0.25,
            waveHeight = 0.12,
            glintStrength = 0.05,
            glintSize = 0.55,
            glintColor = SUN,
            shadeGain = 2.5,
        )

    val PRESETS: Map<String, OceanLook> = linkedMapOf("today" to TODAY)

    const val DEFAULT_PRESET = "today"
}
