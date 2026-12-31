package com.uaybalam.worldhop.ui.windows.search

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Process
import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.core.airports.Airport
import com.uaybalam.worldhop.core.airports.AirportSearch
import com.uaybalam.worldhop.core.airports.AirportsState
import com.uaybalam.worldhop.core.airports.Suggestion
import com.uaybalam.worldhop.core.config.SearchConfig
import com.uaybalam.worldhop.core.globe.FocusReason
import com.uaybalam.worldhop.core.globe.GlobeAction
import com.uaybalam.worldhop.core.globe.GlobeMessage
import com.uaybalam.worldhop.core.saved.SavedTrip
import com.uaybalam.worldhop.core.settings.AppSettings
import com.uaybalam.worldhop.core.trip.Field
import com.uaybalam.worldhop.core.trip.RecentSearch
import com.uaybalam.worldhop.core.trip.SelectSource
import com.uaybalam.worldhop.core.trip.TripAction
import com.uaybalam.worldhop.core.trip.TripDraft
import com.uaybalam.worldhop.core.trip.TripRules
import com.uaybalam.worldhop.core.trip.TripType
import com.uaybalam.worldhop.domain.CompanionSession
import com.uaybalam.worldhop.domain.DatesPanelCommand
import com.uaybalam.worldhop.domain.DatesSession
import com.uaybalam.worldhop.domain.FareState
import com.uaybalam.worldhop.domain.SearchStatus
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.platform.AppContainer
import com.uaybalam.worldhop.platform.DebugCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeParseException

data class Typing(val field: Field, val query: String, val suggestions: List<Suggestion>?)

enum class DockMessage { NO_AIRPORTS_HERE, LINK_COPIED }

