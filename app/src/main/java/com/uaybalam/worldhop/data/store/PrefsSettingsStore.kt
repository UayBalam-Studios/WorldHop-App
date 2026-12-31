package com.uaybalam.worldhop.data.store

import android.content.Context
import android.content.SharedPreferences
import com.uaybalam.worldhop.core.links.FlightProvider
import com.uaybalam.worldhop.core.math.DistanceUnit
import com.uaybalam.worldhop.core.settings.AppSettings
import com.uaybalam.worldhop.core.settings.LabelScale

class PrefsSettingsStore(private val context: Context) {
    private val prefs: SharedPreferences by lazy { context.getSharedPreferences(NAME, Context.MODE_PRIVATE) }

    fun load(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            provider = read(null) { prefs.getString(PROVIDER, null) }?.let(::provider) ?: defaults.provider,
            autoRotate = read(defaults.autoRotate) { prefs.getBoolean(AUTO_ROTATE, defaults.autoRotate) },
            reduceMotion = read(defaults.reduceMotion) { prefs.getBoolean(REDUCE_MOTION, defaults.reduceMotion) },
            labelScale = LabelScale.of(read(defaults.labelScale.factor.toFloat()) { prefs.getFloat(LABEL_SCALE, defaults.labelScale.factor.toFloat()) }.toDouble()),
            units = read(null) { prefs.getString(UNITS, null) }?.let(::unit),
            landmarks = read(defaults.landmarks) { prefs.getBoolean(LANDMARKS, defaults.landmarks) },
            chupi = read(defaults.chupi) { prefs.getBoolean(CHUPI, defaults.chupi) },
            chupiSounds = read(defaults.chupiSounds) { prefs.getBoolean(CHUPI_SOUNDS, defaults.chupiSounds) },
            liveServices = read(defaults.liveServices) { prefs.getBoolean(LIVE_SERVICES, defaults.liveServices) },
        )
    }

    fun save(settings: AppSettings) {
        val editor =
            prefs.edit()
                .putString(PROVIDER, settings.provider.name)
                .putBoolean(AUTO_ROTATE, settings.autoRotate)
                .putBoolean(REDUCE_MOTION, settings.reduceMotion)
                .putFloat(LABEL_SCALE, settings.labelScale.factor.toFloat())
                .putBoolean(LANDMARKS, settings.landmarks)
                .putBoolean(CHUPI, settings.chupi)
                .putBoolean(CHUPI_SOUNDS, settings.chupiSounds)
                .putBoolean(LIVE_SERVICES, settings.liveServices)
        val units = settings.units
        if (units == null) editor.remove(UNITS) else editor.putString(UNITS, units.name)
        editor.commit()
    }

    private fun provider(name: String): FlightProvider? = FlightProvider.entries.firstOrNull { it.name == name }

    private fun unit(name: String): DistanceUnit? = DistanceUnit.entries.firstOrNull { it.name == name }

    private inline fun <T> read(default: T, get: () -> T): T =
        try {
            get()
        } catch (e: ClassCastException) {
            default
        }

    companion object {
        const val NAME = "globehop_prefs"
        private const val PROVIDER = "provider"
        private const val AUTO_ROTATE = "auto_rotate"
        private const val REDUCE_MOTION = "reduce_motion"
        private const val LABEL_SCALE = "label_scale"
        private const val UNITS = "units"
        private const val LANDMARKS = "landmarks"
        private const val CHUPI = "chupi"
        private const val CHUPI_SOUNDS = "chupi_sounds"
        private const val LIVE_SERVICES = "live_services"
    }
}
