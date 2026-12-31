package com.uaybalam.worldhop.ui.common

import androidx.annotation.StringRes
import com.uaybalam.worldhop.R
import com.uaybalam.worldhop.core.links.FlightProvider

@StringRes
fun FlightProvider.nameRes(): Int =
    when (this) {
        FlightProvider.GOOGLE_FLIGHTS -> R.string.provider_google
        FlightProvider.KAYAK -> R.string.provider_kayak
        FlightProvider.SKYSCANNER -> R.string.provider_skyscanner
    }
