package com.uaybalam.worldhop.core.airports

enum class AirportsFailure { MISSING_FILE, READ_ERROR, BAD_HEADER, TOO_FEW_ROWS }

sealed interface AirportsState {
    data object Loading : AirportsState

    class Ready(val index: AirportIndex, val skipped: Int) : AirportsState

    data class Failed(val reason: AirportsFailure) : AirportsState
}
