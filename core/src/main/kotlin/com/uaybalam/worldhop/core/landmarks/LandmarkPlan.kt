package com.uaybalam.worldhop.core.landmarks

data class ShownLandmarks(val iata: String, val landmarks: List<Landmark>, val source: Source) {
    enum class Source(val code: String) {
        TRIP("trip"),
        DEBUG("debug"),
    }
}

enum class LandmarksHidden(val code: String) {
    NO_CATALOG("no_catalog"),
    SWITCH("switch"),
    WINDOW("window"),
    NO_TRIP("no_trip"),
    NO_LANDMARKS("no_landmarks"),
}

data class LandmarkDecision(val shown: ShownLandmarks?, val hidden: LandmarksHidden?)

object LandmarkPlan {
    fun decide(
        catalog: LandmarkCatalog?,
        switchOn: Boolean,
        tripsOpen: Boolean,
        destination: String?,
        debugDestination: String? = null,
    ): LandmarkDecision {
        val hidden =
            when {
                catalog == null -> LandmarksHidden.NO_CATALOG
                !switchOn -> LandmarksHidden.SWITCH
                !tripsOpen -> LandmarksHidden.WINDOW
                (debugDestination ?: destination) == null -> LandmarksHidden.NO_TRIP
                else -> null
            }
        if (hidden != null || catalog == null) return LandmarkDecision(null, hidden ?: LandmarksHidden.NO_CATALOG)
        val iata = debugDestination ?: checkNotNull(destination)
        val landmarks = catalog.forDestination(iata)
        if (landmarks.isEmpty()) return LandmarkDecision(null, LandmarksHidden.NO_LANDMARKS)
        val source = if (debugDestination != null) ShownLandmarks.Source.DEBUG else ShownLandmarks.Source.TRIP
        return LandmarkDecision(ShownLandmarks(iata, landmarks, source), null)
    }
}
