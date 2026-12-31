package com.uaybalam.worldhop.platform

import android.app.LocaleManager
import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import com.uaybalam.worldhop.R
import com.uaybalam.worldhop.core.l10n.UiLanguage
import java.time.ZoneId
import java.util.Locale

data class AppLocale(val ui: UiLanguage, val region: String?) {
    val locale: Locale = Locale.Builder().setLanguageTag(ui.tag).apply { region?.let(::setRegion) }.build()

    val tag: String get() = locale.toLanguageTag()

    companion object {
        val DEFAULT = AppLocale(UiLanguage.EN, null)

        fun read(context: Context): AppLocale {
            val ui = UiLanguage.of(context.getString(R.string.ui_language)) ?: UiLanguage.EN
            return AppLocale(ui, systemRegion(context) ?: zoneRegion(ZoneId.systemDefault().id))
        }

        fun systemRegion(context: Context): String? =
            runCatching { context.getSystemService(LocaleManager::class.java)?.systemLocales?.get(0)?.country }
                .getOrNull()
                ?.takeIf(::isRegion)

        fun zoneRegion(zone: String): String? = runCatching { android.icu.util.TimeZone.getRegion(zone) }.getOrNull()?.takeIf(::isRegion)

        private fun isRegion(code: String?): Boolean = code != null && code.length == REGION_LENGTH && code.all { it in 'A'..'Z' }

        private const val REGION_LENGTH = 2
    }
}

val LocalAppLocale = staticCompositionLocalOf { AppLocale.DEFAULT }
