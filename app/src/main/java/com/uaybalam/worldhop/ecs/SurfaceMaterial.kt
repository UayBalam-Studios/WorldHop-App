package com.uaybalam.worldhop.ecs

import android.graphics.Bitmap
import android.os.SystemClock
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.ShaderGraphMaterial
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.math.Vector3
import com.uaybalam.worldhop.core.config.OceanConfig
import com.uaybalam.worldhop.core.config.ReliefConfig
import com.uaybalam.worldhop.core.ocean.OceanInput
import com.uaybalam.worldhop.core.ocean.OceanLook
import com.uaybalam.worldhop.core.terrain.OceanRamp
import com.uaybalam.worldhop.core.terrain.PolarBias
import com.uaybalam.worldhop.core.terrain.RampStop
import com.uaybalam.worldhop.log.GhLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class SurfaceMaterial(
    private val bundle: MaterialBundle,
    private val ocean: OceanTuning,
) {
    private val free = ArrayDeque<ShaderGraphMaterial>()
    private val inUse = ArrayList<ShaderGraphMaterial>()
    private val pool = Mutex()
    private val failedParams = mutableSetOf<String>()
    private var loaded = false
    private var failed = false
    private var light = Vector3(LIGHT_DEFAULT, LIGHT_DEFAULT, LIGHT_DEFAULT)
    private var view = Vector3(0f, 0f, 1f)

    private var polarFromDeg = ReliefConfig.POLAR_BIAS_FROM_DEG
    private var polarMaxMips = ReliefConfig.POLAR_BIAS_MAX
    private val phases = FloatArray(ocean.look.trains.size) { ocean.look.trains[it].phase0.toFloat() }
    private var warpOffset = Vector3(0f, 0f, 0f)

    var ramp: TextureResource? = null
        private set

    private var rampSharp: TextureResource? = null

    var parameterNames: List<String> = emptyList()
        private set

    val available: Boolean get() = loaded && !failed

    suspend fun load(stops: List<RampStop>): Boolean =
        pool.withLock {
            if (loaded || failed) return@withLock available
            val start = SystemClock.elapsedRealtime()
            var first: MaterialBundle.Attempt<ShaderGraphMaterial>? = null
            repeat(PRELOAD) {
                val attempt = bundle.load { ShaderGraphMaterial.loadFromAssetBundle(it, MATERIAL_PATH) }
                if (first == null) first = attempt
                attempt.value?.let { free += prepare(it) }
            }
            val opened = first
            if (free.isEmpty() || opened == null) {
                failed = true
                val error = opened?.error
                GhLog.evt("surface_material_failed", "reason" to error?.javaClass?.simpleName, "detail" to error?.message?.take(DETAIL_CHARS))
                return@withLock false
            }
            ramp = if (stops.isEmpty()) null else withContext(Dispatchers.Default) { rampTexture(stops, legacy = false) }
            rampSharp = if (stops.isEmpty()) null else withContext(Dispatchers.Default) { rampTexture(stops, legacy = true) }
            parameterNames = runCatching { free.first().getParameterNames().toList() }.getOrDefault(emptyList())
            loaded = true
            GhLog.evt(
                "surface_material_loaded",
                "ms" to SystemClock.elapsedRealtime() - start,
                "thread" to opened.thread,
                "attempts" to opened.attempts,
                "params" to parameterNames.joinToString(","),
                "instances" to free.size,
                "ramp" to stops.size,
            )
            true
        }

    suspend fun acquire(): ShaderGraphMaterial? =
        pool.withLock {
            if (!available) return@withLock null
            val material = free.removeFirstOrNull() ?: bundle.load { ShaderGraphMaterial.loadFromAssetBundle(it, MATERIAL_PATH) }.value?.let(::prepare)
            material?.also { inUse += it }
        }

    fun release(material: ShaderGraphMaterial) {
        if (inUse.remove(material)) free += material
    }

    fun configure(
        material: ShaderGraphMaterial,
        albedo: TextureResource,
        terrain: TextureResource,
        relief: Double,
        sharpRelief: Boolean,
    ) {
        setTextures(material, albedo, terrain, sharpRelief)
        set(material, PARAM_RAMP) { it.setParameter(PARAM_RAMP, if (ramp != null) 1f else 0f) }
        set(material, PARAM_GAIN) { it.setParameter(PARAM_GAIN, ReliefConfig.GAIN.toFloat()) }
        setRelief(material, relief)
        set(material, PARAM_LIGHT) { it.setParameter(PARAM_LIGHT, light) }
        applyPolar(material)
        applyOcean(material)
    }

    fun setPolarBias(fromDeg: Double, maxMips: Double) {
        polarFromDeg = fromDeg
        polarMaxMips = maxMips
        for (material in inUse) applyPolar(material)
    }

    private fun applyPolar(material: ShaderGraphMaterial) {
        val offset = PolarBias.offset(polarFromDeg).toFloat()
        val min = PolarBias.min(polarMaxMips).toFloat()
        set(material, PARAM_POLAR_OFFSET) { it.setParameter(PARAM_POLAR_OFFSET, offset) }
        set(material, PARAM_POLAR_MIN) { it.setParameter(PARAM_POLAR_MIN, min) }
    }

    fun setTextures(
        material: ShaderGraphMaterial,
        albedo: TextureResource,
        terrain: TextureResource,
        sharpRelief: Boolean,
    ) {
        val slopeMax = if (sharpRelief) ReliefConfig.SLOPE_MAX_SHARP else ReliefConfig.SLOPE_MAX_WORLD
        val dataSrgb = !sharpRelief && ReliefConfig.DATA_SRGB
        set(material, PARAM_ALBEDO) { it.setParameter(PARAM_ALBEDO, albedo) }
        set(material, PARAM_TERRAIN) { it.setParameter(PARAM_TERRAIN, terrain) }
        set(material, PARAM_SLOPE_MAX) { it.setParameter(PARAM_SLOPE_MAX, slopeMax.toFloat()) }
        set(material, PARAM_DATA_SRGB) { it.setParameter(PARAM_DATA_SRGB, if (dataSrgb) 1f else 0f) }
        (if (sharpRelief) rampSharp else ramp)?.let { texture -> set(material, PARAM_OCEAN_RAMP) { it.setParameter(PARAM_OCEAN_RAMP, texture) } }
    }

    fun setOceanMode() {
        val mode = ocean.mode.toFloat()
        for (material in inUse) set(material, OceanLook.OCEAN_MODE) { it.setParameter(OceanLook.OCEAN_MODE, mode) }
    }

    fun setOceanLook() {
        for (material in inUse) applyLook(material)
    }

    fun setView(
        x: Float,
        y: Float,
        z: Float,
    ) {
        view = Vector3(x, y, z)
        for (material in inUse) set(material, OceanLook.VIEW_DIR) { it.setParameter(OceanLook.VIEW_DIR, view) }
    }

    fun setWaves(
        phase: DoubleArray,
        warp: DoubleArray,
    ) {
        for (i in phases.indices) phases[i] = phase[i].toFloat()
        warpOffset = Vector3(warp[0].toFloat(), warp[1].toFloat(), warp[2].toFloat())
        for (material in inUse) applyWaves(material)
    }

    fun setRampProbe(on: Boolean, lo: Int = 0, hi: Int = OceanRamp.CODES - 1) {
        val texture =
            if (on) {
                val pixels = IntArray(OceanRamp.CODES) { code ->
                    val v = ((code - lo).toDouble() / (hi - lo)).coerceIn(0.0, 1.0)
                    val byte = ((if (ReliefConfig.DATA_SRGB) OceanRamp.linearToSrgb(v) else v) * 255).toInt().coerceIn(0, 255)
                    (0xFF shl 24) or (byte shl 16) or (byte shl 8) or byte
                }
                TextureResource.create(Bitmap.createBitmap(pixels, OceanRamp.CODES, 1, Bitmap.Config.ARGB_8888)).also { it.toGlobal() }
            } else {
                ramp
            } ?: return
        for (material in inUse) set(material, PARAM_OCEAN_RAMP) { it.setParameter(PARAM_OCEAN_RAMP, texture) }
    }

    fun setDataSrgb(material: ShaderGraphMaterial, on: Boolean) = set(material, PARAM_DATA_SRGB) { it.setParameter(PARAM_DATA_SRGB, if (on) 1f else 0f) }

    fun setRelief(material: ShaderGraphMaterial, relief: Double) = set(material, PARAM_RELIEF) { it.setParameter(PARAM_RELIEF, relief.toFloat()) }

    fun setLight(x: Float, y: Float, z: Float) {
        light = Vector3(x, y, z)
        for (material in inUse) set(material, PARAM_LIGHT) { it.setParameter(PARAM_LIGHT, light) }
    }

    private fun applyOcean(material: ShaderGraphMaterial) {
        set(material, OceanLook.OCEAN_MODE) { it.setParameter(OceanLook.OCEAN_MODE, ocean.mode.toFloat()) }
        applyLook(material)
        set(material, OceanLook.VIEW_DIR) { it.setParameter(OceanLook.VIEW_DIR, view) }
        set(material, OceanLook.WAVE_GAIN) { it.setParameter(OceanLook.WAVE_GAIN, 1f) }
        applyWaves(material)
    }

    private fun applyLook(material: ShaderGraphMaterial) {
        for (input in ocean.look.inputs()) {
            when (input) {
                is OceanInput.Scalar -> set(material, input.name) { it.setParameter(input.name, input.value.toFloat()) }
                is OceanInput.Triple ->
                    set(material, input.name) {
                        it.setParameter(input.name, Vector3(input.value.x.toFloat(), input.value.y.toFloat(), input.value.z.toFloat()))
                    }
            }
        }
    }

    private fun applyWaves(material: ShaderGraphMaterial) {
        for (i in phases.indices) {
            val name = PHASE_NAMES[i]
            set(material, name) { it.setParameter(name, phases[i]) }
        }
        set(material, OceanLook.WARP_OFFSET) { it.setParameter(OceanLook.WARP_OFFSET, warpOffset) }
    }

    private fun prepare(material: ShaderGraphMaterial): ShaderGraphMaterial =
        material.apply {
            toGlobal()
            setBlendingMode(BlendingMode.OPAQUE)
            setDepthWrite(true)
            setDepthTest(true)
            setCullingMode(MaterialCullingMode.BACK)
        }

    private fun rampTexture(stops: List<RampStop>, legacy: Boolean): TextureResource {
        val bitmap = Bitmap.createBitmap(OceanRamp.pixels(stops, ReliefConfig.DATA_SRGB, legacy), OceanRamp.CODES, 1, Bitmap.Config.ARGB_8888)
        return TextureResource.create(bitmap).also { it.toGlobal() }
    }

    private inline fun set(material: ShaderGraphMaterial, name: String, apply: (ShaderGraphMaterial) -> Unit) {
        if (name in failedParams) return
        runCatching { apply(material) }.onFailure { error ->
            if (failedParams.add(name)) GhLog.evt("surface_param_failed", "name" to name, "reason" to error.javaClass.simpleName)
        }
    }

    companion object {
        const val MATERIAL_PATH = "${MaterialBundle.SCENE}/Root/GlobeSurfaceCarrier/DefaultMaterial"

        const val PARAM_ALBEDO = "albedo"
        const val PARAM_TERRAIN = "terrain"
        const val PARAM_OCEAN_RAMP = "ocean_ramp"
        const val PARAM_LIGHT = "light_dir"
        const val PARAM_RELIEF = "relief"
        const val PARAM_GAIN = "relief_gain"
        const val PARAM_SLOPE_MAX = "slope_max"
        const val PARAM_RAMP = "ramp"
        const val PARAM_DATA_SRGB = "data_srgb"
        const val PARAM_POLAR_OFFSET = "polar_bias_offset"
        const val PARAM_POLAR_MIN = "polar_bias_min"

        private val PHASE_NAMES = Array(OceanConfig.TRAINS_PER_SET * 2) { OceanLook.wavePhase(it) }

        private const val PRELOAD = 1
        private const val DETAIL_CHARS = 120
        private const val LIGHT_DEFAULT = 0.577f
    }
}
