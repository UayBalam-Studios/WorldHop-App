package com.uaybalam.worldhop.ecs

import com.uaybalam.worldhop.core.config.GlobeConfig
import com.uaybalam.worldhop.core.config.GlobeGeometry
import com.uaybalam.worldhop.core.config.LevelSpecs
import com.uaybalam.worldhop.core.math.LatLon
import com.uaybalam.worldhop.core.terrain.GlobeHeights
import com.uaybalam.worldhop.core.terrain.TerrainLift

data class MarkerLift(val rise: Double, val heights: GlobeHeights?) {
    fun liftM(at: LatLon, level: Int, geometry: GlobeGeometry, extraReachDeg: Double = 0.0): Double {
        val grid = heights ?: return 0.0
        if (rise <= 0.0) return 0.0
        val halo = Math.toDegrees(GlobeConfig.RING_HALO_DOTS * LevelSpecs[level].dotRadiusM(geometry) / LevelSpecs[level].surfaceRadiusM(geometry))
        return TerrainLift.liftM(TerrainLift.heightM(grid, at, maxOf(halo, extraReachDeg)), level, geometry, rise)
    }

    fun dotLiftM(at: LatLon, level: Int, geometry: GlobeGeometry): Double {
        val grid = heights ?: return 0.0
        if (rise <= 0.0) return 0.0
        return TerrainLift.liftM(TerrainLift.heightM(grid, at, TerrainLift.dotFootprintDeg(level, geometry)), level, geometry, rise)
    }

    companion object {
        val NONE = MarkerLift(0.0, null)
    }
}
