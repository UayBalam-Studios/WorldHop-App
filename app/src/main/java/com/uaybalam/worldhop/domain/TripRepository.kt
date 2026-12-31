package com.uaybalam.worldhop.domain

import com.uaybalam.worldhop.core.airports.AirportIndex
import com.uaybalam.worldhop.core.config.TripConfig
import com.uaybalam.worldhop.core.trip.Field
import com.uaybalam.worldhop.core.trip.RecentSearch
import com.uaybalam.worldhop.core.trip.SelectSource
import com.uaybalam.worldhop.core.trip.TripAction
import com.uaybalam.worldhop.core.trip.TripDraft
import com.uaybalam.worldhop.core.trip.TripReducer
import com.uaybalam.worldhop.core.trip.TripRules
import com.uaybalam.worldhop.data.store.FileTripStore
import com.uaybalam.worldhop.data.store.StoreRead
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.platform.Clock
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class TripRepository(
    private val store: FileTripStore,
    private val scope: CoroutineScope,
    private val clock: Clock,
) {
    private val _state = MutableStateFlow(TripDraft())
    val state: StateFlow<TripDraft> = _state.asStateFlow()

    private val _datesPassed = MutableStateFlow(false)
    val datesPassed: StateFlow<Boolean> = _datesPassed.asStateFlow()

    private val saved = scope.async(Dispatchers.IO) { store.load(clock.nowEpochMs()) }
    private val restored = CompletableDeferred<Unit>()
    private val writes = Mutex()
    private var saveJob: Job? = null
    private var written: TripDraft? = null
    private var changed = false

    fun dispatch(action: TripAction) {
        val result = TripReducer.reduce(_state.value, action)
        _state.value = result.draft
        result.events.forEach(GhLog::evt)
        if (action is TripAction.SetDates || action is TripAction.Restore || action is TripAction.SetUp) _datesPassed.value = false
        if (action !is TripAction.Restore) changed = true
        scheduleSave()
    }

    suspend fun restore() {
        val read = saved.await()
        if (read is StoreRead.Corrupt) {
            GhLog.evt("store_corrupt", "file" to read.file, "renamed" to read.renamedTo, "reason" to read.reason)
        }
        val draft = (read as? StoreRead.Ok)?.value
        if (draft != null) {
            written = draft
            if (!changed) {
                val (clean, cleared) = sanitized(draft)
                dispatch(TripAction.Restore(clean, SelectSource.RESTORE))
                GhLog.evt(
                    "trip_restored",
                    "from" to clean.from,
                    "to" to clean.to,
                    "dep" to clean.departure,
                    "ret" to clean.returnDate,
                    "cleared" to cleared,
                )
            }
        }
        restored.complete(Unit)
    }

    suspend fun hadFile(): Boolean = saved.await() !is StoreRead.Absent

    fun dropUnknownAirports(index: AirportIndex) {
        for (field in Field.entries) {
            val iata = _state.value.airport(field) ?: continue
            if (index[iata] == null) dispatch(TripAction.Clear(field))
        }
    }

    fun applyRecent(recent: RecentSearch, index: AirportIndex, position: Int) {
        val draft = recent.toDraft(_state.value.active)
        val known = draft.copy(from = draft.from?.takeIf { index[it] != null }, to = draft.to?.takeIf { index[it] != null })
        val (clean, cleared) = sanitized(known)
        dispatch(TripAction.Restore(clean, SelectSource.RECENT))
        _datesPassed.value = cleared
        GhLog.evt("recent_applied", "index" to position)
    }

    private fun sanitized(draft: TripDraft): Pair<TripDraft, Boolean> {
        val clean = TripRules.sanitize(draft, clock.today())
        return clean to (clean.departure != draft.departure || clean.returnDate != draft.returnDate)
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob =
            scope.launch {
                delay(TripConfig.SAVE_DELAY_MS)
                restored.await()
                val draft = _state.value
                if (draft != written) withContext(NonCancellable) { save(draft) }
            }
    }

    suspend fun flush() {
        saveJob?.cancel()
        if (restored.isCompleted) {
            val draft = _state.value
            if (draft != written) withContext(NonCancellable) { save(draft) }
        }
        writes.withLock {}
    }

    private suspend fun save(draft: TripDraft) {
        try {
            writes.withLock { withContext(Dispatchers.IO) { store.save(draft) } }
        } catch (e: IOException) {
            GhLog.evt("store_write_failed", "file" to FileTripStore.NAME, "reason" to e.javaClass.simpleName)
            return
        }
        written = draft
        GhLog.evt("trip_saved")
    }
}
