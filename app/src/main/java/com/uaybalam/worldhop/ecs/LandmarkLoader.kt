package com.uaybalam.worldhop.ecs

import android.os.SystemClock
import com.pico.spatial.core.ecs.Entity
import com.uaybalam.worldhop.log.GhLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

object LandmarkLoader {
    suspend fun load(uri: String, iata: String, id: String): Entity? {
        val start = SystemClock.elapsedRealtime()
        val offMain = withContext(Dispatchers.IO + NonCancellable) { runCatching { Entity.load(uri) } }
        val loaded = offMain.getOrNull() ?: withContext(NonCancellable) { runCatching { Entity.loadSuspend(uri) }.getOrNull() }
        if (loaded == null) {
            GhLog.evt("landmark_load_failed", "iata" to iata, "id" to id, "reason" to offMain.exceptionOrNull()?.javaClass?.simpleName)
            return null
        }
        GhLog.evt(
            "landmark_loaded",
            "iata" to iata,
            "id" to id,
            "ms" to SystemClock.elapsedRealtime() - start,
            "thread" to if (offMain.isSuccess) "io" else "main",
        )
        return loaded
    }
}
