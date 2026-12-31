package com.uaybalam.worldhop.data.landmarks

import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import com.uaybalam.worldhop.core.config.LandmarkConfig
import com.uaybalam.worldhop.core.config.ShelfConfig
import com.uaybalam.worldhop.core.landmarks.thumbFor
import com.uaybalam.worldhop.data.destination.PhotoCache
import com.uaybalam.worldhop.data.destination.PhotoLoader
import com.uaybalam.worldhop.log.GhLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class LandmarkThumbnails(private val source: LandmarkSource) : PhotoLoader {
    private val memory = LruCache<String, ImageBitmap>(ShelfConfig.THUMB_MEMORY_ENTRIES)
    private val refused = HashSet<String>()

    override fun cached(url: String): ImageBitmap? = memory.get(url)

    override suspend fun load(url: String): ImageBitmap? {
        memory.get(url)?.let { return it }
        if (!url.startsWith(PREFIX) || synchronized(refused) { url in refused }) return null
        val path = url.removePrefix(SCHEME)
        val (bitmap, reason) =
            withContext(Dispatchers.IO) {
                try {
                    val decoded = source.open(path).use { PhotoCache.decode(it.readBytes()) }
                    decoded to if (decoded == null) REASON_DECODE else null
                } catch (e: IOException) {
                    null to REASON_MISSING
                }
            }
        if (bitmap == null) {
            synchronized(refused) { refused += url }
            GhLog.evt("thumb_failed", "model" to path.substringAfterLast('/'), "reason" to reason)
            return null
        }
        memory.put(url, bitmap)
        return bitmap
    }

    companion object {
        private const val SCHEME = "asset://"
        private const val PREFIX = SCHEME + LandmarkConfig.ASSET_DIR + "/" + ShelfConfig.THUMB_DIR + "/"
        private const val REASON_MISSING = "missing"
        private const val REASON_DECODE = "decode"

        fun urlFor(model: String): String = SCHEME + LandmarkConfig.ASSET_DIR + "/" + thumbFor(model)
    }
}
