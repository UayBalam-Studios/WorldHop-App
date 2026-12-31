package com.uaybalam.worldhop.ecs

import android.os.SystemClock
import com.pico.spatial.core.ecs.Entity
import com.uaybalam.worldhop.log.GhLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PlaneLoader {
    private const val URI = "asset://models/narrowbody_airliner.glb"

    suspend fun load(): Entity? {
        val start = SystemClock.elapsedRealtime()
        val offMain = withContext(Dispatchers.IO) { runCatching { Entity.load(URI) } }
        val loaded = offMain.getOrNull() ?: runCatching { Entity.loadSuspend(URI) }.getOrNull()
        if (loaded == null) {
            GhLog.evt("plane_load_failed", "reason" to offMain.exceptionOrNull()?.javaClass?.simpleName)
            return null
        }
        GhLog.evt("plane_loaded", "ms" to SystemClock.elapsedRealtime() - start, "thread" to if (offMain.isSuccess) "io" else "main")
        return loaded
    }
}
