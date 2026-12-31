package com.uaybalam.worldhop.core.config

object ChupiChatConfig {
    const val CHAT_ON = false

    const val DEFAULT_PROMPT_NAME = "globehop-companion"
    const val DEFAULT_PROMPT_LABEL = "prod"

    const val SONNET = "claude-sonnet-5-5"
    const val HAIKU = "claude-haiku-5-5"
    val ALLOWED_MODELS = setOf(SONNET, HAIKU)

    const val DEFAULT_MODEL = SONNET

    val THINKING_OFF = mapOf(SONNET to "between_tools", HAIKU to "disabled")

    val EFFORTS = setOf("low", "medium", "high")
    const val DEFAULT_EFFORT = "low"

    const val DEFAULT_MAX_TOKENS = 1_024
    const val MIN_MAX_TOKENS = 256
    const val MAX_MAX_TOKENS = 2_048

    const val MAX_TURNS = 30
    const val IDLE_RESET_MS = 30 * 60_000L

    const val MAX_QUESTION_CHARS = 400
    const val MAX_REPLY_CHARS = 1_000

    const val SHORT_WORDS = 6
    const val MEDIUM_WORDS = 14

    const val CJK_CHARS_PER_WORD = 2

    const val PHRASE_GAP_MS = 120L

    const val FAKE_FIRST_MS = 600L
    const val FAKE_SLOW_FIRST_MS = 20_000L
    const val FAKE_WORD_MS = 45L
}
