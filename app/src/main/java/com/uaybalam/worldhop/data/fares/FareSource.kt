package com.uaybalam.worldhop.data.fares

import com.uaybalam.worldhop.core.fares.FareQuery
import com.uaybalam.worldhop.core.fares.FareResult

enum class FareFailure(val code: String) {
    UNAUTHORIZED("http_401"),
    RATE_LIMITED("http_429"),
    HTTP("http"),
    TIMEOUT("timeout"),
    OFFLINE("offline"),
    PARSE("parse"),
    API("api_error"),
}

sealed interface FareResponse {
    data class Ok(val result: FareResult) : FareResponse

    data class Failed(val failure: FareFailure, val detail: String? = null) : FareResponse
}

interface FareSource {
    fun fetch(query: FareQuery): FareResponse
}
