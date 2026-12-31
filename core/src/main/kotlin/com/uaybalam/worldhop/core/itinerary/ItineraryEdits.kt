package com.uaybalam.worldhop.core.itinerary

import com.uaybalam.worldhop.core.config.ItineraryConfig

data class StopRef(val day: Int, val index: Int)

sealed interface NewStop {
    data class Text(val title: String) : NewStop

    data class AtPlace(val place: PlaceSnapshot) : NewStop

    data class FromGuide(val title: String, val note: String?, val slot: TimeOfDay, val meal: Meal?) : NewStop
}

enum class EditRefusal(val code: String) {
    NO_STOP("no_stop"),

    PINNED("pinned"),
    BEFORE_LANDING("before_landing"),
    AFTER_HOME("after_home"),

    BLANK("blank"),
}

sealed interface EditResult {
    data class Done(val itinerary: Itinerary, val stop: ItineraryStop, val at: StopRef, val slotFrom: TimeOfDay?) : EditResult

    data object Same : EditResult

    data class Refused(val reason: EditRefusal) : EditResult
}

object ItineraryEdits {
    fun insertRange(day: ItineraryDay, without: Int? = null): IntRange {
        val stops = day.stops.filterIndexed { index, _ -> index != without }
        val first = stops.indexOfLast { it.kind == StopKind.ARRIVAL } + 1
        val home = stops.indexOfFirst { it.kind == StopKind.DEPARTURE }
        return first..(if (home >= 0) home else stops.size)
    }

    fun slotBetween(own: TimeOfDay, before: ItineraryStop?, after: ItineraryStop?): TimeOfDay {
        val low = before?.timeOfDay ?: TimeOfDay.EARLY_MORNING
        val high = after?.timeOfDay ?: TimeOfDay.NIGHT
        return if (high < low) low else own.coerceIn(low, high)
    }

    fun addSlot(day: ItineraryDay): TimeOfDay {
        val last = day.stops.lastOrNull { it.timeOfDay != null }?.timeOfDay ?: return TimeOfDay.MORNING
        return TimeOfDay.entries.getOrNull(last.ordinal + 1) ?: TimeOfDay.NIGHT
    }

    fun move(itinerary: Itinerary, from: StopRef, toDay: Int, toIndex: Int, nowEpochMs: Long): EditResult {
        val stop = itinerary.stopAt(from) ?: return EditResult.Refused(EditRefusal.NO_STOP)
        if (stop.pinned) return EditResult.Refused(EditRefusal.PINNED)
        val target = itinerary.days.getOrNull(toDay) ?: return EditResult.Refused(EditRefusal.NO_STOP)
        val without = from.index.takeIf { toDay == from.day }
        val rest = target.stops.filterIndexed { index, _ -> index != without }
        if (toIndex < 0 || toIndex > rest.size) return EditResult.Refused(EditRefusal.NO_STOP)
        val range = insertRange(target, without)
        if (toIndex < range.first) return EditResult.Refused(EditRefusal.BEFORE_LANDING)
        if (toIndex > range.last) return EditResult.Refused(EditRefusal.AFTER_HOME)
        if (toDay == from.day && toIndex == from.index) return EditResult.Same
        val own = stop.timeOfDay ?: TimeOfDay.NIGHT
        val moved = stop.copy(timeOfDay = slotBetween(own, rest.getOrNull(toIndex - 1), rest.getOrNull(toIndex)))
        val landed = rest.toMutableList().apply { add(toIndex, moved) }
        val days =
            itinerary.days.mapIndexed { index, day ->
                when (index) {
                    toDay -> day.copy(stops = landed)
                    from.day -> day.copy(stops = day.stops.filterIndexed { stopIndex, _ -> stopIndex != from.index })
                    else -> day
                }
            }
        return EditResult.Done(itinerary.copy(days = days, editedAtEpochMs = nowEpochMs), moved, StopRef(toDay, toIndex), stop.timeOfDay)
    }

    fun remove(itinerary: Itinerary, from: StopRef, nowEpochMs: Long): EditResult {
        val stop = itinerary.stopAt(from) ?: return EditResult.Refused(EditRefusal.NO_STOP)
        if (stop.pinned) return EditResult.Refused(EditRefusal.PINNED)
        val days =
            itinerary.days.mapIndexed { index, day ->
                if (index == from.day) day.copy(stops = day.stops.filterIndexed { stopIndex, _ -> stopIndex != from.index }) else day
            }
        return EditResult.Done(itinerary.copy(days = days, editedAtEpochMs = nowEpochMs), stop, from, stop.timeOfDay)
    }

    fun add(itinerary: Itinerary, day: Int, stop: NewStop, nowEpochMs: Long): EditResult {
        val target = itinerary.days.getOrNull(day) ?: return EditResult.Refused(EditRefusal.NO_STOP)
        val place = (stop as? NewStop.AtPlace)?.place
        val words =
            when (stop) {
                is NewStop.Text -> stop.title
                is NewStop.AtPlace -> stop.place.title
                is NewStop.FromGuide -> stop.title
            }
        val title = ItineraryParser.clean(words, ItineraryConfig.MAX_TITLE)
        if (title.isEmpty()) return EditResult.Refused(EditRefusal.BLANK)
        val range = insertRange(target)
        val index: Int
        val slot: TimeOfDay
        if (stop is NewStop.FromGuide) {
            index =
                target.stops.indexOfFirst { it.timeOfDay == null || it.timeOfDay > stop.slot }
                    .let { if (it < 0) target.stops.size else it }
                    .coerceIn(range)
            slot = slotBetween(stop.slot, target.stops.getOrNull(index - 1), target.stops.getOrNull(index))
        } else {
            index = range.last
            slot = addSlot(target)
        }
        val guide = stop as? NewStop.FromGuide
        val note = guide?.note?.let { ItineraryParser.clean(it, ItineraryConfig.MAX_NOTE) }?.takeIf { it.isNotEmpty() }
        val added = ItineraryStop(StopKind.SUGGESTED, slot, title, note = note, place = place, meal = guide?.meal)
        val stops = target.stops.toMutableList().apply { add(index, added) }
        val days = itinerary.days.mapIndexed { dayIndex, item -> if (dayIndex == day) item.copy(stops = stops) else item }
        return EditResult.Done(itinerary.copy(days = days, editedAtEpochMs = nowEpochMs), added, StopRef(day, index), slotFrom = null)
    }

    private fun Itinerary.stopAt(ref: StopRef): ItineraryStop? = days.getOrNull(ref.day)?.stops?.getOrNull(ref.index)
}
