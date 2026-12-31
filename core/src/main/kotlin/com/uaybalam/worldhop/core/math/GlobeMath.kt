package com.uaybalam.worldhop.core.math

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

object GlobeMath {
    const val EARTH_RADIUS_KM = 6371.0088

    private const val HALF_TURN_DEG = 180.0

    fun unit(lat: Double, lon: Double): Vec3 {
        val phi = Math.toRadians(lat)
        val lambda = Math.toRadians(lon)
        return Vec3(cos(phi) * sin(lambda), sin(phi), cos(phi) * cos(lambda))
    }

    fun unit(p: LatLon): Vec3 = unit(p.lat, p.lon)

    fun latLonOf(n: Vec3): LatLon {
        val u = n.normalized()
        val lat = Math.toDegrees(asin(u.y.coerceIn(-1.0, 1.0)))
        val lon = Math.toDegrees(atan2(u.x, u.z))
        return LatLon(lat, lon)
    }

    fun orientation(focus: LatLon): Quat =
        Quat.aboutX(Math.toRadians(focus.lat)) * Quat.aboutY(-Math.toRadians(focus.lon))

    fun orientationInto(lat: Double, lon: Double, out: DoubleArray) {
        val halfPhi = Math.toRadians(lat) / 2
        val halfBeta = -Math.toRadians(lon) / 2
        val sx = sin(halfPhi)
        val cx = cos(halfPhi)
        val sy = sin(halfBeta)
        val cy = cos(halfBeta)
        out[0] = sx * cy
        out[1] = cx * sy
        out[2] = sx * sy
        out[3] = cx * cy
    }

    fun toView(focus: LatLon, n: Vec3): Vec3 = orientation(focus).rotate(n)

    fun toGlobe(focus: LatLon, u: Vec3): Vec3 = orientation(focus).conjugate().rotate(u)

    fun latLonAtView(focus: LatLon, u: Vec3): LatLon = latLonOf(toGlobe(focus, u))

    fun wrap180(lon: Double): Double {
        if (lon >= -HALF_TURN_DEG && lon <= HALF_TURN_DEG) return lon
        val wrapped = ((lon + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
        return if (wrapped == -180.0 && lon > 0) 180.0 else wrapped
    }

    fun clampFocus(focus: LatLon, latLimit: Double): LatLon =
        LatLon(focus.lat.coerceIn(-latLimit, latLimit), wrap180(focus.lon))
}
