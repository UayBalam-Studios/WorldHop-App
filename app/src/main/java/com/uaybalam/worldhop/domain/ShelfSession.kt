package com.uaybalam.worldhop.domain

import com.uaybalam.worldhop.core.airports.AirportsState
import com.uaybalam.worldhop.core.config.ShelfConfig
import com.uaybalam.worldhop.core.globe.FocusReason
import com.uaybalam.worldhop.core.globe.GlobeAction
import com.uaybalam.worldhop.core.landmarks.LandmarkShelf
import com.uaybalam.worldhop.core.landmarks.PreviewSelection
import com.uaybalam.worldhop.core.landmarks.ShelfCard
import com.uaybalam.worldhop.core.landmarks.ShelfCatalog
import com.uaybalam.worldhop.core.landmarks.ShelfRegion
import com.uaybalam.worldhop.core.trip.Field
import com.uaybalam.worldhop.core.trip.SelectSource
import com.uaybalam.worldhop.core.trip.TripAction
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.platform.Clock
import com.uaybalam.worldhop.platform.ContainerController
import com.uaybalam.worldhop.platform.DebugCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ShelfSession(
    private val shelf: StateFlow<ShelfCatalog?>,
    private val loaded: StateFlow<Boolean>,
    private val containers: ContainerController,
    private val globe: GlobeSession,
    private val airports: StateFlow<AirportsState>,
    private val trips: TripRepository,
    private val clock: Clock,
    private val debugCommands: SharedFlow<DebugCommand>,
    private val scope: CoroutineScope,
) {
    private val _region = MutableStateFlow<ShelfRegion?>(null)

    val region: StateFlow<ShelfRegion?> = _region.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _searching = MutableStateFlow(false)

    val searching: StateFlow<Boolean> = _searching.asStateFlow()

    private val _preview = MutableStateFlow<PreviewSelection?>(null)

    val preview: StateFlow<PreviewSelection?> = _preview.asStateFlow()

    private val _fromPicks = MutableStateFlow(false)

    val fromPicks: StateFlow<Boolean> = _fromPicks.asStateFlow()

    var backToPicks: (() -> Unit)? = null

    private val _scrollRequests = MutableSharedFlow<Int>(extraBufferCapacity = 1)

    val scrollRequests: SharedFlow<Int> = _scrollRequests.asSharedFlow()

    var scrollIndex = 0
    var scrollOffset = 0

    private var restoreNext = false
    private var searchLog: Job? = null

    fun start() {
        scope.launch { debugCommands.collect(::onDebugCommand) }
    }

    suspend fun openAtLaunch(reason: String = REASON_LAUNCH) {
        loaded.first { it }
        if (shelf.value?.cities.isNullOrEmpty()) return
        delay(ShelfConfig.LAUNCH_DELAY_MS)
        containers.openShelfAtLaunch(reason)
    }

    fun beginShow(): ShelfStart {
        if (!restoreNext) {
            _region.value = null
            _query.value = ""
            _searching.value = false
            scrollIndex = 0
            scrollOffset = 0
        }
        restoreNext = false
        return ShelfStart(scrollIndex, scrollOffset)
    }

    fun setRegion(region: ShelfRegion?) {
        _region.value = region
        val catalog = shelf.value ?: return
        GhLog.evt("shelf_region", "value" to (region?.code ?: ALL), "count" to LandmarkShelf.cards(catalog, region, "").size)
    }

    fun setSearching(on: Boolean) {
        _searching.value = on
        if (!on) setQuery("")
    }

    fun setQuery(text: String) {
        if (_query.value == text) return
        _query.value = text
        searchLog?.cancel()
        searchLog =
            scope.launch {
                delay(ShelfConfig.SEARCH_LOG_DELAY_MS)
                val catalog = shelf.value ?: return@launch
                GhLog.evt("shelf_search", "chars" to text.length, "count" to LandmarkShelf.cards(catalog, _region.value, text).size)
            }
    }

    fun cards(catalog: ShelfCatalog): List<ShelfCard> = LandmarkShelf.cards(catalog, _region.value, _query.value)

    fun onCard(card: ShelfCard, source: String = SOURCE_CARD) {
        _fromPicks.value = false
        show(PreviewSelection.of(card), source)
        containers.openPreview(REASON_CARD)
    }

    fun previewFromPicks(cityId: String, iata: String) {
        val city = shelf.value?.city(cityId) ?: return
        _fromPicks.value = true
        show(PreviewSelection(city.id, city.lead.id, iata), SOURCE_CHUPI)
        containers.openPreview(REASON_PICKS)
    }

    fun selectLandmark(id: String, source: String = SOURCE_MORE) {
        val catalog = shelf.value ?: return
        val next = _preview.value?.withLandmark(id, catalog) ?: return
        if (next != _preview.value) show(next, source)
    }

    fun selectAirport(iata: String) {
        val catalog = shelf.value ?: return
        val current = _preview.value ?: return
        val next = current.withAirport(iata, catalog) ?: return
        if (next == current) return
        _preview.value = next
        GhLog.evt("preview_airport", "city" to next.cityId, "iata" to iata)
        flyTo(iata)
    }

    fun setDestination() {
        val selection = _preview.value ?: return
        trips.dispatch(TripAction.SelectAirport(selection.airport, Field.TO, SelectSource.LANDMARK))
        GhLog.evt("landmark_destination", "city" to selection.cityId, "iata" to selection.airport)
    }

    fun back() {
        if (_fromPicks.value) {
            _fromPicks.value = false
            containers.closePreview(REASON_BACK)
            backToPicks?.invoke()
            return
        }
        restoreNext = true
        containers.closePreview(REASON_BACK)
        containers.openShelf(REASON_BACK)
    }

    fun onPreviewGone() {
        if (!containers.previewWanted()) {
            _preview.value = null
            _fromPicks.value = false
        }
    }

    private fun show(selection: PreviewSelection, source: String) {
        val airportChanged = _preview.value?.airport != selection.airport
        _preview.value = selection
        GhLog.evt(
            "landmark_previewed",
            "city" to selection.cityId,
            "id" to selection.landmarkId,
            "airport" to selection.airport,
            "source" to source,
        )
        if (airportChanged) flyTo(selection.airport)
    }

    private fun flyTo(iata: String) {
        val airport = (airports.value as? AirportsState.Ready)?.index?.get(iata) ?: return
        globe.dispatch(GlobeAction.FlyTo(airport.latLon, FocusReason.LANDMARK, clock.uptimeMs()))
    }

    private fun onDebugCommand(command: DebugCommand) {
        val arg = command.arg?.trim().orEmpty()
        when (command.cmd) {
            "shelf" ->
                when (arg) {
                    "open" -> containers.openShelf(REASON_DEBUG)
                    "close" -> containers.closeShelf(REASON_DEBUG)
                    "toggle" -> containers.toggleShelf()
                    else -> ignored(command)
                }
            "shelf_region" ->
                when {
                    arg == ALL -> setRegion(null)
                    ShelfRegion.of(arg) != null -> setRegion(ShelfRegion.of(arg))
                    else -> ignored(command)
                }
            "shelf_search" ->
                if (arg.isEmpty() || arg == OFF) {
                    setSearching(false)
                } else {
                    _searching.value = true
                    setQuery(arg)
                }
            "shelf_scroll" -> arg.toIntOrNull()?.takeIf { it >= 1 }?.let { _scrollRequests.tryEmit(it - 1) } ?: ignored(command)
            "shelf_card" -> {
                val catalog = shelf.value
                val card = arg.toIntOrNull()?.let { n -> catalog?.let(::cards)?.getOrNull(n - 1) }
                if (card != null) onCard(card, SOURCE_DEBUG) else ignored(command)
            }
            "preview_landmark" -> selectLandmark(arg, SOURCE_DEBUG)
            "preview_airport" -> selectAirport(arg.uppercase())
            "preview_back" -> back()
            "preview_destination" -> setDestination()
        }
    }

    private fun ignored(command: DebugCommand) = GhLog.evt("debug_cmd_ignored", "cmd" to command.cmd, "arg" to command.arg)

    private companion object {
        const val REASON_LAUNCH = "launch"
        const val ALL = "all"
        const val OFF = "off"
        const val SOURCE_CARD = "card"
        const val SOURCE_MORE = "more"
        const val SOURCE_DEBUG = "debug"
        const val SOURCE_CHUPI = "chupi"
        const val REASON_CARD = "card"
        const val REASON_PICKS = "picks"
        const val REASON_BACK = "back"
        const val REASON_DEBUG = "debug"
    }
}

data class ShelfStart(val index: Int, val offset: Int)
