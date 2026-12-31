package com.uaybalam.worldhop.core.config

object FareConfig {
    const val ENDPOINT = "https://serpapi.com/search.json"
    const val ENGINE = "google_flights"

    const val FALLBACK_CURRENCY = "USD"
    const val FALLBACK_LANGUAGE = "en"

    const val CONNECT_TIMEOUT_MS = 10_000
    const val READ_TIMEOUT_MS = 30_000

    const val CACHE_TTL_MS = 3_600_000L
    const val CACHE_MAX_ENTRIES = 16

    const val MAX_OPTIONS = 8

    const val LOGO_URL_PREFIX = "https://www.gstatic.com/flights/airline_logos/"
    const val LOGO_MAX_BYTES = 65_536

    const val LOGO_MEMORY_ENTRIES = 32
    const val LOGO_DIR = "airline_logos"
}
