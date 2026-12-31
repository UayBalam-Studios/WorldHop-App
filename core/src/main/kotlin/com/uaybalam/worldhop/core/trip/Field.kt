package com.uaybalam.worldhop.core.trip

enum class Field {
    FROM,
    TO,
    ;

    val other: Field get() = if (this == FROM) TO else FROM
}
