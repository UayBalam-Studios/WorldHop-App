package com.uaybalam.worldhop.core.config

object ChupiQuotaConfig {
    const val LIMIT = 3
    const val WINDOW_MS = 24 * 60 * 60_000L

    const val CONTRACT_VERSION = 1
    const val QUOTA_PATH = "/v1/chupi/quota"
    const val ASK_PATH = "/v1/chupi/ask"

    const val HEADSET_HEADER = "X-WorldHop-Headset"

    const val HEADSET_ID_SALT = "worldhop-chupi:v1:"

    const val MAX_LIMIT = 100
    const val MIN_WINDOW_MS = 60 * 60_000L
    const val MAX_WINDOW_MS = 7 * 24 * 60 * 60_000L

    const val FRESH_MS = 60_000L

    const val TICK_MS = 30_000L

    const val CONNECT_TIMEOUT_MS = 10_000
    const val READ_TIMEOUT_MS = 15_000

    const val MAX_ERROR_CHARS = 2_048

    const val MAX_REPLY_SENT_CHARS = 8_000
}
