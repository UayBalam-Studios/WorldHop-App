package com.uaybalam.worldhop.core.config

object ShelfConfig {
    const val FILE = "shelf.json"

    const val ZH_FILE = "shelf.zh-Hans.json"
    const val VERSION = 1

    val CITY_ID = LandmarkConfig.ID

    const val MAX_AIRPORTS = 8
    const val MAX_LANDMARKS = LandmarkConfig.MAX_PER_DESTINATION

    const val MAX_NAME = 32
    const val MAX_PLACE = 48
    const val MAX_LABEL = 24
    const val MAX_FACT = 60

    const val THUMB_DIR = "thumbs"
    const val THUMB_MEMORY_ENTRIES = 32

    const val LAUNCH_DELAY_MS = 300L

    const val SEARCH_LOG_DELAY_MS = 500L
}
