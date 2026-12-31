package com.uaybalam.worldhop.core.itinerary

import com.uaybalam.worldhop.core.config.ItineraryConfig

enum class PlanFailure(val code: String) {
    HTTP_401("http_401"),

    HTTP_429("http_429"),

    OVERLOADED("overloaded"),
    HTTP("http"),
    TIMEOUT("timeout"),
    OFFLINE("offline"),

    PROMPT("prompt"),

    DECLINED("declined"),

    TOO_LONG("too_long"),

    PARSE("parse"),

    NO_GUIDE("no_guide"),
    ;

    companion object {
        fun of(code: String): PlanFailure? = entries.firstOrNull { it.code == code }
    }
}

enum class PlanStage(val code: String) {
    PROMPT("prompt"),
    CLAUDE("claude"),
    PARSE("parse"),

    GUIDE("guide"),
}

object PlanFailures {
    fun claude(status: Int?, errorType: String?): PlanFailure =
        when (errorType) {
            AUTHENTICATION_ERROR, PERMISSION_ERROR -> PlanFailure.HTTP_401
            RATE_LIMIT_ERROR -> PlanFailure.HTTP_429
            OVERLOADED_ERROR, API_ERROR -> PlanFailure.OVERLOADED
            else -> byStatus(status)
        }

    fun ofStream(result: StreamResult): PlanFailure? =
        when {
            result.errorType != null -> claude(null, result.errorType)
            result.stopReason == END_TURN -> null
            result.stopReason == REFUSAL -> PlanFailure.DECLINED
            result.stopReason == MAX_TOKENS || result.stopReason == CONTEXT_EXCEEDED -> PlanFailure.TOO_LONG
            result.stopReason == null && !result.complete -> PlanFailure.OFFLINE
            else -> PlanFailure.PARSE
        }

    fun detail(result: StreamResult): String =
        result.errorType
            ?: result.stopCategory?.takeIf { result.stopReason == REFUSAL }
            ?: result.stopReason
            ?: EOF

    private fun byStatus(status: Int?): PlanFailure =
        when {
            status == UNAUTHORIZED || status == FORBIDDEN -> PlanFailure.HTTP_401
            status == TOO_MANY_REQUESTS -> PlanFailure.HTTP_429
            status != null && status >= SERVER_ERROR -> PlanFailure.OVERLOADED
            else -> PlanFailure.HTTP
        }

    private const val UNAUTHORIZED = 401
    private const val FORBIDDEN = 403
    private const val TOO_MANY_REQUESTS = 429
    private const val SERVER_ERROR = 500

    private const val AUTHENTICATION_ERROR = "authentication_error"
    private const val PERMISSION_ERROR = "permission_error"
    private const val RATE_LIMIT_ERROR = "rate_limit_error"
    private const val OVERLOADED_ERROR = "overloaded_error"
    private const val API_ERROR = "api_error"

    private const val END_TURN = "end_turn"
    private const val REFUSAL = "refusal"
    private const val MAX_TOKENS = "max_tokens"
    private const val CONTEXT_EXCEEDED = "model_context_window_exceeded"
    private const val EOF = "eof"
}

object PlanRetry {
    fun shouldRetry(failure: PlanFailure, attempt: Int, textSeen: Boolean): Boolean =
        failure == PlanFailure.OVERLOADED && !textSeen && attempt < ItineraryConfig.MAX_RETRIES
}
