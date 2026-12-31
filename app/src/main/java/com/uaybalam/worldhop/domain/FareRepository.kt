package com.uaybalam.worldhop.domain

import com.uaybalam.worldhop.core.fares.FareCache
import com.uaybalam.worldhop.core.fares.FareQuery
import com.uaybalam.worldhop.core.fares.FareResult
import com.uaybalam.worldhop.core.trip.TripCheck
import com.uaybalam.worldhop.core.trip.TripDraft
import com.uaybalam.worldhop.core.trip.TripRules
import com.uaybalam.worldhop.data.fares.FareFailure
import com.uaybalam.worldhop.data.fares.FareResponse
import com.uaybalam.worldhop.data.fares.FareSource
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.platform.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

sealed interface FareState {
    data object Off : FareState

    data object Idle : FareState

    data class Loading(val query: FareQuery) : FareState

    data class Ready(val query: FareQuery, val result: FareResult, val cached: Boolean) : FareState

    data class Failed(val query: FareQuery, val failure: FareFailure) : FareState
}

data class FareLookup(val response: FareResponse, val cached: Boolean)

class FareRepository(
    private val trip: TripRepository,
    private val clock: Clock,
    private val scope: CoroutineScope,
    source: FareSource?,
    private val locale: () -> Locale = Locale::getDefault,
    private val live: () -> Boolean = { true },
) {
    private val cache = FareCache()
    private var searchJob: Job? = null

    var source: FareSource? = source
        private set

    private val _state = MutableStateFlow<FareState>(if (source == null) FareState.Off else FareState.Idle)
    val state: StateFlow<FareState> = _state.asStateFlow()

    private val _cleared = MutableSharedFlow<String>(extraBufferCapacity = CLEARED_BUFFER)

    val cleared: SharedFlow<String> = _cleared

    fun start() {
        scope.launch {
            trip.state.map(::queryFor).distinctUntilChanged().collect { current ->
                val searched = searched() ?: return@collect
                if (current?.cacheKey != searched.cacheKey) clear(REASON_TRIP)
            }
        }
    }

    fun search(draft: TripDraft) {
        val source = source ?: return
        if (!live()) return GhLog.evt("fares_skipped", "reason" to REASON_OFFLINE)
        val query = queryFor(draft) ?: return
        begin(query, source, force = false)
    }

    suspend fun lookup(query: FareQuery, force: Boolean = false): FareLookup? {
        val source = source ?: return null
        if (!live()) return null
        if (!force) {
            cache.get(query.cacheKey, clock.uptimeMs())?.let { return FareLookup(FareResponse.Ok(it), cached = true) }
        }
        val response = withContext(Dispatchers.IO) { source.fetch(query) }
        if (response is FareResponse.Ok) cache.put(query.cacheKey, response.result, clock.uptimeMs())
        return FareLookup(response, cached = false)
    }

    fun refresh() {
        val source = source ?: return
        searched()?.let { begin(it, source, force = true) }
    }

    fun use(source: FareSource?, reason: String = REASON_DEBUG) {
        cache.clear()
        this.source = source
        if (searched() != null) clear(reason) else _state.value = idle()
    }

    private fun begin(query: FareQuery, source: FareSource, force: Boolean) {
        searchJob?.cancel()
        searchJob = scope.launch { serve(query, source, force) }
    }

    private fun queryFor(draft: TripDraft): FareQuery? =
        draft.takeIf { TripRules.check(it, clock.today()) == TripCheck.Ready }?.let { FareQuery.of(it, locale()) }

    private fun searched(): FareQuery? =
        when (val state = _state.value) {
            is FareState.Loading -> state.query
            is FareState.Ready -> state.query
            is FareState.Failed -> state.query
            FareState.Idle, FareState.Off -> null
        }

    private fun idle(): FareState = if (source == null) FareState.Off else FareState.Idle

    private fun clear(reason: String) {
        searchJob?.cancel()
        _state.value = idle()
        GhLog.evt("fares_cleared", "reason" to reason)
        _cleared.tryEmit(reason)
    }

    private suspend fun serve(query: FareQuery, source: FareSource, force: Boolean) {
        val cached = if (force) null else cache.get(query.cacheKey, clock.uptimeMs())
        if (cached != null) {
            ready(query, cached, ms = 0, cached = true)
            return
        }
        _state.value = FareState.Loading(query)
        val trip = query.link
        GhLog.evt(
            "fares_requested",
            "from" to trip.from,
            "to" to trip.to,
            "dep" to trip.departure,
            "ret" to trip.returnDate,
            "pax" to trip.passengers,
            "type" to trip.tripType,
            "currency" to query.currency,
        )
        val startMs = clock.uptimeMs()
        val response = withContext(Dispatchers.IO) { source.fetch(query) }
        val ms = clock.uptimeMs() - startMs
        when (response) {
            is FareResponse.Ok -> {
                cache.put(query.cacheKey, response.result, clock.uptimeMs())
                ready(query, response.result, ms, cached = false)
            }
            is FareResponse.Failed -> {
                _state.value = FareState.Failed(query, response.failure)
                GhLog.evt("fares_failed", "reason" to response.failure.code, "detail" to response.detail, "ms" to ms)
            }
        }
    }

    private fun ready(query: FareQuery, result: FareResult, ms: Long, cached: Boolean) {
        _state.value = FareState.Ready(query, result, cached)
        GhLog.evt(
            "fares_ready",
            "ms" to ms,
            "count" to result.options.size,
            "lowest" to result.cheapest,
            "level" to result.priceLevel?.name?.lowercase(Locale.ROOT),
            "currency" to query.currency,
            "cached" to cached,
        )
    }

    private companion object {
        const val REASON_TRIP = "trip_changed"
        const val REASON_DEBUG = "debug"
        const val CLEARED_BUFFER = 4
    }
}

private const val REASON_OFFLINE = "offline"
