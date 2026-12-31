package com.uaybalam.worldhop.core.config

object BasemapConfig {
    const val ASSET_DIR = "basemap"
    const val MANIFEST_FILE = "manifest.json"

    const val SHARP_IMAGERY_FORMAT = "ASTC6x6_SRGB"

    const val SHARP_IMAGERY_GAMUT = "DisplayP3"
    const val SHARP_IMAGERY_WIDTH = 16384
    const val SHARP_IMAGERY_HEIGHT = 8192
    const val SHARP_RELIEF_FORMAT = "ASTC4x4"
    const val SHARP_RELIEF_WIDTH = 8192
    const val SHARP_RELIEF_HEIGHT = 4096

    const val SHARP_LOAD_ATTEMPTS = 4
    const val SHARP_RETRY_MS = 500L

    const val SHARP_WAIT_MS = 8000L
}
