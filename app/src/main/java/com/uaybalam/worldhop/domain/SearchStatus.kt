package com.uaybalam.worldhop.domain

import com.uaybalam.worldhop.core.airports.AirportsState
import com.uaybalam.worldhop.core.trip.BlockReason
import com.uaybalam.worldhop.core.trip.TripCheck

sealed interface SearchStatus {
    data object Loading : SearchStatus

    data object DataFailed : SearchStatus

    data class Blocked(val reason: BlockReason) : SearchStatus

    data object DatesPassed : SearchStatus

    data object Ready : SearchStatus

    data object ShelfPrompt : SearchStatus

    data class DestinationSet(val to: String) : SearchStatus

    val code: String
        get() =
            when (this) {
                Loading -> "LOADING"
                DataFailed -> "DATA_FAILED"
                is Blocked -> reason.name
                DatesPassed -> "DATES_PASSED"
                Ready -> "READY"
                ShelfPrompt -> "SHELF_PROMPT"
                is DestinationSet -> "DESTINATION_SET"
            }

    companion object {
        fun of(
            airports: AirportsState,
            check: TripCheck,
            datesPassed: Boolean = false,
            to: String? = null,
            shelfShowing: Boolean = false,
        ): SearchStatus =
            when {
                airports is AirportsState.Loading -> Loading
                airports is AirportsState.Failed -> DataFailed
                check is TripCheck.Blocked && check.reason == BlockReason.NO_DEPARTURE && datesPassed -> DatesPassed
                check is TripCheck.Blocked && check.reason == BlockReason.NO_FROM && to != null -> DestinationSet(to)
                check is TripCheck.Blocked && check.reason == BlockReason.NO_FROM && shelfShowing -> ShelfPrompt
                check is TripCheck.Blocked -> Blocked(check.reason)
                else -> Ready
            }
    }
}
