package com.uaybalam.worldhop.core.config

enum class SuggestMode { POPUP, INLINE }

object SearchConfig {
    const val MAX_SUGGESTIONS = 6
    const val DEBOUNCE_MS = 120L

    const val MIN_HAN_SUBSTRING = 2

    val SUGGEST_MODE = SuggestMode.POPUP
}
