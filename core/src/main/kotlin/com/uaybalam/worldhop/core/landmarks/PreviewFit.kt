package com.uaybalam.worldhop.core.landmarks

import com.uaybalam.worldhop.core.config.PreviewConfig
import kotlin.math.hypot
import kotlin.math.min

data class ModelBox(val minX: Double, val minY: Double, val minZ: Double, val maxX: Double, val maxY: Double, val maxZ: Double)

data class PreviewFit(
    val scale: Double,
    val offsetX: Double,
    val offsetY: Double,
    val offsetZ: Double,
    val height: Double,
    val radius: Double,
) {
    companion object {
        fun of(box: ModelBox, fitRadius: Double = PreviewConfig.FIT_RADIUS_M, fitHeight: Double = PreviewConfig.FIT_HEIGHT_M): PreviewFit? {
            val height = box.maxY - box.minY
            val reach = hypot((box.maxX - box.minX) / 2, (box.maxZ - box.minZ) / 2)
            val scale =
                when {
                    !height.isFinite() || !reach.isFinite() -> return null
                    height > 0 && reach > 0 -> min(fitRadius / reach, fitHeight / height)
                    height > 0 -> fitHeight / height
                    reach > 0 -> fitRadius / reach
                    else -> return null
                }
            val centerX = (box.minX + box.maxX) / 2
            val centerZ = (box.minZ + box.maxZ) / 2
            return PreviewFit(scale, -centerX * scale, -box.minY * scale, -centerZ * scale, height * scale, reach * scale)
        }
    }
}
