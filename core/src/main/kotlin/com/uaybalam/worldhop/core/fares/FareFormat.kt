package com.uaybalam.worldhop.core.fares

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

object FareFormat {
    private const val NO_BREAK_SPACE = ' '

    fun money(amount: Int, currency: String, locale: Locale): String {
        val format = NumberFormat.getCurrencyInstance(locale)
        runCatching { format.currency = Currency.getInstance(currency) }
        format.minimumFractionDigits = 0
        format.maximumFractionDigits = 0
        val text = format.format(amount)
        return if (text.contains(currency)) text else "$text$NO_BREAK_SPACE$currency"
    }
}
