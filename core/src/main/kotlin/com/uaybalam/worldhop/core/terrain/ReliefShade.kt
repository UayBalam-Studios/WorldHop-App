package com.uaybalam.worldhop.core.terrain

import com.uaybalam.worldhop.core.config.ReliefConfig

class ReliefShade(
    val perLevel: DoubleArray = ReliefConfig.SHADE_SHARP.copyOf(),
    var world: Double = ReliefConfig.SHADE_WORLD,
) {
    fun at(
        level: Int,
        sharp: Boolean,
    ): Double = if (sharp) perLevel[level] else world

    fun during(
        from: Int,
        to: Int,
        progress: Double,
        sharp: Boolean,
    ): Double {
        if (!sharp) return world
        val p = progress.coerceIn(0.0, 1.0)
        return perLevel[from] + (perLevel[to] - perLevel[from]) * p
    }
}
