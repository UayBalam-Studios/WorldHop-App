package com.uaybalam.worldhop.ecs

import android.content.Context
import com.uaybalam.worldhop.core.airports.AirportIndex
import com.uaybalam.worldhop.core.config.GlobeGeometry
import com.uaybalam.worldhop.core.l10n.UiLanguage
import com.uaybalam.worldhop.core.math.LatLon
import com.uaybalam.worldhop.core.settings.LabelScale
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class RouteMarker(val text: String, val midpoint: LatLon, val apexM: Double, val price: String? = null)

data class RingMarker(val iata: String, val text: String)

class LevelMarkers(
    context: Context,
    geometry: GlobeGeometry,
    private val frame: MarkerFrame,
    private val index: AirportIndex,
    language: UiLanguage = UiLanguage.EN,
) {
    private val pins = PinAssembler(geometry)
    private val rings = RingAssembler(geometry)
    private val labels = LabelAssembler(context, geometry, language)
    private var shownAirports: Pair<String?, String?>? = null
    private var shownScale: LabelScale? = null
    private var shownRoute: RouteMarker? = null
    private var shownRing: RingMarker? = null
    private var shownLift: MarkerLift? = null
    private val updates = Mutex()

    val labelCount: Int get() = labels.count
    val triangles: Int get() = labels.triangles + rings.triangles

    suspend fun show(
        from: String?,
        to: String?,
        labelScale: LabelScale,
        route: RouteMarker? = null,
        ring: RingMarker? = null,
        lift: MarkerLift = MarkerLift.NONE,
    ): Int =
        updates.withLock {
            val airports = from to to
            if (airports == shownAirports && labelScale == shownScale && route == shownRoute && ring == shownRing && lift == shownLift) return@withLock triangles
            val fromAirport = from?.let(index::get)
            val toAirport = to?.let(index::get)
            if (airports != shownAirports || lift != shownLift) {
                pins.show(frame, fromAirport, toAirport, lift)
                shownAirports = airports
            }
            if (ring?.iata != shownRing?.iata || lift != shownLift) rings.show(frame, ring?.iata?.let(index::get), lift)
            labels.show(frame, index, fromAirport, toAirport, labelScale.factor, route, ring, lift)
            shownScale = labelScale
            shownRoute = route
            shownRing = ring
            shownLift = lift
            triangles
        }

    fun dispose() {
        labels.dispose()
        rings.dispose()
        pins.dispose()
        shownAirports = null
        shownScale = null
        shownRoute = null
        shownRing = null
        shownLift = null
    }
}
