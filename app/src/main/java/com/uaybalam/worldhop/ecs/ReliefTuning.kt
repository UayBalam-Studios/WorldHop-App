package com.uaybalam.worldhop.ecs

import com.uaybalam.worldhop.core.config.ReliefConfig
import com.uaybalam.worldhop.core.math.Vec3
import com.uaybalam.worldhop.core.terrain.ReliefLight
import com.uaybalam.worldhop.core.terrain.ReliefShade

class ReliefTuning {
    val shade = ReliefShade()
    var rise: Double = ReliefConfig.RISE
    var light: Vec3 = ReliefLight.VIEW
    var on: Boolean = true
}
