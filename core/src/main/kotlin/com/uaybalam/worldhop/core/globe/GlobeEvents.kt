package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.log.Evt
import com.uaybalam.worldhop.core.log.LatLonValue
import com.uaybalam.worldhop.core.log.evt
import com.uaybalam.worldhop.core.math.LatLon

object GlobeEvents {
    fun pick(hit: LatLon, level: Int, candidates: Int, result: String): Evt =
        evt(
            "globe_pick",
            "lat" to LatLonValue(hit.lat),
            "lon" to LatLonValue(hit.lon),
            "level" to level,
            "candidates" to candidates,
            "result" to result,
        )

    fun focus(focus: LatLon, reason: FocusReason): Evt =
        evt("globe_focus", "lat" to LatLonValue(focus.lat), "lon" to LatLonValue(focus.lon), "reason" to reason.code)

    fun level(from: Int, to: Int, focus: LatLon, reason: LevelReason): Evt =
        evt(
            "globe_level",
            "from" to from,
            "to" to to,
            "lat" to LatLonValue(focus.lat),
            "lon" to LatLonValue(focus.lon),
            "reason" to reason.code,
        )

    fun routeShown(route: Route): Evt = evt("route_shown", "from" to route.from.iata, "to" to route.to.iata, "km" to route.km)

    fun routeHidden(reason: String): Evt = evt("route_hidden", "reason" to reason)

    fun spin(on: Boolean, reason: SpinReason): Evt = evt("spin", "state" to if (on) "on" else "off", "reason" to reason.code)

    fun coastOn(coast: Coast): Evt = evt("globe_coast", "state" to "on", "deg_s" to coast.degPerS, "ms" to coast.durationMs)

    fun coastOff(reason: String): Evt = evt("globe_coast", "state" to "off", "reason" to reason)
}
