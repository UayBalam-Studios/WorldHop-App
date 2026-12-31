package com.uaybalam.worldhop.ecs

import android.os.SystemClock
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.ui.foundation.dsl.registerSystem
import com.pico.spatial.ui.foundation.dsl.unregisterSystem

class FrameDriver : System() {
    override fun update(context: SceneUpdateContext) {
        ticker?.tick(SystemClock.uptimeMillis())
    }

    fun interface Ticker {
        fun tick(nowMs: Long)
    }

    companion object {
        private var users = 0

        var ticker: Ticker? = null

        fun acquire() {
            if (users++ == 0) registerSystem<FrameDriver>()
        }

        fun release() {
            if (users > 0 && --users == 0) unregisterSystem<FrameDriver>()
        }
    }
}
