package com.uaybalam.worldhop.core.companion.quota

import com.uaybalam.worldhop.core.config.ChupiQuotaConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull

data class QuotaAnswer(
    val open: Boolean,
    val limit: Int,
    val windowMs: Long,
    val used: Int,
    val left: Int,
    val serverNowMs: Long,
    val nextFreeAtMs: Long?,
    val paused: Boolean,
) {
    val waitMs: Long? get() = nextFreeAtMs?.let { it - serverNowMs }
}

object QuotaCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun decode(text: String): QuotaAnswer? {
        val o = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return null
        if (o.long("version") != ChupiQuotaConfig.CONTRACT_VERSION.toLong()) return null
        val open = o.bool("open") ?: return null
        val paused = o.bool("paused") ?: return null
        val limit = o.long("limit")?.takeIf { it in 1L..ChupiQuotaConfig.MAX_LIMIT.toLong() } ?: return null
        val windowMs = o.long("window_ms")?.takeIf { it in ChupiQuotaConfig.MIN_WINDOW_MS..ChupiQuotaConfig.MAX_WINDOW_MS } ?: return null
        val used = o.long("used")?.takeIf { it in 0L..Int.MAX_VALUE.toLong() } ?: return null
        val left = o.long("left") ?: return null
        if (left != maxOf(0L, limit - used)) return null
        val now = o.long("now")?.takeIf { it > 0 } ?: return null
        val next =
            when (val raw = o["next_free_at"]) {
                null, JsonNull -> null
                else -> (raw as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull ?: return null
            }
        if ((next == null) != (used == 0L)) return null
        if (next != null && (next <= now || next - now > windowMs)) return null
        return QuotaAnswer(open, limit.toInt(), windowMs, used.toInt(), left.toInt(), now, next, paused)
    }

    private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull

    private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull
}

enum class GateError(val code: String) {
    NOT_OPEN("not_open"),

    BAD_CONVERSATION("bad_conversation"),

    TOO_LARGE("too_large"),

    PROMPT("prompt"),

    CLAUDE("claude"),

    USED_UP("used_up"),

    PAUSED("paused"),

    BAD_HEADSET("bad_headset"),

    NOT_CONFIGURED("not_configured"),

    GATE("gate"),
    METHOD("method"),
    NOT_FOUND("not_found"),
    ;

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun of(body: String): GateError? {
            val o = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
            val code = (o["error"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
            return entries.firstOrNull { it.code == code }
        }

        fun claude(body: String): Pair<Int?, String?> {
            val o = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null to null
            val status = (o["status"] as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toIntOrNull()
            val type = (o["type"] as? JsonPrimitive)?.takeIf { it.isString }?.content
            return status to type
        }
    }
}
