package com.uaybalam.worldhop.domain

import android.os.SystemClock
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import com.uaybalam.worldhop.core.companion.Absence
import com.uaybalam.worldhop.core.companion.Arrival
import com.uaybalam.worldhop.core.companion.CardFootprint
import com.uaybalam.worldhop.core.companion.ChupiButton
import com.uaybalam.worldhop.core.companion.Clip
import com.uaybalam.worldhop.core.companion.CompanionPlan
import com.uaybalam.worldhop.core.companion.CompanionCommand
import com.uaybalam.worldhop.core.companion.CompanionDirector
import com.uaybalam.worldhop.core.companion.CompanionEvent
import com.uaybalam.worldhop.core.companion.CompanionState
import com.uaybalam.worldhop.core.companion.Facing
import com.uaybalam.worldhop.core.companion.Flight
import com.uaybalam.worldhop.core.companion.HoverMotion
import com.uaybalam.worldhop.core.companion.Look
import com.uaybalam.worldhop.core.companion.Panel
import com.uaybalam.worldhop.core.companion.Place
import com.uaybalam.worldhop.core.companion.Pose
import com.uaybalam.worldhop.core.companion.PresenceFacts
import com.uaybalam.worldhop.core.companion.PresenceState
import com.uaybalam.worldhop.core.companion.PresenceTracker
import com.uaybalam.worldhop.core.companion.Reaction
import com.uaybalam.worldhop.core.companion.RoomGeometry
import com.uaybalam.worldhop.core.companion.RoomSpots
import com.uaybalam.worldhop.core.companion.SpotKind
import com.uaybalam.worldhop.core.companion.Turn
import com.uaybalam.worldhop.core.config.ChupiChatConfig
import com.uaybalam.worldhop.core.config.CompanionConfig
import com.uaybalam.worldhop.core.fares.PriceLevel
import com.uaybalam.worldhop.core.globe.ZoomGeometry
import com.uaybalam.worldhop.core.math.Vec3
import com.uaybalam.worldhop.core.trip.TripDraft
import com.uaybalam.worldhop.ecs.AfterCallback
import com.uaybalam.worldhop.ecs.CompanionAudio
import com.uaybalam.worldhop.ecs.CompanionProp
import com.uaybalam.worldhop.ecs.GlobeHandle
import com.uaybalam.worldhop.ecs.PerchProp
import com.uaybalam.worldhop.ecs.SoundSlot
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.platform.ContainerController
import com.uaybalam.worldhop.platform.DebugCommand
import com.uaybalam.worldhop.platform.RoomUser
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class CompanionSession(
    private val settings: SettingsRepository,
    private val containers: ContainerController,
    private val globeSession: GlobeSession,
    private val globe: StateFlow<GlobeHandle?>,
    private val globeForeground: StateFlow<Boolean>,
    private val trip: StateFlow<TripDraft>,
    private val fares: StateFlow<FareState>,
    private val savedTripAdded: Flow<String?>,
    private val previewShown: Flow<String?>,
    private val tourShowing: Flow<Boolean>,
    private val tourDone: () -> Boolean,
    private val walkthrough: StateFlow<Boolean>,
    private val debugCommands: SharedFlow<DebugCommand>,
    private val audio: CompanionAudio,
    private val chat: ChupiChat,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(CompanionState())

    val state: StateFlow<CompanionState> = _state.asStateFlow()

    private val _presence = MutableStateFlow(PresenceState())

    val presence: StateFlow<PresenceState> = _presence.asStateFlow()

    private var prop: CompanionProp? = null
    private var hmd: HMDTrackingProvider? = null

    private var frameSeenMs = 0L
    private var loading: Job? = null

    private var flight: Flight? = null
    private var flightPlace: Place? = null
    private var restSpot = SpotKind.AWAY
    private var rest: Place? = null
    private var position = Vec3.ZERO
    private var yaw = 0.0
    private var look = Look.USER
    private var lastFrameMs = 0L
    private var landing = false
    private var pitch = 0.0

    private var humUntilMs = 0L

    private var perch: PerchProp? = null
    private var perchReady = false
    private var perchLoading: Job? = null
    private var perchWait: Job? = null

    private var pendingPerch = false

    private var perchRefusedUntilMs = 0L

    private var inPerchNow = false

    private var perchMotion: PerchMotion? = null

    private var afterRise: SpotKind? = null

    private var perchLocal = Vec3.ZERO
    private var perchYaw = 0.0

    private var branchShown = false
    private var branchOpacity = 0f
    private var branchHideAtMs: Long? = null

    private var closePerchWhenClear = false

    val inPerch: Boolean get() = inPerchNow

    private var rightBusy = false

    private var card: CardFootprint? = null

    private var pressMs = -1L
    private var pressView: String? = null

    private var leftBusy = false

    private var chirpsEndMs = 0L

    private var summonUntilMs = 0L

    private val chatHost =
        object : ChatHost {
            override fun onChatThinking(on: Boolean) = dispatch(CompanionEvent.ChatThinking(on))

            override fun onChatPhrases(soundIds: List<String>) = queueChirps(soundIds)

            override fun onChatTrouble() = run(CompanionCommand.Sound(CompanionDirector.SOUND_OOPS))

            override fun onChatClosed(reason: String) = dispatch(CompanionEvent.ChatClosed(now()))
        }
    private var releasing = false
    private var givenUp = false
    private var retryJob: Job? = null
    private var headLogged = false

    private val zoom = ZoomGeometry()

    private val plan = CompanionPlan(zoom)

    fun start() {
        chat.host = chatHost
        scope.launch {
            settings.awaitLoaded()
            settings.state.map { it.chupi }.distinctUntilChanged().collect(::onSwitch)
        }
        scope.launch { settings.state.map { it.chupiSounds }.distinctUntilChanged().collect { audio.enabled = it } }
        scope.launch { trip.map { it.from }.distinctUntilChanged().drop(1).filterNotNull().collect { react(Reaction.FROM) } }
        scope.launch { trip.map { it.to }.distinctUntilChanged().drop(1).filterNotNull().collect { react(Reaction.TO) } }
        scope.launch { watchFares() }
        scope.launch { savedTripAdded.distinctUntilChanged().drop(1).filterNotNull().collect { react(Reaction.SAVED) } }
        scope.launch { previewShown.distinctUntilChanged().drop(1).filterNotNull().collect { react(Reaction.PREVIEW) } }
        scope.launch {
            tourShowing.distinctUntilChanged().collect { on ->
                dispatch(CompanionEvent.Guide(on, now(), boxOffered = boxOffered(), keepChat = !on && tourDone()))
            }
        }
        scope.launch {
            val right =
                combine(containers.faresOpen, containers.tripsOpen, containers.shelfOpen, containers.previewOpen, containers.picksOpen) { a, b, c, d, e ->
                    a || b || c || d || e
                }
            combine(right, containers.settingsOpen) { r, l -> r to l }
                .distinctUntilChanged()
                .collect { (r, l) ->
                    rightBusy = r
                    leftBusy = l
                    if (l) chat.close(ChupiChat.CLOSE_SETTINGS)
                    spotsMoved()
                }
        }
        scope.launch { containers.roomOpen.drop(1).collect(::onRoomOpen) }
        scope.launch {
            globeForeground.drop(1).filter { it }.collect {
                maybeShow()
                if (!givenUp) return@collect
                givenUp = false
                if (_state.value.wanted) wantRoom()
            }
        }
        scope.launch { globeSession.open.drop(1).filter { !it }.collect { if (_state.value.dismissed) dispatch(CompanionEvent.Recalled) } }
        scope.launch { debugCommands.collect(::onDebugCommand) }
        scope.launch {
            while (true) {
                delay(CompanionConfig.TICK_MS)
                watch()
                tick()
            }
        }
    }

    fun attach(prop: CompanionProp, hmd: HMDTrackingProvider) {
        this.prop?.takeIf { it !== prop }?.let(::detach)
        this.prop = prop
        this.hmd = hmd
        headLogged = false
        anchorHead = null
        maybeShow()
    }

    fun detach(prop: CompanionProp) {
        if (this.prop !== prop) return
        loading?.cancel()
        loading = null
        dispatch(CompanionEvent.Gone)
        flight = null
        rest = null
        leavePerchWindow()
        containers.closePerch(REASON_ROOM)
        audio.source = null
        this.prop = null
        hmd = null
    }

    fun attachPerch(prop: PerchProp) {
        perch = prop
        perchReady = false
        perchLoading?.cancel()
        perchLoading = scope.launch {
            val ok = prop.load()
            if (perch !== prop) return@launch
            if (!ok) {
                perchRefusedUntilMs = now() + CompanionConfig.ROOM_RETRY_MS
                containers.closePerch(REASON_FAILED)
                if (pendingPerch) perchLost("load_failed")
                return@launch
            }
            perchReady = true
            prop.setBranchOpacity(branchOpacity)
            if (!pendingPerch) return@launch
            pendingPerch = false
            perchWait?.cancel()
            val p = this@CompanionSession.prop
            val s = _state.value
            if (p != null && s.at == SpotKind.PERCH && s.flying) fly(p, SpotKind.PERCH)
        }
    }

    fun detachPerch(prop: PerchProp, byPlayer: Boolean) {
        if (perch !== prop) return
        perchLoading?.cancel()
        if (byPlayer && _state.value.wanted) {
            val withWindow = inPerchNow
            if (withWindow) this.prop?.shown = false
            perch = null
            perchReady = false
            branchOpacity = 0f
            closePerchWhenClear = false
            leavePerchWindow()
            GhLog.evt("chupi_dismissed", "with_window" to withWindow, "guiding" to _state.value.guiding)
            summonUntilMs = 0L
            AfterCallback.post { dispatch(CompanionEvent.Dismissed(now(), withWindow)) }
            return
        }
        val rising = afterRise
        afterRise = null
        val wasIn = inPerchNow
        val waiting = pendingPerch
        if (wasIn) exitPerch()
        perch = null
        perchReady = false
        branchShown = false
        branchOpacity = 0f
        branchHideAtMs = null
        closePerchWhenClear = false
        val p = this.prop
        val s = _state.value
        when {
            rising != null && p != null -> fly(p, rising)
            wasIn || waiting || (s.shown && s.at == SpotKind.PERCH) -> perchLost("window_gone")
        }
    }

    private fun leavePerchWindow() {
        perch?.chupi?.shown = false
        inPerchNow = false
        perchMotion = null
        afterRise = null
        pendingPerch = false
        perchWait?.cancel()
        branchShown = false
        branchHideAtMs = null
    }

    private fun perchLost(reason: String) {
        pendingPerch = false
        perchWait?.cancel()
        GhLog.evt("chupi_perch", "result" to "lost", "reason" to reason)
        AfterCallback.post { dispatch(CompanionEvent.PerchLost(now())) }
    }

    private fun perchUsable(): Boolean = perch != null && perchReady

    private fun waitForPerch() {
        pendingPerch = true
        if (!containers.perchWanted()) containers.openPerch(REASON_CHUPI)
        perchWait?.cancel()
        perchWait = scope.launch {
            delay(CompanionConfig.PERCH_OPEN_TIMEOUT_MS)
            if (!pendingPerch) return@launch
            perchRefusedUntilMs = now() + CompanionConfig.ROOM_RETRY_MS
            if (!containers.perchOpen.value) containers.dropPerchOpen()
            perchLost("timeout")
        }
    }

    private fun bodyLocal(p: PerchProp) = p.feet + Vec3.UP * CompanionConfig.PERCH_LIFT_M

    private fun hoverLocal(p: PerchProp) = bodyLocal(p) + Vec3.UP * CompanionConfig.PERCH_APPROACH_UP_M

    private fun enterPerch(p: CompanionProp, pr: PerchProp) {
        val hover = hoverLocal(pr)
        pr.chupi.loop(p.loopClip ?: Clip.HOVER)
        perchYaw = pr.yawInRoom(p.root) ?: perchYaw
        pr.chupi.place(hover, yaw - perchYaw, pitch)
        pr.chupi.shown = true
        p.shown = false
        inPerchNow = true
        perchLocal = hover
        perchMotion = PerchMotion(hover, bodyLocal(pr), now(), CompanionConfig.PERCH_LAND_MS)
        showBranch()
        GhLog.evt("chupi_perch", "state" to "in", "feet" to fmt(pr.feet))
    }

    private fun startRise(spot: SpotKind) {
        val pr = perch
        if (pr == null) {
            exitPerch()
            prop?.let { fly(it, spot) }
            return
        }
        afterRise = spot
        restSpot = spot
        rest = null
        perchMotion = PerchMotion(perchLocal, hoverLocal(pr), now(), CompanionConfig.PERCH_RISE_MS)
        humUntilMs = now() + CompanionConfig.PERCH_RISE_MS + CompanionConfig.HUM_TAIL_MS
    }

    private fun exitPerch() {
        if (!inPerchNow) return
        val p = prop
        val pr = perch
        inPerchNow = false
        perchMotion = null
        if (p != null) {
            pr?.toRoom(perchLocal, p.root)?.let { position = it }
            p.place(position, yaw, pitch)
            p.loop(pr?.chupi?.loopClip ?: Clip.HOVER)
            p.shown = true
        }
        pr?.chupi?.shown = false
        scheduleHideBranch()
        GhLog.evt("chupi_perch", "state" to "out")
    }

    private fun showBranch() {
        branchShown = true
        branchHideAtMs = null
    }

    private fun scheduleHideBranch() {
        if (branchShown && branchHideAtMs == null) branchHideAtMs = now() + CompanionConfig.PERCH_HIDE_DELAY_MS
    }

    private fun stepBranch(now: Long, dt: Double) {
        branchHideAtMs?.let {
            if (now >= it) {
                branchShown = false
                branchHideAtMs = null
            }
        }
        val target = if (branchShown) 1f else 0f
        if (branchOpacity != target) {
            val step = (dt * 1000.0 / CompanionConfig.PERCH_FADE_MS).toFloat()
            branchOpacity = if (target > branchOpacity) minOf(target, branchOpacity + step) else maxOf(target, branchOpacity - step)
            if (perchReady) perch?.setBranchOpacity(branchOpacity)
        }
        if (closePerchWhenClear && !branchShown && branchOpacity == 0f && !inPerchNow) {
            closePerchWhenClear = false
            containers.closePerch(REASON_COVERED)
        }
    }

    private fun spotsMoved() {
        val kept = inPerchNow && perchVisible()
        if (inPerchNow && !kept) closePerchWhenClear = true
        dispatch(CompanionEvent.Moved(now(), perchKept = kept))
    }

    private fun perchVisible(): Boolean {
        val p = prop ?: return false
        val g = geometry(p) ?: return false
        return RoomSpots.place(SpotKind.PERCH, g) != null
    }

    private fun onSwitch(on: Boolean) {
        dispatch(CompanionEvent.Switch(on))
        if (!on) {
            summonUntilMs = 0L
            chat.reset(ChupiChat.REASON_OFF)
        }
        if (on) {
            givenUp = false
            wantRoom()
            maybeShow()
        } else if (!_state.value.shown) {
            releaseRoom(REASON_OFF)
        }
    }

    private fun wantRoom() {
        retryJob?.cancel()
        scope.launch {
            globeForeground.first { it }
            delay(CompanionConfig.ROOM_OPEN_DELAY_MS)
            if (!_state.value.wanted || givenUp) return@launch
            val open = containers.openRoom(RoomUser.CHUPI)
            if (open || !_state.value.wanted || givenUp) return@launch
            retryJob = scope.launch {
                delay(CompanionConfig.ROOM_RETRY_MS)
                if (_state.value.wanted && !containers.roomOpen.value && !givenUp) wantRoom()
            }
        }
    }

    private fun releaseRoom(reason: String) {
        retryJob?.cancel()
        scope.launch {
            releasing = true
            if (!containers.releaseRoom(RoomUser.CHUPI, reason)) releasing = false
        }
    }

    private fun onRoomOpen(open: Boolean) {
        if (open) return
        if (releasing) {
            releasing = false
            if (_state.value.wanted) wantRoom()
            return
        }
        if (_state.value.wanted) {
            givenUp = true
            GhLog.evt("chupi_room", "result" to "closed_by_system")
        }
    }

    private fun mayCome(): Boolean = _state.value.wanted && !_state.value.dismissed

    private fun maybeShow() {
        val p = prop ?: return
        if (!mayCome() || _state.value.shown || loading?.isActive == true) return
        loading = scope.launch {
            audio.load()
            globeForeground.first { it }
            if (!p.load() || prop !== p || !mayCome()) return@launch
            var tries = 0
            while (!p.hasClips && tries < CompanionConfig.CLIP_RELOAD_TRIES) {
                tries += 1
                globeForeground.first { it }
                delay(CompanionConfig.CLIP_RELOAD_DELAY_MS)
                GhLog.evt("chupi_reload", "reason" to "no_clips", "try" to tries)
                p.dropModel()
                if (!p.load() || prop !== p || !mayCome()) return@launch
            }
            globe.first { it != null }
            while (prop === p && geometry(p) == null) delay(CompanionConfig.HEAD_POLL_MS)
            withTimeoutOrNull(CompanionConfig.HEAD_WAIT_MS) {
                while (trackedHead() == null) delay(CompanionConfig.HEAD_POLL_MS)
            }
            if (prop !== p || !mayCome()) return@launch
            audio.source = p.holder
            dispatch(CompanionEvent.Shown(now()))
            if (summonUntilMs > 0L && now() <= summonUntilMs) {
                summonUntilMs = 0L
                GhLog.evt("chupi_summon", "result" to "call", "when" to "shown")
                dispatch(CompanionEvent.Tapped(now(), perchOffered()))
            }
            summonUntilMs = 0L
        }
    }

    fun summon(source: String) {
        val s = _state.value
        val seen = _presence.value
        if (!ChupiButton.of(seen.presence, walkthrough.value, panelOpen = false).usable) {
            return GhLog.evt("chupi_summon", "source" to source, "result" to "refused", "reason" to "walkthrough")
        }
        val settingsClosed = leftBusy && !s.chatting
        if (settingsClosed) containers.closeSettings()
        val why = absence(now())
        val recovering = why != null && (seen.missing || (s.shown && !s.leaving && seen.absentSinceMs != null))
        val result =
            when {
                recovering -> "recover"
                s.dismissed -> "return"
                s.shown && !s.leaving -> if (s.chatting) "close" else "call"
                !s.wanted -> "switch_on"
                else -> "pending"
            }
        GhLog.evt(
            "chupi_summon",
            "source" to source,
            "result" to result,
            "settings_closed" to settingsClosed,
            "at" to s.at.name.lowercase(Locale.ROOT),
            "absence" to why?.code,
        )
        if (recovering) return recover(why)
        if (s.shown && !s.leaving) return dispatch(CompanionEvent.Tapped(now(), perchOffered()))
        summonUntilMs = now() + CompanionConfig.SUMMON_WAIT_MS
        if (!s.wanted) return settings.setChupi(true)
        if (s.dismissed) dispatch(CompanionEvent.Recalled)
        setPresence(PresenceTracker.called(now()))
        if (givenUp || !containers.roomOpen.value) {
            givenUp = false
            wantRoom()
        }
        maybeShow()
    }

    fun openBox(source: String) {
        val s = _state.value
        val result =
            when {
                walkthrough.value -> "walkthrough"
                s.chatting -> "open"
                !s.shown || s.leaving -> "away"
                else -> "call"
            }
        GhLog.evt("chupi_box", "source" to source, "result" to result)
        if (result == "call") dispatch(CompanionEvent.Tapped(now(), perchOffered()))
    }

    private fun watch() {
        val now = now()
        val facts = PresenceFacts(
            wanted = _state.value.wanted,
            expected = globeForeground.value && globe.value != null,
            absence = absence(now),
            dismissed = _state.value.dismissed,
        )
        setPresence(PresenceTracker.next(_presence.value, facts, now))
    }

    private fun setPresence(next: PresenceState) {
        val was = _presence.value
        _presence.value = next
        if (was.presence == next.presence) return
        GhLog.evt(
            "chupi_presence",
            "state" to next.presence.code,
            "was" to was.presence.code,
            "absence" to next.absence?.code,
            "gone_ms" to next.absentSinceMs?.let { now() - it },
            "believed" to if (_state.value.shown) _state.value.at.name.lowercase(Locale.ROOT) else "away",
            "in_perch" to inPerchNow,
            "drawn_m" to (if (inPerchNow) perch?.chupi else prop)?.drawnM(),
        )
    }

    private fun absence(now: Long): Absence? {
        val p = prop
        if (p == null || !containers.roomOpen.value) return Absence.NO_ROOM
        if (now - frameSeenMs > CompanionConfig.FRAME_STALE_MS) return Absence.NO_FRAMES
        if (inPerchNow && (perch == null || !perchReady || !containers.perchOpen.value)) return Absence.PERCH_WINDOW
        val copy = shownCopy(p)
        if (!copy.loaded) return Absence.NO_MODEL
        if (!copy.shown) return Absence.HIDDEN
        if (copy.drawsNothing()) return Absence.EMPTY
        val off = lastGeometry?.let { (position - it.globeCenter).length() } ?: 0.0
        return if (off <= CompanionConfig.ASTRAY_M) null else Absence.ASTRAY
    }

    private fun recover(why: Absence?) {
        val p = prop
        val sat = inPerchNow
        loading?.cancel()
        loading = null
        retryJob?.cancel()
        dispatch(CompanionEvent.Gone)
        flight = null
        flightPlace = null
        rest = null
        restSpot = SpotKind.AWAY
        landing = false
        p?.shown = false
        leavePerchWindow()
        if (sat) {
            perch = null
            perchReady = false
            perchLoading?.cancel()
            containers.closePerch(REASON_RECOVER)
        }
        perchRefusedUntilMs = 0L
        givenUp = false
        audio.loop(SoundSlot.HUM, null)
        audio.loop(SoundSlot.MOOD, null)
        summonUntilMs = now() + CompanionConfig.SUMMON_WAIT_MS
        setPresence(PresenceTracker.called(now()))
        when {
            !containers.roomOpen.value -> wantRoom()
            p == null || why == Absence.NO_FRAMES ->
                scope.launch {
                    releasing = true
                    containers.closeRoom(REASON_RECOVER)
                }
            else -> {
                if (why == Absence.EMPTY) p.dropModel()
                maybeShow()
            }
        }
    }

    private suspend fun watchFares() {
        var prev: FareState? = null
        fares.collect { s ->
            val was = prev
            prev = s
            when (s) {
                is FareState.Loading -> dispatch(CompanionEvent.Thinking(true, now()))
                is FareState.Ready -> if (was !is FareState.Ready) react(if (s.result.priceLevel == PriceLevel.LOW) Reaction.FARES_LOW else Reaction.FARES)
                is FareState.Failed -> if (was !is FareState.Failed) react(Reaction.FARES_FAILED)
                else -> if (was is FareState.Loading) dispatch(CompanionEvent.Thinking(false, now()))
            }
        }
    }

    private fun react(reaction: Reaction) {
        val s = _state.value
        val result = when {
            !s.shown -> "away"
            s.leaving -> "leaving"
            s.chatting -> "perched"
            else -> "ok"
        }
        GhLog.evt("chupi_reaction", "reaction" to reaction.code, "result" to result)
        dispatch(CompanionEvent.React(reaction, now()))
    }

    fun onPointer(view: String, down: Boolean, kind: String, hit: Boolean?) {
        val t = now()
        if (down) {
            pressMs = if (hit == true) t else -1L
            pressView = view
        } else if (pressMs >= 0L && pressView == view) {
            val held = t - pressMs
            pressMs = -1L
            if (held <= CompanionConfig.TAP_MAX_MS) tapped(view, kind, held)
        }
        GhLog.evt(
            "chupi_input",
            "view" to view,
            "event" to if (down) "down" else "up",
            "kind" to kind,
            "hit" to when (hit) {
                true -> "chupi"
                false -> "other"
                null -> "none"
            },
            "at" to _state.value.at.name.lowercase(Locale.ROOT),
            "in_perch" to inPerchNow,
        )
    }

    private fun tapped(view: String, kind: String, heldMs: Long) {
        GhLog.evt("chupi_tap", "source" to "pinch", "view" to view, "kind" to kind, "ms" to heldMs)
        dispatch(CompanionEvent.Tapped(now(), perchOffered()))
    }

    fun onTourCard(footprint: CardFootprint?) {
        if (footprint == card) return
        card = footprint
        GhLog.evt(
            "chupi_card",
            "state" to if (footprint == null) "gone" else "shown",
            "align" to (footprint?.anchor?.align?.name?.lowercase(Locale.ROOT) ?: "-"),
            "w_m" to (footprint?.widthM ?: 0.0),
            "h_m" to (footprint?.heightM ?: 0.0),
        )
        spotsMoved()
    }

    private fun perchOffered(): Boolean {
        if (prop == null || !globeForeground.value || now() < perchRefusedUntilMs) return false
        if (!perchUsable()) return true
        return perchVisible()
    }

    private fun boxOffered(): Boolean = perchOffered() && !leftBusy

    private fun dispatch(event: CompanionEvent) {
        val before = _state.value
        val step = CompanionDirector.reduce(before, event)
        _state.value = step.state
        if (before.at != step.state.at || before.pose != step.state.pose || before.shown != step.state.shown) {
            GhLog.evt("chupi_state", "at" to step.state.at.name.lowercase(Locale.ROOT), "pose" to step.state.pose.name.lowercase(Locale.ROOT), "shown" to step.state.shown, "event" to event::class.simpleName)
        }
        step.commands.forEach(::run)
        settlePerch()
        hum()
    }

    private fun settlePerch() {
        val pr = perch ?: return
        if (!inPerchNow || perchMotion != null || afterRise != null) return
        val hovering = _state.value.pose == Pose.HOVER
        val want = if (hovering) hoverLocal(pr) else bodyLocal(pr)
        if ((want - perchLocal).length() < SETTLED_M) return
        val ms = if (hovering) CompanionConfig.PERCH_RISE_MS else CompanionConfig.PERCH_LAND_MS
        perchMotion = PerchMotion(perchLocal, want, now(), ms)
        if (hovering) humUntilMs = now() + ms + CompanionConfig.HUM_TAIL_MS
    }

    private fun run(command: CompanionCommand) {
        if (command is CompanionCommand.Chat) return chat.show(command.open, command.reason, command.guide)
        val p = prop ?: return
        when (command) {
            is CompanionCommand.Appear -> appear(p, command.at)
            is CompanionCommand.FlyTo -> fly(p, command.spot)
            is CompanionCommand.Loop -> if (flight?.dart == true) Unit else shownCopy(p).loop(command.clip)
            is CompanionCommand.Once -> shownCopy(p).once(command.clips, if (flight?.dart == true) Clip.DART else command.then)
            is CompanionCommand.Sound ->
                if (command.delayMs == 0L) audio.play(command.id)
                else scope.launch {
                    delay(command.delayMs)
                    if (_state.value.shown) audio.play(command.id)
                }
            is CompanionCommand.SoundLoop -> audio.loop(SoundSlot.MOOD, command.id)
            is CompanionCommand.Face -> look = command.look
            is CompanionCommand.Chat -> Unit
            CompanionCommand.Vanish -> vanish(p)
        }
    }

    private fun queueChirps(soundIds: List<String>) {
        val t = now()
        var at = maxOf(t, chirpsEndMs)
        for (id in soundIds) {
            run(CompanionCommand.Sound(id, at - t))
            at += (audio.longestMs(id) ?: 0L) + ChupiChatConfig.PHRASE_GAP_MS
        }
        chirpsEndMs = at
    }

    private fun shownCopy(p: CompanionProp): CompanionProp = if (inPerchNow) perch?.chupi ?: p else p

    private fun appear(p: CompanionProp, spot: SpotKind) {
        val g = geometry(p) ?: return
        val place = RoomSpots.place(spot, g) ?: return
        position = place.position
        rest = place
        restSpot = spot
        yaw = RoomSpots.yawToward(position, g.head) ?: 0.0
        p.place(position, yaw)
        p.shown = true
        lastFrameMs = now()
        GhLog.evt("chupi_shown", "x" to position.x, "y" to position.y, "z" to position.z)
        hum()
    }

    private fun fly(p: CompanionProp, spot: SpotKind) {
        pendingPerch = false
        perchWait?.cancel()
        if (inPerchNow) return startRise(spot)
        if (spot == SpotKind.PERCH && !perchUsable()) return waitForPerch()
        val g = geometry(p) ?: return
        if (spot == SpotKind.PERCH && RoomSpots.place(SpotKind.PERCH, g) == null) {
            containers.closePerch(REASON_COVERED)
            return perchLost("covered")
        }
        val place = RoomSpots.place(spot, g) ?: RoomSpots.place(SpotKind.HOME, g) ?: return
        if (spot == SpotKind.PERCH) showBranch() else scheduleHideBranch()
        val f = Flight(position, place.position, g, now())
        flight = f
        flightPlace = place
        restSpot = spot
        rest = null
        if (f.dart) p.loop(Clip.DART)
        GhLog.evt("chupi_fly", "to" to spot.name.lowercase(Locale.ROOT), "m" to f.lengthM, "ms" to f.durationMs, "dart" to f.dart, "clear_deg" to RoomSpots.clearanceDeg(place.position, g))
        hum()
        if (f.durationMs == 0L) land()
    }

    private fun land() {
        flight = null
        rest = flightPlace
        humUntilMs = now() + CompanionConfig.HUM_TAIL_MS
        val p = prop
        val pr = perch
        if (restSpot == SpotKind.PERCH && p != null && pr != null && perchReady) enterPerch(p, pr)
        dispatch(CompanionEvent.Arrived(now()))
    }

    private fun vanish(p: CompanionProp) {
        p.shown = false
        flight = null
        rest = null
        leavePerchWindow()
        containers.closePerch(REASON_OFF)
        audio.loop(SoundSlot.HUM, null)
        audio.loop(SoundSlot.MOOD, null)
        GhLog.evt("chupi_vanished")
        if (!_state.value.wanted) releaseRoom(REASON_OFF) else maybeShow()
    }

    private fun hum() {
        val s = _state.value
        val id = when {
            prop?.shown != true && !inPerchNow -> null
            flight?.dart == true -> CompanionDirector.SOUND_WING_DART
            flight != null -> CompanionDirector.SOUND_WING_HOVER
            s.pose != Pose.HOVER -> null
            now() < humUntilMs -> CompanionDirector.SOUND_WING_HOVER
            else -> null
        }
        audio.loop(SoundSlot.HUM, id)
    }

    fun onFrame() {
        val p = prop ?: return
        val now = now()
        frameSeenMs = now
        val dt = (now - lastFrameMs).coerceIn(0L, MAX_FRAME_MS) / 1000.0
        lastFrameMs = now
        stepBranch(now, dt)
        if (inPerchNow) return framePerch(p, now, dt)
        if (!p.shown) return
        val f = flight
        var heading: Double? = null
        if (f != null) {
            val point = f.at(now)
            position = point.position
            if (f.dart) heading = point.headingYaw
            if (point.done && !landing) {
                landing = true
                AfterCallback.post {
                    landing = false
                    if (flight === f) land()
                }
            }
        }
        val bob = if (_state.value.pose == Pose.HOVER && flight?.dart != true) HoverMotion.offset(now) else Vec3.ZERO
        val shown = position + bob
        val looking = lookTarget()
        val target = heading ?: looking?.let { RoomSpots.yawToward(shown, it) }
        if (target != null) yaw = Turn.toward(yaw, target, dt)
        val share = if (_state.value.pose == Pose.HOVER) CompanionConfig.FACE_PITCH_SHARE else CompanionConfig.PERCH_PITCH_SHARE
        val pitchTarget = if (heading != null || looking == null) 0.0 else Facing.noseDown(shown, looking, share)
        pitch = Turn.approach(pitch, pitchTarget, dt)
        p.place(shown, yaw, pitch)
    }

    private fun framePerch(p: CompanionProp, now: Long, dt: Double) {
        val pr = perch ?: return
        val m = perchMotion
        val local = if (m == null) perchLocal else {
            val u = ((now - m.startMs).toDouble() / m.ms).coerceIn(0.0, 1.0)
            if (u >= 1.0 && !m.done) {
                m.done = true
                if (afterRise == null) AfterCallback.post { logLanded(pr) }
                AfterCallback.post {
                    val spot = afterRise
                    if (perchMotion === m) perchMotion = null
                    if (spot != null && inPerchNow) {
                        afterRise = null
                        exitPerch()
                        prop?.let { fly(it, spot) }
                    }
                }
            }
            m.from + (m.to - m.from) * Flight.ease(u)
        }
        perchLocal = local
        pr.toRoom(local, p.root)?.let { position = it }
        pr.yawInRoom(p.root)?.let { perchYaw = it }
        val looking = lookTarget()
        val target = looking?.let { RoomSpots.yawToward(position, it) }
        if (target != null) yaw = Turn.toward(yaw, target, dt)
        val share = if (_state.value.pose == Pose.HOVER) CompanionConfig.FACE_PITCH_SHARE else CompanionConfig.PERCH_PITCH_SHARE
        pitch = Turn.approach(pitch, looking?.let { Facing.noseDown(position, it, share) } ?: 0.0, dt)
        pr.chupi.place(local, yaw - perchYaw, pitch)
        p.place(position, yaw, pitch)
    }

    private fun logLanded(pr: PerchProp) {
        if (perch !== pr || !inPerchNow) return
        val b = pr.chupiBounds()
        val half = Vec3(CompanionConfig.PERCH_VOLUME_W_M / 2.0, CompanionConfig.PERCH_VOLUME_H_M / 2.0, CompanionConfig.PERCH_VOLUME_D_M / 2.0)
        val inside = b != null && listOf(b.first.x, b.first.y, b.first.z).zip(listOf(-half.x, -half.y, -half.z)).all { (v, lo) -> v >= lo } &&
            listOf(b.second.x, b.second.y, b.second.z).zip(listOf(half.x, half.y, half.z)).all { (v, hi) -> v <= hi }
        GhLog.evt(
            "chupi_perch",
            "state" to "landed",
            "body" to fmt(perchLocal),
            "min" to (b?.first?.let(::fmt) ?: "-"),
            "max" to (b?.second?.let(::fmt) ?: "-"),
            "inside" to inside,
        )
    }

    private fun lookTarget(): Vec3? {
        val g = lastGeometry ?: return null
        return when (look) {
            Look.USER -> trackedHead() ?: g.head
            Look.GLOBE -> RoomSpots.globeFront(g)
        }
    }

    private fun tick() {
        val p = prop ?: return
        val s = _state.value
        if (!s.shown) return
        val g = geometry(p) ?: return
        if (flight == null && rest != null && restSpot != SpotKind.AWAY && !inPerchNow) {
            val now = RoomSpots.place(restSpot, g)
            val drift = now?.let { (it.position - position).length() } ?: 0.0
            val clear = RoomSpots.clearanceDeg(position, g)
            if (now != null && (drift > CompanionConfig.DRIFT_M || clear < CompanionConfig.CLEAR_DEG / 2)) {
                GhLog.evt("chupi_drift", "spot" to restSpot.name.lowercase(Locale.ROOT), "m" to drift, "clear_deg" to clear)
                spotsMoved()
            }
        }
        val hover = RoomSpots.place(SpotKind.PERCH, g)
        val f = flight
        val toPerch = f != null && restSpot == SpotKind.PERCH
        when {
            toPerch && hover != null && (hover.position - f!!.to).length() > CompanionConfig.DRIFT_M -> {
                val next = Flight(position, hover.position, g, now())
                flight = next
                flightPlace = hover
                GhLog.evt("chupi_fly", "to" to "perch", "m" to next.lengthM, "ms" to next.durationMs, "dart" to next.dart, "reason" to "perch_moved")
            }
            toPerch && perchUsable() && hover == null -> {
                flight = null
                containers.closePerch(REASON_COVERED)
                perchLost("covered")
            }
            inPerchNow && perchMotion == null && hover == null && perchUsable() -> spotsMoved()
            !inPerchNow && f == null && perchUsable() && hover == null && !branchShown -> containers.closePerch(REASON_COVERED)
        }
        dispatch(CompanionEvent.Tick(now(), perchOffered = perchOffered(), boxOffered = boxOffered()))
    }

    private var lastGeometry: RoomGeometry? = null

    private var roomScale = 1.0

    private var anchorHead: Vec3? = null

    private fun geometry(p: CompanionProp): RoomGeometry? {
        val head = head(p)
        val handle = globe.value
        val level = globeSession.view.value.level
        val localRadius = zoom.radiusM(level)
        val center = handle?.let { h -> runCatching { h.root.convertPositionTo(Vector3(0f, 0f, 0f), p.root) }.getOrNull()?.toVec3() }
            ?: return null
        val surface = handle?.let { h -> runCatching { h.root.convertPositionTo(Vector3(localRadius.toFloat(), 0f, 0f), p.root) }.getOrNull()?.toVec3() }
        val radius = surface?.let { (it - center).length() }?.takeIf { it > 0.0 } ?: localRadius
        roomScale = radius / localRadius
        val hover = perch?.takeIf { perchReady }?.let { it.toRoom(hoverLocal(it), p.root) }
        fun panelIn(corners: List<Vec3>): Panel? {
            val h = handle ?: return null
            return Panel(corners.map { v -> runCatching { h.root.convertPositionTo(Vector3(v.x.toFloat(), v.y.toFloat(), v.z.toFloat()), p.root) }.getOrNull()?.toVec3() ?: return null })
        }
        val columns = plan.columns().mapNotNull { panelIn(it) }
        val now = listOfNotNull(panelIn(plan.column(level)))
        val shownCard = card?.let { panelIn(plan.card(it)) }
        return RoomGeometry(
            head = head,
            globeCenter = center,
            globeRadiusM = plan.radiusM() * roomScale,
            perch = hover,
            rightBusy = rightBusy,
            leftBusy = leftBusy,
            panels = columns,
            nowRadiusM = radius,
            nowPanels = now,
            card = shownCard,
        ).also { lastGeometry = it }
    }

    private fun trackedHead(): Vec3? {
        val raw = runCatching { hmd?.latestData?.hmdPose?.position }.getOrNull() ?: return null
        if (raw.y < CompanionConfig.MIN_HEAD_Y_M) return null
        val root = prop?.root ?: return null
        return runCatching { root.convertPositionFrom(raw, null) }.getOrNull()?.toVec3()?.takeIf { it.y >= CompanionConfig.MIN_HEAD_Y_M }
    }

    private fun head(p: CompanionProp): Vec3 {
        val v = trackedHead() ?: return anchorHead ?: Vec3(0.0, CompanionConfig.DEFAULT_HEAD_Y_M, 0.0)
        if (!headLogged) {
            headLogged = true
            val raw = runCatching { hmd?.latestData?.hmdPose?.position }.getOrNull()?.toVec3()
            GhLog.evt("chupi_head", "raw" to (raw?.let(::fmt) ?: "-"), "stage" to fmt(v))
        }
        val anchor = anchorHead
        if (anchor == null || (v - anchor).length() > CompanionConfig.HEAD_MOVE_M) anchorHead = v
        return anchorHead ?: v
    }

    private fun onDebugCommand(command: DebugCommand) {
        val arg = command.arg?.trim().orEmpty()
        when (command.cmd) {
            CMD_TAP -> {
                GhLog.evt("chupi_tap", "source" to "debug")
                dispatch(CompanionEvent.Tapped(now(), perchOffered()))
            }
            CMD_REACT -> Reaction.of(arg)?.let(::react) ?: GhLog.evt("debug_chupi", "cmd" to command.cmd, "result" to "unknown", "arg" to arg)
            CMD_FLY -> {
                val spot = SpotKind.entries.firstOrNull { it.name.equals(arg, ignoreCase = true) }
                val p = prop
                if (spot == null || p == null || !_state.value.shown) return GhLog.evt("debug_chupi", "cmd" to command.cmd, "result" to "refused", "arg" to arg)
                _state.value = _state.value.copy(at = spot, flying = true, arrival = null, returnAtMs = null)
                fly(p, spot)
            }
            CMD_CLIP -> {
                val parts = arg.split(Regex("\\s+"))
                val clip = Clip.of(parts.firstOrNull().orEmpty())
                val p = prop
                if (clip == null || p == null) return GhLog.evt("debug_chupi", "cmd" to command.cmd, "result" to "refused", "arg" to arg)
                if (parts.getOrNull(1) == "once" || !clip.loop) p.once(listOf(clip), p.loopClip ?: Clip.HOVER) else p.loop(clip)
            }
            CMD_SOUND -> audio.play(arg)
            CMD_CHAT ->
                when (arg) {
                    "open" -> if (_state.value.shown && !_state.value.leaving) dispatch(CompanionEvent.Tapped(now(), perchOffered())) else chat.show(true, REASON_DEBUG)
                    "close" -> chat.close(REASON_DEBUG)
                    else -> GhLog.evt("debug_chupi", "cmd" to command.cmd, "result" to "bad_arg", "arg" to arg)
                }
            CMD_ASK -> GhLog.evt("debug_chupi", "cmd" to command.cmd, "result" to if (chat.send(arg.removeSurrounding("\""))) "sent" else "refused")
            CMD_CHAT_RESET -> chat.reset(ChupiChat.REASON_DEBUG)
            CMD_FIELD_FOCUS -> chat.requestFocus()
            CMD_SUMMON -> summon(SOURCE_DEBUG)
            CMD_LOSE -> {
                when (arg) {
                    "hide" -> {
                        prop?.shown = false
                        perch?.chupi?.shown = false
                    }
                    "room" -> scope.launch { containers.closeRoom(REASON_DEBUG) }
                    "close" -> containers.debugClosePerch()
                    else -> return GhLog.evt("debug_chupi", "cmd" to command.cmd, "result" to "bad_arg", "arg" to arg)
                }
                GhLog.evt("debug_chupi", "cmd" to command.cmd, "arg" to arg)
            }
            CMD_HALO -> {
                val opacity = arg.toFloatOrNull()?.coerceIn(0f, 1f) ?: return GhLog.evt("debug_chupi", "cmd" to command.cmd, "result" to "bad_arg")
                prop?.setHaloOpacity(opacity)
                perch?.chupi?.setHaloOpacity(opacity)
                GhLog.evt("debug_chupi", "cmd" to command.cmd, "opacity" to opacity)
            }
            CMD_IDLE -> {
                val back = if (arg == "nap") CompanionConfig.IDLE_NAP_MS else CompanionConfig.IDLE_PERCH_MS
                _state.value = _state.value.copy(idleSinceMs = now() - back)
                GhLog.evt("debug_chupi", "cmd" to command.cmd, "arg" to arg.ifEmpty { "perch" })
                tick()
            }
            CMD_PERCH ->
                when (arg) {
                    "open" -> containers.openPerch(REASON_DEBUG)
                    "close" -> containers.closePerch(REASON_DEBUG)
                    else -> {
                        val p = prop
                        if (p == null || !_state.value.shown || inPerchNow) {
                            return GhLog.evt("debug_chupi", "cmd" to command.cmd, "result" to if (inPerchNow) "there" else "away")
                        }
                        GhLog.evt("debug_chupi", "cmd" to command.cmd, "offered" to perchOffered())
                        _state.value = _state.value.copy(at = SpotKind.PERCH, flying = true, pose = Pose.HOVER, arrival = Arrival(), returnAtMs = null)
                        fly(p, SpotKind.PERCH)
                    }
                }
            CMD_GEOMETRY -> {
                val p = prop ?: return GhLog.evt("debug_chupi", "cmd" to command.cmd, "result" to "away")
                headLogged = false
                val g = geometry(p) ?: return
                GhLog.evt(
                    "chupi_geometry",
                    "head" to fmt(g.head),
                    "globe" to fmt(g.globeCenter),
                    "radius" to g.globeRadiusM,
                    "radius_now" to g.nowRadiusM,
                    "left_busy" to g.leftBusy,
                    "room_scale" to roomScale,
                    "globe_deg" to RoomSpots.globeDeg(g),
                    "perch" to (g.perch?.let(::fmt) ?: "-"),
                    "in_perch" to inPerchNow,
                    "perch_yaw_deg" to Math.toDegrees(perchYaw),
                    "right_busy" to g.rightBusy,
                    "card" to (g.card != null),
                    "at" to fmt(position),
                    "clear_deg" to RoomSpots.clearanceDeg(position, g),
                )
            }
        }
    }

    private fun now(): Long = SystemClock.uptimeMillis()

    private fun fmt(v: Vec3) = String.format(Locale.US, "%.3f,%.3f,%.3f", v.x, v.y, v.z)

    private fun Vector3.toVec3() = Vec3(x.toDouble(), y.toDouble(), z.toDouble())

    private class PerchMotion(val from: Vec3, val to: Vec3, val startMs: Long, val ms: Long) {
        var done = false
    }

    companion object {
        const val REASON_OFF = "chupi_off"
        const val REASON_CHUPI = "chupi"
        const val REASON_ROOM = "room"
        const val REASON_COVERED = "covered"
        const val REASON_FAILED = "failed"
        const val REASON_DEBUG = "debug"
        const val REASON_RECOVER = "recover"

        const val SOURCE_BUTTON = "button"
        const val SOURCE_DEBUG = "debug"

        const val SETTLED_M = 0.002

        const val MAX_FRAME_MS = 100L

        const val CMD_TAP = "chupi_tap"
        const val CMD_REACT = "chupi_react"
        const val CMD_FLY = "chupi_fly"
        const val CMD_CLIP = "chupi_clip"
        const val CMD_SOUND = "chupi_sound"
        const val CMD_HALO = "chupi_halo"
        const val CMD_IDLE = "chupi_idle"
        const val CMD_GEOMETRY = "chupi_geometry"
        const val CMD_PERCH = "chupi_perch"
        const val CMD_CHAT = "chupi_chat"
        const val CMD_ASK = "chupi_ask"
        const val CMD_CHAT_RESET = "chupi_chat_reset"
        const val CMD_FIELD_FOCUS = "chupi_field_focus"
        const val CMD_SUMMON = "chupi_summon"
        const val CMD_LOSE = "chupi_lose"
        val COMMANDS =
            setOf(
                CMD_TAP, CMD_REACT, CMD_FLY, CMD_CLIP, CMD_SOUND, CMD_HALO, CMD_IDLE, CMD_GEOMETRY, CMD_PERCH,
                CMD_CHAT, CMD_ASK, CMD_CHAT_RESET, CMD_FIELD_FOCUS, CMD_SUMMON, CMD_LOSE,
            )
    }
}
