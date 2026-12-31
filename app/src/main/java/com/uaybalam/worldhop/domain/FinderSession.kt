package com.uaybalam.worldhop.domain

import com.uaybalam.worldhop.core.airports.Airport
import com.uaybalam.worldhop.core.airports.AirportSearch
import com.uaybalam.worldhop.core.airports.AirportsState
import com.uaybalam.worldhop.core.airports.Suggestion
import com.uaybalam.worldhop.core.config.FinderConfig
import com.uaybalam.worldhop.core.config.SearchConfig
import com.uaybalam.worldhop.core.finder.Company
import com.uaybalam.worldhop.core.finder.FinderAction
import com.uaybalam.worldhop.core.finder.FinderContext
import com.uaybalam.worldhop.core.finder.FinderEffect
import com.uaybalam.worldhop.core.finder.FinderReducer
import com.uaybalam.worldhop.core.finder.FinderStage
import com.uaybalam.worldhop.core.finder.FinderState
import com.uaybalam.worldhop.core.finder.Guide
import com.uaybalam.worldhop.core.finder.HomeAirports
import com.uaybalam.worldhop.core.finder.HomeHints
import com.uaybalam.worldhop.core.finder.Reach
import com.uaybalam.worldhop.core.finder.TripLength
import com.uaybalam.worldhop.core.finder.TripStyle
import com.uaybalam.worldhop.core.finder.WeatherWish
import com.uaybalam.worldhop.core.globe.FocusReason
import com.uaybalam.worldhop.core.globe.GlobeAction
import com.uaybalam.worldhop.core.l10n.UiLanguage
import com.uaybalam.worldhop.core.landmarks.GlobeRing
import com.uaybalam.worldhop.core.landmarks.ShelfCatalog
import com.uaybalam.worldhop.core.tour.TourCard
import com.uaybalam.worldhop.core.tour.TourStep
import com.uaybalam.worldhop.core.trip.Field
import com.uaybalam.worldhop.core.trip.SelectSource
import com.uaybalam.worldhop.core.trip.TripAction
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.platform.AppLocale
import com.uaybalam.worldhop.platform.Clock
import com.uaybalam.worldhop.platform.ContainerController
import com.uaybalam.worldhop.platform.DebugCommand
import java.time.Month
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class FromTyping(val query: String = "", val matches: List<Suggestion>? = null)

