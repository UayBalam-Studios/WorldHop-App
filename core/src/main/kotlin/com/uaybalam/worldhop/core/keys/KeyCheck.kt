package com.uaybalam.worldhop.core.keys

import com.uaybalam.worldhop.core.destination.int
import com.uaybalam.worldhop.core.itinerary.ClaudeMessages
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

enum class KeyCheckResult(val code: String) {
    VALID("valid"),
    NO_SEARCHES_LEFT("no_searches"),
    REJECTED("rejected"),
    REFUSED_ACCESS("refused"),
    BUSY("busy"),
    OFFLINE("offline"),
    UNREADABLE("unreadable"),
    ;

    val saves: Boolean get() = this != REJECTED

    val retries: Boolean get() = this == BUSY || this == OFFLINE || this == UNREADABLE

    companion object {
        fun fromCode(code: String?): KeyCheckResult? = entries.firstOrNull { it.code == code }
    }
}

data class KeyCheckOutcome(val result: KeyCheckResult, val searchesLeft: Int? = null)

object SerpApiAccount {
    private val json = Json { ignoreUnknownKeys = true }

    fun classify(status: Int, body: String?): KeyCheckOutcome =
        when {
            status == OK -> account(body)
            status == UNAUTHORIZED -> KeyCheckOutcome(KeyCheckResult.REJECTED)
            status == FORBIDDEN -> KeyCheckOutcome(KeyCheckResult.REFUSED_ACCESS)
            status == TOO_MANY_REQUESTS || status in SERVER_ERRORS -> KeyCheckOutcome(KeyCheckResult.BUSY)
            else -> KeyCheckOutcome(KeyCheckResult.UNREADABLE)
        }

    private fun account(body: String?): KeyCheckOutcome {
        val root = body?.let { runCatching { json.parseToJsonElement(it) as? JsonObject }.getOrNull() }
        if (root == null || root.containsKey(ERROR)) return KeyCheckOutcome(KeyCheckResult.UNREADABLE)
        val left = root.int(TOTAL_SEARCHES_LEFT) ?: root.int(PLAN_SEARCHES_LEFT)
        return KeyCheckOutcome(if (left == 0) KeyCheckResult.NO_SEARCHES_LEFT else KeyCheckResult.VALID, left)
    }

    private const val ERROR = "error"
    private const val TOTAL_SEARCHES_LEFT = "total_searches_left"
    private const val PLAN_SEARCHES_LEFT = "plan_searches_left"
}

object AnthropicKeyCheck {
    fun classify(status: Int, errorType: String?): KeyCheckOutcome =
        KeyCheckOutcome(
            when {
                status == OK -> KeyCheckResult.VALID
                errorType == AUTHENTICATION_ERROR || status == UNAUTHORIZED -> KeyCheckResult.REJECTED
                errorType == PERMISSION_ERROR || status == FORBIDDEN -> KeyCheckResult.REFUSED_ACCESS
                (errorType != null && errorType in BUSY_TYPES) || status == TOO_MANY_REQUESTS || status == OVERLOADED || status in SERVER_ERRORS ->
                    KeyCheckResult.BUSY
                else -> KeyCheckResult.UNREADABLE
            },
        )

    fun errorType(body: String?): String? = body?.let(ClaudeMessages::errorType)

    private const val AUTHENTICATION_ERROR = "authentication_error"
    private const val PERMISSION_ERROR = "permission_error"
    private val BUSY_TYPES = setOf("rate_limit_error", "overloaded_error", "api_error")
    private const val OVERLOADED = 529
}

private const val OK = 200
private const val UNAUTHORIZED = 401
private const val FORBIDDEN = 403
private const val TOO_MANY_REQUESTS = 429
private val SERVER_ERRORS = 500..599
