package com.uaybalam.worldhop.platform

import android.app.Application
import android.content.Context
import com.pico.spatial.ui.platform.containers.OpenStageResult
import com.pico.spatial.ui.platform.containers.StageStyle
import com.pico.spatial.ui.platform.containers.closeStage
import com.pico.spatial.ui.platform.containers.closeWindowContainer
import com.pico.spatial.ui.platform.containers.openStage
import com.pico.spatial.ui.platform.containers.openWindowContainer
import com.uaybalam.worldhop.core.config.CompanionConfig
import com.uaybalam.worldhop.domain.GlobeSession
import com.uaybalam.worldhop.log.GhLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

enum class RoomUser(val code: String) {
    LANDMARKS("landmarks"),
    CHUPI("chupi"),
}

class ContainerController(
    private val app: Application,
    private val activities: ActivityTracker,
    private val session: GlobeSession,
    private val clock: Clock,
) {
    private val _settingsOpen = MutableStateFlow(false)
    val settingsOpen: StateFlow<Boolean> = _settingsOpen.asStateFlow()

    private val spots = RightSpots()
    private val shown = RightSpot.entries.associateWith { MutableStateFlow(false) }

    val faresOpen: StateFlow<Boolean> = shown.getValue(RightSpot.FARES).asStateFlow()
    val tripsOpen: StateFlow<Boolean> = shown.getValue(RightSpot.TRIPS).asStateFlow()

    val shelfOpen: StateFlow<Boolean> = shown.getValue(RightSpot.SHELF).asStateFlow()

    val previewOpen: StateFlow<Boolean> = shown.getValue(RightSpot.PREVIEW).asStateFlow()

    val picksOpen: StateFlow<Boolean> = shown.getValue(RightSpot.PICKS).asStateFlow()

    private val _landmarksWanted = MutableStateFlow(false)

    val landmarksWanted: StateFlow<Boolean> = _landmarksWanted.asStateFlow()

    private val _roomOpen = MutableStateFlow(false)

    val roomOpen: StateFlow<Boolean> = _roomOpen.asStateFlow()
    private val roomWants = mutableSetOf<RoomUser>()
    private val _roomWanted = MutableStateFlow<Set<RoomUser>>(emptySet())

    val roomWanted: StateFlow<Set<RoomUser>> = _roomWanted.asStateFlow()
    private val roomLock = Mutex()
    private var roomCloseReason: String? = null

    private val perch = WindowSlot()
    private val _perchOpen = MutableStateFlow(false)

    val perchOpen: StateFlow<Boolean> = _perchOpen.asStateFlow()

    private var globeCloseReason: String? = null
    private var globeCreatedAtMs: Long? = null

    fun closeGlobe(reason: String) {
        if (!session.open.value) return
        globeCloseReason = reason
        context().closeWindowContainer(ContainerIds.GLOBE)
    }

    fun onGlobeCreated() {
        globeCreatedAtMs = clock.elapsedRealtimeMs()
    }

    fun msSinceGlobeCreated(): Long? = globeCreatedAtMs?.let { clock.elapsedRealtimeMs() - it }

    fun onGlobeShown() = session.setOpen(true)

    fun onGlobeGone() {
        val reason = globeCloseReason ?: REASON_USER
        globeCloseReason = null
        session.setOpen(false)
        GhLog.evt("globe_closed", "reason" to reason)
        run(spots.closeAll(REASON_GLOBE))
        if (_settingsOpen.value) closeSettings()
        closePerch(REASON_GLOBE)
    }

    fun toggleSettings(context: Context? = null) = if (_settingsOpen.value) closeSettings() else openSettings(context)

    fun openSettings(context: Context? = null) =
        (context ?: context()).openWindowContainer(ContainerIds.SETTINGS, ContainerIds.SETTINGS)

    fun closeSettings() = context().closeWindowContainer(ContainerIds.SETTINGS, ContainerIds.SETTINGS)

    fun onSettingsShown() {
        _settingsOpen.value = true
        GhLog.evt("settings_opened")
    }

    fun onSettingsGone() {
        _settingsOpen.value = false
        GhLog.evt("settings_closed")
    }

    fun openFares(reason: String, context: Context? = null) = run(spots.open(RightSpot.FARES, reason), context)

    fun closeFares(reason: String) = run(spots.close(RightSpot.FARES, reason))

    fun onFaresShown() = onShown(RightSpot.FARES)

    fun onFaresGone() = onGone(RightSpot.FARES)

    fun openTrips(reason: String, context: Context? = null) = run(spots.open(RightSpot.TRIPS, reason), context)

    fun closeTrips(reason: String) = run(spots.close(RightSpot.TRIPS, reason))

    fun toggleTrips(context: Context? = null) {
        if (spots.isWanted(RightSpot.TRIPS)) closeTrips(REASON_BUTTON) else openTrips(REASON_BUTTON, context)
    }

    fun onTripsShown() = onShown(RightSpot.TRIPS)

    fun onTripsGone() = onGone(RightSpot.TRIPS)

    fun openShelf(reason: String, context: Context? = null) = run(spots.open(RightSpot.SHELF, reason), context)

    fun closeShelf(reason: String) = run(spots.close(RightSpot.SHELF, reason))

    fun openShelfAtLaunch(reason: String = REASON_LAUNCH) {
        if (!spots.anyWanted()) openShelf(reason)
    }

    fun closeRight(reason: String) = run(spots.closeAll(reason))

    fun toggleShelf(context: Context? = null) {
        if (spots.isWanted(RightSpot.SHELF) || spots.isWanted(RightSpot.PREVIEW)) {
            closeShelf(REASON_BUTTON)
            closePreview(REASON_BUTTON)
        } else {
            openShelf(REASON_BUTTON, context)
        }
    }

    fun onShelfShown() = onShown(RightSpot.SHELF)

    fun onShelfGone() = onGone(RightSpot.SHELF)

    fun openPreview(reason: String, context: Context? = null) = run(spots.open(RightSpot.PREVIEW, reason), context)

    fun closePreview(reason: String) = run(spots.close(RightSpot.PREVIEW, reason))

    fun previewWanted(): Boolean = spots.isWanted(RightSpot.PREVIEW)

    fun onPreviewShown() = onShown(RightSpot.PREVIEW)

    fun onPreviewGone() = onGone(RightSpot.PREVIEW)

    fun openPicks(reason: String, context: Context? = null) = run(spots.open(RightSpot.PICKS, reason), context)

    fun closePicks(reason: String) = run(spots.close(RightSpot.PICKS, reason))

    fun picksWanted(): Boolean = spots.isWanted(RightSpot.PICKS)

    fun onPicksShown() = onShown(RightSpot.PICKS)

    fun onPicksGone() = onGone(RightSpot.PICKS)

    fun openPerch(reason: String) = runPerch(perch.open(reason))

    fun closePerch(reason: String) = runPerch(perch.close(reason))

    fun perchWanted(): Boolean = perch.wanted

    fun perchCloseAsked(): Boolean = perch.closeAsked

    fun debugClosePerch() = context().closeWindowContainer(ContainerIds.PERCH, ContainerIds.PERCH)

    fun dropPerchOpen() {
        if (perch.abandonOpen()) GhLog.evt("perch_window", "state" to "dropped")
    }

    fun onPerchShown() {
        val (reason, next) = perch.shown()
        _perchOpen.value = true
        GhLog.evt("perch_window", "state" to "open", "reason" to reason)
        runPerch(next)
    }

    fun onPerchGone() {
        val (reason, next) = perch.gone()
        _perchOpen.value = false
        GhLog.evt("perch_window", "state" to "closed", "reason" to reason)
        runPerch(next)
    }

    private fun runPerch(command: WindowSlot.Command?) {
        when (command) {
            WindowSlot.Command.OPEN -> context().openWindowContainer(ContainerIds.PERCH, ContainerIds.PERCH)
            WindowSlot.Command.CLOSE -> context().closeWindowContainer(ContainerIds.PERCH, ContainerIds.PERCH)
            null -> Unit
        }
    }

    private fun onShown(spot: RightSpot) {
        val (event, next) = spots.shown(spot)
        shown.getValue(spot).value = true
        GhLog.evt(spot.evt, "state" to "open", "reason" to event.reason)
        run(next)
    }

    private fun onGone(spot: RightSpot) {
        val (event, next) = spots.gone(spot)
        shown.getValue(spot).value = false
        GhLog.evt(spot.evt, "state" to "closed", "reason" to event.reason)
        run(next)
    }

    private fun run(commands: List<SpotCommand>, context: Context? = null) = commands.forEach { run(it, context) }

    private fun run(command: SpotCommand?, context: Context? = null) {
        when (command) {
            is SpotCommand.Open -> (context ?: context()).openWindowContainer(command.spot.id, command.spot.id)
            is SpotCommand.Close -> context().closeWindowContainer(command.spot.id, command.spot.id)
            null -> Unit
        }
        _landmarksWanted.value = spots.isWanted(RightSpot.SHELF) || spots.isWanted(RightSpot.PREVIEW)
    }

    suspend fun openRoom(user: RoomUser): Boolean {
        roomWants += user
        _roomWanted.value = roomWants.toSet()
        return roomLock.withLock {
            if (_roomOpen.value) return@withLock true
            when (val result = context().openStage(ContainerIds.ROOM, StageStyle.Mixed)) {
                OpenStageResult.Allowed -> {
                    _roomOpen.value = true
                    GhLog.evt("room_stage", "state" to "open", "result" to "allowed", "by" to user.code, "wanted" to wantedCodes())
                }
                OpenStageResult.NotAllowed ->
                    GhLog.evt("room_stage", "state" to "open", "result" to "not_allowed", "by" to user.code, "wanted" to wantedCodes())
                is OpenStageResult.Error ->
                    GhLog.evt("room_stage", "state" to "open", "result" to "error", "by" to user.code, "code" to result.code, "reason" to result.reason)
            }
            _roomOpen.value
        }
    }

    suspend fun releaseRoom(user: RoomUser, reason: String): Boolean {
        roomWants -= user
        _roomWanted.value = roomWants.toSet()
        if (roomWants.isNotEmpty() || !_roomOpen.value || roomCloseReason != null) return false
        roomCloseReason = reason
        closeStage()
        return true
    }

    suspend fun closeRoom(reason: String) {
        if (!_roomOpen.value) return
        roomCloseReason = reason
        closeStage()
        if (withTimeoutOrNull(CompanionConfig.ROOM_CLOSE_TIMEOUT_MS) { _roomOpen.first { !it } } == null) onRoomGone()
    }

    fun onRoomGone() {
        if (!_roomOpen.value) return
        _roomOpen.value = false
        GhLog.evt("room_stage", "state" to "closed", "reason" to (roomCloseReason ?: REASON_SYSTEM), "wanted" to wantedCodes())
        roomCloseReason = null
    }

    private fun wantedCodes(): String = roomWants.joinToString(",") { it.code }.ifEmpty { "-" }

    fun openWebProbe() = context().openWindowContainer(ContainerIds.WEBPROBE, ContainerIds.WEBPROBE)

    fun context(): Context = activities.contextOr(app)

    private companion object {
        const val REASON_SYSTEM = "system"
        const val REASON_USER = "user"
        const val REASON_BUTTON = "button"
        const val REASON_GLOBE = "globe"
        const val REASON_LAUNCH = "launch"
    }
}
