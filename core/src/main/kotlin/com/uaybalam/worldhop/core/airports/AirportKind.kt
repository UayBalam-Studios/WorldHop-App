package com.uaybalam.worldhop.core.airports

enum class AirportKind(val code: Char) {
    LARGE('L'),
    MEDIUM('M'),
    SMALL('S'),
    SEAPLANE_BASE('W'),
    HELIPORT('H'),
    ;

    companion object {
        fun fromCode(code: String): AirportKind? = if (code.length == 1) entries.firstOrNull { it.code == code[0] } else null
    }
}
