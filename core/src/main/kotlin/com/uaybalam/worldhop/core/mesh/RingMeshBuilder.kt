package com.uaybalam.worldhop.core.mesh

import com.uaybalam.worldhop.core.config.GlobeConfig
import com.uaybalam.worldhop.core.config.GlobeGeometry
import com.uaybalam.worldhop.core.config.LevelSpecs
import com.uaybalam.worldhop.core.math.GlobeMath
import com.uaybalam.worldhop.core.math.LatLon
import com.uaybalam.worldhop.core.math.Quat
import com.uaybalam.worldhop.core.math.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class RingRadii(val inner: Double, val outer: Double, val halo: Double, val lift: Double)

data class RingStand(val base: Vec3, val normal: Vec3)

object RingMeshBuilder {
    fun radii(level: Int, geometry: GlobeGeometry): RingRadii {
        val dot = LevelSpecs[level].dotRadiusM(geometry)
        return RingRadii(
            inner = dot * GlobeConfig.RING_INNER_DOTS,
            outer = dot * GlobeConfig.RING_OUTER_DOTS,
            halo = dot * GlobeConfig.RING_HALO_DOTS,
            lift = GlobeConfig.RING_LIFT_M * geometry.scale,
        )
    }

    fun annulus(
        inner: Double,
        outer: Double,
        lift: Double,
        segments: Int = GlobeConfig.RING_SEGMENTS,
        windingCcw: Boolean = GlobeConfig.WINDING_CCW,
    ): MeshData {
        require(segments >= MIN_SEGMENTS && inner >= 0 && outer > inner) { "annulus $inner–$outer in $segments segments" }
        val positions = FloatArray(2 * segments * AXES)
        val normals = FloatArray(positions.size)
        for (k in 0 until segments) {
            val angle = 2 * PI * k / segments
            val c = cos(angle)
            val s = -sin(angle)
            for ((j, radius) in listOf(inner, outer).withIndex()) {
                val p = (2 * k + j) * AXES
                positions[p] = (c * radius).toFloat()
                positions[p + 1] = lift.toFloat()
                positions[p + 2] = (s * radius).toFloat()
                normals[p + 1] = 1f
            }
        }
        val indices = IntArray(2 * segments * AXES)
        for (k in 0 until segments) {
            val innerHere = 2 * k
            val outerHere = innerHere + 1
            val innerNext = 2 * ((k + 1) % segments)
            val outerNext = innerNext + 1
            val t = 2 * k * AXES
            triangle(indices, t, innerHere, outerHere, outerNext, windingCcw)
            triangle(indices, t + AXES, innerHere, outerNext, innerNext, windingCcw)
        }
        return MeshData(positions, normals, FloatArray(2 * segments * 2), indices)
    }

    fun stand(level: Int, at: LatLon, geometry: GlobeGeometry): RingStand {
        val n = GlobeMath.unit(at)
        return RingStand(n * LevelSpecs[level].surfaceRadiusM(geometry), n)
    }

    fun placed(mesh: MeshData, stand: RingStand): MeshData {
        val turn = Quat.fromTo(Vec3.UP, stand.normal)
        val positions = FloatArray(mesh.positions.size)
        val normals = FloatArray(mesh.normals.size)
        for (i in 0 until mesh.vertexCount) {
            val p = i * AXES
            val q = turn.rotate(Vec3(mesh.positions[p].toDouble(), mesh.positions[p + 1].toDouble(), mesh.positions[p + 2].toDouble())) + stand.base
            val n = turn.rotate(Vec3(mesh.normals[p].toDouble(), mesh.normals[p + 1].toDouble(), mesh.normals[p + 2].toDouble()))
            positions[p] = q.x.toFloat()
            positions[p + 1] = q.y.toFloat()
            positions[p + 2] = q.z.toFloat()
            normals[p] = n.x.toFloat()
            normals[p + 1] = n.y.toFloat()
            normals[p + 2] = n.z.toFloat()
        }
        return MeshData(positions, normals, mesh.uvs.copyOf(), mesh.indices.copyOf())
    }

    private fun triangle(indices: IntArray, at: Int, a: Int, b: Int, c: Int, windingCcw: Boolean) {
        indices[at] = a
        indices[at + 1] = if (windingCcw) b else c
        indices[at + 2] = if (windingCcw) c else b
    }

    private const val AXES = 3
    private const val MIN_SEGMENTS = 3
}
