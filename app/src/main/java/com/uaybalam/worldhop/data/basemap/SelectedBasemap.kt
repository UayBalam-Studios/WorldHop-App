package com.uaybalam.worldhop.data.basemap

import android.content.res.AssetManager
import com.uaybalam.worldhop.core.basemap.BasemapManifest
import com.uaybalam.worldhop.core.basemap.SharpTexture
import com.uaybalam.worldhop.core.config.BasemapConfig
import com.uaybalam.worldhop.core.mesh.Hemisphere
import java.io.IOException

class SelectedBasemap(private val assets: AssetManager) : BasemapSource {
    private val placeholder = PlaceholderBasemap()
    private val manifest: BasemapManifest? by lazy { readManifest() }
    private val tiles: TileBasemap? by lazy { manifest?.let { TileBasemap(assets) } }

    val terrain: TerrainSource? by lazy { manifest?.readableTerrain?.let { TerrainBasemap(assets, it) } }

    val sharpImagery: SharpTexture? get() = manifest?.readableSharpImagery
    val sharpRelief: SharpTexture? get() = manifest?.readableSharpRelief

    @Volatile private var preferTiles = true

    @Volatile var prefersSharp = true
        private set

    private val current: BasemapSource get() = if (preferTiles) tiles ?: placeholder else placeholder

    override val sourceName: String get() = current.sourceName

    override fun hemisphere(hemisphere: Hemisphere) = current.hemisphere(hemisphere)

    fun use(sourceName: String): Boolean {
        when (sourceName) {
            SHARP -> {
                prefersSharp = true
                preferTiles = true
            }
            TileBasemap.SOURCE_NAME -> {
                if (tiles == null) return false
                prefersSharp = false
                preferTiles = true
            }
            placeholder.sourceName -> {
                prefersSharp = false
                preferTiles = false
            }
            else -> return false
        }
        return true
    }

    private fun readManifest(): BasemapManifest? =
        try {
            assets.open("${BasemapConfig.ASSET_DIR}/${BasemapConfig.MANIFEST_FILE}").use { BasemapManifest.parse(it.reader().readText()) }
        } catch (e: IOException) {
            null
        }

    companion object {
        const val SHARP = "sharp"
    }
}
