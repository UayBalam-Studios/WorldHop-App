package com.uaybalam.worldhop.core.globe

import com.uaybalam.worldhop.core.config.GlobeConfig
import com.uaybalam.worldhop.core.config.GlobeGeometry
import com.uaybalam.worldhop.core.config.LevelSpecs
import com.uaybalam.worldhop.core.log.evt
import com.uaybalam.worldhop.core.math.GlobeMath
import com.uaybalam.worldhop.core.math.LatLon
import com.uaybalam.worldhop.core.trip.SelectSource

class GlobeReducer(private val picker: GlobePicker?, private val geometry: GlobeGeometry = GlobeGeometry()) {
    fun reduce(state: GlobeViewState, action: GlobeAction): GlobeResult {
        val effects = ArrayList<GlobeEffect>()
        val next =
            when (action) {
                is GlobeAction.TapAt -> tap(interact(state, action.nowMs, effects), action.hit, effects)
                is GlobeAction.ChooseCandidate -> choose(interact(state, action.nowMs, effects), action.index, effects)
                is GlobeAction.DismissCandidates -> dismiss(interact(state, action.nowMs, effects), action.reason, effects)
                is GlobeAction.ZoomInHere -> zoomInHere(interact(state, action.nowMs, effects), effects)
                is GlobeAction.ZoomIn -> zoomBy(interact(state, action.nowMs, effects), 1, LevelReason.BUTTON, effects)
                is GlobeAction.ZoomOut -> zoomBy(interact(state, action.nowMs, effects), -1, LevelReason.BUTTON, effects)
                is GlobeAction.ScaleEnd -> scaled(interact(state, action.nowMs, effects), action.factor, effects)
                is GlobeAction.DragStart -> {
                    val still = interact(state, action.nowMs, effects)
                    effects += stopFlight(still)
                    still.copy(dragStart = still.focus, flight = null)
                }
                is GlobeAction.DragUpdate -> {
                    val start = state.dragStart
                    if (start == null || state.transitioning) state else state.copy(focus = dragged(start, state.level, action.dx, action.dy))
                }
                is GlobeAction.DragEnd ->
                    dragEnd(interact(state, action.nowMs, effects), action.dx, action.dy, action.speedX, action.nowMs, effects)
                is GlobeAction.CoastDone -> coastDone(state, action.nowMs, effects)
                is GlobeAction.FlyTo -> fly(interact(state, action.nowMs, effects), action.target, action.reason, effects)
                is GlobeAction.Reset -> reset(interact(state, action.nowMs, effects), action.target, effects)
                GlobeAction.AnimationDone -> {
                    val flight = state.flight
                    if (flight == null) {
                        state
                    } else {
                        effects += GlobeEffect.Emit(GlobeEvents.focus(flight.focus, flight.reason))
                        state.copy(focus = flight.focus, flight = null)
                    }
                }
                is GlobeAction.TransitionDone -> transitionDone(state, action, effects)
                is GlobeAction.Settle -> state.copy(focus = clamp(action.focus, state.level), flight = null)
                is GlobeAction.Pause -> holdStill(state, action.nowMs, SpinReason.INTERACTION, effects).copy(dragStart = null)
                is GlobeAction.SetFocus ->
                    setFocus(coastOff(spinOff(state, SpinReason.INTERACTION, effects), SpinReason.INTERACTION, effects), action.focus, action.reason, effects)
                is GlobeAction.SetLevel -> {
                    val level = action.level.coerceIn(0, LevelSpecs.MAX_LEVEL)
                    if (level == state.level) {
                        state
                    } else {
                        val still = holdStill(state, action.nowMs, SpinReason.LEVEL, effects)
                        changeLevel(still, level, still.focus, action.reason, effects)
                    }
                }
                is GlobeAction.Tick ->
                    if (AutoSpin.shouldStart(state, action.nowMs)) {
                        effects += GlobeEffect.Emit(GlobeEvents.spin(on = true, SpinReason.IDLE))
                        state.copy(spinStartMs = action.nowMs)
                    } else {
                        state
                    }
                is GlobeAction.SetReduceMotion -> setReduceMotion(state, action, effects)
                is GlobeAction.SetAutoRotate -> {
                    val still = if (action.on) state else stopSpin(state, action.nowMs, SpinReason.SETTING, effects)
                    still.copy(autoRotate = action.on)
                }
                is GlobeAction.SetRoute -> setRoute(state, action, effects)
                is GlobeAction.HoldSpin ->
                    when {
                        action.held == state.spinHeld -> state
                        action.held -> stopSpin(state, action.nowMs, SpinReason.TOUR, effects).copy(spinHeld = true)
                        else -> state.copy(spinHeld = false, lastInteractionMs = action.nowMs)
                    }
            }
        return GlobeResult(next, effects)
    }

