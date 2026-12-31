package com.uaybalam.worldhop.core.mesh

import com.uaybalam.worldhop.core.airports.AirportIndex
import com.uaybalam.worldhop.core.config.GlobeConfig
import com.uaybalam.worldhop.core.config.GlobeGeometry
import com.uaybalam.worldhop.core.config.LabelConfig
import com.uaybalam.worldhop.core.config.LevelSpecs
import com.uaybalam.worldhop.core.config.RouteConfig
import com.uaybalam.worldhop.core.math.GlobeMath
import com.uaybalam.worldhop.core.math.LatLon
import com.uaybalam.worldhop.core.math.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

enum class LabelKind { FROM, TO, ROUTE, IATA, RING }

data class LabelRequest(val key: String, val kind: LabelKind, val widthEm: Double, val at: LatLon, val tier: Int = 0)

data class PlacedLabel(
    val request: LabelRequest,
    val center: Vec3,
    val right: Vec3,
    val up: Vec3,
    val widthM: Double,
    val heightM: Double,
)

data class RouteLabel(val request: LabelRequest, val apexM: Double, val price: LabelRequest? = null)

data class LabelPlan(val labels: List<PlacedLabel>, val dropped: Int) {
    val iataCount: Int get() = labels.count { it.request.kind == LabelKind.IATA }
}

object LabelPlanner {
    fun quadHeight(geometry: GlobeGeometry, labelScale: Double): Double =
        LabelConfig.QUAD_HEIGHT_EM * LabelConfig.LABEL_TEXT_M * labelScale * geometry.scale

    fun quadWidth(widthEm: Double, geometry: GlobeGeometry, labelScale: Double): Double =
        (widthEm + LabelConfig.QUAD_PAD_EM) * LabelConfig.LABEL_TEXT_M * labelScale * geometry.scale

    fun planTrip(
        level: Int,
        from: LabelRequest?,
        to: LabelRequest?,
        geometry: GlobeGeometry = GlobeGeometry(),
        labelScale: Double = 1.0,
        route: RouteLabel? = null,
        ring: LabelRequest? = null,
    ): List<PlacedLabel> {
        val radius = LevelSpecs[level].surfaceRadiusM(geometry)
        val pins = pinLabels(from, to, radius, geometry, labelScale)
        val gap = LabelConfig.LABEL_GAP_M * geometry.scale
        val placed = if (route == null) pins else pins + clearOfPins(routeLabels(route, radius, geometry, labelScale), pins, gap)
        return if (ring == null) placed else placed + movedClear(ringLabel(ring, level, radius, geometry, labelScale), placed, gap)
    }

    fun planL0(
        from: LabelRequest?,
        to: LabelRequest?,
        geometry: GlobeGeometry = GlobeGeometry(),
        labelScale: Double = 1.0,
        route: RouteLabel? = null,
        ring: LabelRequest? = null,
    ): List<PlacedLabel> = planTrip(0, from, to, geometry, labelScale, route, ring)

    fun planGlobe(
        level: Int,
        iata: List<LabelRequest>,
        trip: List<PlacedLabel> = emptyList(),
        pins: List<LabelRequest> = emptyList(),
        ring: LabelRequest? = null,
        geometry: GlobeGeometry = GlobeGeometry(),
        labelScale: Double = 1.0,
    ): LabelPlan {
        val radius = LevelSpecs[level].surfaceRadiusM(geometry)
        val gap = LabelConfig.LABEL_GAP_M * geometry.scale
        val height = quadHeight(geometry, labelScale)
        val lift = radius + LabelConfig.LABEL_LIFT_M * geometry.scale
        val offset = LabelConfig.LABEL_OFFSET_M * geometry.scale
        val candidates =
            iata.map { request ->
                val (right, up) = tangentBasis(request.at)
                val width = quadWidth(request.widthEm, geometry, labelScale)
                PlacedLabel(request, GlobeMath.unit(request.at) * lift + right * (offset + width / 2), right, up, width, height)
            }
        val obstacles = trip + pins.map { pinHead(it, radius, geometry) } + listOfNotNull(ring?.let { ringSquare(it, level, radius, geometry) })
        val reach = 2 * ((candidates + obstacles).maxOfOrNull { it.widthM + it.heightM } ?: 0.0) + gap
        val neighbors = neighborCounts(candidates, reach)
        val ordered = candidates.indices.sortedWith(compareBy({ candidates[it].request.tier }, { neighbors[it] }, { candidates[it].request.key }))
        val placed = LabelGrid(reach).apply { obstacles.forEach(::add) }
        val kept = ArrayList<PlacedLabel>()
        var dropped = 0
        for (i in ordered) {
            val label = candidates[i]
            if (kept.size >= LabelConfig.MAX_GLOBE_LABELS || placed.near(label.center).any { conflicts(it, label, gap) }) {
                dropped++
                continue
            }
            kept += label
            placed.add(label)
        }
        return LabelPlan(kept, dropped)
    }

