package com.uaybalam.worldhop.core.settings

import com.uaybalam.worldhop.core.config.LinkConfig
import com.uaybalam.worldhop.core.links.FlightProvider
import com.uaybalam.worldhop.core.math.DistanceUnit
import kotlin.math.abs
import kotlin.math.roundToInt

enum class LabelScale(val factor: Double, val code: String) {
    NORMAL(1.0, "1.0"),
    LARGE(1.25, "1.25"),
    LARGEST(1.5, "1.5"),
    ;

    val percent: Int get() = (factor * PERCENT).roundToInt()

    companion object {
        val DEFAULT = NORMAL

        fun parse(value: String?): LabelScale? = value?.trim()?.toDoubleOrNull()?.let(::matching)

        fun of(factor: Double): LabelScale = matching(factor) ?: DEFAULT

        private fun matching(factor: Double): LabelScale? = entries.firstOrNull { abs(it.factor - factor) < EPSILON }

        private const val PERCENT = 100
        private const val EPSILON = 1e-6
    }
}

data class AppSettings(
    val provider: FlightProvider = LinkConfig.DEFAULT_PROVIDER,
    val autoRotate: Boolean = true,
    val reduceMotion: Boolean = false,
    val labelScale: LabelScale = LabelScale.DEFAULT,
    val units: DistanceUnit? = null,
    val landmarks: Boolean = true,
    val chupi: Boolean = true,
    val chupiSounds: Boolean = true,
    val liveServices: Boolean = false,
) {
    fun effectiveProvider(flags: Map<FlightProvider, Boolean> = LinkConfig.ENABLED): FlightProvider =
        if (flags[provider] == true) provider else LinkConfig.DEFAULT_PROVIDER

    fun effectiveUnits(countryCode: String?): DistanceUnit = units ?: DistanceUnit.forCountry(countryCode)
}
