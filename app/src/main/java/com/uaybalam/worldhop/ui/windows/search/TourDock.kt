package com.uaybalam.worldhop.ui.windows.search

import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.core.tour.TourCard
import com.uaybalam.worldhop.core.tour.TourStep

enum class DockControl {
    FROM,
    TO,
    SWAP,
    DATES,
    SEARCH,
}

data class TourDock(val target: DockControl?, val dimmed: Set<DockControl>, val alpha: Float, val columnAlpha: Float) {
    fun alphaOf(control: DockControl): Float = if (control in dimmed) alpha else OPAQUE

    companion object {
        private const val OPAQUE = 1f

        val NONE = TourDock(null, emptySet(), OPAQUE, OPAQUE)

        fun of(card: TourCard?): TourDock =
            when (card) {
                null, is TourCard.Done, TourCard.Saved -> NONE
                TourCard.Welcome -> TourDock(null, DockControl.entries.toSet(), UiConfig.TOUR_WELCOME_DIM_ALPHA, UiConfig.TOUR_WELCOME_DIM_ALPHA)
                is TourCard.Step ->
                    when (card.step) {
                        TourStep.TO ->
                            TourDock(DockControl.TO, setOf(DockControl.FROM, DockControl.SWAP, DockControl.DATES, DockControl.SEARCH), UiConfig.TOUR_DIM_ALPHA, OPAQUE)
                        TourStep.FROM -> TourDock(DockControl.FROM, setOf(DockControl.SWAP, DockControl.DATES, DockControl.SEARCH), UiConfig.TOUR_DIM_ALPHA, OPAQUE)
                        TourStep.DATES -> TourDock(DockControl.DATES, setOf(DockControl.SEARCH), UiConfig.TOUR_DIM_ALPHA, OPAQUE)
                        TourStep.SEARCH ->
                            TourDock(DockControl.SEARCH, setOf(DockControl.FROM, DockControl.TO, DockControl.SWAP, DockControl.DATES), UiConfig.TOUR_SOFT_DIM_ALPHA, OPAQUE)
                    }
            }
    }
}
