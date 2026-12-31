package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.config.GlobeLayoutConfig
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.tan

data class LayoutPoint(val x: Double, val y: Double, val z: Double)

class GlobeLayout(private val zoom: ZoomGeometry = ZoomGeometry()) {
    fun frontZ(level: Int): Double = zoom.radiusM(level) + GlobeLayoutConfig.CLEAR_M

    fun silhouetteDeg(level: Int): Double = Math.toDegrees(asin(zoom.radiusM(level) / GlobeLayoutConfig.VIEW_DISTANCE_M))

    fun dockTop(level: Int): LayoutPoint {
        val z = frontZ(level)
        val angle = min(silhouetteDeg(level) + GlobeLayoutConfig.MARGIN_DEG, GlobeLayoutConfig.MAX_DOWN_DEG)
        return LayoutPoint(0.0, -(GlobeLayoutConfig.VIEW_DISTANCE_M - z) * tan(Math.toRadians(angle)), z)
    }

    fun titleBottom(level: Int): LayoutPoint {
        val z = frontZ(level)
        val angle = min(silhouetteDeg(level) + GlobeLayoutConfig.TITLE_MARGIN_DEG, GlobeLayoutConfig.MAX_UP_DEG)
        return LayoutPoint(0.0, (GlobeLayoutConfig.VIEW_DISTANCE_M - z) * tan(Math.toRadians(angle)), z)
    }

    fun columnRight(level: Int): LayoutPoint {
        val z = frontZ(level)
        val angle = min(silhouetteDeg(level) + GlobeLayoutConfig.COLUMN_MARGIN_DEG, GlobeLayoutConfig.MAX_SIDE_DEG)
        return LayoutPoint(-(GlobeLayoutConfig.VIEW_DISTANCE_M - z) * tan(Math.toRadians(angle)), 0.0, z)
    }

    fun noteFitsLeftOfColumn(level: Int, columnWidthM: Double, noteWidthM: Double): Boolean {
        val right = columnRight(level)
        val far = -right.x + columnWidthM + noteWidthM
        return Math.toDegrees(atan(far / (GlobeLayoutConfig.VIEW_DISTANCE_M - right.z))) <= GlobeLayoutConfig.TOUR_EDGE_MAX_DEG
    }

    companion object {
        fun offAxisDeg(point: LayoutPoint): Double =
            Math.toDegrees(atan(hypot(point.x, point.y) / (GlobeLayoutConfig.VIEW_DISTANCE_M - point.z)))
    }
}
