package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.airports.Airport
import com.uaybalam.worldhop.core.config.RouteConfig
import com.uaybalam.worldhop.core.math.Geo
import com.uaybalam.worldhop.core.math.GlobeMath
import com.uaybalam.worldhop.core.math.GreatCircle
import com.uaybalam.worldhop.core.math.LatLon

data class Route(val from: Airport, val to: Airport, val km: Double, val midpoint: LatLon) {
    val flyTarget: LatLon get() = GlobeMath.clampFocus(midpoint, RouteConfig.MID_LAT_LIMIT_DEG)

    fun sameAirports(other: Route?): Boolean = other != null && from.iata == other.from.iata && to.iata == other.to.iata

    companion object {
        fun between(from: Airport?, to: Airport?): Route? {
            if (from == null || to == null || from.iata == to.iata) return null
            return Route(from, to, Geo.distanceKm(from.latLon, to.latLon), GreatCircle.midpoint(from.latLon, to.latLon))
        }
    }
}
