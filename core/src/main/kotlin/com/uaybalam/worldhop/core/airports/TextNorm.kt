package com.uaybalam.worldhop.core.airports

import java.text.Normalizer
import java.util.Locale

object TextNorm {
    private val DROPPED = Regex("[\\p{M}\\u02B0-\\u02FF]+")
    private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")

    private val FOLDS =
        mapOf(
            'ø' to "o",
            'ł' to "l",
            'ı' to "i",
            'æ' to "ae",
            'œ' to "oe",
            'đ' to "d",
            'ð' to "d",
            'þ' to "th",
            'ß' to "ss",
            'ħ' to "h",
        )

    fun normalize(raw: String): String {
        val bare = DROPPED.replace(Normalizer.normalize(raw, Normalizer.Form.NFKD), "").lowercase(Locale.ROOT)
        val folded = if (bare.any { it in FOLDS }) buildString { bare.forEach { c -> append(FOLDS[c] ?: c) } } else bare
        return NON_WORD.replace(folded, " ").trim()
    }

    fun compact(raw: String): String = normalize(raw).replace(" ", "")
}
