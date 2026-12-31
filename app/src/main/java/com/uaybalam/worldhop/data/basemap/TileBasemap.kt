package com.uaybalam.worldhop.data.basemap

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.uaybalam.worldhop.core.basemap.TileMath
import com.uaybalam.worldhop.core.mesh.Hemisphere
import java.io.IOException

class TileBasemap(private val assets: AssetManager) : BasemapSource {
    override val sourceName = SOURCE_NAME

    @Synchronized
    override fun hemisphere(hemisphere: Hemisphere): Bitmap =
        assets.open(TileMath.hemispherePath(hemisphere.name.lowercase())).use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 })
        } ?: throw IOException("can't decode the ${hemisphere.name} hemisphere")

    companion object {
        const val SOURCE_NAME = "t0"
    }
}