class FinderSession(
    private val guide: StateFlow<Guide?>,
    private val airports: StateFlow<AirportsState>,
    private val airportSearch: () -> AirportSearch?,
    private val landmarks: StateFlow<ShelfCatalog?>,
    private val shelf: ShelfSession,
    private val trip: TripRepository,
    private val recents: RecentsRepository,
    private val containers: ContainerController,
    private val globeSession: GlobeSession,
    private val search: SearchCoordinator,
    private val chat: ChupiChat,
    private val tourCard: StateFlow<TourCard?>,
    private val walkthrough: StateFlow<Boolean>,
    private val dates: DatesSession,
    private val clock: Clock,
    private val debugCommands: SharedFlow<DebugCommand>,
    private val scope: CoroutineScope,
    private val region: () -> String? = { null },
    private val ui: () -> UiLanguage = { UiLanguage.EN },
) {
    private val _state = MutableStateFlow(FinderState())
    val state: StateFlow<FinderState> = _state.asStateFlow()

    private val _ring = MutableStateFlow<GlobeRing?>(null)
    val ring: StateFlow<GlobeRing?> = _ring.asStateFlow()

    private val _focusRequests = MutableSharedFlow<Field>(extraBufferCapacity = 1)

    val focusRequests: SharedFlow<Field> = _focusRequests.asSharedFlow()

    private val _fromTyping = MutableStateFlow(FromTyping())

    val fromTyping: StateFlow<FromTyping> = _fromTyping.asStateFlow()
    private var fromSearch: Job? = null

    private val _fieldFocus = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    val fieldFocus: SharedFlow<Unit> = _fieldFocus.asSharedFlow()

    val available: StateFlow<Boolean> = guide.map { it != null }.stateIn(scope, SharingStarted.Eagerly, false)

    private var zoneOverride: String? = null
    private val zoneChanged = MutableStateFlow(0)

    val homes: StateFlow<List<Airport>> =
        combine(airports, trip.state.map { it.from }.distinctUntilChanged(), recents.items, landmarks, zoneChanged) { state, from, recent, catalog, _ ->
            val index = (state as? AirportsState.Ready)?.index ?: return@combine emptyList()
            HomeAirports.suggest(index, hints(from, recent.map { it.from }), catalog)
        }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    var openBox: () -> Unit = {}

    var searchNow: () -> Unit = {}

    fun start() {
        shelf.backToPicks = { dispatch(FinderAction.PreviewBack) }
        scope.launch {
            chat.ui.map { it.open && !it.guide }.distinctUntilChanged().filter { it }.collect {
                dispatch(FinderAction.Open(inTour = false, tripFrom = trip.state.value.from, reason = REASON_BOX))
            }
        }
        scope.launch {
            tourCard.map { it == TourCard.Step(TourStep.TO) }.distinctUntilChanged().filter { it }.collect {
                dispatch(FinderAction.Open(inTour = true, tripFrom = trip.state.value.from, reason = REASON_WALKTHROUGH))
            }
        }
        scope.launch {
            trip.state.collect { t ->
                val s = _state.value
                if (s.stage == FinderStage.ASK && s.step == 1 && t.from != null && t.from != s.answers.from) {
                    dispatch(FinderAction.SetFrom(t.from!!, fromTrip = true))
                }
                if (s.stage == FinderStage.READY) dispatch(FinderAction.TripChanged(t.from, t.to, t.departure, t.returnDate))
            }
        }
        scope.launch {
            state.map { it.typingFrom }.distinctUntilChanged().filter { !it }.collect {
                fromSearch?.cancel()
                _fromTyping.value = FromTyping()
            }
        }
        scope.launch { search.started.collect { dispatch(FinderAction.Searched) } }
        scope.launch { search.saved.collect { dispatch(FinderAction.Searched) } }
        scope.launch { containers.picksOpen.drop(1).filter { !it }.collect { dispatch(FinderAction.PicksClosed) } }
        scope.launch { containers.previewOpen.drop(1).filter { !it }.collect { dispatch(FinderAction.PreviewGone) } }
        scope.launch { debugCommands.collect(::onDebugCommand) }
    }

    fun dispatch(action: FinderAction) {
        val index = (airports.value as? AirportsState.Ready)?.index
        val step = FinderReducer.reduce(_state.value, action, FinderContext(guide.value ?: Guide.EMPTY, index, clock.today()))
        _state.value = step.state
        step.events.forEach(GhLog::evt)
        step.effects.forEach(::run)
    }

    fun onFromQuery(text: String) {
        if (!_state.value.typingFrom) return
        fromSearch?.cancel()
        _fromTyping.value = FromTyping(text)
        if (text.isBlank()) return
        val airportSearch = airportSearch() ?: return
        fromSearch =
            scope.launch {
                delay(SearchConfig.DEBOUNCE_MS)
                val start = clock.uptimeMs()
                val found = withContext(Dispatchers.Default) { airportSearch.search(text, FinderConfig.FROM_MATCHES) }
                _fromTyping.value = FromTyping(text, found)
                GhLog.evt("finder_from_search", "chars" to text.trim().length, "count" to found.size, "ms" to clock.uptimeMs() - start)
            }
    }

    fun pickFromMatch(index: Int): Boolean {
        val airport = _fromTyping.value.matches?.getOrNull(index)?.airport ?: return false
        dispatch(FinderAction.SetFrom(airport.iata))
        return true
    }

    fun onFromKey(): Boolean {
        val typing = _fromTyping.value
        val found = typing.matches ?: airportSearch()?.search(typing.query, FinderConfig.FROM_MATCHES) ?: return false
        val airport = AirportSearch.keyPick(found) ?: return false
        dispatch(FinderAction.SetFrom(airport.iata))
        return true
    }

    fun airport(iata: String?): Airport? = iata?.let { (airports.value as? AirportsState.Ready)?.index?.get(it) }

    fun notNow() = chat.close(REASON_NOT_NOW)

    fun searchFares() {
        searchNow()
        chat.close(REASON_SEARCH)
    }

    private fun run(effect: FinderEffect) {
        when (effect) {
            is FinderEffect.SetFrom -> trip.dispatch(TripAction.SelectAirport(effect.iata, Field.FROM, SelectSource.CHUPI))
            FinderEffect.FocusTo -> _focusRequests.tryEmit(Field.TO)
            FinderEffect.OpenShelf -> containers.openShelf(REASON_FINDER)
            is FinderEffect.CloseBox -> chat.close(effect.reason)
            FinderEffect.OpenPicks -> containers.openPicks(REASON_FINDER)
            FinderEffect.ClosePicks -> containers.closePicks(REASON_FINDER)
            is FinderEffect.Preview -> shelf.previewFromPicks(effect.city, effect.iata)
            is FinderEffect.Show -> show(effect.iata)
            FinderEffect.ClearRing -> _ring.value = null
            is FinderEffect.SetUp -> {
                dates.close(REASON_FINDER)
                val t = effect.trip
                trip.dispatch(TripAction.SetUp(t.from, t.to, t.departure, t.returnDate, SelectSource.CHUPI))
                if (!chat.ui.value.open && !walkthrough.value) openBox()
            }
        }
    }

    private fun show(iata: String) {
        val airport = (airports.value as? AirportsState.Ready)?.index?.get(iata) ?: return
        val name = _state.value.detail?.place?.name ?: airport.cityIn(ui())
        _ring.value = GlobeRing(iata, name, 1)
        globeSession.dispatch(GlobeAction.FlyTo(airport.latLon, FocusReason.CHUPI, clock.uptimeMs()))
    }

    private fun hints(from: String?, recentFroms: List<String>): HomeHints {
        val zone = zoneOverride ?: ZoneId.systemDefault().id
        return HomeHints(tripFrom = from, recentFroms = recentFroms, zoneCity = HomeAirports.zoneCity(zone), country = zoneCountry(zone))
    }

    private fun zoneCountry(zone: String): String? = AppLocale.zoneRegion(zone) ?: region()

    private fun onDebugCommand(command: DebugCommand) {
        val arg = command.arg?.trim().orEmpty()
        when (command.cmd) {
            "finder" ->
                when (arg) {
                    "start" -> dispatch(FinderAction.HelpMe)
                    "next" -> dispatch(FinderAction.Next)
                    "back" -> dispatch(FinderAction.Back)
                    "others" -> dispatch(FinderAction.Others)
                    "closer" -> dispatch(FinderAction.Closer)
                    "setup" -> dispatch(FinderAction.SetUp)
                    "see" -> dispatch(FinderAction.SeeMyPicks)
                    "edit" -> dispatch(FinderAction.Edit)
                    "again" -> dispatch(FinderAction.Again)
                    "know" -> dispatch(FinderAction.KnowWhere)
                    "look" -> dispatch(FinderAction.LookAround)
                    "somewhere" -> dispatch(FinderAction.SomewhereElse)
                    "close_from" -> dispatch(FinderAction.CloseFromField)
                    "close" -> chat.close(REASON_DEBUG)
                    "reset" -> {
                        _state.value = FinderState()
                        _ring.value = null
                        GhLog.evt("finder_state", "state" to FinderStage.OFFER.code, "reason" to REASON_DEBUG)
                    }
                    else -> ignored(command)
                }
            "finder_answers" -> if (!answerAll(arg)) ignored(command)
            "finder_tell" -> arg.toIntOrNull()?.let { dispatch(FinderAction.Tell(it - 1)) } ?: ignored(command)
            "finder_date" -> arg.toIntOrNull()?.let { dispatch(FinderAction.PickOption(it - 1)) } ?: ignored(command)
            "finder_ready" ->
                when (arg) {
                    "search" -> searchFares()
                    "not_now" -> notNow()
                    else -> ignored(command)
                }
            "finder_from" -> onFromQuery(arg)
            "finder_from_pick" -> arg.toIntOrNull()?.let { if (!pickFromMatch(it - 1)) ignored(command) } ?: ignored(command)
            "finder_from_key" -> if (!onFromKey()) ignored(command)
            "finder_field_focus" -> _fieldFocus.tryEmit(Unit)
            "finder_home" -> {
                zoneOverride = arg.ifEmpty { null }
                zoneChanged.value++
                GhLog.evt("finder_home", "zone" to (zoneOverride ?: "device"), "suggested" to homes.value.joinToString(",") { it.iata })
            }
        }
    }

    private fun answerAll(arg: String): Boolean {
        val parts = arg.split(' ').filter { it.isNotBlank() }
        if (parts.size != ANSWER_PARTS) return false
        val company = Company.of(parts[1]) ?: return false
        val reach = Reach.of(parts[2]) ?: return false
        val styles = parts[3].split(',').map { TripStyle.of(it) ?: return false }
        val weather = WeatherWish.of(parts[4]) ?: return false
        val months = if (parts[5] == ANY) null else parts[5].split(',').map { month(it) ?: return false }
        val length = TripLength.of(parts[6]) ?: return false
        dispatch(FinderAction.HelpMe)
        dispatch(FinderAction.SetFrom(parts[0].uppercase()))
        dispatch(FinderAction.Next)
        dispatch(FinderAction.SetCompany(company))
        dispatch(FinderAction.SetReach(reach))
        dispatch(FinderAction.Next)
        val chosen = _state.value.answers.styles
        styles.filter { it !in chosen }.forEach { dispatch(FinderAction.ToggleStyle(it)) }
        dispatch(FinderAction.SetWeather(weather))
        dispatch(FinderAction.Next)
        if (months == null) {
            if (!_state.value.answers.anyTime) dispatch(FinderAction.AnyTime)
        } else {
            val picked = _state.value.answers.months
            months.filter { it !in picked }.forEach { dispatch(FinderAction.ToggleMonth(it)) }
        }
        dispatch(FinderAction.SetLength(length))
        dispatch(FinderAction.Next)
        return true
    }

    private fun month(code: String): Month? = Month.entries.firstOrNull { it.name.take(MONTH_CODE).equals(code, ignoreCase = true) }

    private fun ignored(command: DebugCommand) = GhLog.evt("debug_cmd_ignored", "cmd" to command.cmd, "arg" to command.arg)

    companion object {
        val COMMANDS =
            setOf(
                "finder",
                "finder_answers",
                "finder_tell",
                "finder_date",
                "finder_ready",
                "finder_home",
                "finder_from",
                "finder_from_pick",
                "finder_from_key",
                "finder_field_focus",
            )

        const val REASON_BOX = "box"
        const val REASON_WALKTHROUGH = "walkthrough"
        const val REASON_FINDER = "finder"
        const val REASON_NOT_NOW = "not_now"
        const val REASON_SEARCH = "search"
        const val REASON_DEBUG = "debug"

        private const val ANSWER_PARTS = 7
        private const val ANY = "any"
        private const val MONTH_CODE = 3
    }
}
