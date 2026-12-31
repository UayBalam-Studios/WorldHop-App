package com.uaybalam.worldhop.domain

import com.uaybalam.worldhop.core.trip.TripAction
import com.uaybalam.worldhop.log.GhLog
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface DatesPanelCommand {
    data class Pick(val departure: LocalDate, val returnDate: LocalDate?) : DatesPanelCommand

    data object Confirm : DatesPanelCommand
}

class DatesSession(private val trip: TripRepository) {
    private val _open = MutableStateFlow(false)
    val open: StateFlow<Boolean> = _open.asStateFlow()

    private val _commands = MutableSharedFlow<DatesPanelCommand>(extraBufferCapacity = COMMAND_BUFFER)
    val commands: SharedFlow<DatesPanelCommand> = _commands

    fun command(command: DatesPanelCommand) {
        _commands.tryEmit(command)
    }

    fun show(reason: String) {
        if (_open.value) return
        _open.value = true
        GhLog.evt("dates_panel", "state" to "open", "reason" to reason)
    }

    fun close(reason: String) {
        if (!_open.value) return
        _open.value = false
        GhLog.evt("dates_panel", "state" to "closed", "reason" to reason)
    }

    fun confirm(departure: LocalDate, returnDate: LocalDate?) {
        trip.dispatch(TripAction.SetDates(departure, returnDate))
        close(REASON_OK)
    }

    companion object {
        const val REASON_OK = "ok"
        const val REASON_CANCEL = "cancel"
        const val REASON_GLOBE = "globe"
        private const val COMMAND_BUFFER = 4
    }
}
