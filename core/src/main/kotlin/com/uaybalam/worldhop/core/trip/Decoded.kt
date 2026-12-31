package com.uaybalam.worldhop.core.trip

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.time.DateTimeException

sealed interface Decoded<out T> {
    data class Ok<T>(val value: T) : Decoded<T>

    data class Corrupt(val reason: String) : Decoded<Nothing>
}

internal object StoreJson {
    const val VERSION = 1

    val format = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun <R, T> decode(text: String, serializer: KSerializer<R>, convert: (R) -> T): Decoded<T> =
        try {
            Decoded.Ok(convert(format.decodeFromString(serializer, text)))
        } catch (e: IllegalArgumentException) {
            Decoded.Corrupt(REASON_JSON)
        } catch (e: DateTimeException) {
            Decoded.Corrupt(REASON_DATE)
        }

    private const val REASON_JSON = "json"
    private const val REASON_DATE = "date"
}
