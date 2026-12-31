package com.uaybalam.worldhop.domain

import android.content.Context
import com.uaybalam.worldhop.core.config.ApiKeyConfig
import com.uaybalam.worldhop.core.config.SavedTripsConfig
import com.uaybalam.worldhop.core.destination.Place
import com.uaybalam.worldhop.core.fares.FareQuery
import com.uaybalam.worldhop.core.keys.ApiKind
import com.uaybalam.worldhop.core.links.FlightLinkBuilder
import com.uaybalam.worldhop.core.links.FlightProvider
import com.uaybalam.worldhop.core.links.GoogleFlightsItinerary
import com.uaybalam.worldhop.core.links.GoogleMapsPlace
import com.uaybalam.worldhop.core.links.LinkQuery
import com.uaybalam.worldhop.core.saved.PriceCheck
import com.uaybalam.worldhop.core.saved.SavedTrip
import com.uaybalam.worldhop.core.saved.SavedTrips
import com.uaybalam.worldhop.core.settings.AppSettings
import com.uaybalam.worldhop.core.trip.SearchDecision
import com.uaybalam.worldhop.core.trip.SearchThrottle
import com.uaybalam.worldhop.core.trip.TripCheck
import com.uaybalam.worldhop.core.trip.TripDraft
import com.uaybalam.worldhop.core.trip.TripRules
import com.uaybalam.worldhop.data.fares.FareResponse
import com.uaybalam.worldhop.data.links.LinkOpener
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.platform.Clock
import com.uaybalam.worldhop.platform.ContainerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

