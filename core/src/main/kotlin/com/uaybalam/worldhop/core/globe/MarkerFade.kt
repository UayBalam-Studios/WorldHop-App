package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.config.GlobeConfig
import com.uaybalam.worldhop.core.config.GlobeGeometry
import com.uaybalam.worldhop.core.config.GlobeLayoutConfig
import com.uaybalam.worldhop.core.config.LevelSpecs
import com.uaybalam.worldhop.core.math.Quat
import com.uaybalam.worldhop.core.math.Vec3
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object MarkerFade {
    private val innerDeg = DoubleArray(LevelSpecs.ALL.size) { angleForDisc(it, GlobeConfig.FADE_INNER_DISC) }
    private val outerDeg = DoubleArray(LevelSpecs.ALL.size) { angleForDisc(it, GlobeConfig.FADE_OUTER_DISC) }

    fun innerDeg(level: Int): Double = innerDeg[level]

    fun outerDeg(level: Int): Double = outerDeg[level]

    fun cosInner(level: Int): Double = cos(Math.toRadians(innerDeg[level]))

    fun cosOuter(level: Int): Double = cos(Math.toRadians(outerDeg[level]))

    fun alpha(level: Int, c: Double): Double = smoothstep(cosOuter(level), cosInner(level), c)

    fun pickCos(level: Int): Double = (cosInner(level) + cosOuter(level)) / 2

    fun angleForDisc(
        level: Int,
        disc: Double,
        geometry: GlobeGeometry = GlobeGeometry(),
        distanceM: Double = GlobeLayoutConfig.VIEW_DISTANCE_M,
    ): Double {
        val r = LevelSpecs[level].surfaceRadiusM(geometry)
        val k = disc * r / sqrt(distanceM * distanceM - r * r)
        return Math.toDegrees(asin((k * distanceM / (r * sqrt(1 + k * k))).coerceIn(-1.0, 1.0)) - atan(k))
    }

    fun discAt(
        level: Int,
        deg: Double,
        geometry: GlobeGeometry = GlobeGeometry(),
        distanceM: Double = GlobeLayoutConfig.VIEW_DISTANCE_M,
    ): Double {
        val r = LevelSpecs[level].surfaceRadiusM(geometry)
        val theta = Math.toRadians(deg)
        val rim = r / sqrt(distanceM * distanceM - r * r)
        return r * sin(theta) / (distanceM - r * cos(theta)) / rim
    }

    fun focusDir(q: Quat): Vec3 = q.conjugate().rotate(Vec3(0.0, 0.0, 1.0))

    fun focusDirInto(q: DoubleArray, out: DoubleArray) {
        val x = q[0]
        val y = q[1]
        val z = q[2]
        val w = q[3]
        out[0] = 2 * (x * z - w * y)
        out[1] = 2 * (y * z + w * x)
        out[2] = 1 - 2 * (x * x + y * y)
    }

    fun smoothstep(low: Double, high: Double, x: Double): Double {
        val t = ((x - low) / (high - low)).coerceIn(0.0, 1.0)
        return t * t * (3 - 2 * t)
    }
}
