package com.uaybalam.worldhop.core.companion

import com.uaybalam.worldhop.core.config.CompanionConfig
import com.uaybalam.worldhop.core.math.Vec3
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class Panel(val corners: List<Vec3>)

class PanelOutline(val points: List<Polar>) {
    fun edgeAt(clockDeg: Double, bodyDeg: Double): Double? {
        var edge: Double? = null
        for (p in points) {
            if (abs(wrapDeg(p.clockDeg - clockDeg)) <= RoomSpots.clockSpanDeg(p.offDeg, bodyDeg)) edge = max(edge ?: p.offDeg, p.offDeg)
        }
        return edge
    }
}

data class RoomGeometry(
    val head: Vec3,
    val globeCenter: Vec3,
    val globeRadiusM: Double,
    val perch: Vec3? = null,
    val rightBusy: Boolean = false,
    val leftBusy: Boolean = false,
    val panels: List<Panel> = emptyList(),
    val nowRadiusM: Double = globeRadiusM,
    val nowPanels: List<Panel> = panels,
    val card: Panel? = null,
) {
    val frame: ViewFrame by lazy { ViewFrame(head, globeCenter) }
    val outlines: List<PanelOutline> by lazy { (panels + listOfNotNull(card)).map { RoomSpots.outline(frame, it) } }
    val nowOutlines: List<PanelOutline> by lazy { (nowPanels + listOfNotNull(card)).map { RoomSpots.outline(frame, it) } }
}

data class Polar(val clockDeg: Double, val offDeg: Double, val distanceM: Double)

class ViewFrame(val head: Vec3, globeCenter: Vec3) {
    val forward: Vec3 = (globeCenter - head).normalized()
    val right: Vec3 = (forward cross Vec3.UP).normalized().let { if (it.length() == 0.0) Vec3(1.0, 0.0, 0.0) else it }
    val up: Vec3 = right cross forward

    fun direction(clockDeg: Double, offDeg: Double): Vec3 {
        val c = Math.toRadians(clockDeg)
        val o = Math.toRadians(offDeg)
        return forward * cos(o) + (right * cos(c) + up * sin(c)) * sin(o)
    }

    fun point(polar: Polar): Vec3 = head + direction(polar.clockDeg, polar.offDeg) * polar.distanceM

    fun polar(p: Vec3): Polar {
        val v = p - head
        val d = v.length()
        if (d == 0.0) return Polar(0.0, 0.0, 0.0)
        val n = v * (1.0 / d)
        val along = (n dot forward).coerceIn(-1.0, 1.0)
        val off = Math.toDegrees(kotlin.math.acos(along))
        val clock = Math.toDegrees(atan2(n dot up, n dot right))
        return Polar(clock, off, d)
    }
}

enum class SpotKind { HOME, POINT, NEAR, PERCH, AWAY }

data class Place(val position: Vec3, val perched: Boolean)

object RoomSpots {
    fun globeDeg(g: RoomGeometry): Double = sphereDeg(g, g.globeRadiusM)

    fun bodyDeg(distanceM: Double): Double = radiusDeg(BODY_RADIUS_M, distanceM)

    fun edgeDeg(g: RoomGeometry, clockDeg: Double, bodyDeg: Double): Double = edge(globeDeg(g), g.outlines, clockDeg, bodyDeg)

    fun ringDeg(g: RoomGeometry, distanceM: Double, clockDeg: Double): Double {
        val body = bodyDeg(distanceM)
        return edgeDeg(g, clockDeg, body) + CompanionConfig.CLEAR_DEG + body
    }

    fun clearanceDeg(p: Vec3, g: RoomGeometry): Double {
        val polar = g.frame.polar(p)
        val body = bodyDeg(polar.distanceM)
        return polar.offDeg - edgeDeg(g, polar.clockDeg, body) - body
    }

    fun homeClockDeg(g: RoomGeometry): Double =
        when {
            !g.rightBusy && g.card != null -> CompanionConfig.HOME_RIGHT_TOUR_CLOCK_DEG
            !g.rightBusy -> CompanionConfig.HOME_RIGHT_CLOCK_DEG
            !g.leftBusy -> CompanionConfig.HOME_LEFT_CLOCK_DEG
            else -> CompanionConfig.HOME_TOP_CLOCK_DEG
        }

    fun nearClockDeg(g: RoomGeometry): Double =
        when {
            !g.leftBusy -> CompanionConfig.NEAR_CLOCK_DEG
            !g.rightBusy -> 180.0 - CompanionConfig.NEAR_CLOCK_DEG
            else -> CompanionConfig.HOME_TOP_CLOCK_DEG
        }

    fun awayClockDeg(g: RoomGeometry): Double =
        if (homeClockDeg(g) < 90.0) 180.0 - CompanionConfig.AWAY_CLOCK_DEG else CompanionConfig.AWAY_CLOCK_DEG

