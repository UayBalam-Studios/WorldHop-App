package com.uaybalam.worldhop.core.keys

import com.uaybalam.worldhop.core.config.ApiKeyConfig
import java.util.Base64

object KeyBlob {
    fun encode(iv: ByteArray, ciphertext: ByteArray): String =
        listOf(ApiKeyConfig.BLOB_VERSION, ENCODER.encodeToString(iv), ENCODER.encodeToString(ciphertext)).joinToString(SEPARATOR)

    fun decode(text: String): Pair<ByteArray, ByteArray>? {
        val parts = text.split(SEPARATOR)
        if (parts.size != PARTS || parts[0] != ApiKeyConfig.BLOB_VERSION) return null
        val iv = runCatching { DECODER.decode(parts[1]) }.getOrNull() ?: return null
        val ciphertext = runCatching { DECODER.decode(parts[2]) }.getOrNull() ?: return null
        return if (iv.isEmpty() || ciphertext.isEmpty()) null else iv to ciphertext
    }

    private const val SEPARATOR = ":"
    private const val PARTS = 3
    private val ENCODER = Base64.getEncoder()
    private val DECODER = Base64.getDecoder()
}
