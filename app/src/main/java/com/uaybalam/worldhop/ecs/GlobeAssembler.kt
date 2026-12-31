package com.uaybalam.worldhop.ecs

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.Resource
import com.pico.spatial.core.ecs.resource.ShaderGraphMaterial
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.math.Vector3
import com.uaybalam.worldhop.core.config.BasemapConfig
import com.uaybalam.worldhop.core.config.GlobeGeometry
import com.uaybalam.worldhop.core.config.LevelSpecs
import com.uaybalam.worldhop.core.config.ReliefConfig
import com.uaybalam.worldhop.core.globe.MarkerFade
import com.uaybalam.worldhop.core.globe.ZoomGeometry
import com.uaybalam.worldhop.core.math.GlobeMath
import com.uaybalam.worldhop.core.math.LatLon
import com.uaybalam.worldhop.core.math.Vec3
import com.uaybalam.worldhop.core.mesh.Hemisphere
import com.uaybalam.worldhop.core.mesh.TerrainGlobe
import com.uaybalam.worldhop.core.mesh.TerrainGlobeBuilder
import com.uaybalam.worldhop.core.terrain.GlobeHeights
import com.uaybalam.worldhop.core.terrain.HeightField
import com.uaybalam.worldhop.core.terrain.RampStop
import com.uaybalam.worldhop.core.terrain.ReliefLight
import com.uaybalam.worldhop.core.terrain.TerrainSlopes
import com.uaybalam.worldhop.data.basemap.BasemapSource
import com.uaybalam.worldhop.data.basemap.TerrainSource
import com.uaybalam.worldhop.log.GhLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import com.pico.spatial.core.math.Quat as SdkQuat

interface GlobeHandle {
    val geometry: GlobeGeometry

    val root: Entity

    val l0Group: Entity

    val shownFocus: LatLon
}

class GlobeBuildStats(val triangles: Int, val textures: Int, val imagery: String, val relief: String)