    fun globeRequests(index: AirportIndex, level: Int, exclude: Set<String>, widthEm: (String) -> Double?): List<LabelRequest> {
        val maxTier = LevelSpecs[level].maxLabelTier
        return index.airports
            .filter { it.tier.number <= maxTier && it.iata !in exclude }
            .mapNotNull { airport -> widthEm(airport.iata)?.let { LabelRequest(airport.iata, LabelKind.IATA, it, airport.latLon, airport.tier.number) } }
    }

    fun conflicts(a: PlacedLabel, b: PlacedLabel, gap: Double): Boolean {
        val d = b.center - a.center
        if (d.length() > a.widthM + b.widthM + a.heightM + b.heightM + gap) return false
        val dx = abs(d dot a.right)
        val dy = abs(d dot a.up)
        return dx < (a.widthM + b.widthM) / 2 + gap && dy < (a.heightM + b.heightM) / 2 + gap
    }

    fun tangentBasis(at: LatLon): Pair<Vec3, Vec3> {
        val phi = Math.toRadians(at.lat)
        val lambda = Math.toRadians(at.lon)
        val east = Vec3(cos(lambda), 0.0, -sin(lambda))
        val north = Vec3(-sin(phi) * sin(lambda), cos(phi), -sin(phi) * cos(lambda))
        return east to north
    }

    private fun routeLabels(route: RouteLabel, radius: Double, geometry: GlobeGeometry, labelScale: Double): List<PlacedLabel> {
        val height = quadHeight(geometry, labelScale)
        val u = GlobeMath.unit(route.request.at)
        val (right, up) = tangentBasis(route.request.at)
        val base = u * (radius + route.apexM + (RouteConfig.ARC_TUBE_R_M + LabelConfig.LABEL_LIFT_M) * geometry.scale)
        val gap = LabelConfig.LABEL_GAP_M * geometry.scale
        fun placed(request: LabelRequest, north: Double) =
            PlacedLabel(request, base + up * north, right, up, quadWidth(request.widthEm, geometry, labelScale), height)
        val north = height / 2 + gap
        val label = placed(route.request, north)
        val price = route.price ?: return listOf(label)
        return listOf(label, placed(price, -north))
    }

    private fun pinLabels(
        from: LabelRequest?,
        to: LabelRequest?,
        radius: Double,
        geometry: GlobeGeometry,
        labelScale: Double,
    ): List<PlacedLabel> {
        val placedFrom = from?.let { pinLabel(it, radius, geometry, labelScale) }
        val placedTo = to?.let { pinLabel(it, radius, geometry, labelScale) }
        if (placedFrom == null || placedTo == null) return listOfNotNull(placedFrom, placedTo)
        val gap = LabelConfig.LABEL_GAP_M * geometry.scale
        return listOf(placedFrom, movedClear(placedTo, listOf(placedFrom), gap))
    }

    private fun pinLabel(request: LabelRequest, radius: Double, geometry: GlobeGeometry, labelScale: Double): PlacedLabel {
        val height = quadHeight(geometry, labelScale)
        val width = quadWidth(request.widthEm, geometry, labelScale)
        val top = radius + (GlobeConfig.PIN_STEM_H_M + 2 * GlobeConfig.PIN_HEAD_R_M) * geometry.scale
        val (right, up) = tangentBasis(request.at)
        val north = height / 2 + LabelConfig.PIN_LABEL_NORTH_M * geometry.scale
        return PlacedLabel(request, GlobeMath.unit(request.at) * top + up * north, right, up, width, height)
    }

