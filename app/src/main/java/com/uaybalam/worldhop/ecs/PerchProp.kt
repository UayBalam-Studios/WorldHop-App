package com.uaybalam.worldhop.ecs

import android.os.SystemClock
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.math.Vector3
import com.uaybalam.worldhop.core.config.CompanionConfig
import com.uaybalam.worldhop.core.math.Vec3
import com.uaybalam.worldhop.log.GhLog
import kotlin.math.atan2
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

class PerchProp {
    val root = Entity()

    val chupi = CompanionProp()

    private val stand = Entity().also { root.addChild(it) }
    private var branch: Entity? = null
    private var fade: OpacityControllerComponent? = null

    var feet: Vec3 = DEFAULT_FEET
        private set

    val loaded: Boolean get() = branch != null && chupi.loaded

    init {
        stand.transform.setPosition(Vector3(0f, FLOOR_Y.toFloat(), 0f))
        stand.enabled = false
        root.addChild(chupi.root)
    }

    fun attach(content: SpatialViewContent) {
        content.addEntity(root)
    }

    suspend fun load(): Boolean {
        if (loaded) return true
        val start = SystemClock.elapsedRealtime()
        val uri = CompanionConfig.PERCH_MODEL_URI
        val offMain = withContext(Dispatchers.IO + NonCancellable) { runCatching { Entity.load(uri) } }
        val entity = offMain.getOrNull() ?: withContext(NonCancellable) { runCatching { Entity.loadSuspend(uri) }.getOrNull() }
        if (entity == null) {
            GhLog.evt("perch_load_failed", "part" to "branch", "reason" to offMain.exceptionOrNull()?.javaClass?.simpleName)
            return false
        }
        if (!currentCoroutineContext().isActive) {
            entity.destroy()
            return false
        }
        stand.addChild(entity)
        branch = entity
        fade = OpacityControllerComponent(0f).also(stand.components::set)
        val node = runCatching { entity.findEntity(CompanionConfig.PERCH_POINT_NODE)?.convertPositionTo(Vector3(0f, 0f, 0f), root) }.getOrNull()?.toVec3()
        feet = node?.takeIf { (it - DEFAULT_FEET).length() < NODE_TRUST_M } ?: DEFAULT_FEET
        if (!chupi.load()) {
            GhLog.evt("perch_load_failed", "part" to "chupi")
            return false
        }
        GhLog.evt(
            "perch_loaded",
            "ms" to SystemClock.elapsedRealtime() - start,
            "thread" to if (offMain.isSuccess) "io" else "main",
            "feet" to fmt(feet),
            "node" to (node?.let(::fmt) ?: "-"),
        )
        return true
    }

    fun setBranchOpacity(alpha: Float) {
        val f = fade ?: return
        if (alpha <= 0f) {
            stand.enabled = false
            f.opacity = 0f
        } else {
            stand.enabled = true
            f.opacity = alpha.coerceAtMost(1f)
        }
    }

    fun toRoom(local: Vec3, stage: Entity): Vec3? =
        runCatching { root.convertPositionTo(Vector3(local.x.toFloat(), local.y.toFloat(), local.z.toFloat()), stage) }.getOrNull()?.toVec3()

    fun yawInRoom(stage: Entity): Double? {
        val o = toRoom(Vec3.ZERO, stage) ?: return null
        val z = toRoom(Vec3(0.0, 0.0, 1.0), stage) ?: return null
        val dx = z.x - o.x
        val dz = z.z - o.z
        return if (dx * dx + dz * dz < 1e-8) null else atan2(dx, dz)
    }

    fun chupiBounds(): Pair<Vec3, Vec3>? =
        runCatching {
            val b = chupi.holder.getVisualBounds(root, recursive = true)
            b.min.toVec3() to b.max.toVec3()
        }.getOrNull()

    fun destroy() {
        chupi.destroy()
        branch?.destroy()
        branch = null
        root.destroy()
    }

    private fun Vector3.toVec3() = Vec3(x.toDouble(), y.toDouble(), z.toDouble())

    private fun fmt(v: Vec3) = String.format(java.util.Locale.US, "%.3f,%.3f,%.3f", v.x, v.y, v.z)

    companion object {
        val FLOOR_Y: Double = -CompanionConfig.PERCH_VOLUME_H_M / 2.0 + CompanionConfig.PERCH_FLOOR_CLEAR_M

        val DEFAULT_FEET = Vec3(CompanionConfig.PERCH_POINT_X_M, FLOOR_Y + CompanionConfig.PERCH_POINT_Y_M, CompanionConfig.PERCH_POINT_Z_M)

        const val NODE_TRUST_M = 0.05
    }
}
