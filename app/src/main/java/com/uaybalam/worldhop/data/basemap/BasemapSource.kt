package com.uaybalam.worldhop.data.basemap

import android.graphics.Bitmap
import com.uaybalam.worldhop.core.mesh.Hemisphere

interface BasemapSource {
    val sourceName: String

    fun hemisphere(hemisphere: Hemisphere): Bitmap
}
