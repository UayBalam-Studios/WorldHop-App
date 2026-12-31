package com.uaybalam.worldhop.ui.common

import androidx.annotation.StringRes
import com.uaybalam.worldhop.R
import com.uaybalam.worldhop.core.fares.PriceLevel

@StringRes
fun PriceLevel.nameRes(): Int =
    when (this) {
        PriceLevel.LOW -> R.string.fare_level_low
        PriceLevel.TYPICAL -> R.string.fare_level_typical
        PriceLevel.HIGH -> R.string.fare_level_high
    }
