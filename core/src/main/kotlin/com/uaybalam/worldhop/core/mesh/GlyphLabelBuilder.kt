package com.uaybalam.worldhop.core.mesh

import com.uaybalam.worldhop.core.config.GlobeConfig
import com.uaybalam.worldhop.core.config.LabelConfig
import com.uaybalam.worldhop.core.math.GlobeMath

enum class GlyphPosition { FIRST, MIDDLE, LAST }

data class GlyphCell(val u0: Float, val v0: Float, val u1: Float, val v1: Float, val widthEm: Double)

fun interface GlyphCells {
    fun cell(char: Char, position: GlyphPosition): GlyphCell?
}

object GlyphLabelBuilder {
    fun widthEm(text: String, cells: GlyphCells): Double? = cellsOf(text, cells)?.let { letters -> letters.sumOf { it.widthEm } - LabelConfig.QUAD_PAD_EM }

    fun build(
        labels: List<PlacedLabel>,
        cells: GlyphCells,
        flipV: Boolean = GlobeConfig.FLIP_V,
        windingCcw: Boolean = GlobeConfig.WINDING_CCW,
    ): MeshData {
        val drawable = labels.mapNotNull { label -> cellsOf(label.request.key, cells)?.let { label to it } }
        val quads = drawable.sumOf { it.second.size }
        val positions = FloatArray(quads * CORNERS * AXES)
        val normals = FloatArray(positions.size)
        val uvs = FloatArray(quads * CORNERS * 2)
        val indices = IntArray(quads * TRIANGLES * AXES)
        var quad = 0
        for ((label, letters) in drawable) {
            val n = GlobeMath.unit(label.request.at)
            val total = letters.sumOf { it.widthEm }
            val halfUp = label.up * (label.heightM / 2)
            var left = label.center - label.right * (label.widthM / 2)
            for (cell in letters) {
                val width = label.widthM * cell.widthEm / total
                val right = left + label.right * width
                val corners = arrayOf(left + halfUp, right + halfUp, left - halfUp, right - halfUp)
                val us = floatArrayOf(cell.u0, cell.u1, cell.u0, cell.u1)
                val vs = floatArrayOf(cell.v0, cell.v0, cell.v1, cell.v1)
                val base = quad * CORNERS
                for ((c, corner) in corners.withIndex()) {
                    val p = (base + c) * AXES
                    positions[p] = corner.x.toFloat()
                    positions[p + 1] = corner.y.toFloat()
                    positions[p + 2] = corner.z.toFloat()
                    normals[p] = n.x.toFloat()
                    normals[p + 1] = n.y.toFloat()
                    normals[p + 2] = n.z.toFloat()
                    val t = (base + c) * 2
                    uvs[t] = us[c]
                    uvs[t + 1] = if (flipV) 1f - vs[c] else vs[c]
                }
                DotMeshBuilder.quadIndices(base, windingCcw).copyInto(indices, quad * TRIANGLES * AXES)
                left = right
                quad++
            }
        }
        return MeshData(positions, normals, uvs, indices)
    }

    private fun cellsOf(text: String, cells: GlyphCells): List<GlyphCell>? {
        if (text.length < 2) return null
        return text.mapIndexed { i, char ->
            val position =
                when (i) {
                    0 -> GlyphPosition.FIRST
                    text.lastIndex -> GlyphPosition.LAST
                    else -> GlyphPosition.MIDDLE
                }
            cells.cell(char, position) ?: return null
        }
    }

    private const val CORNERS = 4
    private const val TRIANGLES = 2
    private const val AXES = 3
}
