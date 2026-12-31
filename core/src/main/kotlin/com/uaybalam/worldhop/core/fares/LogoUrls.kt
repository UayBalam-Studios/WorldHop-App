package com.uaybalam.worldhop.core.fares

import com.uaybalam.worldhop.core.config.FareConfig

object LogoUrls {
    private val NAME = Regex("[A-Za-z0-9_-]{1,64}\\.png")

    fun fileName(url: String): String? =
        url.takeIf { it.startsWith(FareConfig.LOGO_URL_PREFIX) }
            ?.removePrefix(FareConfig.LOGO_URL_PREFIX)
            ?.replace('/', '_')
            ?.takeIf { NAME.matches(it) }

    fun code(url: String): String = url.substringAfterLast('/').substringBefore('.')
}
