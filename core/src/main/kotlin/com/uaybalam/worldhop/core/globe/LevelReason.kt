package com.uaybalam.worldhop.core.globe

enum class LevelReason(val code: String) {
    TAP("tap"),
    BUTTON("button"),
    GESTURE("gesture"),
    LIST("list"),
    RESET("reset"),
    ROUTE("route"),
    DEBUG("debug"),
}

enum class SpinReason(val code: String) {
    IDLE("idle"),
    INTERACTION("interaction"),
    SETTING("setting"),
    ROUTE("route"),
    LEVEL("level"),

    TOUR("tour"),
}
