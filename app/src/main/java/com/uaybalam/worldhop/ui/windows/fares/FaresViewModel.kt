package com.uaybalam.worldhop.ui.windows.fares

import android.content.Context
import com.uaybalam.worldhop.core.saved.SavedTrip
import com.uaybalam.worldhop.core.settings.AppSettings
import com.uaybalam.worldhop.data.fares.LogoCache
import com.uaybalam.worldhop.domain.FareState
import com.uaybalam.worldhop.platform.AppContainer
import com.uaybalam.worldhop.platform.DebugCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class FaresViewModel(private val app: AppContainer) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val fares: StateFlow<FareState> = app.fares.state
    val settings: StateFlow<AppSettings> = app.settings.state
    val savedTrips: StateFlow<List<SavedTrip>> = app.savedTrips.items
    val logos: LogoCache = app.logos

    val saveRefused: SharedFlow<Int> = app.searchCoordinator.saveRefused

    fun start() {
        scope.launch { app.debugCommands.collect(::onDebugCommand) }
    }

    fun dispose() = scope.cancel()

    fun onFare(context: Context, index: Int) = app.searchCoordinator.openFare(context, index)

    fun onOpenInBrowser(context: Context) = app.searchCoordinator.openInBrowser(context)

    fun onSave(context: Context, index: Int) = app.searchCoordinator.saveFare(context, index)

    fun onOpenSaved(context: Context, id: String) = app.searchCoordinator.openSaved(context, id)

    private fun onDebugCommand(command: DebugCommand) {
        when (command.cmd) {
            "fare_open" -> command.arg?.trim()?.toIntOrNull()?.let { onFare(app.containers.context(), it - 1) }
            "save_fare" -> command.arg?.trim()?.toIntOrNull()?.let { onSave(app.containers.context(), it - 1) }
            "fares_close" -> app.containers.closeFares(reason = REASON_DEBUG)
        }
    }

    private companion object {
        const val REASON_DEBUG = "debug"
    }
}
