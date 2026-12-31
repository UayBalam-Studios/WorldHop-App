package com.uaybalam.worldhop.core.l10n

import com.uaybalam.worldhop.core.config.L10nConfig
import java.util.Locale

enum class UiLanguage(val tag: String, val code: String) {
    EN("en", "en"),
    ZH_HANS("zh-Hans", "zh"),
    ;

    val cjk: Boolean get() = this == ZH_HANS

    companion object {
        fun of(tag: String): UiLanguage? {
            val locale = Locale.forLanguageTag(tag)
            return when (locale.language) {
                EN.code -> EN
                ZH_HANS.code -> ZH_HANS.takeIf { script(locale) == L10nConfig.HANS_SCRIPT }
                else -> null
            }
        }

        fun resolve(tags: List<String>): UiLanguage = tags.firstNotNullOfOrNull(::of) ?: EN

        private fun script(locale: Locale): String =
            locale.script.ifEmpty {
                if (locale.country in L10nConfig.HANT_REGIONS) L10nConfig.HANT_SCRIPT else L10nConfig.HANS_SCRIPT
            }
    }
}

enum class LanguageChoice(val code: String, val language: UiLanguage?) {
    SYSTEM("system", null),
    EN("en", UiLanguage.EN),
    ZH_HANS("zh", UiLanguage.ZH_HANS),
    ;

    fun tags(region: String?): List<String> {
        val language = language ?: return emptyList()
        val country = region?.uppercase(Locale.ROOT)?.takeIf { it.length == REGION_LENGTH && it.all { c -> c in 'A'..'Z' } }
        return listOf(if (country == null) language.tag else language.tag + "-" + country)
    }

    companion object {
        fun of(tags: List<String>): LanguageChoice =
            when (tags.firstOrNull()?.let(UiLanguage::of)) {
                UiLanguage.EN -> EN
                UiLanguage.ZH_HANS -> ZH_HANS
                null -> SYSTEM
            }

        fun fromCode(code: String): LanguageChoice? = entries.firstOrNull { it.code == code }

        private const val REGION_LENGTH = 2
    }
}
