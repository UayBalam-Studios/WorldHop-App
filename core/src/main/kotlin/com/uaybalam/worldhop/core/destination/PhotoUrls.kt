package com.uaybalam.worldhop.core.destination

import com.uaybalam.worldhop.core.config.DestinationConfig
import java.net.URI
import java.security.MessageDigest

object PhotoUrls {
    fun allowed(url: String?): Boolean {
        val uri = url?.let { runCatching { URI(it) }.getOrNull() } ?: return false
        return uri.scheme == HTTPS && uri.host in DestinationConfig.PHOTO_HOSTS
    }

    fun host(url: String): String = runCatching { URI(url).host }.getOrNull() ?: UNKNOWN

    fun fileName(url: String): String =
        MessageDigest.getInstance(SHA_1).digest(url.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    private const val HTTPS = "https"
    private const val SHA_1 = "SHA-1"
    private const val UNKNOWN = "-"
}
