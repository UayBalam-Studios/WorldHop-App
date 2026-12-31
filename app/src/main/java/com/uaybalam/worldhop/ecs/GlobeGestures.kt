package com.uaybalam.worldhop.ecs

import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.gesture.SpatialDragValue
import com.pico.spatial.ui.foundation.gesture.SpatialScaleValue
import com.pico.spatial.ui.foundation.gesture.SpatialTapValue
import com.uaybalam.worldhop.core.math.Vec3

class TapSample(val pxX: Float, val pxY: Float, val pxZ: Float, val volume: Vec3?)

interface GestureSink {
    fun onTap(sample: TapSample)

    fun onDragStart()

    fun onDrag(dxPx: Float, dyPx: Float, dzPx: Float, dxM: Double, dyM: Double, dzM: Double)

    fun onDragEnd(cancelled: Boolean)

    fun onScaleStart()

    fun onScale(ratio: Float)

    fun onScaleEnd(cancelled: Boolean)

    object None : GestureSink {
        override fun onTap(sample: TapSample) = Unit

        override fun onDragStart() = Unit

        override fun onDrag(dxPx: Float, dyPx: Float, dzPx: Float, dxM: Double, dyM: Double, dzM: Double) = Unit

        override fun onDragEnd(cancelled: Boolean) = Unit

        override fun onScaleStart() = Unit

        override fun onScale(ratio: Float) = Unit

        override fun onScaleEnd(cancelled: Boolean) = Unit
    }
}

class GlobeGestures(private val sink: () -> GestureSink) {
    var content: SpatialViewContent? = null
    var pxToMeters: (Float) -> Double = { 0.0 }

    fun onTap(value: SpatialTapValue) {
        val p = value.position
        val volume =
            content?.let { c ->
                runCatching {
                    c.convertPosition(Vector3(p.x, p.y, p.z), ViewCoordinateSpace.Local, c.localSpatialCoordinateSpace)
                }.getOrNull()
            }
        sink().onTap(TapSample(p.x, p.y, p.z, volume?.let { Vec3(it.x.toDouble(), it.y.toDouble(), it.z.toDouble()) }))
    }

    fun onDragStart() = sink().onDragStart()

    fun onDrag(value: SpatialDragValue) {
        val d = value.dragAmount
        sink().onDrag(d.x, d.y, d.z, pxToMeters(d.x), -pxToMeters(d.y), pxToMeters(d.z))
    }

    fun onDragEnd(cancelled: Boolean) = sink().onDragEnd(cancelled)

    fun onScaleStart() = sink().onScaleStart()

    fun onScale(value: SpatialScaleValue) = sink().onScale(value.scaleValue)

    fun onScaleEnd(cancelled: Boolean) = sink().onScaleEnd(cancelled)
}