    private fun ringLabel(request: LabelRequest, level: Int, radius: Double, geometry: GlobeGeometry, labelScale: Double): PlacedLabel {
        val radii = RingMeshBuilder.radii(level, geometry)
        val height = quadHeight(geometry, labelScale)
        val (right, up) = tangentBasis(request.at)
        val north = radii.halo + LabelConfig.LABEL_GAP_M * geometry.scale + height / 2
        val center = GlobeMath.unit(request.at) * (radius + radii.lift) + up * north
        return PlacedLabel(request, center, right, up, quadWidth(request.widthEm, geometry, labelScale), height)
    }

    private fun ringSquare(request: LabelRequest, level: Int, radius: Double, geometry: GlobeGeometry): PlacedLabel {
        val radii = RingMeshBuilder.radii(level, geometry)
        val (right, up) = tangentBasis(request.at)
        val side = 2 * radii.outer
        return PlacedLabel(request, GlobeMath.unit(request.at) * (radius + radii.lift), right, up, side, side)
    }

    private fun pinHead(request: LabelRequest, radius: Double, geometry: GlobeGeometry): PlacedLabel {
        val r = GlobeConfig.PIN_HEAD_R_M * geometry.scale
        val (right, up) = tangentBasis(request.at)
        val center = GlobeMath.unit(request.at) * (radius + GlobeConfig.PIN_STEM_H_M * geometry.scale + r)
        return PlacedLabel(request, center, right, up, 2 * r, 2 * r)
    }

    private fun movedClear(
        label: PlacedLabel,
        others: List<PlacedLabel>,
        gap: Double,
        toward: Double = 1.0,
        maxMoves: Int = LabelConfig.MAX_TO_MOVES,
    ): PlacedLabel {
        var moved = label
        var moves = 0
        while (moves < maxMoves && others.any { conflicts(it, moved, gap) }) {
            moved = moved.copy(center = moved.center + moved.up * (toward * (moved.heightM + gap)))
            moves++
        }
        return moved
    }

    private fun clearOfPins(route: List<PlacedLabel>, pins: List<PlacedLabel>, gap: Double): List<PlacedLabel> {
        if (pins.isEmpty()) return route
        val label = movedClear(route.first(), pins, gap, maxMoves = LabelConfig.MAX_ROUTE_MOVES)
        val fare = route.getOrNull(1)?.let { movedClear(it, pins, gap, toward = -1.0, maxMoves = LabelConfig.MAX_ROUTE_MOVES) }
        return listOfNotNull(label, fare)
    }

    private fun neighborCounts(candidates: List<PlacedLabel>, reach: Double): IntArray {
        val grid = LabelGrid(reach).apply { candidates.forEach(::add) }
        return IntArray(candidates.size) { i ->
            val label = candidates[i]
            grid.near(label.center).count { it !== label && it.request.tier == label.request.tier && (it.center - label.center).length() <= reach }
        }
    }

    private class LabelGrid(private val cell: Double) {
        private val cells = HashMap<Long, MutableList<PlacedLabel>>()

        fun add(label: PlacedLabel) {
            cells.getOrPut(key(index(label.center.x), index(label.center.y), index(label.center.z))) { ArrayList() } += label
        }

        fun near(p: Vec3): Sequence<PlacedLabel> {
            val x = index(p.x)
            val y = index(p.y)
            val z = index(p.z)
            return sequence {
                for (dx in -1..1) for (dy in -1..1) for (dz in -1..1) cells[key(x + dx, y + dy, z + dz)]?.let { yieldAll(it) }
            }
        }

        private fun index(v: Double): Int = floor(v / cell).toInt()

        private fun key(x: Int, y: Int, z: Int): Long = ((x + OFFSET).toLong() shl SHIFT_X) or ((y + OFFSET).toLong() shl SHIFT_Y) or (z + OFFSET).toLong()

        private companion object {
            const val OFFSET = 1 shl 20
            const val SHIFT_X = 42
            const val SHIFT_Y = 21
        }
    }
}
