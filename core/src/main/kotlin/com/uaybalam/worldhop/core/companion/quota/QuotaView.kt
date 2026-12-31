package com.uaybalam.worldhop.core.companion.quota

import com.uaybalam.worldhop.core.config.ChupiQuotaConfig

enum class QuotaTrouble(val code: String) {
    OFFLINE("offline"),
    TIMEOUT("timeout"),

    HTTP("http"),

    PARSE("parse"),

    NO_ID("no_id"),
    ;

    val offline: Boolean get() = this == OFFLINE || this == TIMEOUT
}

data class QuotaState(
    val gate: Boolean,
    val answer: QuotaAnswer? = null,
    val answeredAtMs: Long = 0L,
    val trouble: QuotaTrouble? = null,
    val checking: Boolean = false,
) {
    fun checking(): QuotaState = copy(checking = true)

    fun answered(a: QuotaAnswer, atMs: Long): QuotaState = copy(answer = a, answeredAtMs = atMs, trouble = null, checking = false)

    fun failed(t: QuotaTrouble): QuotaState = copy(answer = null, trouble = t, checking = false)

    fun needsCheck(nowMs: Long): Boolean {
        if (!gate || checking) return false
        val a = answer ?: return trouble == null
        return stale(a, nowMs)
    }

    fun gateNowMs(nowMs: Long): Long? = answer?.let { it.serverNowMs + ageMs(nowMs) }

    internal fun ageMs(nowMs: Long): Long = (nowMs - answeredAtMs).coerceAtLeast(0L)

    internal fun waitLeftMs(a: QuotaAnswer, nowMs: Long): Long? = a.waitMs?.let { (it - ageMs(nowMs)).coerceAtLeast(0L) }

    internal fun freed(a: QuotaAnswer, nowMs: Long): Boolean = a.left == 0 && waitLeftMs(a, nowMs) == 0L

    internal fun stale(a: QuotaAnswer, nowMs: Long): Boolean = ageMs(nowMs) > ChupiQuotaConfig.FRESH_MS || freed(a, nowMs)
}

enum class QuotaLine(val code: String) {
    OPENS_SOON("opens_soon"),
    CHECKING("checking"),
    OFFLINE("offline"),
    TROUBLE("trouble"),

    LEFT("left"),

    USED_UP("used_up"),

    PAUSED("paused"),
}

data class QuotaView(
    val line: QuotaLine,
    val limit: Int,
    val left: Int?,
    val waitMs: Long?,
    val canAsk: Boolean,
    val canRetry: Boolean,
) {
    companion object {
        val NONE = QuotaView(QuotaLine.OPENS_SOON, ChupiQuotaConfig.LIMIT, left = null, waitMs = null, canAsk = false, canRetry = false)

        fun of(state: QuotaState, nowMs: Long): QuotaView {
            if (!state.gate) return NONE
            val a = state.answer
            if (a == null) {
                val t = state.trouble
                return when {
                    state.checking || t == null -> NONE.copy(line = QuotaLine.CHECKING)
                    t.offline -> NONE.copy(line = QuotaLine.OFFLINE, canRetry = true)
                    else -> NONE.copy(line = QuotaLine.TROUBLE, canRetry = true)
                }
            }
            val wait = state.waitLeftMs(a, nowMs)
            val freed = state.freed(a, nowMs)
            val line =
                when {
                    a.paused -> QuotaLine.PAUSED
                    !a.open -> QuotaLine.OPENS_SOON
                    freed -> QuotaLine.CHECKING
                    a.left == 0 -> QuotaLine.USED_UP
                    else -> QuotaLine.LEFT
                }
            val canAsk = line == QuotaLine.LEFT && !state.checking && !state.stale(a, nowMs)
            return QuotaView(line, a.limit, a.left, wait, canAsk, canRetry = false)
        }
    }
}

data class WaitParts(val hours: Int, val minutes: Int) {
    companion object {
        fun of(ms: Long): WaitParts {
            val totalMinutes = ((ms.coerceAtLeast(0L) + MINUTE_MS - 1) / MINUTE_MS).toInt()
            return WaitParts(totalMinutes / MINUTES_PER_HOUR, totalMinutes % MINUTES_PER_HOUR)
        }

        private const val MINUTE_MS = 60_000L
        private const val MINUTES_PER_HOUR = 60
    }
}
