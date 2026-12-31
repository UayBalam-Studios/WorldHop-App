package com.uaybalam.worldhop.core.terrain

import com.uaybalam.worldhop.core.config.ReliefConfig
import kotlin.math.roundToInt

class GlobeHeights(
    val world: HeightField,
    val spacingDeg: Double = ReliefConfig.GLOBE_SPACING_DEG,
) {
    val smoothed: FloatArray = world.smoothed(boxSize(world, spacingDeg))

    fun at(
        lat: Double,
        lon: Double,
    ): Double = maxOf(0.0, world.sample(smoothed, lat, lon))

    fun maxWithin(
        lat: Double,
        lon: Double,
        radiusDeg: Double,
    ): Double = world.maxWithin(smoothed, lat, lon, radiusDeg + 1.0 / world.pxPerDegLat)

    companion object {
        fun boxSize(
            field: HeightField,
            spacingDeg: Double,
        ): Int = (spacingDeg * field.pxPerDegLat).roundToInt().coerceAtLeast(1) or 1
    }
}
