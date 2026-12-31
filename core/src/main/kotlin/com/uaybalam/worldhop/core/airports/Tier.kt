package com.uaybalam.worldhop.core.airports

enum class Tier(val number: Int) {
    T1(1),
    T2(2),
    T3(3),
    ;

    companion object {
        fun fromNumber(number: Int): Tier? = entries.firstOrNull { it.number == number }
    }
}
