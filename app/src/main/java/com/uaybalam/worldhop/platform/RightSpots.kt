package com.uaybalam.worldhop.platform

enum class RightSpot(val id: String, val evt: String, val code: String) {
    FARES(ContainerIds.FARES, "fares_window", "search"),
    TRIPS(ContainerIds.TRIPS, "trips_window", "trips"),
    SHELF(ContainerIds.SHELF, "shelf_window", "shelf"),
    PREVIEW(ContainerIds.PREVIEW, "preview_window", "preview"),
    PICKS(ContainerIds.PICKS, "picks_window", "picks"),
}

sealed interface SpotCommand {
    data class Open(val spot: RightSpot) : SpotCommand

    data class Close(val spot: RightSpot) : SpotCommand
}

data class SpotEvent(val spot: RightSpot, val open: Boolean, val reason: String)

class RightSpots {
    private enum class Phase { CLOSED, OPENING, OPEN, CLOSING }

    private class Slot {
        var phase = Phase.CLOSED
        var openReason: String? = null
        var closeReason: String? = null
        var reopenReason: String? = null
        var closeOnShown = false
    }

    private val slots = RightSpot.entries.associateWith { Slot() }

    fun isWanted(spot: RightSpot): Boolean {
        val slot = slots.getValue(spot)
        return when (slot.phase) {
            Phase.CLOSED -> false
            Phase.OPENING -> !slot.closeOnShown
            Phase.OPEN -> true
            Phase.CLOSING -> slot.reopenReason != null
        }
    }

    fun anyWanted(): Boolean = RightSpot.entries.any(::isWanted)

    fun open(spot: RightSpot, reason: String): List<SpotCommand> {
        val commands = RightSpot.entries.filter { it != spot }.mapNotNull { close(it, spot.code) }.toMutableList()
        val slot = slots.getValue(spot)
        when (slot.phase) {
            Phase.CLOSED -> {
                slot.phase = Phase.OPENING
                slot.openReason = reason
                commands += SpotCommand.Open(spot)
            }
            Phase.OPENING ->
                if (slot.closeOnShown) {
                    slot.closeOnShown = false
                    slot.closeReason = null
                }
            Phase.OPEN -> commands += SpotCommand.Open(spot)
            Phase.CLOSING -> slot.reopenReason = reason
        }
        return commands
    }

    fun close(spot: RightSpot, reason: String): SpotCommand? {
        val slot = slots.getValue(spot)
        return when (slot.phase) {
            Phase.CLOSED -> null
            Phase.OPENING -> {
                if (!slot.closeOnShown) {
                    slot.closeOnShown = true
                    slot.closeReason = reason
                }
                null
            }
            Phase.OPEN -> {
                slot.phase = Phase.CLOSING
                slot.closeReason = reason
                SpotCommand.Close(spot)
            }
            Phase.CLOSING -> {
                slot.reopenReason = null
                null
            }
        }
    }

    fun closeAll(reason: String): List<SpotCommand> = RightSpot.entries.mapNotNull { close(it, reason) }

    fun shown(spot: RightSpot): Pair<SpotEvent, SpotCommand?> {
        val slot = slots.getValue(spot)
        val event = SpotEvent(spot, open = true, reason = slot.openReason ?: REASON_SYSTEM)
        slot.openReason = null
        slot.phase = Phase.OPEN
        if (!slot.closeOnShown) return event to null
        slot.closeOnShown = false
        slot.phase = Phase.CLOSING
        return event to SpotCommand.Close(spot)
    }

    fun gone(spot: RightSpot): Pair<SpotEvent, SpotCommand?> {
        val slot = slots.getValue(spot)
        val event = SpotEvent(spot, open = false, reason = slot.closeReason ?: REASON_USER)
        slot.closeReason = null
        slot.closeOnShown = false
        val reopen = slot.reopenReason
        slot.reopenReason = null
        if (reopen == null) {
            slot.phase = Phase.CLOSED
            return event to null
        }
        slot.phase = Phase.OPENING
        slot.openReason = reopen
        return event to SpotCommand.Open(spot)
    }

    private companion object {
        const val REASON_SYSTEM = "system"
        const val REASON_USER = "user"
    }
}
