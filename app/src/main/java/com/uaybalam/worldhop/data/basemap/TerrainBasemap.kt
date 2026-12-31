package com.uaybalam.worldhop.data.basemap

import android.content.res.AssetManager
import android.os.SystemClock
import com.uaybalam.worldhop.core.basemap.TerrainManifest
import com.uaybalam.worldhop.core.basemap.TileMath
import com.uaybalam.worldhop.core.terrain.GrayPng
import com.uaybalam.worldhop.core.terrain.HeightField
import com.uaybalam.worldhop.core.terrain.RampStop
import com.uaybalam.worldhop.log.GhLog
import java.io.IOException

interface TerrainSource {
    val rampStops: List<RampStop>

    fun world(): HeightField
}

class TerrainBasemap(private val assets: AssetManager, private val manifest: TerrainManifest) : TerrainSource {
    override val rampStops: List<RampStop> = manifest.rampStops

    private var worldField: HeightField? = null

    @Synchronized
    override fun world(): HeightField =
        worldField ?: run {
            val start = SystemClock.elapsedRealtime()
            val image = GrayPng.decode(read(TileMath.terrainWorldPath()))
            check(image.width == manifest.t0.width && image.height == manifest.t0.height) { "terrain/t0.png is ${image.width} x ${image.height}" }
            HeightField.world(image.pixels, image.width, image.height).also {
                worldField = it
                GhLog.evt("terrain_loaded", "ms" to SystemClock.elapsedRealtime() - start, "width" to image.width, "height" to image.height)
            }
        }

    private fun read(path: String): ByteArray = assets.open(path).use { it.readBytes() } ?: throw IOException("can't read $path")
}
