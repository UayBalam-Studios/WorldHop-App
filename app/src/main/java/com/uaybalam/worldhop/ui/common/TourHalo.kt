package com.uaybalam.worldhop.ui.common

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.ui.theme.GlobeHopColors

fun Modifier.tourHalo(on: Boolean, corner: Dp): Modifier =
    if (!on) {
        this
    } else {
        drawBehind {
            val spread = UiConfig.TOUR_HALO.toPx()
            drawRoundRect(
                color = GlobeHopColors.tourHalo,
                topLeft = Offset(-spread, -spread),
                size = Size(size.width + 2 * spread, size.height + 2 * spread),
                cornerRadius = CornerRadius(corner.toPx() + spread),
            )
        }
    }
