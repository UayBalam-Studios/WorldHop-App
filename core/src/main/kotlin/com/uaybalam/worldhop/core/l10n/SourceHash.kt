package com.uaybalam.worldhop.core.l10n

import java.security.MessageDigest

object SourceHash {
    const val LENGTH = 8

    private val HEX = Regex("^[0-9a-f]{$LENGTH}$")

    fun of(text: String): String {
        val digest = MessageDigest.getInstance(ALGORITHM).digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it.toInt() and BYTE) }.take(LENGTH)
    }

    fun isHash(text: String): Boolean = HEX.matches(text)

    private const val ALGORITHM = "SHA-256"
    private const val BYTE = 0xFF
}
