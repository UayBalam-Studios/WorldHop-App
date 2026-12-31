package com.uaybalam.worldhop.core.config

object ItineraryConfig {
    const val MIN_PLAN_DAYS = 1
    const val MAX_PLAN_DAYS = 14
    const val DEFAULT_ONE_WAY_DAYS = 3

    const val EARLY_MORNING_FROM_HOUR = 0
    const val MORNING_FROM_HOUR = 8
    const val LATE_MORNING_FROM_HOUR = 10
    const val MIDDAY_FROM_HOUR = 12
    const val AFTERNOON_FROM_HOUR = 14
    const val EVENING_FROM_HOUR = 18
    const val NIGHT_FROM_HOUR = 21

    const val MAX_STOPS_PER_DAY = 5

    const val MAX_TITLE = 60
    const val MAX_NOTE = 40

    const val EDIT_UNDO_WINDOW_MS = 6_000L

    const val PLACES_WAIT_MS = 45_000L

    const val PROMPTLAYER_PROVIDER = "anthropic"

    const val PLAN_PROMPT_VERSION = 4

    const val CLAUDE_MESSAGES_URL = "https://api.anthropic.com/v1/messages"
    const val ANTHROPIC_VERSION = "2026-10-21"

    const val ANTHROPIC_BETA = "server-side-fallback-2026-07-01"
    const val FALLBACKS = "default"

    const val DEFAULT_MODEL = "claude-sonnet-5-5"
    const val DEFAULT_EFFORT = "medium"
    const val DEFAULT_MAX_TOKENS = 32_000

    const val MIN_MAX_TOKENS = 8_000
    const val MAX_MAX_TOKENS = 64_000

    val ALLOWED_MODELS = setOf("claude-opus-5-5", "claude-opus-5", "claude-sonnet-5-5", "claude-fable-5-1")
    val EFFORTS = setOf("low", "medium", "high", "xhigh", "max")

    const val CONNECT_TIMEOUT_MS = 10_000
    const val READ_TIMEOUT_MS = 120_000

    const val MAX_RETRIES = 1
    const val RETRY_DELAY_MS = 2_000L

    const val ITINERARY_DIR = "itineraries"
}
