package com.uaybalam.worldhop.debug

import com.uaybalam.worldhop.core.companion.quota.QuotaTrouble
import com.uaybalam.worldhop.core.companion.quota.QuotaWindowRule
import com.uaybalam.worldhop.core.config.ChupiQuotaConfig
import com.uaybalam.worldhop.data.companion.ChupiGate
import com.uaybalam.worldhop.data.companion.GateReply
import com.uaybalam.worldhop.data.companion.QuestionCounter
import com.uaybalam.worldhop.platform.Clock
import kotlinx.coroutines.delay

class FakeChupiGate(private val clock: Clock) : ChupiGate, QuestionCounter {
    override val name = "fake"

    @Volatile var open = true

    @Volatile var paused = false

    @Volatile var fail: QuotaTrouble? = null

    private val times = mutableListOf<Long>()

    private fun now(): Long = EPOCH_MS + clock.elapsedRealtimeMs()

    override suspend fun quota(): GateReply {
        delay(ANSWER_MS)
        fail?.let { return GateReply.Failed(it, DETAIL) }
        val now = now()
        val counted = synchronized(times) { times.toList() }
        return GateReply.Quota(QuotaWindowRule.answer(counted, now, LIMIT, WINDOW_MS, open, paused))
    }

    override suspend fun take(atMs: Long): Boolean =
        synchronized(times) {
            val next = QuotaWindowRule.take(times.toList(), atMs, LIMIT, WINDOW_MS) ?: return@synchronized false
            times.clear()
            times.addAll(next)
            true
        }

    override suspend fun giveBack(atMs: Long) {
        synchronized(times) {
            val next = QuotaWindowRule.giveBack(times.toList(), atMs)
            times.clear()
            times.addAll(next)
        }
    }

    fun setUsed(n: Int, waitMin: Long?) {
        synchronized(times) {
            times.clear()
            val now = now()
            for (i in 0 until n.coerceIn(0, LIMIT)) {
                val wait = if (i == 0 && waitMin != null) waitMin.coerceIn(1, WINDOW_MS / MINUTE_MS) * MINUTE_MS else WINDOW_MS
                times.add(now - WINDOW_MS + wait - (n - 1 - i).coerceAtLeast(0))
            }
            times.sort()
        }
    }

    private companion object {
        const val LIMIT = ChupiQuotaConfig.LIMIT
        const val WINDOW_MS = ChupiQuotaConfig.WINDOW_MS
        const val MINUTE_MS = 60_000L

        const val EPOCH_MS = 1_795_651_200_000L
        const val ANSWER_MS = 250L
        const val DETAIL = "debug"
    }
}
