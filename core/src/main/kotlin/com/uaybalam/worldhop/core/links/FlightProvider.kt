package com.uaybalam.worldhop.core.links

import com.uaybalam.worldhop.core.config.LinkConfig

enum class FlightProvider {
    GOOGLE_FLIGHTS,
    KAYAK,
    SKYSCANNER,
    ;

    companion object {
        fun enabled(flags: Map<FlightProvider, Boolean> = LinkConfig.ENABLED): List<FlightProvider> =
            entries.filter { flags[it] == true }
    }
}
