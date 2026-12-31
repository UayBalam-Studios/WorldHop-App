package com.uaybalam.worldhop.core.landmarks

import com.uaybalam.worldhop.core.math.Quat
import com.uaybalam.worldhop.core.math.Vec3

data class Landmark(
    val id: String,
    val name: String,
    val model: String,
    val heightM: Double,
    val scale: Double,
    val position: Vec3,
    val yawDeg: Double,
    val nameZh: String? = null,
) {
    val rotation: Quat get() = Quat.aboutY(Math.toRadians(yawDeg))

    val shownName: String get() = nameZh ?: name
}

data class LandmarkCatalog(val destinations: Map<String, List<Landmark>>) {
    val landmarkCount: Int get() = destinations.values.sumOf { it.size }

    fun forDestination(iata: String?): List<Landmark> = iata?.let { destinations[it] }.orEmpty()

    companion object {
        val EMPTY = LandmarkCatalog(emptyMap())
    }
}
