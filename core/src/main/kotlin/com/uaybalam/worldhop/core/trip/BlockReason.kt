package com.uaybalam.worldhop.core.trip

enum class BlockReason {
    NO_FROM,
    NO_TO,
    SAME_AIRPORT,
    NO_DEPARTURE,
    DEPARTURE_PAST,
    TOO_FAR_AHEAD,
    NO_RETURN,
    RETURN_BEFORE_DEPARTURE,
}
