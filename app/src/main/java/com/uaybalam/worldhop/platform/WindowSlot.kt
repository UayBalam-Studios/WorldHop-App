package com.uaybalam.worldhop.platform

class WindowSlot {
    enum class Command { OPEN, CLOSE }

    private enum class Phase { CLOSED, OPENING, OPEN, CLOSING }

    private var phase = Phase.CLOSED
    private var openReason: String? = null
    private var closeReason: String? = null
    private var reopenReason: String? = null
    private var closeOnShown = false

    val wanted: Boolean
        get() =
            when (phase) {
                Phase.CLOSED -> false
                Phase.OPENING -> !closeOnShown
                Phase.OPEN -> true
                Phase.CLOSING -> reopenReason != null
            }

    val closeAsked: Boolean get() = phase == Phase.CLOSING || closeOnShown

    fun open(reason: String): Command? =
        when (phase) {
            Phase.CLOSED -> {
                phase = Phase.OPENING
                openReason = reason
                Command.OPEN
            }
            Phase.OPENING -> {
                closeOnShown = false
                closeReason = null
                null
            }
            Phase.OPEN -> null
            Phase.CLOSING -> {
                reopenReason = reason
                null
            }
        }

    fun close(reason: String): Command? =
        when (phase) {
            Phase.CLOSED -> null
            Phase.OPENING -> {
                if (!closeOnShown) {
                    closeOnShown = true
                    closeReason = reason
                }
                null
            }
            Phase.OPEN -> {
                phase = Phase.CLOSING
                closeReason = reason
                Command.CLOSE
            }
            Phase.CLOSING -> {
                reopenReason = null
                null
            }
        }

    fun abandonOpen(): Boolean {
        if (phase != Phase.OPENING) return false
        phase = Phase.CLOSED
        openReason = null
        closeReason = null
        closeOnShown = false
        return true
    }

    fun shown(): Pair<String, Command?> {
        val reason = openReason ?: REASON_SYSTEM
        openReason = null
        phase = Phase.OPEN
        if (!closeOnShown) return reason to null
        closeOnShown = false
        phase = Phase.CLOSING
        return reason to Command.CLOSE
    }

    fun gone(): Pair<String, Command?> {
        val reason = closeReason ?: REASON_USER
        closeReason = null
        closeOnShown = false
        val reopen = reopenReason
        reopenReason = null
        if (reopen == null) {
            phase = Phase.CLOSED
            return reason to null
        }
        phase = Phase.OPENING
        openReason = reopen
        return reason to Command.OPEN
    }

    private companion object {
        const val REASON_SYSTEM = "system"
        const val REASON_USER = "user"
    }
}
