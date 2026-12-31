package com.uaybalam.worldhop.core.tour

import com.uaybalam.worldhop.core.trip.BlockReason
import com.uaybalam.worldhop.core.trip.TripCheck

enum class TourStep(val code: String, val stage: TourStage) {
    TO("to", TourStage.PLACE),
    FROM("from", TourStage.FLIGHT),
    DATES("dates", TourStage.FLIGHT),
    SEARCH("search", TourStage.FLIGHT),
    ;

    companion object {
        fun of(check: TripCheck, hasTo: Boolean): TourStep =
            when {
                !hasTo -> TO
                check == TripCheck.Ready -> SEARCH
                else ->
                    when ((check as TripCheck.Blocked).reason) {
                        BlockReason.NO_FROM, BlockReason.SAME_AIRPORT -> FROM
                        BlockReason.NO_TO -> TO
                        BlockReason.NO_DEPARTURE,
                        BlockReason.DEPARTURE_PAST,
                        BlockReason.TOO_FAR_AHEAD,
                        BlockReason.NO_RETURN,
                        BlockReason.RETURN_BEFORE_DEPARTURE,
                        -> DATES
                    }
            }
    }
}

enum class TourStage {
    PLACE,
    FLIGHT,
    DAYS,
    ;

    val number: Int get() = ordinal + 1

    companion object {
        val COUNT = entries.size
    }
}

enum class TourResult(val code: String) {
    LOADING("loading"),
    READY("ready"),
    FAILED("failed"),

    BROWSER("browser"),
}

enum class TourSource(val code: String) {
    LAUNCH("launch"),
    SETTINGS("settings"),
    DEBUG("debug"),
}

enum class TourMode(val code: String) {
    FARES("fares"),
    BROWSER("browser"),
    PLAN("plan"),
}

enum class TourPlacement {
    BESIDE,
    BESIDE_DOCK,
    UNDER_DOCK,
}

sealed interface TourCard {
    val code: String

    val placement: TourPlacement

    val stage: TourStage?

    data object Welcome : TourCard {
        override val code = "welcome"
        override val placement = TourPlacement.BESIDE
        override val stage: TourStage? = null
    }

    data class Step(val step: TourStep) : TourCard {
        override val code get() = step.code
        override val placement
            get() =
                when (step) {
                    TourStep.SEARCH -> TourPlacement.BESIDE_DOCK
                    TourStep.DATES -> TourPlacement.UNDER_DOCK
                    TourStep.TO, TourStep.FROM -> TourPlacement.BESIDE
                }
        override val stage: TourStage? get() = step.stage
    }

    data class Done(val result: TourResult) : TourCard {
        override val code get() = "done"
        override val placement get() = TourPlacement.UNDER_DOCK
        override val stage: TourStage? get() = TourStage.DAYS
    }

    data object Saved : TourCard {
        override val code = "saved"
        override val placement = TourPlacement.UNDER_DOCK
        override val stage: TourStage? = null
    }
}
