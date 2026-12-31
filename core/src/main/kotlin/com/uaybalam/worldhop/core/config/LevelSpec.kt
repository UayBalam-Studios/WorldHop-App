package com.uaybalam.worldhop.core.config

import com.uaybalam.worldhop.core.math.GlobeMath

data class LevelSpec(
    val level: Int,
    val radiusM: Double?,
    val volumeM: Double,
    val maxTier: Int,
    val dotRadiusM: Double,
    val maxLabelTier: Int,
    val focusLatLimitDeg: Double,
) {

    fun surfaceRadiusM(geometry: GlobeGeometry): Double = radiusM?.let { it * geometry.scale } ?: geometry.r0M

    fun volumeM(geometry: GlobeGeometry): Double = volumeM * geometry.scale

    fun boundsHalfM(geometry: GlobeGeometry): Double = volumeM(geometry) / 2 - GlobeConfig.BOUNDS_MARGIN_M * geometry.scale

    fun dotRadiusM(geometry: GlobeGeometry): Double = dotRadiusM * geometry.scale

    fun pickRadiusKm(geometry: GlobeGeometry): Double =
        geometry.pickRadiusM / surfaceRadiusM(geometry) * GlobeMath.EARTH_RADIUS_KM
}

object LevelSpecs {
    val L0 =
        LevelSpec(
            level = 0, radiusM = null, volumeM = 0.70, maxTier = 1, dotRadiusM = 0.0025, maxLabelTier = 0,
            focusLatLimitDeg = GlobeConfig.L0_LAT_LIMIT_DEG,
        )
    val L1 =
        LevelSpec(
            level = 1, radiusM = 0.33, volumeM = 0.80, maxTier = 2, dotRadiusM = 0.0030, maxLabelTier = 1,
            focusLatLimitDeg = 59.0,
        )
    val L2 =
        LevelSpec(
            level = 2, radiusM = 0.39, volumeM = 0.92, maxTier = 3, dotRadiusM = 0.0035, maxLabelTier = 2,
            focusLatLimitDeg = 69.0,
        )
    val L3 =
        LevelSpec(
            level = 3, radiusM = 0.46, volumeM = 1.06, maxTier = 3, dotRadiusM = 0.0040, maxLabelTier = 3,
            focusLatLimitDeg = 75.0,
        )

    val ALL = listOf(L0, L1, L2, L3)

    val MAX_LEVEL: Int = ALL.lastIndex

    operator fun get(level: Int): LevelSpec = ALL[level]
}