    fun arc(g: RoomGeometry): ClosedFloatingPointRange<Double> {
        val right = if (g.rightBusy) CompanionConfig.ARC_RIGHT_LIMIT_BUSY_DEG else CompanionConfig.ARC_RIGHT_LIMIT_FREE_DEG
        val left = if (g.leftBusy) CompanionConfig.ARC_LEFT_LIMIT_BUSY_DEG else CompanionConfig.ARC_LEFT_LIMIT_DEG
        return right..left
    }

    fun place(kind: SpotKind, g: RoomGeometry): Place? =
        when (kind) {
            SpotKind.HOME -> hover(g, homeClockDeg(g), CompanionConfig.HOME_DISTANCE_M)
            SpotKind.POINT -> hover(g, pointClockDeg(g), CompanionConfig.HOME_DISTANCE_M)
            SpotKind.NEAR -> hover(g, nearClockDeg(g), CompanionConfig.NEAR_DISTANCE_M)
            SpotKind.AWAY -> {
                val d = CompanionConfig.AWAY_DISTANCE_M
                val clock = awayClockDeg(g)
                Place(g.frame.point(Polar(clock, ringDeg(g, d, clock) + CompanionConfig.AWAY_EXTRA_DEG, d)), false)
            }
            SpotKind.PERCH -> perch(g)
        }

    fun pointClockDeg(g: RoomGeometry): Double {
        val home = homeClockDeg(g)
        val shifted = home + if (home < 90.0) POINT_SHIFT_DEG else -POINT_SHIFT_DEG
        return shifted.coerceIn(arc(g))
    }

    fun globeFront(g: RoomGeometry): Vec3 = g.globeCenter + (g.head - g.globeCenter).normalized() * g.nowRadiusM

    fun yawToward(from: Vec3, to: Vec3): Double? {
        val dx = to.x - from.x
        val dz = to.z - from.z
        return if (sqrt(dx * dx + dz * dz) < 1e-6) null else atan2(dx, dz)
    }

    fun outline(frame: ViewFrame, panel: Panel): PanelOutline {
        val c = panel.corners
        val points = ArrayList<Polar>(c.size * OUTLINE_STEPS)
        for (i in c.indices) {
            val a = c[i]
            val b = c[(i + 1) % c.size]
            for (k in 0 until OUTLINE_STEPS) points += frame.polar(a + (b - a) * (k.toDouble() / OUTLINE_STEPS))
        }
        return PanelOutline(points)
    }

    fun clockSpanDeg(offDeg: Double, deg: Double): Double {
        val s = sin(Math.toRadians(offDeg))
        if (s <= 1e-6) return 180.0
        val ratio = sin(Math.toRadians(deg + CompanionConfig.CLEAR_DEG)) / s
        return if (ratio >= 1.0) 180.0 else Math.toDegrees(asin(ratio))
    }

    private fun hover(g: RoomGeometry, clockDeg: Double, distanceM: Double): Place {
        val clock = clockDeg.coerceIn(arc(g))
        return Place(g.frame.point(Polar(clock, ringDeg(g, distanceM, clock), distanceM)), false)
    }

    private fun perch(g: RoomGeometry): Place? {
        val p = g.perch ?: return null
        val polar = g.frame.polar(p)
        val body = radiusDeg(PERCHED_RADIUS_M, polar.distanceM)
        val clear = polar.offDeg - edge(sphereDeg(g, g.nowRadiusM), g.nowOutlines, polar.clockDeg, body) - body
        return if (clear < 0.0) null else Place(p, true)
    }

    private fun sphereDeg(g: RoomGeometry, radiusM: Double): Double {
        val d = (g.globeCenter - g.head).length()
        return if (d <= radiusM) 90.0 else Math.toDegrees(asin(radiusM / d))
    }

    private fun edge(sphereDeg: Double, outlines: List<PanelOutline>, clockDeg: Double, bodyDeg: Double): Double {
        var edge = sphereDeg
        for (o in outlines) o.edgeAt(clockDeg, bodyDeg)?.let { edge = max(edge, it) }
        return edge
    }

    private fun radiusDeg(radiusM: Double, distanceM: Double): Double =
        Math.toDegrees(asin(min(1.0, radiusM / distanceM.coerceAtLeast(radiusM))))

    val BODY_RADIUS_M = CompanionConfig.SPAN_M * 0.55

    val PERCHED_RADIUS_M = CompanionConfig.SPAN_M * 0.3
    const val POINT_SHIFT_DEG = 15.0

    const val OUTLINE_STEPS = 12
}

internal fun wrapDeg(deg: Double): Double {
    val r = ((deg + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
    return if (r == -180.0) 180.0 else r
}
