package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.config.GlobeConfig
import com.uaybalam.worldhop.core.math.Easing
import com.uaybalam.worldhop.core.math.GlobeMath
import com.uaybalam.worldhop.core.math.LatLon
import com.uaybalam.worldhop.core.math.Vec3
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

class OrientationAnimator(from: LatLon, val to: LatLon) {
    private val a: Vec3 = GlobeMath.unit(from)
    private val b: Vec3 = GlobeMath.unit(to)

    val angleRad: Double = acos((a dot b).coerceIn(-1.0, 1.0))
    val durationMs: Long = durationMs(angleRad)

    private val side: Vec3 = pathSide(a, b)

    fun focusAt(elapsedMs: Long): LatLon {
        val t = progress(elapsedMs)
        if (t >= 1.0) return to
        val theta = angleRad * t
        return GlobeMath.latLonOf(a * cos(theta) + side * sin(theta))
    }

    fun sampleInto(elapsedMs: Long, out: DoubleArray): Boolean {
        val t = progress(elapsedMs)
        if (t >= 1.0) {
            GlobeMath.orientationInto(to.lat, to.lon, out)
            return true
        }
        val theta = angleRad * t
        val c = cos(theta)
        val s = sin(theta)
        val x = a.x * c + side.x * s
        val y = a.y * c + side.y * s
        val z = a.z * c + side.z * s
        GlobeMath.orientationInto(Math.toDegrees(asin(y.coerceIn(-1.0, 1.0))), Math.toDegrees(atan2(x, z)), out)
        return false
    }

    private fun progress(elapsedMs: Long): Double = Easing.easeInOutCubic(elapsedMs.toDouble() / durationMs)

    companion object {
        private const val MS_PER_S = 1000.0
        private const val PARALLEL = 1e-9

        fun durationMs(angleRad: Double): Long =
            (Math.toDegrees(angleRad) / GlobeConfig.FLY_DEG_PER_S * MS_PER_S).roundToLong()
                .coerceIn(GlobeConfig.FLY_MIN_MS, GlobeConfig.FLY_MAX_MS)

        fun durationMs(from: LatLon, to: LatLon): Long =
            durationMs(acos((GlobeMath.unit(from) dot GlobeMath.unit(to)).coerceIn(-1.0, 1.0)))

        private fun pathSide(a: Vec3, b: Vec3): Vec3 {
            val axis = a cross b
            return if (axis.length() > PARALLEL) (axis.normalized() cross a).normalized() else (Vec3.UP cross a).normalized()
        }
    }
}
