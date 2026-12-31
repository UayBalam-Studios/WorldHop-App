package com.uaybalam.worldhop.core.config

enum class ToolbarMode { TOOLBAR, AUGMENT, PANEL }

object GlobeConfig {
    const val REFERENCE_VOLUME_M = 0.70

    const val VOLUME_M = 1.42

    val TOOLBAR_MODE = ToolbarMode.AUGMENT

    const val MAX_VOLUME_DP = 2700f

    const val EMULATOR_M_PER_DP = 0.0008

    const val R0_M = 0.28
    const val CONTENT_CENTER_Y_M = 0.0
    const val PANEL_R0_M = 0.26
    const val PANEL_CONTENT_CENTER_Y_M = 0.03
    const val BOUNDS_MARGIN_M = 0.02

    const val DOT_LIFT_M = 0.001

    val DOT_TIER_FACTORS = doubleArrayOf(1.0, 0.8, 0.65)

    const val PIN_STEM_H_M = 0.014
    const val PIN_STEM_R_M = 0.0012
    const val PIN_HEAD_R_M = 0.0042

    const val RING_LIFT_M = 0.0015
    const val RING_INNER_DOTS = 3.6
    const val RING_OUTER_DOTS = 4.4
    const val RING_HALO_DOTS = 7.0
    const val RING_SEGMENTS = 48

    const val PICK_RADIUS_M = 0.020
    const val LIST_MAX = 5

    const val FADE_INNER_DISC = 0.90
    const val FADE_OUTER_DISC = 1.0

    const val DOT_SPRITE_FILL = 0.875

    const val FADE_IN_PLACE = true

    const val FLY_DEG_PER_S = 150.0
    const val FLY_MIN_MS = 400L
    const val FLY_MAX_MS = 1200L
    const val LEVEL_FADE_MS = 200L

    const val ZOOM_GROW_MS = 600L

    const val IDLE_BEFORE_SPIN_MS = 8000L
    const val SPIN_DEG_PER_S = 4.0

    const val FLING_WINDOW_MS = 100L
    const val COAST_MIN_DEG_PER_S = 20.0
    const val COAST_MAX_DEG_PER_S = 270.0
    const val COAST_TAU_S = 2.0
    const val COAST_DECEL_DEG_PER_S2 = 12.0

    const val DOTS_FADE_OUT_MS = 700L
    const val DOTS_FADE_IN_MS = 1400L
    const val SCALE_ZOOM_IN = 1.30
    const val SCALE_ZOOM_OUT = 0.77

    const val FLIP_V = true
    const val WINDING_CCW = true
    const val GLOBE_HOVER = false

    const val L0_LAT_LIMIT_DEG = 70.0

    const val INITIAL_FOCUS_LAT = 20.0
    const val INITIAL_FOCUS_LON = 0.0
}

data class GlobeGeometry(
    val volumeM: Double = GlobeConfig.VOLUME_M,
    val toolbarMode: ToolbarMode = GlobeConfig.TOOLBAR_MODE,
) {
    val scale: Double = volumeM / GlobeConfig.REFERENCE_VOLUME_M
    private val panel = toolbarMode == ToolbarMode.PANEL

    val r0M: Double = (if (panel) GlobeConfig.PANEL_R0_M else GlobeConfig.R0_M) * scale

    val contentCenterYM: Double =
        (if (panel) GlobeConfig.PANEL_CONTENT_CENTER_Y_M else GlobeConfig.CONTENT_CENTER_Y_M) * scale

    val pickRadiusM: Double = GlobeConfig.PICK_RADIUS_M * scale

    val boundsHalfM: Double = volumeM / 2 - GlobeConfig.BOUNDS_MARGIN_M * scale

    companion object {
        val REFERENCE = GlobeGeometry(GlobeConfig.REFERENCE_VOLUME_M, ToolbarMode.TOOLBAR)
    }
}
