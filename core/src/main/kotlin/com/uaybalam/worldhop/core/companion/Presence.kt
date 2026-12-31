package com.uaybalam.worldhop.core.companion

import com.uaybalam.worldhop.core.config.CompanionConfig

enum class Presence(val code: String) {
    OFF("off"),

    WAITING("waiting"),

    COMING("coming"),
    ON_SCENE("on_scene"),

    DISMISSED("dismissed"),

    MISSING("missing"),
}

enum class Absence(val code: String) {
    NO_ROOM("no_room"),

    NO_FRAMES("no_frames"),

    NO_MODEL("no_model"),

    HIDDEN("hidden"),

    PERCH_WINDOW("perch_window"),

    EMPTY("empty"),

    ASTRAY("astray"),
}

data class PresenceFacts(val wanted: Boolean, val expected: Boolean, val absence: Absence?, val dismissed: Boolean = false)

data class PresenceState(
    val presence: Presence = Presence.OFF,
    val absence: Absence? = null,
    val absentSinceMs: Long? = null,
    val graceMs: Long = 0L,
) {
    val missing: Boolean get() = presence == Presence.MISSING
}

object PresenceTracker {
    fun next(s: PresenceState, facts: PresenceFacts, nowMs: Long): PresenceState {
        if (!facts.wanted) return PresenceState(Presence.OFF)
        if (facts.dismissed) return PresenceState(Presence.DISMISSED)
        if (!facts.expected) return PresenceState(Presence.WAITING)
        val absence = facts.absence ?: return PresenceState(Presence.ON_SCENE)
        if (s.missing) return s.copy(absence = absence)
        val since = s.absentSinceMs
        if (since == null) {
            val here = s.presence == Presence.ON_SCENE
            return PresenceState(
                presence = if (here) Presence.ON_SCENE else Presence.COMING,
                absence = absence,
                absentSinceMs = nowMs,
                graceMs = if (here) CompanionConfig.LOST_GRACE_MS else CompanionConfig.COMING_GRACE_MS,
            )
        }
        val presence = if (nowMs - since >= s.graceMs) Presence.MISSING else s.presence
        return s.copy(presence = presence, absence = absence)
    }

    fun called(nowMs: Long): PresenceState = PresenceState(Presence.COMING, absentSinceMs = nowMs, graceMs = CompanionConfig.COMING_GRACE_MS)
}

data class ChupiButton(val usable: Boolean, val tip: Boolean) {
    companion object {
        fun of(presence: Presence, walkthrough: Boolean, panelOpen: Boolean): ChupiButton {
            val gone = presence == Presence.MISSING || presence == Presence.DISMISSED
            return ChupiButton(usable = gone || (!walkthrough && !panelOpen), tip = presence == Presence.MISSING)
        }
    }
}
