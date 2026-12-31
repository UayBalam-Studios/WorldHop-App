package com.uaybalam.worldhop.domain

import com.uaybalam.worldhop.core.airports.AirportIndex
import com.uaybalam.worldhop.core.airports.DefaultFocus
import com.uaybalam.worldhop.core.globe.FocusReason
import com.uaybalam.worldhop.core.globe.GlobeAction
import com.uaybalam.worldhop.core.globe.GlobeEffect
import com.uaybalam.worldhop.core.globe.GlobeMessage
import com.uaybalam.worldhop.core.globe.GlobePicker
import com.uaybalam.worldhop.core.globe.GlobeReducer
import com.uaybalam.worldhop.core.globe.GlobeResult
import com.uaybalam.worldhop.core.globe.GlobeViewState
import com.uaybalam.worldhop.core.globe.OrientationAnimator
import com.uaybalam.worldhop.core.globe.Route
import com.uaybalam.worldhop.core.math.LatLon
import com.uaybalam.worldhop.core.settings.AppSettings
import com.uaybalam.worldhop.core.trip.TripAction
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.platform.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Locale

interface FlightRunner {
    val isFlying: Boolean

    fun start(animator: OrientationAnimator)

    fun stop(): LatLon
}

interface LevelRunner {
    fun rebuild(rebuild: GlobeEffect.Rebuild)
}

class GlobeSession(
    private val trip: TripRepository,
    settings: StateFlow<AppSettings>,
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val region: () -> String? = { Locale.getDefault().country.ifBlank { null } },
) {
    private val _view = MutableStateFlow(GlobeViewState())
    val view: StateFlow<GlobeViewState> = _view.asStateFlow()

    private val _open = MutableStateFlow(false)
    val open: StateFlow<Boolean> = _open.asStateFlow()

    private val _ready = MutableStateFlow(false)

    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _frameProbe = MutableStateFlow(false)
    val frameProbe: StateFlow<Boolean> = _frameProbe.asStateFlow()

    private val _messages = MutableSharedFlow<GlobeMessage>(extraBufferCapacity = MESSAGE_BUFFER)
    val messages: SharedFlow<GlobeMessage> = _messages

    private var reducer = GlobeReducer(picker = null)

    var picker: GlobePicker? = null
        private set

    var pickLift: ((LatLon, Int) -> Double)? = null
        set(value) {
            field = value
            picker?.lift = value
        }

    var runner: FlightRunner? = null

    var levels: LevelRunner? = null
        private set

    init {
        scope.launch {
            settings.map { it.reduceMotion }.distinctUntilChanged().collect {
                dispatch(GlobeAction.SetReduceMotion(it, clock.uptimeMs()))
            }
        }
        scope.launch {
            settings.map { it.autoRotate }.distinctUntilChanged().collect {
                dispatch(GlobeAction.SetAutoRotate(it, clock.uptimeMs()))
            }
        }
    }

    fun attachLevels(runner: LevelRunner) {
        levels = runner
    }

    fun detachLevels(runner: LevelRunner) {
        if (levels !== runner) return
        levels = null
        _view.value.transition?.let { dispatch(GlobeAction.TransitionDone(it.level, it.focus)) }
    }

    fun dispatch(action: GlobeAction) {
        val running = runner
        if (running != null && running.isFlying) {
            if (action is GlobeAction.SetReduceMotion) {
                if (action.on) running.stop()
            } else if (action.interruptsFlight()) {
                apply(reducer.reduce(_view.value, GlobeAction.Settle(running.stop())))
            }
        }
        apply(reducer.reduce(_view.value, action))
    }

    fun setOpen(open: Boolean) {
        _open.value = open
    }

    fun setReady(ready: Boolean) {
        _ready.value = ready
    }

    fun holdSpin(held: Boolean) = dispatch(GlobeAction.HoldSpin(held, clock.uptimeMs()))

    fun setFrameProbe(on: Boolean) {
        _frameProbe.value = on
    }

    fun settleFocus(focus: LatLon) = dispatch(GlobeAction.Settle(focus))

    fun onAirportsReady(index: AirportIndex) {
        val loaded = GlobePicker(index).apply { lift = pickLift }
        picker = loaded
        reducer = GlobeReducer(loaded)
        if (_view.value.lastInteractionMs == 0L) {
            val from = trip.state.value.from?.let(index::get)
            val focus = from?.latLon ?: DefaultFocus.forCountry(index, region())
            dispatch(GlobeAction.SetFocus(focus, FocusReason.DEFAULT))
        }
        scope.launch {
            trip.state.map { it.from to it.to }.distinctUntilChanged().collect { (from, to) ->
                dispatch(GlobeAction.SetRoute(from?.let(index::get), to?.let(index::get), clock.uptimeMs()))
            }
        }
    }

    private fun apply(result: GlobeResult) {
        _view.value = result.state
        for (effect in result.effects) {
            when (effect) {
                is GlobeEffect.Emit -> GhLog.evt(effect.evt)
                is GlobeEffect.SelectAirport -> trip.dispatch(TripAction.SelectAirport(effect.iata, null, effect.source))
                is GlobeEffect.Animate -> {
                    val running = runner
                    if (running != null) running.start(OrientationAnimator(effect.from, effect.to)) else dispatch(GlobeAction.AnimationDone)
                }
                GlobeEffect.StopAnimation -> runner?.takeIf { it.isFlying }?.stop()
                is GlobeEffect.Rebuild -> levels?.rebuild(effect) ?: dispatch(GlobeAction.TransitionDone(effect.level, effect.focus))
                is GlobeEffect.ShowMessage -> _messages.tryEmit(effect.message)
            }
        }
    }

    private fun GlobeAction.interruptsFlight(): Boolean =
        when (this) {
            is GlobeAction.SetRoute -> Route.between(from, to)?.let { !it.sameAirports(_view.value.route) } ?: false
            else ->
                this !is GlobeAction.AnimationDone &&
                    this !is GlobeAction.Settle &&
                    this !is GlobeAction.DragUpdate &&
                    this !is GlobeAction.Tick &&
                    this !is GlobeAction.CoastDone &&
                    this !is GlobeAction.TransitionDone &&
                    this !is GlobeAction.SetAutoRotate &&
                    this !is GlobeAction.HoldSpin
        }

    private companion object {
        const val MESSAGE_BUFFER = 4
    }
}