class GlobeAssembler(
    override val geometry: GlobeGeometry,
    private val basemap: BasemapSource,
    private val fade: FadeMaterial? = null,
    private val terrain: () -> TerrainSource? = { null },
    private val surface: SurfaceMaterial? = null,
    private val relief: ReliefTuning = ReliefTuning(),
    private val sharp: SharpTextures? = null,
    private val prefersSharp: () -> Boolean = { true },
) : GlobeHandle {
    private val zoom = ZoomGeometry(geometry)
    private var rootEntity: Entity? = null
    private var l0Entity: Entity? = null
    private val markerRoots = arrayOfNulls<Entity>(LevelSpecs.ALL.size)
    private val focusDir = DoubleArray(AXES)
    private val lightDir = DoubleArray(AXES)
    private val viewDir = doubleArrayOf(0.0, 0.0, 1.0)
    private val lightOrientation = DoubleArray(QUAT)
    private var hemispheres: List<Entity> = emptyList()
    private var look: SurfaceLook? = null
    private var globeMesh: MeshResource? = null

    private var textures: Textures? = null

    private var shadeLevel = 0

    var terrainGlobe: TerrainGlobe? = null
        private set

    var heights: GlobeHeights? = null
        private set

    var surfaceMaterial: ShaderGraphMaterial? = null
        private set
    private var hitEntity: Entity? = null
    private var hitShape: ShapeResource? = null
    private val resources = mutableListOf<Resource>()

    override val root: Entity get() = checkNotNull(rootEntity) { "globe not built" }
    override val l0Group: Entity get() = checkNotNull(l0Entity) { "globe not built" }

    val l0Markers: Entity get() = markerRoot(0)

    fun markerRoot(level: Int): Entity = checkNotNull(markerRoots[level]) { "globe not built" }

    override var shownFocus: LatLon = LatLon(0.0, 0.0)
        private set

    var shownPose: ZoomGeometry.Pose = ZoomGeometry.Pose(scale = 1.0)
        private set

    val isBuilt: Boolean get() = l0Entity != null

    suspend fun build(content: SpatialViewContent, focus: LatLon): GlobeBuildStats {
        val prepared =
            coroutineScope {
                val waited = async { if (prefersSharp()) sharp?.await(BasemapConfig.SHARP_WAIT_MS) ?: SharpTextures.Loaded.NONE else SharpTextures.Loaded.NONE }
                val shape = withContext(Dispatchers.Default) { prepareShape() }
                val loaded = waited.await()
                withContext(Dispatchers.Default) { shape.withTextures(loaded, prepareTextures(t0Imagery = loaded.imagery == null, t0Relief = loaded.relief == null, shape.world)) }
            }
        val sharpSet = prepared.sharp
        val lit = surface?.takeIf { (prepared.terrainBitmap != null || sharpSet.relief != null) && it.load(prepared.rampStops) }

        val offMain = withContext(Dispatchers.Default) { runCatching { createResources(prepared) } }
        val created = offMain.getOrNull() ?: createResources(prepared)
        resources += created.mesh
        val worn = Textures.of(sharpSet, created, prepared, basemap.sourceName)
        textures = worn

        val mainStartNs = SystemClock.elapsedRealtimeNanos()
        val l0 = Entity().apply { transform.setQuaternion(rotationFor(focus)) }
        var triangles = 0
        val shaded =
            worn.terrain?.let { terrainTexture ->
                lit?.acquire()?.also { lit.configure(it, worn.albedo, terrainTexture, shadeAt(0, 0, 1.0), worn.reliefSharp) }
            }
        surfaceMaterial = shaded
        val material = SurfaceLook(worn.albedo, shaded).also { look = it }.first(relief.on)
        hemispheres = listOf(Entity().apply { components.set(ModelComponent(created.mesh, material)) }.also { l0.addChild(it) })
        triangles += prepared.globe.mesh.triangleCount
        globeMesh = created.mesh
        terrainGlobe = prepared.globe
        heights = prepared.heights
        for (level in LevelSpecs.ALL.indices) {
            val shrink = (1.0 / zoom.pose(level).scale).toFloat()
            markerRoots[level] =
                Entity().apply {
                    if (level > 0) {
                        transform.setScaleVector(Vector3(shrink, shrink, shrink))
                        enabled = false
                    }
                }.also { l0.addChild(it) }
        }
        val globeRoot = Entity().apply { transform.setPosition(Vector3(0f, geometry.contentCenterYM.toFloat(), 0f)) }
        globeRoot.addChild(l0)
        content.addEntity(globeRoot)
        rootEntity = globeRoot
        l0Entity = l0
        shownFocus = focus
        setFadeFocus(focus)
        setLight(focus)
        setHitSphere(geometry.r0M)
        val mainMs = (SystemClock.elapsedRealtimeNanos() - mainStartNs) / NANOS_PER_MS
        GhLog.evt(
            "probe_mesh_thread",
            "main_ms" to mainMs,
            "mesh_ms" to created.meshMs,
            "texture_ms" to created.textureMs,
            "resources_thread" to if (offMain.isSuccess) "default" else "main",
            "off_main_error" to offMain.exceptionOrNull()?.javaClass?.simpleName,
        )
        return GlobeBuildStats(triangles = triangles, textures = if (worn.terrain != null) 2 else 1, imagery = worn.imagerySource, relief = worn.reliefSource)
    }

    private fun createResources(prepared: Prepared): CreatedResources {
        val meshStart = SystemClock.elapsedRealtimeNanos()
        val mesh = MeshFactory.resource(prepared.model, MESH_NAME)
        val textureStart = SystemClock.elapsedRealtimeNanos()
        val texture = prepared.bitmap?.let { TextureResource.create(it) }
        val terrainTexture = prepared.terrainBitmap?.let { TextureResource.create(it) }
        val end = SystemClock.elapsedRealtimeNanos()
        return CreatedResources(
            mesh = mesh,
            texture = texture,
            terrain = terrainTexture,
            meshMs = (textureStart - meshStart) / NANOS_PER_MS,
            textureMs = (end - textureStart) / NANOS_PER_MS,
        )
    }

    suspend fun useSource(sharpOn: Boolean): Pair<String, String>? {
        val surfaceEntity = hemispheres.firstOrNull() ?: return null
        val sharpSet = if (sharpOn) sharp?.await(0) ?: SharpTextures.Loaded.NONE else SharpTextures.Loaded.NONE
        val prepared = withContext(Dispatchers.Default) { prepareTextures(t0Imagery = sharpSet.imagery == null, t0Relief = sharpSet.relief == null) }
        val created = MeshFactory.offMain { prepared.first?.let { TextureResource.create(it) } to prepared.second?.let { TextureResource.create(it) } }
        val worn = Textures.of(sharpSet, created.first, created.second, prepared.first, prepared.second, basemap.sourceName)
        val previous = textures
        textures = worn
        val shaded = surfaceMaterial
        val terrainTexture = worn.terrain
        if (shaded != null && terrainTexture != null) {
            surface?.setTextures(shaded, worn.albedo, terrainTexture, worn.reliefSharp)
            surface?.setRelief(shaded, shadeAt(shadeLevel, shadeLevel, 1.0))
        }
        look = SurfaceLook(worn.albedo, shaded.takeIf { terrainTexture != null }).also { newLook ->
            surfaceEntity.components[ModelComponent::class.java]?.materials?.set(0, newLook.first(relief.on))
        }
        previous?.release()
        return worn.imagerySource to worn.reliefSource
    }

    val sources: Pair<String, String> get() = textures?.let { it.imagerySource to it.reliefSource } ?: (SOURCE_NONE to SOURCE_NONE)

    private fun shadeAt(
        from: Int,
        to: Int,
        progress: Double,
    ): Double = relief.shade.during(from, to, progress, sharp = textures?.reliefSharp == true)

    fun showShade(
        from: Int,
        to: Int,
        progress: Double,
    ) {
        if (progress >= 1.0) shadeLevel = to
        val shown = surfaceMaterial ?: return
        surface?.setRelief(shown, shadeAt(from, to, progress))
    }

    fun applyFocus(focus: LatLon) {
        shownFocus = focus
        l0Entity?.transform?.setQuaternion(rotationFor(focus))
        setFadeFocus(focus)
        setLight(focus)
    }

    fun applyOrientation(q: DoubleArray) {
        l0Entity?.transform?.setQuaternion(SdkQuat(q[0].toFloat(), q[1].toFloat(), q[2].toFloat(), q[3].toFloat()))
        setLight(q)
        val shown = fade ?: return
        MarkerFade.focusDirInto(q, focusDir)
        shown.setFocus(focusDir[0].toFloat(), focusDir[1].toFloat(), focusDir[2].toFloat())
    }

    fun setLight(focus: LatLon) {
        GlobeMath.orientationInto(focus.lat, focus.lon, lightOrientation)
        setLight(lightOrientation)
    }

    private fun setLight(q: DoubleArray) {
        val shown = surface ?: return
        ReliefLight.globeDirInto(q, lightDir, relief.light)
        shown.setLight(lightDir[0].toFloat(), lightDir[1].toFloat(), lightDir[2].toFloat())
        ReliefLight.globeDirInto(q, viewDir, VIEW_AXIS)
        shown.setView(viewDir[0].toFloat(), viewDir[1].toFloat(), viewDir[2].toFloat())
    }

    fun glintAt(): LatLon = GlobeMath.latLonOf(Vec3(lightDir[0] + viewDir[0], lightDir[1] + viewDir[1], lightDir[2] + viewDir[2]).normalized())

    fun setRelief(on: Boolean) {
        look?.set(on, hemispheres)
    }

    suspend fun setRise(rise: Double): TerrainGlobe? {
        val surfaceEntity = hemispheres.firstOrNull() ?: return null
        val globe = withContext(Dispatchers.Default) { TerrainGlobeBuilder.build(heights, geometry.r0M, rise) }
        val mesh = MeshFactory.offMain { MeshFactory.resource(MeshFactory.model(globe.mesh), MESH_NAME) }
        surfaceEntity.components[ModelComponent::class.java]?.mesh = mesh
        globeMesh?.let { resources.remove(it) }
        resources += mesh
        globeMesh = mesh
        terrainGlobe = globe
        return globe
    }

    fun setDataSrgb(on: Boolean) {
        val shown = surfaceMaterial ?: return
        surface?.setDataSrgb(shown, on)
    }

    fun refreshShade() = showShade(shadeLevel, shadeLevel, 1.0)

    val reliefSharp: Boolean get() = textures?.reliefSharp == true

    private fun setFadeFocus(focus: LatLon) {
        val shown = fade ?: return
        val f = GlobeMath.unit(focus)
        shown.setFocus(f.x.toFloat(), f.y.toFloat(), f.z.toFloat())
    }

    fun applyZoom(pose: ZoomGeometry.Pose) {
        shownPose = pose
        val scale = pose.scale.toFloat()
        l0Entity?.transform?.setScaleVector(Vector3(scale, scale, scale))
    }

    fun setHitSphere(radiusM: Double) {
        val parent = rootEntity ?: return
        hitEntity?.destroy()
        hitShape?.close()
        val shape = ShapeResource.createSphere(radiusM.toFloat())
        hitShape = shape
        hitEntity =
            Entity().apply {
                components.set(CollisionComponent(listOf(shape), PhysicsMaterialResource()))
                components.set(InteractableComponent())
            }.also { parent.addChild(it) }
    }

    fun contains(entity: Entity): Boolean {
        if (entity === hitEntity) return true
        val target = l0Entity ?: return false
        var current: Entity? = entity
        while (current != null) {
            if (current === target) return true
            current = current.getParent()
        }
        return false
    }

    fun dispose() {
        rootEntity?.destroy()
        rootEntity = null
        l0Entity = null
        markerRoots.fill(null)
        hitEntity = null
        hitShape?.let { runCatching { it.close() } }
        hitShape = null
        hemispheres = emptyList()
        globeMesh = null
        terrainGlobe = null
        heights = null
        surfaceMaterial?.let { surface?.release(it) }
        surfaceMaterial = null
        look = null
        textures?.release()
        textures = null
        resources.forEach { runCatching { it.close() } }
        resources.clear()
    }

    private fun prepareShape(): Shape {
        val source = terrain()
        val world = source?.let { runCatching { it.world() }.onFailure { e -> GhLog.evt("terrain_failed", "reason" to e.javaClass.simpleName) }.getOrNull() }
        val globeHeights = world?.let { GlobeHeights(it) }
        val globe = TerrainGlobeBuilder.build(globeHeights, geometry.r0M, relief.rise)
        return Shape(MeshFactory.model(globe.mesh), globe, globeHeights, world, source?.rampStops.orEmpty())
    }

    private class Shape(val model: MeshModel, val globe: TerrainGlobe, val heights: GlobeHeights?, val world: HeightField?, val rampStops: List<RampStop>) {
        fun withTextures(
            sharp: SharpTextures.Loaded,
            t0: Pair<Bitmap?, Bitmap?>,
        ) = Prepared(t0.first, model, globe, heights, t0.second, rampStops, sharp)
    }

    private fun prepareTextures(
        t0Imagery: Boolean,
        t0Relief: Boolean,
        world: HeightField? = if (t0Relief) terrain()?.let { runCatching { it.world() }.getOrNull() } else null,
    ): Pair<Bitmap?, Bitmap?> {
        val bitmap =
            if (t0Imagery) {
                val start = SystemClock.elapsedRealtime()
                joined(Hemisphere.entries.map { basemap.hemisphere(it) }).also {
                    GhLog.evt("basemap_ready", "source" to basemap.sourceName, "ms" to SystemClock.elapsedRealtime() - start)
                }
            } else {
                null
            }
        val terrainBitmap =
            if (t0Relief) world?.let { Bitmap.createBitmap(TerrainSlopes.texture(it, ReliefConfig.SLOPE_MAX_WORLD), it.width, it.height, Bitmap.Config.ARGB_8888) } else null
        return bitmap to terrainBitmap
    }

    private fun joined(halves: List<Bitmap>): Bitmap {
        val world = Bitmap.createBitmap(halves.sumOf { it.width }, halves.first().height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(world)
        var left = 0f
        for (half in halves) {
            canvas.drawBitmap(half, left, 0f, null)
            left += half.width
            half.recycle()
        }
        return world
    }

    private class Prepared(
        val bitmap: Bitmap?,
        val model: MeshModel,
        val globe: TerrainGlobe,
        val heights: GlobeHeights?,
        val terrainBitmap: Bitmap?,
        val rampStops: List<RampStop>,
        val sharp: SharpTextures.Loaded,
    )

    private class CreatedResources(
        val mesh: MeshResource,
        val texture: TextureResource?,
        val terrain: TextureResource?,
        val meshMs: Double,
        val textureMs: Double,
    )

    private class Textures(
        val albedo: TextureResource,
        val terrain: TextureResource?,
        val reliefSharp: Boolean,
        val imagerySource: String,
        val reliefSource: String,
        private val owned: List<TextureResource>,
        private val bitmaps: List<Bitmap>,
    ) {
        fun release() {
            owned.forEach { runCatching { it.close() } }
            bitmaps.forEach { it.recycle() }
        }

        companion object {
            fun of(
                sharp: SharpTextures.Loaded,
                created: CreatedResources,
                prepared: Prepared,
                t0Name: String,
            ): Textures = of(sharp, created.texture, created.terrain, prepared.bitmap, prepared.terrainBitmap, t0Name)

            fun of(
                sharp: SharpTextures.Loaded,
                t0Texture: TextureResource?,
                t0Terrain: TextureResource?,
                t0Bitmap: Bitmap?,
                t0TerrainBitmap: Bitmap?,
                t0Name: String,
            ): Textures {
                val albedo = sharp.imagery ?: checkNotNull(t0Texture) { "neither the sharp imagery nor t0's" }
                val terrain = sharp.relief ?: t0Terrain
                return Textures(
                    albedo = albedo,
                    terrain = terrain,
                    reliefSharp = sharp.relief != null,
                    imagerySource = if (sharp.imagery != null) SOURCE_SHARP else t0Name,
                    reliefSource = if (sharp.relief != null) SOURCE_SHARP else if (t0Terrain != null) SOURCE_T0 else SOURCE_NONE,
                    owned = listOfNotNull(t0Texture, t0Terrain),
                    bitmaps = listOfNotNull(t0Bitmap, t0TerrainBitmap),
                )
            }
        }
    }

    private companion object {
        const val NANOS_PER_MS = 1_000_000.0
        const val MESH_NAME = "globe_terrain"
        const val AXES = 3
        const val QUAT = 4

        const val SOURCE_SHARP = "sharp"
        const val SOURCE_T0 = "t0"
        const val SOURCE_NONE = "none"

        val VIEW_AXIS = Vec3(0.0, 0.0, 1.0)

        fun rotationFor(focus: LatLon): SdkQuat {
            val q = GlobeMath.orientation(focus)
            return SdkQuat(q.x.toFloat(), q.y.toFloat(), q.z.toFloat(), q.w.toFloat())
        }
    }
}
