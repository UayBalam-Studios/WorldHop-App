package com.uaybalam.worldhop.core.companion.quota

import com.uaybalam.worldhop.core.config.ChupiQuotaConfig
import java.net.URI
import java.security.MessageDigest
import java.util.Locale

object HeadsetId {
    fun of(androidId: String?): String? {
        val raw = androidId?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() && it != SHARED_ID } ?: return null
        val digest = MessageDigest.getInstance(SHA_256).digest((ChupiQuotaConfig.HEADSET_ID_SALT + raw).toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it.toInt() and BYTE) }
    }

    fun valid(id: String): Boolean = id.length == HEX_LENGTH && id.all { it in '0'..'9' || it in 'a'..'f' }

    private const val SHARED_ID = "9774d56d682e549c"
    private const val SHA_256 = "SHA-256"
    private const val BYTE = 0xff
    private const val HEX_LENGTH = 64
}

object GateUrl {
    fun parse(raw: String): String? {
        val text = raw.trim().trimEnd('/')
        if (text.isEmpty()) return null
        val uri = runCatching { URI(text) }.getOrNull() ?: return null
        if (!uri.scheme.equals(HTTPS, ignoreCase = true) || uri.host.isNullOrEmpty()) return null
        if (uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) return null
        return text
    }

    private const val HTTPS = "https"
}
