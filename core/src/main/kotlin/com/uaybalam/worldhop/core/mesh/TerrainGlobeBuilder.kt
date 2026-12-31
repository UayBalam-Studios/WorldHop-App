package com.uaybalam.worldhop.core.mesh

import com.uaybalam.worldhop.core.config.GlobeConfig
import com.uaybalam.worldhop.core.config.ReliefConfig
import com.uaybalam.worldhop.core.math.GlobeMath
import com.uaybalam.worldhop.core.terrain.GlobeHeights
import kotlin.math.cos
import kotlin.math.roundToInt

class TerrainGlobe(
    val mesh: MeshData,
    val radiusM: Double,
    val relative: FloatArray,
    val relativeMax: Double,
)

object TerrainGlobeBuilder {
    fun build(
        heights: GlobeHeights?,
        radiusM: Double,
        rise: Double = ReliefConfig.RISE,
        spacingDeg: Double = ReliefConfig.GLOBE_SPACING_DEG,
        flipV: Boolean = GlobeConfig.FLIP_V,
        windingCcw: Boolean = GlobeConfig.WINDING_CCW,
    ): TerrainGlobe {
        val rows = rows(spacingDeg)
        val count = rows.sumOf { it.lons.size }
        val positions = FloatArray(count * AXES)
        val normals = FloatArray(count * AXES)
        val uvs = FloatArray(count * 2)
        val relative = FloatArray(count)
        val perMeter = rise / ReliefConfig.EARTH_RADIUS_M
        var relativeMax = 0.0
        var v = 0
        for (row in rows) {
            val pole = kotlin.math.abs(row.lat) >= POLE_DEG
            for (lon in row.lons) {
                val n = GlobeMath.unit(row.lat, lon)
                val rel = if (heights == null || perMeter <= 0.0) 0.0 else heights.at(row.lat, if (pole) 0.0 else lon) * perMeter
                if (rel > relativeMax) relativeMax = rel
                val r = radiusM * (1 + rel)
                positions[v * AXES] = (n.x * r).toFloat()
                positions[v * AXES + 1] = (n.y * r).toFloat()
                positions[v * AXES + 2] = (n.z * r).toFloat()
                normals[v * AXES] = n.x.toFloat()
                normals[v * AXES + 1] = n.y.toFloat()
                normals[v * AXES + 2] = n.z.toFloat()
                relative[v] = rel.toFloat()
                val tv = (POLE_DEG - row.lat) / (2 * POLE_DEG)
                uvs[v * 2] = ((lon + HALF_TURN) / FULL_TURN).toFloat()
                uvs[v * 2 + 1] = (if (flipV) 1.0 - tv else tv).toFloat()
                v++
            }
        }
        val indices = IntArray(triangleCount(rows) * 3)
        var k = 0
        var start = 0
        for (r in 0 until rows.size - 1) {
            val south = rows[r].lons
            val north = rows[r + 1].lons
            val sa = start
            val sb = start + south.size
            var i = 0
            var j = 0
            while (i < south.size - 1 || j < north.size - 1) {
                val a: Int
                val b: Int
                val c: Int
                if (j >= north.size - 1 || (i < south.size - 1 && south[i + 1] <= north[j + 1])) {
                    a = sa + i
                    b = sa + i + 1
                    c = sb + j
                    i++
                } else {
                    a = sa + i
                    b = sb + j + 1
                    c = sb + j
                    j++
                }
                indices[k++] = a
                indices[k++] = if (windingCcw) b else c
                indices[k++] = if (windingCcw) c else b
            }
            start = sb
        }
        return TerrainGlobe(MeshData(positions, normals, uvs, indices), radiusM, relative, relativeMax)
    }

    class Row(val lat: Double, val lons: DoubleArray)

    fun rows(spacingDeg: Double): List<Row> {
        val steps = (2 * POLE_DEG / spacingDeg).roundToInt()
        require(steps >= 2 && kotlin.math.abs(steps * spacingDeg - 2 * POLE_DEG) < 1e-9) { "$spacingDeg° must divide 180°" }
        fun ring(lat: Double): DoubleArray {
            val segments = maxOf(MIN_ROW, (FULL_TURN * cos(Math.toRadians(lat)) / spacingDeg).roundToInt())
            return DoubleArray(segments + 1) { -HALF_TURN + FULL_TURN * it / segments }
        }
        val firstRing = ring(-POLE_DEG + spacingDeg)
        val lastRing = ring(POLE_DEG - spacingDeg)
        return (0..steps).map { k ->
            val lat = -POLE_DEG + k * spacingDeg
            when (k) {
                0 -> Row(-POLE_DEG, firstRing.copyOf())
                steps -> Row(POLE_DEG, lastRing.copyOf())
                else -> Row(lat, ring(lat))
            }
        }
    }

    fun triangleCount(rows: List<Row>): Int = (0 until rows.size - 1).sumOf { rows[it].lons.size - 1 + rows[it + 1].lons.size - 1 }

    private const val AXES = 3
    private const val FULL_TURN = 360.0
    private const val HALF_TURN = 180.0
    private const val POLE_DEG = 90.0
    private const val MIN_ROW = 3
}
