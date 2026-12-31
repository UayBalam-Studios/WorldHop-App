package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.config.GlobeGeometry
import com.uaybalam.worldhop.core.config.LevelSpecs
import com.uaybalam.worldhop.core.math.Easing
import kotlin.math.pow

class ZoomGeometry(private val geometry: GlobeGeometry = GlobeGeometry()) {
    data class Pose(val scale: Double)

    fun radiusM(level: Int): Double = LevelSpecs[level].surfaceRadiusM(geometry)

    fun volumeM(level: Int): Double = LevelSpecs[level].volumeM(geometry)

    fun pose(level: Int): Pose = Pose(radiusM(level) / geometry.r0M)

    fun poseAt(from: Int, to: Int, t: Double): Pose {
        val e = Easing.easeInOutCubic(t)
        return Pose(radiusM(from) * (radiusM(to) / radiusM(from)).pow(e) / geometry.r0M)
    }

    fun progressAt(t: Double): Double = Easing.easeInOutCubic(t.coerceIn(0.0, 1.0))
}
