package com.uaybalam.worldhop.core.config

object LandmarkConfig {
    const val ASSET_DIR = "landmarks"
    const val MANIFEST_FILE = "landmarks.json"

    const val MANIFEST_VERSION = 1

    val IATA = Regex("^[A-Z]{3}$")
    val ID = Regex("^[a-z0-9-]+$")
    val MODEL = Regex("^models/[A-Za-z0-9_.-]+\\.glb$")

    const val MAX_PER_DESTINATION = 6

    const val MIN_HEIGHT_M = 0.05
    const val MAX_HEIGHT_M = 500.0
    const val MAX_DISTANCE_M = 300.0

    const val CLOSE_DELAY_MS = 1_500L
}
