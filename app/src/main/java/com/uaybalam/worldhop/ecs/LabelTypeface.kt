package com.uaybalam.worldhop.ecs

import android.content.Context
import android.graphics.Typeface
import com.uaybalam.worldhop.R
import com.uaybalam.worldhop.core.l10n.UiLanguage

object LabelTypeface {
    fun of(context: Context, language: UiLanguage): Typeface = context.resources.getFont(if (language.cjk) R.font.inter_medium else R.font.inter_bold)
}
