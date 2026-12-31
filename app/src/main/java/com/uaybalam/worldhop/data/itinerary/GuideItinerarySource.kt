package com.uaybalam.worldhop.data.itinerary

import com.uaybalam.worldhop.core.config.FinderConfig
import com.uaybalam.worldhop.core.finder.Guide
import com.uaybalam.worldhop.core.finder.GuideLines
import com.uaybalam.worldhop.core.finder.GuidePlanner
import com.uaybalam.worldhop.core.itinerary.PlanFacts
import com.uaybalam.worldhop.core.itinerary.PlanFailure
import com.uaybalam.worldhop.core.itinerary.PlanStage

class GuideItinerarySource(
    private val currentGuide: () -> Guide?,
    private val lines: () -> GuideLines = { GuideLines.EN },
) : ItinerarySource {
    override val name = NAME
    override val saved = true

    override val usesPlaces = false

    override val guide = true

    private val seeds = HashMap<String, Int>()

    override suspend fun plan(facts: PlanFacts): ItineraryResponse {
        val guide = currentGuide() ?: return noGuide(DETAIL_LOADING)
        val place = guide.placeAt(facts.airport) ?: return noGuide(DETAIL_NO_PLACE)
        val ideas = guide.ideasFor(place).ifEmpty { return noGuide(DETAIL_NO_IDEAS) }
        val seed = synchronized(seeds) { (seeds[facts.tripId] ?: 0).also { seeds[facts.tripId] = it + 1 } }
        val days = GuidePlanner.days(place.name, ideas, facts.start, facts.days, facts.departureDay, facts.landing, seed, lines())
        return ItineraryResponse.Ok(GuidePlanner.json(days), FinderConfig.GUIDE_MODEL, promptVersion = null)
    }

    private fun noGuide(detail: String) = ItineraryResponse.Failed(PlanFailure.NO_GUIDE, PlanStage.GUIDE, detail)

    companion object {
        const val NAME = "guide"
        private const val DETAIL_LOADING = "loading"
        private const val DETAIL_NO_PLACE = "no_place"
        private const val DETAIL_NO_IDEAS = "no_ideas"
    }
}
