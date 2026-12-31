package com.uaybalam.worldhop.data.landmarks

import com.uaybalam.worldhop.core.config.LandmarkConfig
import com.uaybalam.worldhop.core.config.ShelfConfig
import com.uaybalam.worldhop.core.l10n.OverlayFile
import com.uaybalam.worldhop.core.l10n.Overlays
import com.uaybalam.worldhop.core.l10n.UiLanguage
import com.uaybalam.worldhop.core.landmarks.LandmarkCatalog
import com.uaybalam.worldhop.core.landmarks.LandmarkCodec
import com.uaybalam.worldhop.core.landmarks.LandmarkManifest
import com.uaybalam.worldhop.core.landmarks.ShelfCatalog
import com.uaybalam.worldhop.core.landmarks.ShelfCodec
import com.uaybalam.worldhop.core.landmarks.ShelfManifest
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.platform.Clock
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun interface LandmarkSource {
    fun open(path: String): InputStream
}

class AssetLandmarkRepository(
    private val source: LandmarkSource,
    scope: CoroutineScope,
    private val clock: Clock,
    private val language: UiLanguage = UiLanguage.EN,
) {
    private val _catalog = MutableStateFlow<LandmarkCatalog?>(null)
    val catalog: StateFlow<LandmarkCatalog?> = _catalog.asStateFlow()

    private val _shelf = MutableStateFlow<ShelfCatalog?>(null)

    val shelf: StateFlow<ShelfCatalog?> = _shelf.asStateFlow()

    private val _loaded = MutableStateFlow(false)

    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    init {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { load() }
            _catalog.value = loaded?.first
            _shelf.value = loaded?.second
            _loaded.value = true
        }
    }

    fun modelUri(model: String): String = ASSET_SCHEME + LandmarkConfig.ASSET_DIR + "/" + model

    private fun load(): Pair<LandmarkCatalog, ShelfCatalog?>? {
        val start = clock.elapsedRealtimeMs()
        val text =
            read(LandmarkConfig.MANIFEST_FILE) ?: run {
                GhLog.evt("landmarks_failed", "reason" to "missing")
                return null
            }
        return when (val manifest = LandmarkCodec.decode(text)) {
            is LandmarkManifest.Invalid -> {
                GhLog.evt("landmarks_failed", "reason" to manifest.errors.first(), "errors" to manifest.errors.size)
                null
            }
            is LandmarkManifest.Ok -> {
                val catalog = manifest.catalog
                val shelf = loadShelf(catalog)
                GhLog.evt(
                    "landmarks_loaded",
                    "destinations" to catalog.destinations.size,
                    "landmarks" to catalog.landmarkCount,
                    "cities" to (shelf?.cities?.size ?: 0),
                    "ms" to clock.elapsedRealtimeMs() - start,
                )
                catalog to shelf
            }
        }
    }

    private fun loadShelf(catalog: LandmarkCatalog): ShelfCatalog? {
        val text =
            read(ShelfConfig.FILE) ?: run {
                GhLog.evt("shelf_failed", "reason" to "missing", "errors" to 1)
                return null
            }
        return when (val shelf = ShelfCodec.decode(text, catalog)) {
            is ShelfManifest.Invalid -> {
                GhLog.evt("shelf_failed", "reason" to shelf.errors.first(), "errors" to shelf.errors.size)
                null
            }
            is ShelfManifest.Ok -> if (language.cjk) inChinese(shelf.catalog) else shelf.catalog
        }
    }

    private fun inChinese(catalog: ShelfCatalog): ShelfCatalog {
        val start = clock.elapsedRealtimeMs()
        val text =
            read(ShelfConfig.ZH_FILE) ?: run {
                GhLog.evt("l10n_failed", "file" to ShelfConfig.ZH_FILE, "reason" to "missing")
                return catalog
            }
        return when (val overlay = Overlays.decodeShelf(text)) {
            is OverlayFile.Invalid -> {
                GhLog.evt("l10n_failed", "file" to ShelfConfig.ZH_FILE, "reason" to overlay.errors.first(), "errors" to overlay.errors.size)
                catalog
            }
            is OverlayFile.Ok -> {
                val (applied, report) = Overlays.applyShelf(catalog, overlay.value)
                GhLog.evt(
                    "l10n_loaded",
                    "file" to ShelfConfig.ZH_FILE,
                    "entries" to report.applied,
                    "missing" to report.missing.size,
                    "stale" to report.stale.size,
                    "ms" to clock.elapsedRealtimeMs() - start,
                )
                applied
            }
        }
    }

    private fun read(file: String): String? =
        try {
            source.open(LandmarkConfig.ASSET_DIR + "/" + file).bufferedReader().use { it.readText() }
        } catch (e: IOException) {
            null
        }

    private companion object {
        const val ASSET_SCHEME = "asset://"
    }
}
