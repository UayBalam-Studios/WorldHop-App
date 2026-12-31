package com.uaybalam.worldhop.core.basemap

import com.uaybalam.worldhop.core.config.BasemapConfig

object TileMath {
    fun terrainWorldPath(): String = "${BasemapConfig.ASSET_DIR}/terrain/t0.png"

    fun hemispherePath(name: String): String = "${BasemapConfig.ASSET_DIR}/${BasemapManifest.HEMISPHERES}/$name.jpg"

    fun sharpPath(file: String): String = "${BasemapConfig.ASSET_DIR}/$file"
}
