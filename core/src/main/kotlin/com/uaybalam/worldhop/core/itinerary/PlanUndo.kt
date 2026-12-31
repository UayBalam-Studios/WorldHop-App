package com.uaybalam.worldhop.core.itinerary

enum class EditKind(val code: String) {
    MOVE("move"),
    REMOVE("remove"),
}

data class LastEdit(val id: Long, val tripId: String, val kind: EditKind, val before: Itinerary, val after: Itinerary, val atMs: Long)

enum class UndoRefusal(val code: String) {
    NONE("none"),

    STALE("stale"),

    EXPIRED("expired"),
}

sealed interface UndoCheck {
    data class Ok(val before: Itinerary) : UndoCheck

    data class Refused(val reason: UndoRefusal) : UndoCheck
}

object PlanUndo {
    fun check(last: LastEdit?, id: Long?, tripId: String?, current: Itinerary?, nowMs: Long, windowMs: Long): UndoCheck =
        when {
            last == null -> UndoCheck.Refused(UndoRefusal.NONE)
            (id != null && id != last.id) || (tripId != null && tripId != last.tripId) || current != last.after ->
                UndoCheck.Refused(UndoRefusal.STALE)
            nowMs - last.atMs > windowMs -> UndoCheck.Refused(UndoRefusal.EXPIRED)
            else -> UndoCheck.Ok(last.before)
        }
}
