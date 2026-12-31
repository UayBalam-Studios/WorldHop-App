package com.uaybalam.worldhop.core.terrain

import com.uaybalam.worldhop.core.config.ReliefConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

object TerrainSlopes {
    const val FLAT = 128
    private const val STEPS = 127.0
    private const val MIN_COS = 0.05
    private const val SOBEL = 8.0
    private const val OPAQUE = 0xFF shl 24

    fun encode(
        slope: Double,
        max: Double,
    ): Int {
        val v = (sqrt((abs(slope) / max).coerceAtMost(1.0)) * STEPS).roundToInt()
        return if (slope < 0) FLAT - v else FLAT + v
    }

    fun decode(
        byte: Int,
        max: Double,
    ): Double {
        val v = (byte - FLAT) / STEPS
        return (if (v < 0) -v * v else v * v) * max
    }

    private val METERS_PER_DEG = ReliefConfig.EARTH_RADIUS_M * PI / 180.0

    fun slopeAt(field: HeightField, x: Int, y: Int, out: DoubleArray) = slopeAt(field, field.landMeters(), x, y, out)

    fun slopeAt(field: HeightField, land: FloatArray, x: Int, y: Int, out: DoubleArray) {
        if (TerrainCode.isWater(field.code(x, y))) {
            out[0] = 0.0
            out[1] = 0.0
            return
        }
        val w = field.width
        val yn = (y - 1).coerceAtLeast(0) * w
        val ys = (y + 1).coerceAtMost(field.height - 1) * w
        val row = y * w
        val xw = field.xIndex(x - 1)
        val xe = field.xIndex(x + 1)
        val dy = METERS_PER_DEG / field.pxPerDegLat
        val dx = METERS_PER_DEG / field.pxPerDegLon * max(cos(Math.toRadians(field.latOfRow(y))), MIN_COS)
        out[0] = ((land[row + xe] - land[row + xw]) * 2.0 + (land[yn + xe] - land[yn + xw]) + (land[ys + xe] - land[ys + xw])) / (SOBEL * dx)
        out[1] = ((land[yn + x] - land[ys + x]) * 2.0 + (land[yn + xe] - land[ys + xe]) + (land[yn + xw] - land[ys + xw])) / (SOBEL * dy)
    }

    fun texture(
        field: HeightField,
        slopeMax: Double,
    ): IntArray {
        val out = IntArray(field.width * field.height)
        val slope = DoubleArray(2)
        val land = field.landMeters()
        for (y in 0 until field.height) {
            for (x in 0 until field.width) {
                slopeAt(field, land, x, y, slope)
                out[y * field.width + x] = OPAQUE or (encode(slope[0], slopeMax) shl 16) or (encode(slope[1], slopeMax) shl 8) or field.code(x, y)
            }
        }
        return out
    }
}
