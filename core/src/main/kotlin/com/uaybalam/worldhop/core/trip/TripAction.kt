package com.uaybalam.worldhop.core.trip

import java.time.LocalDate

enum class SelectSource(val code: String) {
    SEARCH("search"),
    GLOBE("globe"),
    LIST("list"),
    RECENT("recent"),
    RESTORE("restore"),

    LANDMARK("landmark"),

    CHUPI("chupi"),
}

sealed interface TripAction {
    data class SelectAirport(val iata: String, val field: Field?, val source: SelectSource) : TripAction

    data class SetActive(val field: Field) : TripAction

    data object Swap : TripAction

    data class Clear(val field: Field) : TripAction

    data class SetTripType(val tripType: TripType) : TripAction

    data class SetPassengers(val count: Int) : TripAction

    data class SetDates(val departure: LocalDate, val returnDate: LocalDate?) : TripAction

    data class Restore(val draft: TripDraft, val source: SelectSource) : TripAction

    data class SetUp(val from: String, val to: String, val departure: LocalDate, val returnDate: LocalDate, val source: SelectSource) : TripAction

    data class StartOver(val reason: String) : TripAction
}