    private fun setRoute(state: GlobeViewState, action: GlobeAction.SetRoute, effects: MutableList<GlobeEffect>): GlobeViewState {
        val route = Route.between(action.from, action.to)
        val current = state.route
        if (route == null) {
            if (current == null) return state
            if (state.routeShown) effects += GlobeEffect.Emit(GlobeEvents.routeHidden(HIDDEN_CLEARED))
            return state.copy(route = null)
        }
        if (route.sameAirports(current)) return state
        val still = holdStill(state, action.nowMs, SpinReason.ROUTE, effects).copy(route = route, lastInteractionMs = action.nowMs)
        if (still.level > 0) {
            val zoomedOut = changeLevel(still, 0, route.flyTarget, LevelReason.ROUTE, effects, FocusReason.ROUTE)
            effects += GlobeEffect.Emit(GlobeEvents.routeShown(route))
            return zoomedOut
        }
        effects += GlobeEffect.Emit(GlobeEvents.routeShown(route))
        return fly(still, route.flyTarget, FocusReason.ROUTE, effects)
    }

    private fun tap(state: GlobeViewState, hit: LatLon, effects: MutableList<GlobeEffect>): GlobeViewState {
        if (state.transitioning) {
            effects += GlobeEffect.Emit(GlobeEvents.pick(hit, state.level, 0, "busy"))
            return state
        }
        val found = picker?.candidates(hit, state.focus, state.level).orEmpty()
        effects += stopFlight(state)
        val next = state.copy(flight = null)
        return when (val result = PickResolver.resolve(hit, found, state.level)) {
            is PickResult.Select -> {
                if (state.candidates != null) effects += dismissed("selection")
                effects += GlobeEffect.Emit(GlobeEvents.pick(hit, state.level, found.size, "select"))
                effects += GlobeEffect.SelectAirport(result.iata, result.source)
                next.copy(candidates = null)
            }
            is PickResult.ShowList -> {
                effects += GlobeEffect.Emit(GlobeEvents.pick(hit, state.level, found.size, "list"))
                effects += GlobeEffect.Emit(evt("candidate_list_shown", "count" to result.list.airports.size))
                next.copy(candidates = result.list)
            }
            PickResult.Zoom -> {
                effects += GlobeEffect.Emit(GlobeEvents.pick(hit, state.level, 0, "zoom"))
                changeLevel(next, state.level + 1, hit, LevelReason.TAP, effects)
            }
            PickResult.None -> {
                effects += GlobeEffect.Emit(GlobeEvents.pick(hit, state.level, 0, "none"))
                effects += GlobeEffect.ShowMessage(GlobeMessage.NO_AIRPORTS_HERE)
                next
            }
        }
    }

    private fun choose(state: GlobeViewState, index: Int, effects: MutableList<GlobeEffect>): GlobeViewState {
        val airport = state.candidates?.airports?.getOrNull(index) ?: return state
        effects += stopFlight(state)
        effects += GlobeEffect.Emit(evt("candidate_chosen", "index" to index + 1, "iata" to airport.iata))
        effects += GlobeEffect.SelectAirport(airport.iata, SelectSource.LIST)
        return state.copy(candidates = null, flight = null)
    }

    private fun dismiss(state: GlobeViewState, reason: String, effects: MutableList<GlobeEffect>): GlobeViewState {
        if (state.candidates == null) return state
        effects += dismissed(reason)
        return state.copy(candidates = null)
    }

    private fun zoomInHere(state: GlobeViewState, effects: MutableList<GlobeEffect>): GlobeViewState {
        val list = state.candidates
        if (state.transitioning || list == null || !list.zoomable) return state
        return changeLevel(state, state.level + 1, list.hit, LevelReason.LIST, effects)
    }

