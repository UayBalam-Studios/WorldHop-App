package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.airports.Airport
import com.uaybalam.worldhop.core.airports.AirportIndex
import com.uaybalam.worldhop.core.config.GlobeGeometry
import com.uaybalam.worldhop.core.config.GlobeLayoutConfig
import com.uaybalam.worldhop.core.config.LevelSpecs
import com.uaybalam.worldhop.core.math.GlobeMath
import com.uaybalam.worldhop.core.math.LatLon
import com.uaybalam.worldhop.core.math.Vec3
import kotlin.math.sin
import kotlin.math.sqrt

class GlobePicker(private val index: AirportIndex, private val geometry: GlobeGeometry = GlobeGeometry()) {
    var lift: ((LatLon, Int) -> Double)? = null
        set(value) {
            field = value
            lifts.clear()
        }

    private val lifts = HashMap<Long, Double>()

    fun latLonAt(hit: Vec3, focus: LatLon): LatLon = GlobeMath.latLonAtView(focus, hit - center)

    fun surfacePoint(latLon: LatLon, focus: LatLon, level: Int = 0): Vec3? {
        val u = GlobeMath.toView(focus, GlobeMath.unit(latLon))
        if (!VisibleSet.pickable(level, u)) return null
        val r = LevelSpecs[level].surfaceRadiusM(geometry)
        val up = lift?.invoke(latLon, level) ?: 0.0
        val seen = if (up > 0.0) apparent(u, r, up) else u * r
        return seen?.let { center + it }
    }

    fun candidates(hit: LatLon, focus: LatLon, level: Int = 0): List<Airport> {
        val spec = LevelSpecs[level]
        val r = spec.surfaceRadiusM(geometry)
        val radius = geometry.pickRadiusM / r
        val maxChord = 2 * sin(radius / 2)
        val raise = lift
        val window = if (raise == null) maxChord else 2 * sin((radius + PARALLAX_WINDOW_RAD) / 2)
        val h = GlobeMath.unit(hit)
        val orientation = GlobeMath.orientation(focus)
        val hView = orientation.rotate(h)
        val units = index.units
        val found = ArrayList<Pair<Airport, Double>>()
        for ((i, airport) in index.airports.withIndex()) {
            if (!VisibleSet.shows(level, airport.tier)) continue
            val n = Vec3(units[AXES * i].toDouble(), units[AXES * i + 1].toDouble(), units[AXES * i + 2].toDouble())
            val chord = (n - h).length()
            if (chord > window || !VisibleSet.pickable(level, orientation, n)) continue
            if (raise == null) {
                found += airport to chord
                continue
            }
            val up = lifts.getOrPut(i.toLong() * LEVEL_KEYS + level) { raise(airport.latLon, level) }
            val seen = apparent(orientation.rotate(n), r, up) ?: continue
            val apparentChord = (seen * (1.0 / r) - hView).length()
            if (apparentChord <= maxChord) found += airport to apparentChord
        }
        return found.sortedWith(compareBy({ it.second }, { it.first.tier.number })).map { it.first }
    }

    private fun apparent(u: Vec3, r: Double, up: Double): Vec3? {
        if (up <= 0.0) return u * r
        val dir = (u * (r + up) - eye).normalized()
        val b = eye dot dir
        val disc = b * b - ((eye dot eye) - r * r)
        if (disc < 0.0) return null
        return eye + dir * (-b - sqrt(disc))
    }

    private val center = Vec3(0.0, geometry.contentCenterYM, 0.0)

    private val eye = Vec3(0.0, -geometry.contentCenterYM, GlobeLayoutConfig.VIEW_DISTANCE_M)

    private companion object {
        const val AXES = 3
        const val LEVEL_KEYS = 8L

        const val PARALLAX_WINDOW_RAD = 0.436
    }
}
