package com.uaybalam.worldhop.core.ocean

import com.uaybalam.worldhop.core.config.GlobeGeometry
import com.uaybalam.worldhop.core.config.OceanConfig
import com.uaybalam.worldhop.core.globe.MarkerFade.smoothstep
import com.uaybalam.worldhop.core.math.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

sealed interface OceanInput {
    val name: String

    data class Scalar(override val name: String, val value: Double) : OceanInput

    data class Triple(override val name: String, val value: Vec3) : OceanInput
}

data class WaveTrain(
    val cycles: Double,
    val rows: Double,
    val east: Double,
    val north: Double,
    val omega: Double,
    val phase0: Double,
    val eastward: Boolean,
    val wavelengthM: Double,
)

data class OceanLook(
    val waveSizeM: Double,
    val waveSpeed: Double,
    val waveHeight: Double,
    val glintStrength: Double,
    val glintSize: Double,
    val glintColor: Vec3,
    val shadeGain: Double,
    val circumferenceM: Double = 2 * PI * GlobeGeometry().r0M,
) {
    val trains: List<WaveTrain> by lazy {
        (0 until 2 * OceanConfig.TRAINS_PER_SET).map { index ->
            val eastward = index >= OceanConfig.TRAINS_PER_SET
            val i = index % OceanConfig.TRAINS_PER_SET
            val theta = (if (eastward) 0.0 else PI) + OceanConfig.SPREAD[i]
            val lambda = waveSizeM * (1 - OceanConfig.WAVELENGTH_STEP * i) * (1 + OceanConfig.WAVELENGTH_JITTER * sin(index * JITTER_FREQ))
            val cycles = floor(circumferenceM * cos(theta) / lambda + 0.5)
            val rows = 0.5 * circumferenceM * sin(theta) / lambda
            val amp = 1 / (1 + OceanConfig.AMP_STEP * i)
            WaveTrain(
                cycles = cycles,
                rows = rows,
                east = amp * lambda * cycles / circumferenceM,
                north = -amp * sin(theta),
                omega = sqrt(2 * PI / lambda) * waveSpeed * OceanConfig.SPEED_SCALE,
                phase0 = (index * OceanConfig.PHASE_STEP) % (2 * PI),
                eastward = eastward,
                wavelengthM = lambda,
            )
        }
    }

    val amplitudeSum: Double get() = (0 until OceanConfig.TRAINS_PER_SET).sumOf { 1 / (1 + OceanConfig.AMP_STEP * it) }

    val waveSlope: Double get() = OceanConfig.SLOPE_SCALE * waveHeight / amplitudeSum

    val glintPower: Double get() = OceanConfig.GLINT_POWER_MIN + (1 - glintSize) * (1 - glintSize) * OceanConfig.GLINT_POWER_RANGE

    val warpAmount: Double get() = OceanConfig.WARP * waveSizeM / circumferenceM

    val aaK: Double get() = circumferenceM / (waveSizeM * OceanConfig.AA_WAVELENGTH)

    fun inputs(): List<OceanInput> =
        buildList {
            add(OceanInput.Scalar(LIMB_COS_INNER, OceanConfig.LIMB_COS_INNER))
            add(OceanInput.Scalar(LIMB_COS_OUTER, OceanConfig.LIMB_COS_OUTER))
            add(OceanInput.Scalar(WARP_FREQ, OceanConfig.WARP_FREQ))
            add(OceanInput.Scalar(WARP_AMOUNT, warpAmount))
            add(OceanInput.Scalar(WAVE_SLOPE, waveSlope))
            add(OceanInput.Scalar(AA_K, aaK))
            add(OceanInput.Scalar(SHADE_GAIN, shadeGain))
            add(OceanInput.Scalar(GLINT_POWER, glintPower))
            add(OceanInput.Scalar(GLINT_STRENGTH, glintStrength))
            add(OceanInput.Triple(GLINT_COLOR, glintColor))
            trains.forEachIndexed { i, t ->
                add(OceanInput.Scalar(waveU(i), 2 * PI * t.cycles))
                add(OceanInput.Scalar(waveV(i), 2 * PI * t.rows))
                add(OceanInput.Triple(waveG(i), Vec3(t.east, t.north, 0.0)))
            }
        }

    fun with(
        name: String,
        values: List<Double>,
    ): OceanLook? {
        val v = values.singleOrNull()?.takeIf { it >= 0 && it.isFinite() }
        val triple = values.takeIf { x -> x.size == 3 && x.all { it >= 0 && it.isFinite() } }?.let { Vec3(it[0], it[1], it[2]) }
        return when (name) {
            WAVE_SIZE -> v?.takeIf { it > 0 }?.let { copy(waveSizeM = it) }
            WAVE_SPEED -> v?.let { copy(waveSpeed = it) }
            WAVE_HEIGHT -> v?.let { copy(waveHeight = it) }
            GLINT_STRENGTH -> v?.let { copy(glintStrength = it) }
            GLINT_SIZE -> v?.takeIf { it <= 1 }?.let { copy(glintSize = it) }
            GLINT_COLOR -> triple?.let { copy(glintColor = it) }
            SHADE_GAIN -> v?.let { copy(shadeGain = it) }
            else -> null
        }
    }

    fun maxShade(): Double = min(1.0, shadeGain * min(1.0, waveSlope * amplitudeSum * OceanConfig.MAX_EAST_STRETCH))

    fun glintPeak(): Double = glintStrength * luminance(glintColor)

    fun brightestWater(base: Vec3): Vec3 = base * (1 + maxShade()) + glintColor * glintStrength

    companion object {
        const val WAVE_SIZE = "wave_size"
        const val WAVE_SPEED = "wave_speed"
        const val WAVE_HEIGHT = "wave_height"
        const val GLINT_SIZE = "glint_size"

        const val LIMB_COS_INNER = "limb_cos_inner"
        const val LIMB_COS_OUTER = "limb_cos_outer"
        const val WARP_FREQ = "warp_freq"
        const val WARP_AMOUNT = "warp_amount"
        const val WAVE_SLOPE = "wave_slope"
        const val AA_K = "aa_k"
        const val SHADE_GAIN = "shade_gain"
        const val GLINT_POWER = "glint_power"
        const val GLINT_STRENGTH = "glint_strength"
        const val GLINT_COLOR = "glint_color"

        const val OCEAN_MODE = "ocean_mode"
        const val VIEW_DIR = "view_dir"
        const val WARP_OFFSET = "warp_offset"
        const val WAVE_GAIN = "wave_gain"

        fun waveU(i: Int) = "wave_u$i"

        fun waveV(i: Int) = "wave_v$i"

        fun waveG(i: Int) = "wave_g$i"

        fun wavePhase(i: Int) = "wave_phase$i"

        fun wet(code: Double): Double = 1 - smoothstep(OceanConfig.WET_LOW, OceanConfig.WET_HIGH, code)

        fun dark(albedoMax: Double): Double = 1 - smoothstep(OceanConfig.DARK_LOW, OceanConfig.DARK_HIGH, albedoMax)

        fun westerly(latDeg: Double): Double =
            smoothstep(OceanConfig.WESTERLY_FROM, OceanConfig.WESTERLY_TO, kotlin.math.abs(sin(Math.toRadians(latDeg))))

        fun twinkleHz(
            wavelengthM: Double,
            radiusM: Double,
            degPerS: Double,
        ): Double = Math.toRadians(degPerS) * radiusM / wavelengthM

        fun luminance(c: Vec3): Double = 0.2126 * c.x + 0.7152 * c.y + 0.0722 * c.z

        fun displayed(linear: Double): Double {
            val curve = OceanConfig.TONE_CURVE_SRGB
            val x = (linear / OceanConfig.TONE_CURVE_STEP).coerceIn(0.0, (curve.size - 1).toDouble())
            val i = x.toInt().coerceAtMost(curve.size - 2)
            val byte = curve[i] + (curve[i + 1] - curve[i]) * (x - i)
            return srgbToLinear(byte / BYTE)
        }

        fun displayedLuminance(c: Vec3): Double = luminance(Vec3(displayed(c.x), displayed(c.y), displayed(c.z)))

        fun contrast(
            a: Double,
            b: Double,
        ): Double = (max(a, b) + FLARE) / (min(a, b) + FLARE)

        private fun srgbToLinear(v: Double): Double = if (v <= SRGB_KNEE) v / SRGB_LINEAR_SLOPE else Math.pow((v + SRGB_OFFSET) / (1 + SRGB_OFFSET), SRGB_GAMMA)

        private const val JITTER_FREQ = 3.7
        private const val BYTE = 255.0
        private const val FLARE = 0.05
        private const val SRGB_KNEE = 0.04045
        private const val SRGB_LINEAR_SLOPE = 12.92
        private const val SRGB_OFFSET = 0.055
        private const val SRGB_GAMMA = 2.4
    }
}