    private fun zoomBy(state: GlobeViewState, step: Int, reason: LevelReason, effects: MutableList<GlobeEffect>): GlobeViewState {
        val level = state.level + step
        if (state.transitioning || level !in 0..LevelSpecs.MAX_LEVEL) return state
        return changeLevel(state, level, state.focus, reason, effects)
    }

    private fun scaled(state: GlobeViewState, factor: Double, effects: MutableList<GlobeEffect>): GlobeViewState =
        when {
            factor >= GlobeConfig.SCALE_ZOOM_IN -> zoomBy(state, 1, LevelReason.GESTURE, effects)
            factor <= GlobeConfig.SCALE_ZOOM_OUT -> zoomBy(state, -1, LevelReason.GESTURE, effects)
            else -> state
        }

    private fun dragEnd(
        state: GlobeViewState,
        dx: Double,
        dy: Double,
        speedX: Double,
        nowMs: Long,
        effects: MutableList<GlobeEffect>,
    ): GlobeViewState {
        val start = state.dragStart ?: state.focus
        val ended = state.copy(dragStart = null)
        if (state.transitioning) return ended
        val focus = dragged(start, state.level, dx, dy)
        effects += stopFlight(state)
        effects += GlobeEffect.Emit(GlobeEvents.focus(focus, FocusReason.DRAG))
        val coast = if (state.reduceMotion || state.dragStart == null) null else Coast.fromRelease(speedX, state.level, geometry, nowMs)
        coast?.let { effects += GlobeEffect.Emit(GlobeEvents.coastOn(it)) }
        return ended.copy(focus = focus, flight = null, coast = coast)
    }

    private fun coastDone(state: GlobeViewState, nowMs: Long, effects: MutableList<GlobeEffect>): GlobeViewState {
        val coast = state.coast ?: return state
        if (!coast.done(nowMs)) return state
        val focus = clamp(LatLon(state.focus.lat, coast.lonAt(state.focus.lon, coast.endMs)), state.level)
        effects += GlobeEffect.Emit(GlobeEvents.coastOff(COAST_DONE))
        effects += GlobeEffect.Emit(GlobeEvents.focus(focus, FocusReason.COAST))
        return state.copy(focus = focus, coast = null, lastInteractionMs = nowMs)
    }

    private fun fly(state: GlobeViewState, target: LatLon, reason: FocusReason, effects: MutableList<GlobeEffect>): GlobeViewState {
        if (state.transitioning) return recenter(state, target, reason, effects)
        val to = clamp(target, state.level)
        effects += stopFlight(state)
        if (state.reduceMotion) {
            effects += GlobeEffect.Emit(GlobeEvents.focus(to, reason))
            return state.copy(focus = to, flight = null)
        }
        effects += GlobeEffect.Animate(state.focus, to, OrientationAnimator.durationMs(state.focus, to))
        return state.copy(flight = FlyTarget(to, reason))
    }

    private fun reset(state: GlobeViewState, target: LatLon, effects: MutableList<GlobeEffect>): GlobeViewState {
        val closed = dismiss(state, "reset", effects)
        return if (closed.level == 0) {
            fly(closed, target, FocusReason.RESET, effects)
        } else {
            changeLevel(closed, 0, target, LevelReason.RESET, effects, FocusReason.RESET)
        }
    }

    private fun setFocus(state: GlobeViewState, focus: LatLon, reason: FocusReason, effects: MutableList<GlobeEffect>): GlobeViewState {
        if (state.transitioning) return recenter(state, focus, reason, effects)
        val to = clamp(focus, state.level)
        effects += stopFlight(state)
        effects += GlobeEffect.Emit(GlobeEvents.focus(to, reason))
        return state.copy(focus = to, flight = null)
    }

    private fun setReduceMotion(
        state: GlobeViewState,
        action: GlobeAction.SetReduceMotion,
        effects: MutableList<GlobeEffect>,
    ): GlobeViewState {
        val flight = state.flight
        val landed =
            if (action.on && flight != null) {
                effects += GlobeEffect.StopAnimation
                effects += GlobeEffect.Emit(GlobeEvents.focus(flight.focus, flight.reason))
                state.copy(focus = flight.focus, flight = null)
            } else {
                state
            }
        val still = if (action.on) holdStill(landed, action.nowMs, SpinReason.SETTING, effects) else landed
        return still.copy(reduceMotion = action.on)
    }