class SearchCoordinator(
    private val trip: TripRepository,
    private val recents: RecentsRepository,
    private val settings: StateFlow<AppSettings>,
    private val clock: Clock,
    private val fares: FareRepository,
    private val containers: ContainerController,
    private val savedTrips: SavedTripsRepository,
    private val tripsSession: TripsSession,
    private val scope: CoroutineScope,
    private val opener: () -> LinkOpener,
    private val live: () -> Boolean = { true },
    private val locale: () -> Locale = Locale::getDefault,
) {
    private val throttle = SearchThrottle()

    private val _failedUrl = MutableStateFlow<String?>(null)
    val failedUrl: StateFlow<String?> = _failedUrl.asStateFlow()

    private val _saveRefused = MutableSharedFlow<Int>(extraBufferCapacity = 1)

    val saveRefused: SharedFlow<Int> = _saveRefused

    private val _started = MutableSharedFlow<String>(extraBufferCapacity = 1)

    val started: SharedFlow<String> = _started

    private val _saved = MutableSharedFlow<String>(extraBufferCapacity = 1)

    val saved: SharedFlow<String> = _saved

    fun check(): TripCheck = TripRules.check(trip.state.value, clock.today())

    fun search(context: Context, planSource: String = PLAN_DOCK) {
        val draft = trip.state.value
        val check = TripRules.check(draft, clock.today())
        when (throttle.decide(clock.elapsedRealtimeMs(), ready = check == TripCheck.Ready)) {
            SearchDecision.BLOCKED -> GhLog.evt("search_blocked", "reason" to (check as TripCheck.Blocked).reason)
            SearchDecision.IGNORE -> GhLog.evt("search_ignored", "reason" to "repeat")
            SearchDecision.START -> if (!live()) savePlan(context, draft, planSource) else {
                val query = LinkQuery.of(draft)
                val provider = settings.value.effectiveProvider()
                val faresOn = fares.source != null
                GhLog.evt(
                    "search_started",
                    "mode" to if (faresOn) MODE_FARES else MODE_BROWSER,
                    "provider" to provider,
                    "from" to query.from,
                    "to" to query.to,
                    "type" to query.tripType,
                    "pax" to query.passengers,
                    "dep" to query.departure,
                    "ret" to query.returnDate,
                )
                recents.record(query, provider)
                if (faresOn) {
                    fares.search(draft)
                    containers.openFares(reason = REASON_SEARCH, context = context)
                } else {
                    browse(context, query, provider)
                }
                _started.tryEmit(if (faresOn) MODE_FARES else MODE_BROWSER)
            }
        }
    }

    private fun savePlan(context: Context, draft: TripDraft, source: String) {
        val query = FareQuery.of(draft, locale())
        recents.record(query.link, settings.value.effectiveProvider())
        scope.launch {
            when (val result = savedTrips.savePlan(query)) {
                is SavedTrips.AddResult.Added -> {
                    val saved = result.items.first()
                    val link = saved.query.link
                    GhLog.evt(
                        "saved_plan_added",
                        "id" to saved.id,
                        "from" to link.from,
                        "to" to link.to,
                        "dep" to link.departure,
                        "ret" to link.returnDate,
                        "pax" to link.passengers,
                        "source" to source,
                    )
                    tripsSession.select(saved.id, SOURCE_SAVE, isNew = true)
                    tripsSession.post(TripsMessage.PlanSaved(saved.id))
                    _saved.tryEmit(saved.id)
                    showTrips(context, REASON_SAVE)
                }
                is SavedTrips.AddResult.Duplicate -> {
                    GhLog.evt("saved_plan_duplicate", "id" to result.existingId, "source" to source)
                    tripsSession.select(result.existingId, SOURCE_SAVED)
                    tripsSession.post(TripsMessage.AlreadySaved)
                    _saved.tryEmit(result.existingId)
                    showTrips(context, REASON_SAVED)
                }
                SavedTrips.AddResult.Full -> {
                    GhLog.evt("saved_trip_refused", "reason" to "max")
                    tripsSession.post(TripsMessage.Full(SavedTripsConfig.MAX_SAVED_TRIPS))
                    showTrips(context, REASON_FULL)
                }
            }
        }
    }

    fun openInBrowser(context: Context) {
        val draft = trip.state.value
        if (TripRules.check(draft, clock.today()) != TripCheck.Ready) return
        browse(context, LinkQuery.of(draft), settings.value.effectiveProvider())
    }

    fun openFare(context: Context, index: Int) {
        val ready = fares.state.value as? FareState.Ready ?: return
        val option = ready.result.options.getOrNull(index) ?: return
        val itinerary = GoogleFlightsItinerary.itinerary(ready.query, option)
        val url = itinerary ?: FlightLinkBuilder.build(FlightProvider.GOOGLE_FLIGHTS, ready.query.link)
        val result = opener().open(context, url)
        GhLog.evt(
            "fare_opened",
            "index" to index + 1,
            "link" to if (itinerary != null) LINK_FLIGHT else LINK_SEARCH,
            "ok" to result.ok,
            "handler" to result.handler,
            "reason" to result.reason,
        )
        if (!result.ok) _failedUrl.value = url
    }

    fun saveFare(context: Context, index: Int) {
        val ready = fares.state.value as? FareState.Ready ?: return
        val option = ready.result.options.getOrNull(index) ?: return
        scope.launch {
            when (val result = savedTrips.save(ready.query, option, ready.result.destination)) {
                is SavedTrips.AddResult.Added -> {
                    val saved = result.items.first()
                    val link = saved.query.link
                    GhLog.evt(
                        "saved_trip_added",
                        "id" to saved.id,
                        "from" to link.from,
                        "to" to link.to,
                        "dep" to link.departure,
                        "ret" to link.returnDate,
                        "pax" to link.passengers,
                        "price" to option.price,
                        "currency" to saved.query.currency,
                        "flights" to option.flightNumbers.joinToString(","),
                    )
                    tripsSession.select(saved.id, SOURCE_SAVE, isNew = true)
                    _saved.tryEmit(saved.id)
                    showTrips(context, REASON_SAVE)
                }
                is SavedTrips.AddResult.Duplicate -> {
                    GhLog.evt("saved_trip_duplicate", "id" to result.existingId)
                    tripsSession.select(result.existingId, SOURCE_SAVED)
                    tripsSession.post(TripsMessage.AlreadySaved)
                    _saved.tryEmit(result.existingId)
                    showTrips(context, REASON_SAVED)
                }
                SavedTrips.AddResult.Full -> {
                    GhLog.evt("saved_trip_refused", "reason" to "max")
                    _saveRefused.tryEmit(SavedTripsConfig.MAX_SAVED_TRIPS)
                }
            }
        }
    }

    fun openSaved(context: Context, id: String) {
        tripsSession.select(id, SOURCE_SAVED)
        showTrips(context, REASON_ROW)
    }

    fun canCheck(saved: SavedTrip): Boolean = fares.source != null && live() && !saved.isPlan && !datesPassed(saved)

    fun datesPassed(saved: SavedTrip): Boolean = saved.query.link.departure < clock.today()

    fun checkSaved(id: String, force: Boolean = false) {
        val saved = savedTrips.find(id) ?: return
        if (!canCheck(saved)) return
        val fare = saved.fare ?: return
        scope.launch {
            val startMs = clock.uptimeMs()
            val lookup = fares.lookup(saved.query, force) ?: return@launch
            val ms = clock.uptimeMs() - startMs
            val currency = saved.query.currency
            when (val response = lookup.response) {
                is FareResponse.Ok -> {
                    val price = response.result.options.firstOrNull { SavedTrips.sameFare(it, fare) }?.price
                    val cheapest = response.result.cheapest
                    savedTrips.recordCheck(id, PriceCheck(clock.nowEpochMs(), listed = price != null, cheapest = cheapest), price)
                    GhLog.evt(
                        "saved_trip_checked",
                        "id" to id,
                        "ms" to ms,
                        "listed" to (price != null),
                        "price" to price,
                        "cheapest" to cheapest,
                        "cached" to lookup.cached,
                    )
                    val message = if (price != null) TripsMessage.PriceChecked(price, currency) else TripsMessage.NotListed(cheapest, currency)
                    tellTrips(message)
                }
                is FareResponse.Failed -> {
                    GhLog.evt("saved_trip_check_failed", "id" to id, "reason" to response.failure.code)
                    tellTrips(TripsMessage.CheckFailed)
                }
            }
        }
    }

    fun bookSaved(context: Context, saved: SavedTrip) {
        if (datesPassed(saved)) return
        val itinerary = saved.fare?.let { GoogleFlightsItinerary.itinerary(saved.query, it) }
        val url = itinerary ?: FlightLinkBuilder.build(FlightProvider.GOOGLE_FLIGHTS, saved.query.link)
        val result = opener().open(context, url)
        GhLog.evt(
            "saved_trip_booked",
            "id" to saved.id,
            "link" to if (itinerary != null) LINK_FLIGHT else LINK_SEARCH,
            "ok" to result.ok,
            "handler" to result.handler,
            "reason" to result.reason,
        )
        if (!result.ok) _failedUrl.value = url
    }

    fun openKeyPage(context: Context, kind: ApiKind) {
        val url =
            when (kind) {
                ApiKind.SERPAPI -> ApiKeyConfig.SERPAPI_KEY_PAGE
                ApiKind.ANTHROPIC -> ApiKeyConfig.ANTHROPIC_KEY_PAGE
            }
        val result = opener().open(context, url)
        GhLog.evt("key_page_opened", "kind" to kind.code, "ok" to result.ok, "handler" to result.handler, "reason" to result.reason)
        if (!result.ok) _failedUrl.value = url
    }

    fun openPlace(context: Context, iata: String, place: Place, index: Int) {
        val url = GoogleMapsPlace.url(place)
        val result = opener().open(context, url)
        GhLog.evt(
            "place_opened",
            "iata" to iata,
            "index" to index,
            "link" to GoogleMapsPlace.kind(place).code,
            "ok" to result.ok,
            "handler" to result.handler,
            "reason" to result.reason,
        )
        if (!result.ok) _failedUrl.value = url
    }

    fun dismissFailure() {
        _failedUrl.value = null
    }

    private fun showTrips(context: Context, reason: String) {
        containers.closeFares(reason)
        containers.openTrips(reason, context)
    }

    private fun tellTrips(message: TripsMessage) {
        if (containers.tripsOpen.value) tripsSession.post(message)
    }

    private fun browse(context: Context, query: LinkQuery, provider: FlightProvider) {
        val url = FlightLinkBuilder.build(provider, query)
        GhLog.evt("link_built", "provider" to provider, "host" to FlightLinkBuilder.host(url), "chars" to url.length)
        val result = opener().open(context, url)
        GhLog.evt("link_opened", "provider" to provider, "ok" to result.ok, "handler" to result.handler, "reason" to result.reason)
        if (!result.ok) _failedUrl.value = url
    }

    companion object {
        const val PLAN_DOCK = "dock"
        const val PLAN_CHUPI = "chupi"
        private const val REASON_FULL = "full"
        private const val MODE_FARES = "fares"
        private const val MODE_BROWSER = "browser"
        private const val REASON_SEARCH = "search"
        private const val REASON_SAVE = "save"
        private const val REASON_SAVED = "saved"
        private const val REASON_ROW = "row"
        private const val SOURCE_SAVE = "save"
        private const val SOURCE_SAVED = "saved"
        private const val LINK_FLIGHT = "flight"
        private const val LINK_SEARCH = "search"
    }
}