class SearchViewModel(private val app: AppContainer) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val trip: StateFlow<TripDraft> = app.tripRepository.state
    val datesPassed: StateFlow<Boolean> = app.tripRepository.datesPassed
    val airports: StateFlow<AirportsState> = app.airports.state
    val recents: StateFlow<List<RecentSearch>> = app.recents.items
    val savedTrips: StateFlow<List<SavedTrip>> = app.savedTrips.items
    val savedTripsLoaded: StateFlow<Boolean> = app.savedTrips.loaded
    val settings: StateFlow<AppSettings> = app.settings.state
    val failedUrl: StateFlow<String?> = app.searchCoordinator.failedUrl

    private val _message = MutableStateFlow<DockMessage?>(null)
    val message: StateFlow<DockMessage?> = _message.asStateFlow()
    private var messageJob: Job? = null

    val fares: StateFlow<FareState> = app.fares.state

    private val _typing = MutableStateFlow<Typing?>(null)
    val typing: StateFlow<Typing?> = _typing.asStateFlow()
    private var searchJob: Job? = null

    private var focusedField: Field? = null

    val datesOpen: StateFlow<Boolean> = app.dates.open

    private val _focusRequests = MutableSharedFlow<Field>(extraBufferCapacity = 1)
    val focusRequests: SharedFlow<Field> = _focusRequests

    private val _closeKeyboard = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val closeKeyboard: SharedFlow<String> = _closeKeyboard

    private fun closeKeyboard(reason: String) {
        if (focusedField == null) return
        _closeKeyboard.tryEmit(reason)
    }

    fun onKeyboardClosed(reason: String) = GhLog.evt("keyboard_closed", "reason" to reason)

    fun start() {
        scope.launch { app.debugCommands.collect(::onDebugCommand) }
        scope.launch { app.finder.focusRequests.collect { _focusRequests.tryEmit(it) } }
        scope.launch {
            app.globeSession.messages.collect { message ->
                when (message) {
                    GlobeMessage.NO_AIRPORTS_HERE -> show(DockMessage.NO_AIRPORTS_HERE)
                }
            }
        }
        scope.launch {
            var previous = trip.value
            trip.collect { draft ->
                val typing = _typing.value
                if (typing != null && draft.airport(typing.field) != previous.airport(typing.field)) {
                    onDismissSuggestions()
                    closeKeyboard(KEYBOARD_SELECTION)
                }
                previous = draft
            }
        }
    }

    fun dispose() {
        app.dates.close(DatesSession.REASON_GLOBE)
        scope.cancel()
    }

    fun onFirstComposition() {
        if (app.launchHandled) return
        app.launchHandled = true
        GhLog.evt(
            "launch_window_shown",
            "elapsed_ms" to app.clock.elapsedRealtimeMs() - Process.getStartElapsedRealtime(),
        )
    }

    private fun show(message: DockMessage) {
        messageJob?.cancel()
        _message.value = message
        messageJob =
            scope.launch {
                delay(HINT_MESSAGE_MS)
                _message.value = null
            }
    }

    fun onRecentsShown(field: Field, count: Int) = GhLog.evt("recents_shown", "field" to field, "count" to count)

    fun onHintShown(kind: String) = GhLog.evt("hint", "kind" to kind)

    fun status(trip: TripDraft, airports: AirportsState, datesPassed: Boolean, shelfShowing: Boolean = false): SearchStatus =
        SearchStatus.of(airports, TripRules.check(trip, app.clock.today()), datesPassed, trip.to, shelfShowing)

    fun airport(iata: String?): Airport? = iata?.let { (airports.value as? AirportsState.Ready)?.index?.get(it) }

    fun onFieldTapped(field: Field) = app.tripRepository.dispatch(TripAction.SetActive(field))

    fun onFieldFocus(field: Field, focused: Boolean) {
        val typing = _typing.value
        focusedField = if (focused) field else focusedField.takeIf { it != field }
        if (focused) {
            onFieldTapped(field)
            if (typing?.field != field) {
                searchJob?.cancel()
                _typing.value = Typing(field, query = "", suggestions = null)
            }
        } else if (typing?.field == field && (typing.query.isBlank() || typing.suggestions == null)) {
            onDismissSuggestions()
        }
    }

    fun onQueryChange(field: Field, text: String) {
        searchJob?.cancel()
        _typing.value = Typing(field, text, suggestions = null)
        if (text.isBlank()) return
        val search = app.airports.search ?: return
        searchJob =
            scope.launch {
                delay(SearchConfig.DEBOUNCE_MS)
                val (found, ms) = withContext(Dispatchers.Default) { timed(search, text) }
                _typing.value = Typing(field, text, found)
                GhLog.evt(
                    "suggestions",
                    "field" to field,
                    "query" to text,
                    "count" to found.size,
                    "first" to found.firstOrNull()?.airport?.iata,
                    "ms" to ms,
                )
            }
    }

    fun onSuggestionChosen(index: Int) {
        val typing = _typing.value ?: return
        val suggestion = typing.suggestions?.getOrNull(index) ?: return
        choose(typing.field, suggestion.airport)
    }

    fun onImeSearch(field: Field) {
        val typing = _typing.value?.takeIf { it.field == field }
        val suggestions = typing?.let { it.suggestions ?: app.airports.search?.search(it.query) }
        suggestions?.let(AirportSearch::keyPick)?.let { choose(field, it) }
        closeKeyboard(KEYBOARD_SEARCH_KEY)
    }

    fun onSuggestionsDismissed() {
        val typing = _typing.value ?: return
        if (typing.field == focusedField) {
            searchJob?.cancel()
            _typing.value = typing.copy(suggestions = null)
        } else {
            onDismissSuggestions()
        }
    }

    fun onDismissSuggestions() {
        searchJob?.cancel()
        _typing.value = null
    }

    fun onClear(field: Field) {
        if (_typing.value?.field == field) onDismissSuggestions()
        app.tripRepository.dispatch(TripAction.Clear(field))
    }

    fun onSwap() = app.tripRepository.dispatch(TripAction.Swap)

    fun onTripType(tripType: TripType) = app.tripRepository.dispatch(TripAction.SetTripType(tripType))

    fun onPassengers(count: Int) = app.tripRepository.dispatch(TripAction.SetPassengers(count))

    fun onDates(departure: LocalDate, returnDate: LocalDate?) =
        app.tripRepository.dispatch(TripAction.SetDates(departure, returnDate))

    fun onOpenDates(reason: String = REASON_USER) {
        if (datesOpen.value) return
        onDismissSuggestions()
        app.dates.show(reason)
    }

    fun onSearch(context: Context) = app.searchCoordinator.search(context)

    fun onCopyLink(context: Context) {
        val url = failedUrl.value ?: return
        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(CLIP_LABEL, url))
        GhLog.evt("link_copied")
        app.searchCoordinator.dismissFailure()
        show(DockMessage.LINK_COPIED)
    }

    fun onDismissFailure() = app.searchCoordinator.dismissFailure()

    fun onSettings(context: Context) = app.containers.toggleSettings(context)

    fun onTrips(context: Context) = app.containers.toggleTrips(context)

    fun onLandmarks(context: Context) = app.containers.toggleShelf(context)

    fun onChupi() = app.companion.summon(CompanionSession.SOURCE_BUTTON)

    fun onChupiTip(left: Boolean) = GhLog.evt("chupi_tip", "side" to if (left) "left" else "right")

    fun onRecentChosen(index: Int) {
        val recent = recents.value.getOrNull(index) ?: return
        val loaded = (airports.value as? AirportsState.Ready)?.index ?: return
        onDismissSuggestions()
        closeKeyboard(KEYBOARD_RECENT)
        app.tripRepository.applyRecent(recent, loaded, position = index + 1)
        if (routeComplete()) return
        airport(trip.value.from)?.let { app.globeSession.dispatch(GlobeAction.FlyTo(it.latLon, FocusReason.FLY, app.clock.uptimeMs())) }
    }

    private fun choose(field: Field, airport: Airport) {
        onDismissSuggestions()
        closeKeyboard(KEYBOARD_PICK)
        app.tripRepository.dispatch(TripAction.SelectAirport(airport.iata, field, SelectSource.SEARCH))
        if (routeComplete()) return
        app.globeSession.dispatch(GlobeAction.FlyTo(airport.latLon, FocusReason.SEARCH, app.clock.uptimeMs()))
    }

    private fun routeComplete(): Boolean = trip.value.let { it.from != null && it.to != null && it.from != it.to }

    private fun timed(search: AirportSearch, text: String): Pair<List<Suggestion>, Double> {
        val start = System.nanoTime()
        val found = search.search(text)
        return found to (System.nanoTime() - start) / NANOS_PER_MS
    }

    private fun onDebugCommand(command: DebugCommand) {
        val arg = command.arg?.trim()
        when (command.cmd) {
            "field" -> field(arg)?.let(::onFieldTapped)
            "field_focus" -> field(arg)?.let(_focusRequests::tryEmit)
            "type" -> if (arg != null) onQueryChange(trip.value.active, arg)
            "suggest" -> arg?.toIntOrNull()?.let { onSuggestionChosen(it - 1) }
            "clear" -> field(arg)?.let(::onClear)
            "swap" -> onSwap()
            "trip" ->
                when (arg) {
                    "round" -> onTripType(TripType.ROUND_TRIP)
                    "oneway" -> onTripType(TripType.ONE_WAY)
                }
            "pax" -> arg?.toIntOrNull()?.let(::onPassengers)
            "dates" -> dates(arg)?.let { (departure, returnDate) -> onDates(departure, returnDate) }
            "dates_panel" -> datesPanel(arg)
            "search" -> onSearch(app.containers.context())
            "trips" -> onTrips(app.containers.context())
            "recent" -> arg?.toIntOrNull()?.let { onRecentChosen(it - 1) }
            "recents" -> field(arg)?.let(_focusRequests::tryEmit)
        }
    }

    private fun datesPanel(arg: String?) {
        val words = arg?.split(' ')?.filter { it.isNotBlank() } ?: return
        when (words.firstOrNull()) {
            "open" -> onOpenDates()
            "cancel" -> app.dates.close(DatesSession.REASON_CANCEL)
            "ok" -> app.dates.command(DatesPanelCommand.Confirm)
            "pick" ->
                dates(words.drop(1).joinToString(" "))?.let { (departure, returnDate) ->
                    app.dates.command(DatesPanelCommand.Pick(departure, returnDate))
                }
        }
    }

    private fun field(arg: String?): Field? =
        when (arg) {
            "from" -> Field.FROM
            "to" -> Field.TO
            else -> null
        }

    private fun dates(arg: String?): Pair<LocalDate, LocalDate?>? {
        val parts = arg?.split(' ')?.filter { it.isNotBlank() } ?: return null
        return try {
            LocalDate.parse(parts[0]) to parts.getOrNull(1)?.let(LocalDate::parse)
        } catch (e: DateTimeParseException) {
            null
        } catch (e: IndexOutOfBoundsException) {
            null
        }
    }

    private companion object {
        const val CLIP_LABEL = "World Hop"
        const val NANOS_PER_MS = 1_000_000.0
        const val HINT_MESSAGE_MS = UiConfig.NO_AIRPORTS_SNACK_MS
        const val REASON_USER = "user"
        const val KEYBOARD_PICK = "pick"
        const val KEYBOARD_RECENT = "recent"
        const val KEYBOARD_SEARCH_KEY = "search_key"
        const val KEYBOARD_SELECTION = "selection"
    }
}