    private fun transitionDone(
        state: GlobeViewState,
        action: GlobeAction.TransitionDone,
        effects: MutableList<GlobeEffect>,
    ): GlobeViewState {
        val transition = state.transition
        if (transition == null || transition.level != action.level || transition.focus != action.focus) return state
        transition.focusReason?.let { effects += GlobeEffect.Emit(GlobeEvents.focus(transition.focus, it)) }
        return state.copy(transition = null)
    }

    private fun changeLevel(
        state: GlobeViewState,
        level: Int,
        target: LatLon,
        reason: LevelReason,
        effects: MutableList<GlobeEffect>,
        focusReason: FocusReason? = null,
    ): GlobeViewState {
        val focus = clamp(target, level)
        val closed = dismiss(state, "level", effects)
        effects += GlobeEffect.Emit(GlobeEvents.level(state.level, level, focus, reason))
        return transition(closed, level, focus, focusReason, effects)
    }

    private fun recenter(state: GlobeViewState, target: LatLon, reason: FocusReason, effects: MutableList<GlobeEffect>): GlobeViewState {
        val focus = clamp(target, state.level)
        if (focus == state.focus) {
            if (!state.transitioning) effects += GlobeEffect.Emit(GlobeEvents.focus(focus, reason))
            return state
        }
        return transition(state, state.level, focus, reason, effects)
    }

    private fun transition(
        state: GlobeViewState,
        level: Int,
        focus: LatLon,
        focusReason: FocusReason?,
        effects: MutableList<GlobeEffect>,
    ): GlobeViewState {
        effects += stopFlight(state)
        effects += GlobeEffect.Rebuild(level, focus, instant = state.reduceMotion)
        return state.copy(level = level, focus = focus, flight = null, transition = Transition(level, focus, focusReason))
    }

    private fun dragged(start: LatLon, level: Int, dx: Double, dy: Double): LatLon {
        val radius = LevelSpecs[level].surfaceRadiusM(geometry)
        val turned = LatLon(start.lat - Math.toDegrees(dy / radius), GlobeMath.wrap180(start.lon - Math.toDegrees(dx / radius)))
        return clamp(turned, level)
    }

    private fun interact(state: GlobeViewState, nowMs: Long, effects: MutableList<GlobeEffect>): GlobeViewState =
        holdStill(state, nowMs, SpinReason.INTERACTION, effects).copy(lastInteractionMs = nowMs)

    private fun holdStill(state: GlobeViewState, nowMs: Long, reason: SpinReason, effects: MutableList<GlobeEffect>): GlobeViewState {
        val coast = state.coast ?: return stopSpin(state, nowMs, reason, effects)
        val drawn = clamp(LatLon(state.focus.lat, coast.lonAt(state.focus.lon, nowMs)), state.level)
        return coastOff(stopSpin(state, nowMs, reason, effects).copy(focus = drawn), reason, effects)
    }

    private fun coastOff(state: GlobeViewState, reason: SpinReason, effects: MutableList<GlobeEffect>): GlobeViewState {
        if (state.coast == null) return state
        effects += GlobeEffect.Emit(GlobeEvents.coastOff(reason.code))
        return state.copy(coast = null)
    }

    private fun stopSpin(state: GlobeViewState, nowMs: Long, reason: SpinReason, effects: MutableList<GlobeEffect>): GlobeViewState =
        if (state.spinning) spinOff(state.copy(focus = AutoSpin.focusAt(state, nowMs)), reason, effects) else state

    private fun spinOff(state: GlobeViewState, reason: SpinReason, effects: MutableList<GlobeEffect>): GlobeViewState {
        if (!state.spinning) return state
        effects += GlobeEffect.Emit(GlobeEvents.spin(on = false, reason))
        return state.copy(spinStartMs = null)
    }

    private fun clamp(focus: LatLon, level: Int): LatLon = GlobeMath.clampFocus(focus, LevelSpecs[level].focusLatLimitDeg)

    private fun stopFlight(state: GlobeViewState): List<GlobeEffect> =
        if (state.flight != null) listOf(GlobeEffect.StopAnimation) else emptyList()

    private fun dismissed(reason: String) = GlobeEffect.Emit(evt("candidate_list_dismissed", "reason" to reason))

    private companion object {
        const val HIDDEN_CLEARED = "cleared"
        const val COAST_DONE = "done"
    }
}
