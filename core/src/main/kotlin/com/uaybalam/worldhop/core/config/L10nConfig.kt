package com.uaybalam.worldhop.core.config

object L10nConfig {
    const val ZH_ENABLED = true

    const val HANS_SCRIPT = "Hans"
    const val HANT_SCRIPT = "Hant"

    val HANT_REGIONS = setOf("AU", "BN", "GB", "GF", "HK", "ID", "MO", "PA", "PF", "PH", "SR", "TH", "TW", "US", "VN")

    fun googleHl(language: String): String = if (language == ZH_LANGUAGE) ZH_GOOGLE_HL else language

    private const val ZH_LANGUAGE = "zh"
    private const val ZH_GOOGLE_HL = "zh-CN"

    val COUNTRY_NAMES_ZH = mapOf("TW" to "中国台湾", "HK" to "中国香港", "MO" to "中国澳门")

    const val RESTART_FLUSH_TIMEOUT_MS = 3_000L

    const val RESTART_CLOSE_WAIT_MS = 600L

    const val RESTART_DEATH_WAIT_MS = 3_000L
    const val RESTART_POLL_MS = 50L

    const val RESTART_HELPER_WAIT_MS = 2_000L
}
