package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.airports.Tier
import com.uaybalam.worldhop.core.config.LevelSpecs
import com.uaybalam.worldhop.core.math.Quat
import com.uaybalam.worldhop.core.math.Vec3

object VisibleSet {
    fun shows(level: Int, tier: Tier): Boolean = tier.number <= LevelSpecs[level].maxTier

    fun pickable(level: Int, u: Vec3): Boolean = u.z >= MarkerFade.pickCos(level)

    fun pickable(level: Int, orientation: Quat, n: Vec3): Boolean = pickable(level, orientation.rotate(n))
}
