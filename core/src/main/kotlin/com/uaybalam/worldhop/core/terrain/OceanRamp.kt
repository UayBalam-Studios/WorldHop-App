package com.uaybalam.worldhop.core.terrain

import kotlin.math.pow
import kotlin.math.roundToInt

data class RampStop(val code: Int, val r: Double, val g: Double, val b: Double)

object OceanRamp {
    const val CODES = 256
    private const val BYTE = 255.0
    private const val OPAQUE = 0xFF shl 24

    fun lut(stops: List<RampStop>): FloatArray {
        val out = FloatArray(CODES * 3)
        if (stops.isEmpty()) return out
        val sorted = stops.sortedBy { it.code }
        for (code in 0 until TerrainCode.SEA_LEVEL) {
            val upper = sorted.indexOfFirst { it.code >= code }
            val (a, b) =
                when (upper) {
                    -1 -> sorted.last() to sorted.last()
                    0 -> sorted.first() to sorted.first()
                    else -> sorted[upper - 1] to sorted[upper]
                }
            val t = if (b.code == a.code) 0.0 else (code - a.code).toDouble() / (b.code - a.code)
            out[code * 3] = (a.r + (b.r - a.r) * t).toFloat()
            out[code * 3 + 1] = (a.g + (b.g - a.g) * t).toFloat()
            out[code * 3 + 2] = (a.b + (b.b - a.b) * t).toFloat()
        }
        return out
    }

    fun pixels(
        stops: List<RampStop>,
        srgb: Boolean,
        legacy: Boolean = false,
    ): IntArray {
        val lut = lut(stops)
        return IntArray(CODES) { code ->
            val at = if (legacy && code < TerrainCode.SEA_LEVEL) legacyCode(code.toDouble()).coerceIn(0.0, (TerrainCode.SEA_LEVEL - 1).toDouble()) else code.toDouble()
            val lo = at.toInt()
            val hi = minOf(lo + 1, CODES - 1)
            val t = at - lo
            var argb = OPAQUE
            for (ch in 0 until 3) {
                val v = (lut[lo * 3 + ch] + (lut[hi * 3 + ch] - lut[lo * 3 + ch]) * t).toDouble().coerceIn(0.0, 1.0)
                val byte = ((if (srgb) linearToSrgb(v) else v) * BYTE).roundToInt()
                argb = argb or (byte shl (16 - 8 * ch))
            }
            argb
        }
    }

    fun legacyCode(code: Double): Double {
        val flat = srgbToLinear(FLAT_SLOPE / BYTE)
        val blue = P3_BLUE_FROM_R * flat + P3_BLUE_FROM_G * flat + P3_BLUE_FROM_B * srgbToLinear(code / BYTE)
        return linearToSrgb(blue) * BYTE
    }

    fun linearToSrgb(v: Double): Double = if (v <= 0.0031308) v * 12.92 else 1.055 * v.pow(1 / 2.4) - 0.055

    fun srgbToLinear(v: Double): Double = if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)

    private const val FLAT_SLOPE = 128.0

    private const val P3_BLUE_FROM_R = 0.0170827
    private const val P3_BLUE_FROM_G = 0.0723974
    private const val P3_BLUE_FROM_B = 0.9105199
}
