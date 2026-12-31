package com.uaybalam.worldhop.core.keys

import com.uaybalam.worldhop.core.config.ApiKeyConfig

enum class KeyRefusal(val code: String) {
    EMPTY("empty"),
    BAD_CHARS("bad_chars"),
    TOO_SHORT("too_short"),
    TOO_LONG("too_long"),
}

enum class KeyWarning(val code: String) {
    NO_ANTHROPIC_PREFIX("no_anthropic_prefix"),
}

object ApiKeyText {
    sealed interface Normalized {
        data class Ok(val key: String, val warnings: Set<KeyWarning>) : Normalized {
            override fun toString(): String = "Ok(warnings=$warnings)"
        }

        data class Refused(val reason: KeyRefusal) : Normalized
    }

    fun normalize(kind: ApiKind, raw: String): Normalized {
        var key = raw.trim(::isBlank)
        for ((open, close) in QUOTES) {
            if (key.length >= 2 && key.first() == open && key.last() == close) {
                key = key.substring(1, key.length - 1).trim(::isBlank)
                break
            }
        }
        return when {
            key.isEmpty() -> Normalized.Refused(KeyRefusal.EMPTY)
            key.any { it.code !in PRINTABLE } -> Normalized.Refused(KeyRefusal.BAD_CHARS)
            key.length < ApiKeyConfig.MIN_LENGTH -> Normalized.Refused(KeyRefusal.TOO_SHORT)
            key.length > ApiKeyConfig.MAX_LENGTH -> Normalized.Refused(KeyRefusal.TOO_LONG)
            else -> Normalized.Ok(key, warnings(kind, key))
        }
    }

    fun shown(key: String): String = key.takeLast(ApiKeyConfig.SHOWN_CHARS)

    private fun warnings(kind: ApiKind, key: String): Set<KeyWarning> =
        if (kind == ApiKind.ANTHROPIC && !key.startsWith(ApiKeyConfig.ANTHROPIC_PREFIX)) setOf(KeyWarning.NO_ANTHROPIC_PREFIX) else emptySet()

    private fun isBlank(char: Char): Boolean = char.isWhitespace() || Character.isSpaceChar(char)

    private val QUOTES = listOf('"' to '"', '\'' to '\'', '`' to '`')
    private val PRINTABLE = 0x21..0x7E
}
