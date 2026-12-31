package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.airports.Airport
import com.uaybalam.worldhop.core.math.LatLon

data class CandidateList(val hit: LatLon, val airports: List<Airport>, val total: Int, val zoomable: Boolean)
