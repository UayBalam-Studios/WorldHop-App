package com.uaybalam.worldhop.core.config

object CompanionConfig {
    const val MODEL_URI = "asset://models/chupi.glb"
    const val SPAN_M = 0.25
    const val MODEL_SPAN = 1.0

    const val COLLIDER_RADIUS_M = 0.12

    const val HALO_INNER_M = 0.140
    const val HALO_OUTER_M = 0.147
    const val HALO_SEGMENTS = 64

    const val SOUND_DIR = "audio/chupi"
    const val SOUND_MANIFEST = "audio/chupi/sounds.json"
    const val SOUND_MANIFEST_VERSION = 1

    const val DEFAULT_HEAD_Y_M = 1.55

    const val MIN_HEAD_Y_M = 0.4

    const val HOME_DISTANCE_M = 1.30

    const val CLEAR_DEG = 5.0

    const val HOME_RIGHT_CLOCK_DEG = 30.0

    const val HOME_RIGHT_TOUR_CLOCK_DEG = 24.0
    const val HOME_LEFT_CLOCK_DEG = 140.0
    const val HOME_TOP_CLOCK_DEG = 90.0

    const val ARC_LEFT_LIMIT_DEG = 150.0
    const val ARC_LEFT_LIMIT_BUSY_DEG = 100.0
    const val ARC_RIGHT_LIMIT_FREE_DEG = -20.0
    const val ARC_RIGHT_LIMIT_BUSY_DEG = 40.0

    const val NEAR_DISTANCE_M = 1.0
    const val NEAR_CLOCK_DEG = 140.0

    const val COLUMN_WIDTH_M = 0.075
    const val COLUMN_FOOTPRINT_HEIGHT_M = 0.6

    const val AWAY_DISTANCE_M = 2.4
    const val AWAY_CLOCK_DEG = 125.0
    const val AWAY_EXTRA_DEG = 38.0

    const val PERCH_VOLUME_W_M = 0.44f
    const val PERCH_VOLUME_H_M = 0.50f
    const val PERCH_VOLUME_D_M = 0.38f

    const val PERCH_MODEL_URI = "asset://models/PH_chupi_perch.glb"
    const val PERCH_FLOOR_CLEAR_M = 0.02

    const val PERCH_POINT_NODE = "perch_point"
    const val PERCH_POINT_X_M = 0.0
    const val PERCH_POINT_Y_M = 0.1935
    const val PERCH_POINT_Z_M = 0.0

    const val PERCH_LIFT_M = 0.042

    const val PERCH_APPROACH_UP_M = 0.10
    const val PERCH_LAND_MS = 500L
    const val PERCH_RISE_MS = 600L

    const val PERCH_FADE_MS = 400L
    const val PERCH_HIDE_DELAY_MS = 700L

    const val PERCH_CLEAR_DEG = 3.0

    const val PERCH_OPEN_TIMEOUT_MS = 8_000L

    const val HEAD_MOVE_M = 0.25

    const val DRIFT_M = 0.20

    const val TICK_MS = 1_000L

    const val ROOM_RETRY_MS = 15_000L

    const val ROOM_OPEN_DELAY_MS = 1_500L

    const val DART_SPEED_MPS = 1.1
    const val MIN_FLIGHT_MS = 550L
    const val MAX_FLIGHT_MS = 2_400L

    const val FLIGHT_BOW_DEG = 6.0

    const val GLIDE_MAX_M = 0.18

    const val TURN_DEG_PER_S = 360.0

    const val FACE_PITCH_SHARE = 0.75
    const val PERCH_PITCH_SHARE = 0.4
    const val FACE_UP_MAX_DEG = 25.0
    const val FACE_DOWN_MAX_DEG = 40.0
    const val PITCH_DEG_PER_S = 120.0

    const val TAP_MAX_MS = 600L

    const val SUMMON_WAIT_MS = 30_000L

    const val COMING_GRACE_MS = 20_000L

    const val LOST_GRACE_MS = 5_000L

    const val FRAME_STALE_MS = 2_500L

    const val MIN_DRAWN_M = 0.02

    const val ASTRAY_M = 5.0

    const val ROOM_CLOSE_TIMEOUT_MS = 3_000L

    const val HUM_TAIL_MS = 1_500L

    const val HEAD_WAIT_MS = 3_000L
    const val HEAD_POLL_MS = 100L

    const val CLIP_RELOAD_TRIES = 2
    const val CLIP_RELOAD_DELAY_MS = 500L

    const val SPIN_MS = 700L

    const val BOB_M = 0.012
    const val BOB_HZ = 0.55
    const val BOB2_M = 0.005
    const val BOB2_HZ = 1.3
    const val SWAY_M = 0.006
    const val SWAY_HZ = 0.35

    const val POINT_HOLD_MS = 4_000L
    const val NEAR_HOLD_MS = 6_000L

    const val IDLE_PERCH_MS = 60_000L
    const val IDLE_NAP_MS = 300_000L

    const val CROSSFADE_S = 0.25f
}
