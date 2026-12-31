package com.uaybalam.worldhop.ecs

import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Vector3
import com.uaybalam.worldhop.config.GlobeVisualConfig
import com.uaybalam.worldhop.core.config.GlobeGeometry
import com.uaybalam.worldhop.core.config.RouteConfig
import com.uaybalam.worldhop.core.globe.Route
import com.uaybalam.worldhop.core.math.LatLon
import com.uaybalam.worldhop.core.mesh.PlaneTrack
import com.uaybalam.worldhop.core.mesh.RouteArcBuilder
import com.uaybalam.worldhop.log.GhLog
import com.pico.spatial.core.math.Quat as SdkQuat

class RouteAssembler(private val geometry: GlobeGeometry) {
    private var root: Entity? = null
    private var arc: Entity? = null
    private var material: UnlitMaterial? = null
    private var mesh: MeshResource? = null
    private var steps: List<MeshModel> = emptyList()
    private var bounds: BoundingBox? = null
    private var shownStep = -1
    private var plane: Entity? = null
    private var planeLoaded = false
    private var track: PlaneTrack? = null
    private var built: Route? = null
    private var builtScale = 1.0
    private var builtLift: ((LatLon) -> Double)? = null

    var lift: (LatLon) -> Double = { 0.0 }
    private var growStartMs = NOT_RUNNING
    private var flyStartMs = NOT_RUNNING
    private val pose = DoubleArray(PlaneTrack.POSE_SIZE)

    val animating: Boolean get() = growStartMs != NOT_RUNNING || flyStartMs != NOT_RUNNING

    suspend fun show(globe: GlobeHandle, route: Route, reduceMotion: Boolean, now: () -> Long, scale: Double = 1.0) {
        if (!route.sameAirports(built) || scale != builtScale || lift !== builtLift) build(globe, route, scale)
        root?.enabled = true
        if (reduceMotion) park() else grow(now())
    }

    fun hide() {
        root?.enabled = false
        growStartMs = NOT_RUNNING
        flyStartMs = NOT_RUNNING
    }

    fun clear() = dispose()

    fun tick(nowMs: Long) {
        if (growStartMs != NOT_RUNNING) {
            val elapsed = nowMs - growStartMs
            if (elapsed >= RouteConfig.ARC_GROW_MS) {
                fly(nowMs)
            } else {
                showStep((elapsed * RouteConfig.ARC_GROW_STEPS / RouteConfig.ARC_GROW_MS).toInt().coerceIn(0, steps.lastIndex))
            }
        }
        if (flyStartMs != NOT_RUNNING) place(PlaneTrack.tAt(nowMs - flyStartMs))
    }

    fun dispose() {
        root?.destroy()
        root = null
        arc = null
        plane = null
        planeLoaded = false
        mesh = null
        steps = emptyList()
        bounds = null
        shownStep = -1
        material = null
        track = null
        built = null
        builtScale = 1.0
        builtLift = null
        growStartMs = NOT_RUNNING
        flyStartMs = NOT_RUNNING
    }

    private fun grow(nowMs: Long) {
        flyStartMs = NOT_RUNNING
        plane?.enabled = false
        showStep(0)
        growStartMs = nowMs
    }

    private fun fly(nowMs: Long) {
        growStartMs = NOT_RUNNING
        showStep(steps.lastIndex)
        flyStartMs = nowMs
        place(0.0)
        plane?.enabled = true
        GhLog.evt("plane_started")
    }

    private fun park() {
        growStartMs = NOT_RUNNING
        flyStartMs = NOT_RUNNING
        showStep(steps.lastIndex)
        place(RouteConfig.PLANE_PARKED_T)
        plane?.enabled = true
        GhLog.evt("plane_parked")
    }

    private fun showStep(step: Int) {
        val shown = mesh ?: return
        if (step == shownStep || step !in steps.indices) return
        shown.replaceWithMeshModel(steps[step], bounds)
        arc?.components?.get(ModelComponent::class.java)?.mesh = shown
        shownStep = step
    }

    private fun place(t: Double) {
        val entity = plane ?: return
        val track = track ?: return
        track.poseInto(t, pose)
        entity.transform
            .setPosition(Vector3(pose[0].toFloat(), pose[1].toFloat(), pose[2].toFloat()))
            .setQuaternion(SdkQuat(pose[3].toFloat(), pose[4].toFloat(), pose[5].toFloat(), pose[6].toFloat()))
    }

    private suspend fun build(globe: GlobeHandle, route: Route, scale: Double) {
        val shrink = 1.0 / scale
        val raise = lift
        val routeArc = RouteArcBuilder.arc(route.from.latLon, route.to.latLon, geometry, shrink, raise(route.from.latLon), raise(route.to.latLon))
        val (models, full) =
            MeshFactory.offMain {
                val models =
                    (1..RouteConfig.ARC_GROW_STEPS).map { step ->
                        val segments = RouteConfig.ARC_SEGMENTS * step / RouteConfig.ARC_GROW_STEPS
                        MeshFactory.model(RouteArcBuilder.tube(routeArc, segments, geometry, shrink = shrink))
                    }
                models to MeshFactory.resource(models.last(), MESH_NAME)
            }
        val group = root ?: Entity().also { root = it }.also { globe.l0Group.addChild(it) }
        val shownMaterial =
            material ?: UnlitMaterial.create(BlendingMode.TRANSPARENT).apply {
                setBaseColor(color4(GlobeVisualConfig.ROUTE_ARC))
                setOpacity(GlobeVisualConfig.ROUTE_ARC_ALPHA)
            }.also { material = it }
        val current = arc
        if (current == null) {
            arc = Entity().apply { components.set(ModelComponent(full, shownMaterial)) }.also { group.addChild(it) }
        } else {
            current.components[ModelComponent::class.java]?.mesh = full
        }
        mesh = full
        steps = models
        bounds = full.getBoundingBox()
        shownStep = models.lastIndex
        track = PlaneTrack(routeArc)
        built = route
        builtScale = scale
        builtLift = raise
        if (!planeLoaded) {
            planeLoaded = true
            plane =
                PlaneLoader.load()?.also {
                    it.enabled = false
                    group.addChild(it)
                }
        }
        val length = (RouteConfig.PLANE_LEN_M * geometry.scale * shrink / RouteConfig.PLANE_MODEL_LEN).toFloat()
        plane?.transform?.setScaleVector(Vector3(length, length, length))
    }

    private companion object {
        const val NOT_RUNNING = -1L
        const val MESH_NAME = "route"
    }
}
