package com.uaybalam.worldhop.domain

import com.uaybalam.worldhop.core.saved.SavedTrip
import com.uaybalam.worldhop.log.GhLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface TripsMessage {
    data object AlreadySaved : TripsMessage

    data object Deleted : TripsMessage

    data class PriceChecked(val price: Int, val currency: String) : TripsMessage

    data class NotListed(val cheapest: Int?, val currency: String) : TripsMessage

    data object CheckFailed : TripsMessage

    data class PlanSaved(val id: String) : TripsMessage

    data class Full(val max: Int) : TripsMessage
}

enum class TripsTab(val code: String) {
    OVERVIEW("overview"),
    THINGS("things"),
    PLAN("plan"),
}

class TripsSession(private val trips: SavedTripsRepository, private val scope: CoroutineScope) {
    private val _selectedId = MutableStateFlow<String?>(null)
    val selectedId: StateFlow<String?> = _selectedId.asStateFlow()

    private val _newId = MutableStateFlow<String?>(null)
    val newId: StateFlow<String?> = _newId.asStateFlow()

    private val _tab = MutableStateFlow(TripsTab.OVERVIEW)
    val tab: StateFlow<TripsTab> = _tab.asStateFlow()

    private val _messages = Channel<TripsMessage>(Channel.BUFFERED)

    val messages: Flow<TripsMessage> = _messages.receiveAsFlow()

    fun selected(items: List<SavedTrip> = trips.items.value): SavedTrip? =
        items.firstOrNull { it.id == _selectedId.value } ?: items.firstOrNull()

    fun select(id: String, source: String, isNew: Boolean = false) {
        val index = trips.items.value.indexOfFirst { it.id == id }
        if (index < 0) return
        _newId.value = if (isNew) id else _newId.value?.takeIf { it == id }
        _selectedId.value = id
        GhLog.evt("saved_trip_selected", "id" to id, "index" to index + 1, "source" to source)
    }

    fun selectTab(tab: TripsTab) {
        _tab.value = tab
        GhLog.evt("saved_trip_tab", "tab" to tab.code)
    }

    fun ensureSelection() {
        val items = trips.items.value
        if (items.none { it.id == _selectedId.value }) items.firstOrNull()?.let { select(it.id, SOURCE_DEFAULT) }
    }

    fun delete(id: String, toast: Boolean = true) {
        scope.launch {
            val removal = trips.delete(id) ?: return@launch
            val next = removal.items.getOrNull(removal.index) ?: removal.items.getOrNull(removal.index - 1)
            if (next != null) {
                select(next.id, SOURCE_DELETE)
            } else {
                _selectedId.value = null
                _newId.value = null
            }
            if (toast) post(TripsMessage.Deleted)
        }
    }

    fun undoPlan(id: String) {
        GhLog.evt("saved_plan_undone", "id" to id)
        delete(id, toast = false)
    }

    fun undoDelete() {
        scope.launch { trips.undoDelete()?.let { select(it.id, SOURCE_RESTORE) } }
    }

    fun post(message: TripsMessage) {
        _messages.trySend(message)
    }

    fun onWindowGone() {
        _newId.value = null
        while (_messages.tryReceive().isSuccess) Unit
    }

    companion object {
        const val SOURCE_DEFAULT = "default"
        const val SOURCE_DELETE = "delete"
        const val SOURCE_RESTORE = "restore"
    }
}
