package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.config.GlobeLayoutConfig
import com.uaybalam.worldhop.core.tour.TourPlacement
import kotlin.math.atan
import kotlin.math.min
import kotlin.math.tan

enum class TourAlign {
    CENTER_LEFT,
    BOTTOM_LEFT,
    TOP_CENTER,
}

data class TourAnchor(val point: LayoutPoint, val align: TourAlign, val placement: TourPlacement)

data class TourSizes(val cardWidthM: Double, val dockWidthM: Double, val dockHeightM: Double)

class TourLayout(private val layout: GlobeLayout = GlobeLayout()) {
    fun anchor(placement: TourPlacement, level: Int, sizes: TourSizes): TourAnchor =
        when (placement) {
            TourPlacement.BESIDE -> beside(level, sizes.cardWidthM)
            TourPlacement.BESIDE_DOCK -> besideDock(level, sizes)
            TourPlacement.UNDER_DOCK -> underDock(level, sizes)
        }

    fun beside(level: Int, widthM: Double): TourAnchor {
        val z = layout.frontZ(level)
        val near = across(z, layout.silhouetteDeg(level) + GlobeLayoutConfig.MARGIN_DEG)
        val x = min(near, across(z, GlobeLayoutConfig.TOUR_EDGE_MAX_DEG) - widthM)
        return TourAnchor(LayoutPoint(x, 0.0, z), TourAlign.CENTER_LEFT, TourPlacement.BESIDE)
    }

    fun besideDock(level: Int, sizes: TourSizes): TourAnchor {
        val dock = layout.dockTop(level)
        val x = sizes.dockWidthM / 2 + GlobeLayoutConfig.TOUR_DOCK_GAP_M
        if (x > farthestLeft(dock.z, sizes.cardWidthM)) return beside(level, sizes.cardWidthM)
        return TourAnchor(LayoutPoint(x, dock.y - sizes.dockHeightM, dock.z), TourAlign.BOTTOM_LEFT, TourPlacement.BESIDE_DOCK)
    }

    fun underDock(level: Int, sizes: TourSizes): TourAnchor {
        val dock = layout.dockTop(level)
        val y = dock.y - sizes.dockHeightM - GlobeLayoutConfig.TOUR_DOCK_GAP_M
        return TourAnchor(LayoutPoint(0.0, y, dock.z), TourAlign.TOP_CENTER, TourPlacement.UNDER_DOCK)
    }

    private fun across(z: Double, deg: Double): Double = (GlobeLayoutConfig.VIEW_DISTANCE_M - z) * tan(Math.toRadians(deg))

    private fun farthestLeft(z: Double, widthM: Double): Double = across(z, GlobeLayoutConfig.TOUR_MAX_DEG) - widthM

    companion object {
        fun farEdgeDeg(anchor: TourAnchor, widthM: Double): Double {
            val far =
                when (anchor.align) {
                    TourAlign.CENTER_LEFT, TourAlign.BOTTOM_LEFT -> anchor.point.x + widthM
                    TourAlign.TOP_CENTER -> anchor.point.x + widthM / 2
                }
            return Math.toDegrees(atan(far / (GlobeLayoutConfig.VIEW_DISTANCE_M - anchor.point.z)))
        }

        fun nearEdgeDeg(anchor: TourAnchor, widthM: Double): Double {
            val near =
                when (anchor.align) {
                    TourAlign.CENTER_LEFT, TourAlign.BOTTOM_LEFT -> anchor.point.x
                    TourAlign.TOP_CENTER -> anchor.point.x - widthM / 2
                }
            return Math.toDegrees(atan(near / (GlobeLayoutConfig.VIEW_DISTANCE_M - anchor.point.z)))
        }
    }
}
