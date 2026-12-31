package com.uaybalam.worldhop.core.l10n

import com.uaybalam.worldhop.core.config.L10nConfig
import java.util.Locale

object CountryNames {
    private val ZH = Locale.forLanguageTag("zh-Hans")

    fun zh(code: String): String? {
        val upper = code.uppercase(Locale.ROOT)
        L10nConfig.COUNTRY_NAMES_ZH[upper]?.let { return it }
        if (upper.length != 2) return null
        return Locale.Builder().setRegion(upper).build().getDisplayCountry(ZH).takeIf { it.isNotBlank() && it != upper }
    }
}
