package com.uaybalam.worldhop.platform

import java.time.LocalDate

interface Clock {
    fun elapsedRealtimeMs(): Long

    fun uptimeMs(): Long

    fun nowEpochMs(): Long

    fun today(): LocalDate
}

object SystemClock : Clock {
    override fun elapsedRealtimeMs(): Long = android.os.SystemClock.elapsedRealtime()

    override fun uptimeMs(): Long = android.os.SystemClock.uptimeMillis()

    override fun nowEpochMs(): Long = System.currentTimeMillis()

    override fun today(): LocalDate = LocalDate.now()
}

class AppClock(private val system: Clock = SystemClock) : Clock {
    @Volatile var fixedToday: LocalDate? = null

    override fun elapsedRealtimeMs(): Long = system.elapsedRealtimeMs()

    override fun uptimeMs(): Long = system.uptimeMs()

    override fun nowEpochMs(): Long = system.nowEpochMs()

    override fun today(): LocalDate = fixedToday ?: system.today()
}
