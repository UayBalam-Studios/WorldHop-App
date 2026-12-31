package com.uaybalam.worldhop.ecs

import android.content.res.AssetManager
import android.os.SystemClock
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.resource.TextureColorSpace
import com.pico.spatial.core.ecs.resource.TextureCreateOption
import com.pico.spatial.core.ecs.resource.TextureEncoding
import com.pico.spatial.core.ecs.resource.TextureMipmapMode
import com.pico.spatial.core.ecs.resource.TextureResource
import com.uaybalam.worldhop.core.basemap.SharpTexture
import com.uaybalam.worldhop.core.basemap.TileMath
import com.uaybalam.worldhop.core.config.BasemapConfig
import com.uaybalam.worldhop.log.GhLog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class SharpTextures(
    private val assets: AssetManager,
    private val entries: () -> Pair<SharpTexture?, SharpTexture?>,
) {
    class Loaded(val imagery: TextureResource?, val relief: TextureResource?) {
        companion object {
            val NONE = Loaded(null, null)
        }
    }

    private val imagery = CompletableDeferred<TextureResource?>()
    private val relief = CompletableDeferred<TextureResource?>()
    private var started = false

    fun start(scope: CoroutineScope) {
        if (started) return
        started = true
        scope.launch {
            val (imageryEntry, reliefEntry) = withContext(Dispatchers.IO) { entries() }
            launch { imagery.complete(load(IMAGERY, imageryEntry, data = false)) }
            launch { relief.complete(load(RELIEF, reliefEntry, data = true)) }
        }
    }

    suspend fun await(timeoutMs: Long): Loaded {
        withTimeoutOrNull(timeoutMs) {
            imagery.await()
            relief.await()
        }
        return Loaded(imagery.doneOrNull(), relief.doneOrNull())
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun CompletableDeferred<TextureResource?>.doneOrNull(): TextureResource? = if (isCompleted) getCompleted() else null

    private suspend fun load(
        name: String,
        entry: SharpTexture?,
        data: Boolean,
    ): TextureResource? {
        if (entry == null) return failed(name, REASON_MANIFEST, null, 0)
        val path = TileMath.sharpPath(entry.file)
        val present = withContext(Dispatchers.IO) { runCatching { assets.list(path.substringBeforeLast('/'))?.contains(path.substringAfterLast('/')) == true }.getOrDefault(false) }
        if (!present) return failed(name, REASON_ABSENT, null, 0)
        val option =
            TextureCreateOption().apply {
                colorSpace =
                    when {
                        data -> TextureColorSpace.RAW
                        entry.gamut == BasemapConfig.SHARP_IMAGERY_GAMUT -> TextureColorSpace.DISPLAY_P3
                        else -> TextureColorSpace.SRGB
                    }
                textureEncoding = if (data) TextureEncoding.LINEAR else TextureEncoding.SRGB
                mipmapMode = TextureMipmapMode.NONE
            }
        val start = SystemClock.elapsedRealtime()
        var attempts = 0
        while (true) {
            attempts++
            val result = withContext(Dispatchers.IO) { runCatching { TextureResource.load(path, LoadType.FROM_ASSETS, option) } }
            val texture = result.getOrNull()
            if (texture != null) {
                texture.toGlobal()
                GhLog.evt(
                    "sharp_texture_loaded",
                    "name" to name,
                    "ms" to SystemClock.elapsedRealtime() - start,
                    "bytes" to entry.bytes,
                    "thread" to THREAD_IO,
                    "attempts" to attempts,
                )
                return texture
            }
            val error = result.exceptionOrNull()
            if (error !is UnsatisfiedLinkError || attempts >= BasemapConfig.SHARP_LOAD_ATTEMPTS) {
                return failed(name, error?.javaClass?.simpleName ?: REASON_NULL, error?.message, attempts)
            }
            delay(BasemapConfig.SHARP_RETRY_MS)
        }
    }

    private fun failed(
        name: String,
        reason: String,
        detail: String?,
        attempts: Int,
    ): TextureResource? {
        GhLog.evt("sharp_texture_failed", "name" to name, "reason" to reason, "detail" to detail?.take(DETAIL_CHARS), "attempts" to attempts)
        return null
    }

    companion object {
        const val IMAGERY = "imagery"
        const val RELIEF = "relief"
        private const val THREAD_IO = "io"
        private const val REASON_MANIFEST = "manifest"
        private const val REASON_ABSENT = "absent"
        private const val REASON_NULL = "null"
        private const val DETAIL_CHARS = 120
    }
}
