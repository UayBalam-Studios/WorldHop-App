package com.uaybalam.worldhop.core.companion

import com.uaybalam.worldhop.core.config.CompanionConfig
import com.uaybalam.worldhop.core.config.GlobeLayoutConfig
import com.uaybalam.worldhop.core.config.LevelSpecs
import com.uaybalam.worldhop.core.globe.GlobeLayout
import com.uaybalam.worldhop.core.globe.TourAlign
import com.uaybalam.worldhop.core.globe.TourAnchor
import com.uaybalam.worldhop.core.globe.ZoomGeometry
import com.uaybalam.worldhop.core.math.Vec3
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.max
import kotlin.math.tan

data class CardFootprint(val anchor: TourAnchor, val widthM: Double, val heightM: Double)

class CompanionPlan(private val zoom: ZoomGeometry = ZoomGeometry(), private val layout: GlobeLayout = GlobeLayout(zoom)) {
    val level: Int = LevelSpecs.ALL.lastIndex

    fun radiusM(): Double = zoom.radiusM(level)

    fun column(level: Int): List<Vec3> {
        val a = layout.columnRight(level)
        val h = CompanionConfig.COLUMN_FOOTPRINT_HEIGHT_M / 2.0
        val outer = a.x - CompanionConfig.COLUMN_WIDTH_M
        return listOf(Vec3(a.x, a.y + h, a.z), Vec3(outer, a.y + h, a.z), Vec3(outer, a.y - h, a.z), Vec3(a.x, a.y - h, a.z))
    }

    fun card(f: CardFootprint): List<Vec3> {
        val p = f.anchor.point
        val (left, right) =
            when (f.anchor.align) {
                TourAlign.CENTER_LEFT, TourAlign.BOTTOM_LEFT -> p.x to p.x + f.widthM
                TourAlign.TOP_CENTER -> p.x - f.widthM / 2.0 to p.x + f.widthM / 2.0
            }
        val (bottom, top) =
            when (f.anchor.align) {
                TourAlign.BOTTOM_LEFT -> p.y to p.y + f.heightM
                TourAlign.CENTER_LEFT -> p.y - f.heightM / 2.0 to p.y + f.heightM / 2.0
                TourAlign.TOP_CENTER -> p.y - f.heightM to p.y
            }
        return listOf(Vec3(right, top, p.z), Vec3(left, top, p.z), Vec3(left, bottom, p.z), Vec3(right, bottom, p.z))
    }

    fun columns(): List<List<Vec3>> = LevelSpecs.ALL.indices.map(::column)

    fun levelFor(volumeM: Double): Int = LevelSpecs.ALL.indices.minBy { abs(zoom.volumeM(it) - volumeM) }

    fun perchCenterXM(at: Int = level): Double {
        val view = GlobeLayoutConfig.VIEW_DISTANCE_M
        val g = RoomGeometry(Vec3(0.0, 0.0, view), Vec3.ZERO, zoom.radiusM(at), nowPanels = listOf(Panel(column(at))))
        var lo = 0.0
        var hi = view * PERCH_SEARCH_TAN
        repeat(PERCH_SEARCH_STEPS) {
            val mid = (lo + hi) / 2.0
            if (RoomSpots.place(SpotKind.PERCH, g.copy(perch = Vec3(-mid, 0.0, 0.0))) != null) hi = mid else lo = mid
        }
        val deg = Math.toDegrees(atan(hi / view)) + CompanionConfig.PERCH_CLEAR_DEG
        return view * tan(Math.toRadians(deg))
    }

    fun perchGapM(volumeM: Double): Double =
        max(0.0, perchCenterXM(levelFor(volumeM)) - volumeM / 2.0 - CompanionConfig.PERCH_VOLUME_W_M / 2.0)

    private companion object {
        const val PERCH_SEARCH_TAN = 1.732
        const val PERCH_SEARCH_STEPS = 40
    }
}
