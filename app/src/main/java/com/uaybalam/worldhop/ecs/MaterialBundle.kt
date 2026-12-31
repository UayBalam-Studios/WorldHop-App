package com.uaybalam.worldhop.ecs

import com.pico.spatial.core.ecs.resource.AssetBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MaterialBundle {
    class Attempt<T>(val value: T?, val error: Throwable?, val thread: String, val attempts: Int)

    private var bundle: AssetBundle? = null

    suspend fun <T> load(block: (AssetBundle) -> T): Attempt<T> {
        var attempts = 0
        var offMain: Result<T> = Result.failure(IllegalStateException("not tried"))
        while (attempts < LOAD_ATTEMPTS) {
            attempts++
            offMain = withContext(Dispatchers.IO) { runCatching { block(open()) } }
            if (offMain.isSuccess || offMain.exceptionOrNull() !is UnsatisfiedLinkError) break
            delay(LOAD_RETRY_MS)
        }
        offMain.getOrNull()?.let { return Attempt(it, null, THREAD_IO, attempts) }
        val onMain = runCatching { block(open()) }
        return Attempt(onMain.getOrNull(), onMain.exceptionOrNull(), THREAD_MAIN, attempts)
    }

    @Synchronized
    private fun open(): AssetBundle = bundle ?: AssetBundle.load(URI).also { bundle = it }

    companion object {
        const val URI = "asset://globe_materials.bundle"

        const val SCENE = "GlobeMaterials"

        private const val THREAD_IO = "io"
        private const val THREAD_MAIN = "main"
        private const val LOAD_ATTEMPTS = 4
        private const val LOAD_RETRY_MS = 500L
    }
}
