package com.uaybalam.worldhop.core.trip

import com.uaybalam.worldhop.core.config.TripConfig

enum class SearchDecision { START, IGNORE, BLOCKED }

class SearchThrottle(private val repeatMs: Long = TripConfig.SEARCH_REPEAT_MS) {
    private var lastStartedMs: Long? = null

    fun decide(nowMs: Long, ready: Boolean): SearchDecision {
        if (!ready) return SearchDecision.BLOCKED
        val last = lastStartedMs
        if (last != null && nowMs - last < repeatMs) return SearchDecision.IGNORE
        lastStartedMs = nowMs
        return SearchDecision.START
    }
}
