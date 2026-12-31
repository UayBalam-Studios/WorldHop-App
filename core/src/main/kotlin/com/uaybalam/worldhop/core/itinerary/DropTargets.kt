package com.uaybalam.worldhop.core.itinerary

data class Bounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val centerY: Float get() = (top + bottom) / 2

    fun contains(x: Float, y: Float): Boolean = x >= left && x < right && y >= top && y < bottom
}

sealed interface DropSpot {
    data class InDay(val day: Int, val index: Int) : DropSpot

    data object Remove : DropSpot
}

data class DayFrame(val day: Int, val left: Float, val right: Float, val stops: List<Bounds>, val range: IntRange)

data class DropFrame(
    val row: Bounds,
    val days: List<DayFrame>,
    val remove: Bounds?,
    val slot: DropSpot.InDay?,
    val slotExtent: Float,
    val gap: Float,
)

object DropTargets {
    fun spot(x: Float, y: Float, frame: DropFrame): DropSpot? {
        if (frame.remove?.contains(x, y) == true) return DropSpot.Remove
        if (!frame.row.contains(x, y)) return null
        val half = frame.gap / 2
        val day = frame.days.firstOrNull { x >= it.left - half && x < it.right + half } ?: return null
        val slot = frame.slot?.takeIf { it.day == day.day }
        val above =
            day.stops.withIndex().count { (index, bounds) ->
                val rest = if (slot != null && index >= slot.index) bounds.centerY - frame.slotExtent else bounds.centerY
                rest < y
            }
        if (day.range.isEmpty()) return null
        return DropSpot.InDay(day.day, above.coerceIn(day.range))
    }

    fun edgeSpeed(position: Float, start: Float, end: Float, band: Float, max: Float): Float {
        if (band <= 0f || end <= start) return 0f
        return when {
            position < start + band -> -max * ((start + band - position) / band).coerceAtMost(1f)
            position > end - band -> max * ((position - (end - band)) / band).coerceAtMost(1f)
            else -> 0f
        }
    }
}
