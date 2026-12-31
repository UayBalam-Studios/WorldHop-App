package com.uaybalam.worldhop.ui.windows.trips

import android.content.Context
import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.core.airports.Airport
import com.uaybalam.worldhop.core.airports.AirportsState
import com.uaybalam.worldhop.core.config.SavedTripsConfig
import com.uaybalam.worldhop.core.destination.Place
import com.uaybalam.worldhop.core.destination.PlaceCategory
import com.uaybalam.worldhop.core.destination.PlaceFilter
import com.uaybalam.worldhop.core.destination.RankedCategory
import com.uaybalam.worldhop.core.finder.Guide
import com.uaybalam.worldhop.core.itinerary.ItineraryStop
import com.uaybalam.worldhop.core.itinerary.PlanDays
import com.uaybalam.worldhop.core.landmarks.ShelfCatalog
import com.uaybalam.worldhop.core.saved.SavedTrip
import com.uaybalam.worldhop.core.settings.AppSettings
import com.uaybalam.worldhop.data.destination.PhotoLoader
import com.uaybalam.worldhop.data.fares.LogoCache
import com.uaybalam.worldhop.domain.DestinationKey
import com.uaybalam.worldhop.domain.DestinationState
import com.uaybalam.worldhop.domain.FareState
import com.uaybalam.worldhop.domain.PlanState
import com.uaybalam.worldhop.domain.TripsMessage
import com.uaybalam.worldhop.domain.TripsTab
import com.uaybalam.worldhop.domain.itinerary
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.platform.AppContainer
import com.uaybalam.worldhop.platform.Clock
import com.uaybalam.worldhop.platform.DebugCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TripsViewModel(private val app: AppContainer) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val trips: StateFlow<List<SavedTrip>> = app.savedTrips.items
    val selectedId: StateFlow<String?> = app.tripsSession.selectedId
    val newId: StateFlow<String?> = app.tripsSession.newId
    val settings: StateFlow<AppSettings> = app.settings.state
    val airports: StateFlow<AirportsState> = app.airports.state
    val fares: StateFlow<FareState> = app.fares.state

    val live: StateFlow<Boolean> = app.live

    val guide: StateFlow<Guide?> = app.finderGuide.guide
    val shelf: StateFlow<ShelfCatalog?> = app.landmarks.shelf
    val thumbnails: PhotoLoader = app.thumbnails
    val messages: Flow<TripsMessage> = app.tripsSession.messages
    val logos: LogoCache = app.logos
    val clock: Clock = app.clock
    val tab: StateFlow<TripsTab> = app.tripsSession.tab
    val destinations: StateFlow<Map<DestinationKey, DestinationState>> = app.destinations.states

    val photos: PhotoLoader get() = app.photos

    val plans: StateFlow<Map<String, PlanState>> = app.itineraries.states
    val planOff: StateFlow<Boolean> = app.itineraries.off
    val planGuide: StateFlow<Boolean> = app.itineraries.guide

    private val _planDays = MutableStateFlow<Map<String, Int>>(emptyMap())

    val planDays: StateFlow<Map<String, Int>> = _planDays.asStateFlow()

    private val _planPages = Channel<Int>(Channel.CONFLATED)

    val planPages: Flow<Int> = _planPages.receiveAsFlow()

    val planEditor = PlanEditor(app, scope) { placesOff.value }

    private val _filter = MutableStateFlow(PlaceFilter.ALL)
    val filter: StateFlow<PlaceFilter> = _filter.asStateFlow()

    private var categoriesLogged: Triple<String, List<RankedCategory>, List<PlaceCategory>>? = null

    private val _menuOpen = MutableStateFlow(false)
    val menuOpen: StateFlow<Boolean> = _menuOpen.asStateFlow()

    private val _deleteArmed = MutableStateFlow(false)
    val deleteArmed: StateFlow<Boolean> = _deleteArmed.asStateFlow()
    private var disarm: Job? = null

    private val _note = MutableStateFlow("")

    val note: StateFlow<String> = _note.asStateFlow()
    private var noteTripId: String? = null

    private var pendingNote: Pair<String, String>? = null
    private var noteSave: Job? = null

    fun start() {
        app.tripsSession.ensureSelection()
        app.destinations.onWindowOpened()
        planEditor.start()
        scope.launch { app.debugCommands.collect(::onDebugCommand) }
        scope.launch {
            val source = combine(app.destinations.revision, app.live) { revision, live -> SourceState(revision, live) }
            combine(trips, selectedId, tab, airports, source) { items, _, tab, airports, source ->
                val trip = app.tripsSession.selected(items)
                val airport = trip?.let { (airports as? AirportsState.Ready)?.index?.get(it.query.link.to) }
                DestinationLoad(trip, airport, withPlaces = tab == TripsTab.THINGS, source)
            }
                .distinctUntilChanged { old, new -> old.same(new) }
                .collect { load -> load.trip?.let { app.destinations.load(it, load.airport, load.withPlaces) } }
        }
        scope.launch {
            combine(trips, selectedId, tab, app.itineraries.off, app.itineraries.revision) { items, _, tab, off, revision ->
                app.tripsSession.selected(items)?.takeIf { tab == TripsTab.PLAN && !off }?.let { it to revision }
            }
                .distinctUntilChanged { old, new -> old?.first?.id == new?.first?.id && old?.second == new?.second }
                .collect { shown -> shown?.first?.let(app.itineraries::load) }
        }
        scope.launch {
            combine(trips, selectedId) { items, _ -> app.tripsSession.selected(items) }
                .map { it?.id to it?.note }
                .distinctUntilChanged { old, new -> old.first == new.first }
                .collect { (id, note) ->
                    flushNote()
                    noteTripId = id
                    _note.value = note.orEmpty()
                }
        }
    }

    fun onWindowGone() {
        flushNote()
        planEditor.onWindowGone()
        app.tripsSession.onWindowGone()
    }

    fun dispose() = scope.cancel()

    fun selected(): SavedTrip? = app.tripsSession.selected(trips.value)

    fun onSelect(id: String) = select(id, SOURCE_TAP)

    fun onNoteChange(text: String) {
        val id = noteTripId ?: return
        val capped = text.take(SavedTripsConfig.NOTE_MAX_CHARS)
        _note.value = capped
        pendingNote = id to capped
        noteSave?.cancel()
        noteSave =
            scope.launch {
                delay(SavedTripsConfig.NOTE_SAVE_DELAY_MS)
                savePendingNote()
            }
    }

    fun onBook(context: Context) {
        selected()?.let { app.searchCoordinator.bookSaved(context, it) }
    }

    fun onOpenPlace(context: Context, place: Place) {
        val trip = selected() ?: return
        val places = destinations.value[destinationKey(trip)]?.places.orEmpty()
        app.searchCoordinator.openPlace(context, trip.query.link.to, place, places.indexOf(place) + 1)
    }

    fun canBook(trip: SavedTrip): Boolean = !app.searchCoordinator.datesPassed(trip)

    fun canRefresh(trip: SavedTrip): Boolean = app.searchCoordinator.canCheck(trip)

    fun onMore() {
        _menuOpen.value = true
    }

    fun onMenuDismiss() = closeMenu()

    fun onRefresh(force: Boolean = false) {
        closeMenu()
        selected()?.let { app.searchCoordinator.checkSaved(it.id, force) }
    }

    fun onDelete() {
        val trip = selected() ?: return
        if (!_deleteArmed.value) {
            _deleteArmed.value = true
            disarm?.cancel()
            disarm =
                scope.launch {
                    delay(UiConfig.CONFIRM_ARM_MS)
                    _deleteArmed.value = false
                }
            return
        }
        closeMenu()
        delete(trip.id)
    }

    fun onUndo() = app.tripsSession.undoDelete()

    fun onUndoPlan(id: String) = app.tripsSession.undoPlan(id)

    fun onTab(tab: TripsTab) = app.tripsSession.selectTab(tab)

    fun onFilter(filter: PlaceFilter) {
        _filter.value = filter
        val places = selected()?.let { destinations.value[destinationKey(it)]?.places }.orEmpty()
        GhLog.evt("places_filter", "value" to filter.code, "count" to filter.apply(places).size)
    }

    fun onCategoriesShown(iata: String, ranked: List<RankedCategory>, shown: List<PlaceCategory>) {
        val logged = Triple(iata, ranked, shown)
        if (logged == categoriesLogged) return
        categoriesLogged = logged
        GhLog.evt(
            "places_categories",
            "iata" to iata,
            "ranked" to ranked.joinToString(",") { "${it.category.code}:${it.count}" }.ifEmpty { null },
            "shown" to shown.joinToString(",") { it.code }.ifEmpty { null },
        )
    }

    fun destinationKey(trip: SavedTrip): DestinationKey = app.destinations.key(trip)

    fun onPlanDays(trip: SavedTrip, days: Int) {
        val value = PlanDays.clamp(days)
        if (value == planDaysFor(trip)) return
        _planDays.value = _planDays.value + (trip.id to value)
        GhLog.evt("plan_days", "trip" to trip.id, "value" to value)
    }

    fun onPlan(trip: SavedTrip, days: Int) {
        val index = (airports.value as? AirportsState.Ready)?.index
        app.itineraries.plan(trip, index?.get(trip.query.link.from), index?.get(trip.query.link.to), days)
    }

    fun onPlanAgain(trip: SavedTrip, days: Int) {
        if (planEditor.onPlanAgain(trip)) onPlan(trip, days)
    }

    fun onAddStop(trip: SavedTrip, day: Int) = planEditor.onAddStop(trip, day, toAirport(trip))

    private fun toAirport(trip: SavedTrip): Airport? = (airports.value as? AirportsState.Ready)?.index?.get(trip.query.link.to)

    fun onCancelPlan(trip: SavedTrip) = app.itineraries.cancel(trip.id)

    fun onOpenStop(context: Context, trip: SavedTrip, stop: ItineraryStop) {
        val place = stop.place?.toPlace() ?: return
        val places = destinations.value[destinationKey(trip)]?.places.orEmpty()
        val index = places.indexOfFirst { it.title == place.title && it.placeId == place.placeId }
        app.searchCoordinator.openPlace(context, trip.query.link.to, place, index + 1)
    }

    private fun planDaysFor(trip: SavedTrip): Int {
        val state = plans.value[trip.id]
        return _planDays.value[trip.id]
            ?: (state as? PlanState.Planning)?.days
            ?: (state as? PlanState.Failed)?.days
            ?: state?.itinerary?.days?.size
            ?: PlanDays.default(trip)
    }

    val placesOff: StateFlow<Boolean> =
        combine(app.live, app.apiKeys.state, app.destinations.revision) { _, _, _ -> app.destinations.placesOff() }
            .stateIn(scope, SharingStarted.Eagerly, app.destinations.placesOff())

    private fun select(id: String, source: String) {
        flushNote()
        closeMenu()
        app.tripsSession.select(id, source)
    }

    private fun delete(id: String) {
        if (pendingNote?.first == id) {
            noteSave?.cancel()
            pendingNote = null
        }
        app.tripsSession.delete(id)
    }

    private fun flushNote() {
        noteSave?.cancel()
        savePendingNote()
    }

    private fun savePendingNote() {
        val (id, text) = pendingNote ?: return
        pendingNote = null
        app.savedTrips.setNote(id, text)
    }

    private fun closeMenu() {
        _menuOpen.value = false
        _deleteArmed.value = false
        disarm?.cancel()
    }

    private fun onDebugCommand(command: DebugCommand) {
        val arg = command.arg?.trim()
        val trip = { n: String? -> n?.toIntOrNull()?.let { trips.value.getOrNull(it - 1) } }
        val shown = selected()
        if (planEditor.onDebugCommand(command.cmd, arg, shown, shown?.let(::toAirport))) return
        when (command.cmd) {
            "trip_select" -> trip(arg)?.let { select(it.id, SOURCE_DEBUG) }
            "trip_note" -> arg?.let { onNoteChange(it.removeSurrounding("\"")) }
            "trip_refresh" -> onRefresh(force = arg == FORCE)
            "trip_delete" -> trip(arg)?.let { delete(it.id) }
            "trip_undo" -> onUndo()
            "plan_saved_undo" -> selected()?.takeIf { it.isPlan }?.let { onUndoPlan(it.id) }
            "trip_book" -> onBook(app.containers.context())
            "trip_tab" -> TripsTab.entries.firstOrNull { it.code == arg }?.let(::onTab)
            "places_filter" -> PlaceFilter.of(arg)?.let(::onFilter)
            "place_open" -> arg?.toIntOrNull()?.let(::placeAt)?.let { onOpenPlace(app.containers.context(), it) }
            "plan_run" -> selected()?.let { onPlan(it, arg?.toIntOrNull()?.let(PlanDays::clamp) ?: planDaysFor(it)) }
            "plan_cancel" -> selected()?.let(::onCancelPlan)
            "plan_days" -> selected()?.let { trip -> arg?.toIntOrNull()?.let { onPlanDays(trip, it) } }
            "plan_page" ->
                when (arg) {
                    NEXT -> _planPages.trySend(UiConfig.PLAN_PAGE_SIZE)
                    PREV -> _planPages.trySend(-UiConfig.PLAN_PAGE_SIZE)
                }
            "plan_open" -> stopAt(arg)?.let { (trip, stop) -> onOpenStop(app.containers.context(), trip, stop) }
            "plan_clear" -> selected()?.let { app.itineraries.clear(it.id) }
            "plan_again" -> selected()?.let { onPlanAgain(it, planDaysFor(it)) }
        }
    }

    private fun stopAt(arg: String?): Pair<SavedTrip, ItineraryStop>? {
        val (day, n) = arg?.split(':')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 } ?: return null
        val trip = selected() ?: return null
        val stop = plans.value[trip.id]?.itinerary?.days?.getOrNull(day - 1)?.stops?.getOrNull(n - 1) ?: return null
        return trip to stop
    }

    private fun placeAt(n: Int): Place? = selected()?.let { destinations.value[destinationKey(it)]?.places?.getOrNull(n - 1) }

    private companion object {
        const val SOURCE_TAP = "tap"
        const val SOURCE_DEBUG = "debug"
        const val FORCE = "force"
        const val NEXT = "next"
        const val PREV = "prev"
    }
}

private data class SourceState(val revision: Int, val live: Boolean)

private data class DestinationLoad(val trip: SavedTrip?, val airport: Airport?, val withPlaces: Boolean, val revision: SourceState) {
    fun same(other: DestinationLoad): Boolean =
        trip?.id == other.trip?.id && (airport == null) == (other.airport == null) && withPlaces == other.withPlaces &&
            revision == other.revision
}
