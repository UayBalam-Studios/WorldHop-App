package com.uaybalam.worldhop.core.tour

enum class TourRecord(val code: String) {
    PENDING("pending"),
    SKIPPED("skipped"),
    DONE("done"),
    EXISTING("existing"),
    ;

    companion object {
        fun of(code: String?): TourRecord? = entries.firstOrNull { it.code == code }

        fun firstSight(tripFile: Boolean, recents: Int, savedTrips: Int): TourRecord =
            if (!tripFile && recents == 0 && savedTrips == 0) PENDING else EXISTING
    }
}
