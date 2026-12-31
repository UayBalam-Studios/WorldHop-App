package com.uaybalam.worldhop.core.basemap

import com.uaybalam.worldhop.core.config.BasemapConfig
import com.uaybalam.worldhop.core.config.ReliefConfig
import com.uaybalam.worldhop.core.terrain.RampStop
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class TileLevel(val id: String, val px: Int, val tiles: Int = 0, val rows: Int = 0, val cols: Int = 0, val deg: Int = 0)

@Serializable
data class TerrainWorld(val width: Int, val height: Int)

@Serializable
data class TerrainManifest(
    val encoding: String,
    val landMaxM: Int,
    val seaMaxM: Int,
    val t0: TerrainWorld,
    val sources: List<String> = emptyList(),
    val credit: String = "",
    val oceanRamp: List<List<Double>> = emptyList(),
) {
    val readable: Boolean
        get() = encoding == ReliefConfig.ENCODING && landMaxM == ReliefConfig.LAND_MAX_M.toInt() && seaMaxM == ReliefConfig.SEA_MAX_M.toInt()

    val rampStops: List<RampStop>
        get() = oceanRamp.filter { it.size == RAMP_FIELDS }.map { RampStop(it[0].toInt(), it[1], it[2], it[3]) }

    private companion object {
        const val RAMP_FIELDS = 4
    }
}

@Serializable
data class SharpTexture(
    val file: String,
    val width: Int,
    val height: Int,
    val format: String,
    val gamut: String = "",
    val glInternalFormat: Int,
    val mips: Int,
    val bytes: Long,
    val sha256: String,
    val slopeMax: Double? = null,
) {
    fun matches(
        format: String,
        width: Int,
        height: Int,
    ): Boolean = this.format == format && this.width == width && this.height == height && mips == fullChain(width, height)

    companion object {
        fun fullChain(
            width: Int,
            height: Int,
        ): Int = Int.SIZE_BITS - maxOf(width, height).countLeadingZeroBits()
    }
}

@Serializable
data class SharpManifest(val imagery: SharpTexture, val relief: SharpTexture, val encoder: String = "")

@Serializable
data class BasemapManifest(
    val version: Int,
    val source: String,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val credit: String,
    val levels: List<TileLevel>,
    val terrain: TerrainManifest? = null,
    val sharp: SharpManifest? = null,
) {
    fun level(id: String): TileLevel? = levels.firstOrNull { it.id == id }

    val readableTerrain: TerrainManifest? get() = terrain?.takeIf { it.readable }

    val readableSharpImagery: SharpTexture?
        get() =
            sharp?.imagery?.takeIf {
                it.matches(BasemapConfig.SHARP_IMAGERY_FORMAT, BasemapConfig.SHARP_IMAGERY_WIDTH, BasemapConfig.SHARP_IMAGERY_HEIGHT) &&
                    it.gamut == BasemapConfig.SHARP_IMAGERY_GAMUT
            }

    val readableSharpRelief: SharpTexture?
        get() =
            sharp?.relief?.takeIf {
                it.matches(BasemapConfig.SHARP_RELIEF_FORMAT, BasemapConfig.SHARP_RELIEF_WIDTH, BasemapConfig.SHARP_RELIEF_HEIGHT) &&
                    it.slopeMax == ReliefConfig.SLOPE_MAX_SHARP
            }

    companion object {
        const val HEMISPHERES = "t0"

        private val format = Json { ignoreUnknownKeys = true }

        fun parse(json: String): BasemapManifest? =
            try {
                format.decodeFromString(serializer(), json).takeIf { it.level(HEMISPHERES) != null }
            } catch (e: IllegalArgumentException) {
                null
            }
    }
}
