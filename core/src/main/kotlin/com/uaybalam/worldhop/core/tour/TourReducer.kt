package com.uaybalam.worldhop.core.tour

import com.uaybalam.worldhop.core.log.Evt
import com.uaybalam.worldhop.core.log.evt
import com.uaybalam.worldhop.core.trip.TripCheck

enum class TourPhase {
    OFF,
    WELCOME,
    STEPS,
    DONE,
    SAVED,
}

data class TourState(
    val record: TourRecord? = null,
    val phase: TourPhase = TourPhase.OFF,
    val source: TourSource = TourSource.LAUNCH,
    val replay: Boolean = false,
    val startedAtMs: Long? = null,
    val result: TourResult = TourResult.LOADING,
) {
    fun card(check: TripCheck, hasTo: Boolean): TourCard? =
        when (phase) {
            TourPhase.OFF -> null
            TourPhase.WELCOME -> TourCard.Welcome
            TourPhase.STEPS -> TourCard.Step(TourStep.of(check, hasTo))
            TourPhase.DONE -> TourCard.Done(result)
            TourPhase.SAVED -> TourCard.Saved
        }
}

sealed interface TourAction {
    data class Record(val record: TourRecord, val reason: String) : TourAction

    data class ShowWelcome(val source: TourSource, val replay: Boolean) : TourAction

    data class ShowMe(val nowMs: Long, val cleared: Boolean, val recent: Boolean) : TourAction

    data object Skip : TourAction

    data class SearchStarted(val mode: TourMode, val nowMs: Long) : TourAction

    data class Fares(val result: TourResult) : TourAction

    data object ResultsClosed : TourAction

    data object TripSaved : TourAction

    data class PlanSaved(val nowMs: Long) : TourAction

    data object Finish : TourAction

    data object GlobeGone : TourAction
}

data class TourUpdate(val state: TourState, val events: List<Evt>)

object TourReducer {
    fun reduce(state: TourState, action: TourAction, check: TripCheck, hasTo: Boolean): TourUpdate =
        when (action) {
            is TourAction.Record ->
                TourUpdate(
                    state.copy(record = action.record),
                    listOf(evt("tour_record", "value" to action.record.code, "reason" to action.reason)),
                )
            is TourAction.ShowWelcome ->
                TourUpdate(TourState(record = state.record, phase = TourPhase.WELCOME, source = action.source, replay = action.replay), emptyList())
            is TourAction.ShowMe ->
                if (state.phase != TourPhase.WELCOME) {
                    TourUpdate(state, emptyList())
                } else {
                    TourUpdate(
                        state.copy(phase = TourPhase.STEPS, startedAtMs = action.nowMs),
                        listOf(
                            evt(
                                "tour_started",
                                "source" to state.source.code,
                                "cleared" to action.cleared,
                                "recent" to action.recent,
                            ),
                        ),
                    )
                }
            TourAction.Skip -> skip(state, check, hasTo)
            is TourAction.SearchStarted -> searchStarted(state, action)
            is TourAction.Fares ->
                if (state.phase == TourPhase.DONE && state.result != TourResult.BROWSER) {
                    TourUpdate(state.copy(result = action.result), emptyList())
                } else {
                    TourUpdate(state, emptyList())
                }
            TourAction.ResultsClosed -> close(state, check, hasTo, setOf(TourPhase.DONE), REASON_RESULTS_CLOSED)
            TourAction.TripSaved ->
                if (state.phase == TourPhase.DONE) {
                    TourUpdate(state.copy(phase = TourPhase.SAVED), listOf(evt("tour_saved", "source" to state.source.code)))
                } else {
                    TourUpdate(state, emptyList())
                }
            is TourAction.PlanSaved -> planSaved(state, action)
            TourAction.Finish -> close(state, check, hasTo, setOf(TourPhase.DONE, TourPhase.SAVED), REASON_DONE)
            TourAction.GlobeGone -> close(state, check, hasTo, null, REASON_GLOBE)
        }

    private fun skip(state: TourState, check: TripCheck, hasTo: Boolean): TourUpdate {
        if (state.phase != TourPhase.WELCOME && state.phase != TourPhase.STEPS) return TourUpdate(state, emptyList())
        val card = state.card(check, hasTo) ?: return TourUpdate(state, emptyList())
        val events = mutableListOf(evt("tour_skipped", "card" to card.code, "source" to state.source.code))
        var record = state.record
        if (record == TourRecord.PENDING) {
            record = TourRecord.SKIPPED
            events += evt("tour_record", "value" to record.code, "reason" to REASON_SKIP)
        }
        return TourUpdate(state.copy(record = record, phase = TourPhase.OFF), events)
    }

    private fun searchStarted(state: TourState, action: TourAction.SearchStarted): TourUpdate {
        if (state.phase != TourPhase.STEPS) return TourUpdate(state, emptyList())
        val result = if (action.mode == TourMode.BROWSER) TourResult.BROWSER else TourResult.LOADING
        val events =
            mutableListOf(
                evt("tour_done", "mode" to action.mode.code, "ms" to state.startedAtMs?.let { action.nowMs - it }),
            )
        if (state.record != TourRecord.DONE) events += evt("tour_record", "value" to TourRecord.DONE.code, "reason" to REASON_DONE)
        return TourUpdate(state.copy(record = TourRecord.DONE, phase = TourPhase.DONE, result = result), events)
    }

    private fun planSaved(state: TourState, action: TourAction.PlanSaved): TourUpdate {
        val saved = evt("tour_saved", "source" to state.source.code)
        return when (state.phase) {
            TourPhase.STEPS -> {
                val events =
                    mutableListOf(evt("tour_done", "mode" to TourMode.PLAN.code, "ms" to state.startedAtMs?.let { action.nowMs - it }))
                if (state.record != TourRecord.DONE) events += evt("tour_record", "value" to TourRecord.DONE.code, "reason" to REASON_DONE)
                events += saved
                TourUpdate(state.copy(record = TourRecord.DONE, phase = TourPhase.SAVED), events)
            }
            TourPhase.DONE -> TourUpdate(state.copy(phase = TourPhase.SAVED), listOf(saved))
            else -> TourUpdate(state, emptyList())
        }
    }

    private fun close(state: TourState, check: TripCheck, hasTo: Boolean, only: Set<TourPhase>?, reason: String): TourUpdate {
        val card = state.card(check, hasTo)
        if (card == null || (only != null && state.phase !in only)) return TourUpdate(state, emptyList())
        return TourUpdate(state.copy(phase = TourPhase.OFF), listOf(evt("tour_closed", "card" to card.code, "reason" to reason)))
    }

    const val REASON_FRESH = "fresh"
    const val REASON_EXISTING = "existing"
    const val REASON_STORED = "stored"
    const val REASON_DEBUG = "debug"
    private const val REASON_SKIP = "skip"
    private const val REASON_DONE = "done"
    private const val REASON_RESULTS_CLOSED = "results_closed"
    private const val REASON_GLOBE = "globe"
}
