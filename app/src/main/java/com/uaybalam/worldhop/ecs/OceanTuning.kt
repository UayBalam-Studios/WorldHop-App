package com.uaybalam.worldhop.ecs

import com.uaybalam.worldhop.core.config.OceanConfig
import com.uaybalam.worldhop.core.ocean.OceanLook

class OceanTuning {
    var on: Boolean = true
    var preset: String = OceanConfig.DEFAULT_PRESET
    var look: OceanLook = checkNotNull(OceanConfig.PRESETS[OceanConfig.DEFAULT_PRESET])

    var probe: Int? = null

    val mode: Int get() = if (!on) OceanConfig.MODE_OFF else probe ?: OceanConfig.MODE_ON
}
