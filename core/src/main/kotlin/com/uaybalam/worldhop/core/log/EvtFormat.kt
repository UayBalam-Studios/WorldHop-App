package com.uaybalam.worldhop.core.log

import java.util.Locale

@JvmInline
value class LatLonValue(val degrees: Double)

object EvtFormat {
    fun format(name: String, vararg kv: Pair<String, Any?>): String {
        val line = StringBuilder("EVT ").append(name)
        for ((key, value) in kv) {
            line.append(' ').append(key).append('=').append(render(value))
        }
        return line.toString()
    }

    private fun render(value: Any?): String = when (value) {
        null -> "-"
        is LatLonValue -> decimals("%.3f", value.degrees)
        is Float, is Double -> decimals("%.2f", value)
        is Enum<*> -> value.name
        else -> quoteIfNeeded(value.toString())
    }

    private fun decimals(format: String, value: Any): String {
        val text = String.format(Locale.US, format, value)
        return if (text.startsWith('-') && text.all { it == '-' || it == '0' || it == '.' }) text.substring(1) else text
    }

    private fun quoteIfNeeded(text: String): String =
        if (text.isEmpty() || text.any { it.isWhitespace() || it == '"' }) {
            "\"" + text.replace("\"", "\\\"") + "\""
        } else {
            text
        }
}
