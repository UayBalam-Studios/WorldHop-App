package com.uaybalam.worldhop.ui.volumes.globe

import com.pico.spatial.core.ecs.Entity
import com.uaybalam.worldhop.core.config.GlobeConfig
import com.uaybalam.worldhop.core.globe.GlobeEffect
import com.uaybalam.worldhop.core.globe.OrientationAnimator
import com.uaybalam.worldhop.core.globe.ZoomGeometry
import com.uaybalam.worldhop.core.math.LatLon
import com.uaybalam.worldhop.ecs.GlobeAssembler
import com.uaybalam.worldhop.ecs.LevelFade
import com.uaybalam.worldhop.log.GhLog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class LevelCounts(val triangles: Int, val dots: Int, val labels: Int)

interface LevelLayers {
    fun root(level: Int): Entity

    suspend fun prepare(level: Int)

    fun counts(level: Int): LevelCounts

    fun onShown(level: Int)
}

class LevelDirector(
    private val scope: CoroutineScope,
    private val globe: GlobeAssembler,
    private val zoom: ZoomGeometry,
    private val clock: () -> Long,
    private val layers: LevelLayers,
    private val onAnimationChanged: () -> Unit,
    private val onGrowing: (Boolean) -> Unit,
    private val onVolume: (sideM: Double) -> Unit,
    private val onDone: (level: Int, focus: LatLon) -> Unit,
) {
    private class Target(val rebuild: GlobeEffect.Rebuild, val requestedMs: Long)

    private class Growth(val fromLevel: Int, val toLevel: Int, val turn: OrientationAnimator, val startMs: Long, val durationMs: Long)

    private var posedLevel = 0

    private var markersLevel: Int? = 0
    private var pending: Target? = null
    private var job: Job? = null
    private var growth: Growth? = null
    private var grown: CompletableDeferred<Unit>? = null
    private var fade: LevelFade? = null
    private var fadeEnded: CompletableDeferred<Unit>? = null
    private var disposed = false
    private val orientation = DoubleArray(QUAT_SIZE)

    val growing: Boolean get() = growth != null

    val animating: Boolean get() = growth != null || fade != null

    fun request(rebuild: GlobeEffect.Rebuild) {
        if (disposed) return
        pending = Target(rebuild, clock())
        if (job?.isActive == true) return
        job =
            scope.launch {
                while (true) {
                    val next = pending ?: break
                    pending = null
                    run(next)
                }
            }
    }

    fun tick(nowMs: Long) {
        growth?.let { step(it, nowMs) }
        val running = fade ?: return
        if (running.tick(nowMs)) fadeEnded?.complete(Unit)
    }

    fun dispose() {
        disposed = true
        pending = null
        job?.cancel()
        growth = null
        grown = null
        fade = null
        fadeEnded = null
    }

    private suspend fun run(target: Target) {
        val (level, focus, instant) = target.rebuild
        if (level != posedLevel) {
            markersLevel?.let { layers.root(it).enabled = false }
            markersLevel = null
        }
        val done = startGrowth(posedLevel, level, focus, instant)
        layers.prepare(level)
        done.await()
        if (disposed || pending != null) return
        globe.setHitSphere(zoom.radiusM(level))
        val counts = layers.counts(level)
        ready(target, counts.triangles, counts.dots, counts.labels)
        layers.onShown(level)
        if (markersLevel != level) {
            markersLevel = level
            crossfade(listOf(layers.root(level)), instant)
        }
        onDone(level, focus)
    }

    private fun startGrowth(fromLevel: Int, toLevel: Int, focus: LatLon, instant: Boolean): CompletableDeferred<Unit> {
        if (zoom.volumeM(toLevel) > zoom.volumeM(fromLevel)) onVolume(zoom.volumeM(toLevel))
        val done = CompletableDeferred<Unit>()
        val running = Growth(fromLevel, toLevel, OrientationAnimator(globe.shownFocus, focus), clock(), if (instant) 0L else GlobeConfig.ZOOM_GROW_MS)
        growth = running
        grown = done
        onAnimationChanged()
        onGrowing(true)
        if (instant) step(running, clock())
        return done
    }

    private fun step(running: Growth, nowMs: Long) {
        val t = if (running.durationMs <= 0L) 1.0 else ((nowMs - running.startMs).toDouble() / running.durationMs).coerceIn(0.0, 1.0)
        globe.applyZoom(zoom.poseAt(running.fromLevel, running.toLevel, t))
        globe.showShade(running.fromLevel, running.toLevel, zoom.progressAt(t))
        running.turn.sampleInto((t * running.turn.durationMs).toLong(), orientation)
        globe.applyOrientation(orientation)
        if (t >= 1.0) {
            globe.applyFocus(running.turn.to)
            onVolume(zoom.volumeM(running.toLevel))
            posedLevel = running.toLevel
            growth = null
            onAnimationChanged()
            onGrowing(false)
            grown?.complete(Unit)
        }
    }

    private suspend fun crossfade(incoming: List<Entity>, instant: Boolean) {
        if (instant || !GlobeConfig.FADE_IN_PLACE) {
            incoming.forEach { it.enabled = true }
            return
        }
        val running = LevelFade(incoming, emptyList(), clock())
        val ended = CompletableDeferred<Unit>()
        incoming.forEach { it.enabled = true }
        fade = running
        fadeEnded = ended
        onAnimationChanged()
        try {
            ended.await()
        } finally {
            if (!disposed) {
                running.finish()
                fade = null
                fadeEnded = null
                onAnimationChanged()
            }
        }
    }

    private fun ready(target: Target, triangles: Int, dots: Int, labels: Int) {
        GhLog.evt(
            "globe_level_ready",
            "level" to target.rebuild.level,
            "ms" to clock() - target.requestedMs,
            "tris" to triangles,
            "dots" to dots,
            "labels" to labels,
            "collider" to "sphere",
        )
    }

    private companion object {
        const val QUAT_SIZE = 4
    }
}
