package com.uaybalam.worldhop.core.math

import com.uaybalam.worldhop.core.config.RouteConfig
import kotlin.math.acos
import kotlin.math.sin

object GreatCircle {
    fun direction(a: Vec3, b: Vec3, t: Double): Vec3 {
        if (Math.toDegrees(angle(a, b)) <= RouteConfig.ANTIPODAL_DEG) return slerp(a, b, t)
        val via = detour(a, b)
        return if (t <= HALF) slerp(a, via, t / HALF) else slerp(via, b, (t - HALF) / HALF)
    }

    fun midpoint(a: LatLon, b: LatLon): LatLon = GlobeMath.latLonOf(direction(GlobeMath.unit(a), GlobeMath.unit(b), HALF))

    private fun angle(a: Vec3, b: Vec3): Double = acos((a dot b).coerceIn(-1.0, 1.0))

    private fun slerp(a: Vec3, b: Vec3, t: Double): Vec3 {
        val omega = angle(a, b)
        val s = sin(omega)
        if (s < EPSILON) return (a * (1 - t) + b * t).normalized()
        return (a * (sin((1 - t) * omega) / s) + b * (sin(t * omega) / s)).normalized()
    }

    private fun detour(a: Vec3, b: Vec3): Vec3 {
        val cross = a cross Vec3.UP
        val via = (if (cross.length() < EPSILON) a cross Vec3(1.0, 0.0, 0.0) else cross).normalized()
        return if ((via dot b) < 0) via * -1.0 else via
    }

    private const val HALF = 0.5
    private const val EPSILON = 1e-9
}
