package com.uaybalam.worldhop.core.keys

enum class ApiKind(val code: String) {
    SERPAPI("serpapi"),
    ANTHROPIC("anthropic"),
    ;

    companion object {
        fun fromCode(code: String): ApiKind? = entries.firstOrNull { it.code == code }
    }
}
