package com.uaybalam.worldhop.platform

object DatesSpot {
    private val ORDER = listOf(RightSpot.PREVIEW, RightSpot.SHELF, RightSpot.PICKS, RightSpot.FARES, RightSpot.TRIPS)

    fun over(open: Set<RightSpot>): RightSpot? = ORDER.firstOrNull { it in open }
}
