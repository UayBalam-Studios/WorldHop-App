package com.uaybalam.worldhop.core.companion.quota

object QuotaWindowRule {
    fun kept(times: List<Long>, nowMs: Long, windowMs: Long): List<Long> = times.filter { it > nowMs - windowMs }.sorted()

    fun answer(times: List<Long>, nowMs: Long, limit: Int, windowMs: Long, open: Boolean = true, paused: Boolean = false): QuotaAnswer {
        val k = kept(times, nowMs, windowMs)
        val used = k.size
        val left = maxOf(0, limit - used)
        val next =
            if (used == 0) {
                null
            } else {
                val oldest = if (left > 0) k[0] else k[used - limit]
                (oldest + windowMs).coerceIn(nowMs + 1, nowMs + windowMs)
            }
        return QuotaAnswer(open, limit, windowMs, used, left, nowMs, next, paused)
    }

    fun take(times: List<Long>, atMs: Long, limit: Int, windowMs: Long): List<Long>? {
        val k = kept(times, atMs, windowMs)
        return if (k.size >= limit) null else k + atMs
    }

    fun giveBack(times: List<Long>, atMs: Long): List<Long> {
        val i = times.indexOf(atMs)
        return if (i < 0) times else times.filterIndexed { j, _ -> j != i }
    }
}
