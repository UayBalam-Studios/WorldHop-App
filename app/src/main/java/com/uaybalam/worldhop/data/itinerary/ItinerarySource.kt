package com.uaybalam.worldhop.data.itinerary

import com.uaybalam.worldhop.core.itinerary.PlanFacts
import com.uaybalam.worldhop.core.itinerary.PlanFailure
import com.uaybalam.worldhop.core.itinerary.PlanStage

sealed interface ItineraryResponse {
    data class Ok(
        val text: String,
        val model: String,
        val promptVersion: Int?,
        val inputTokens: Int? = null,
        val outputTokens: Int? = null,
    ) : ItineraryResponse

    data class Failed(val failure: PlanFailure, val stage: PlanStage, val detail: String? = null) : ItineraryResponse
}

interface ItinerarySource {
    val name: String

    val saved: Boolean

    val usesPlaces: Boolean get() = true

    val guide: Boolean get() = false

    val promptVersion: Int? get() = null

    suspend fun plan(facts: PlanFacts): ItineraryResponse
}
