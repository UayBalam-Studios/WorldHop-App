package com.uaybalam.worldhop.ui.common

import android.os.SystemClock
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.isSpecified
import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.log.GhLog
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

fun Modifier.fitWindowHeight(id: String, min: Dp, max: Dp, waitMs: Long, onHeight: (Dp) -> Unit): Modifier =
    composed {
        val density = LocalDensity.current
        val fit = remember { WindowFit() }
        var wanted by remember { mutableStateOf(Dp.Unspecified) }
        var late by remember { mutableStateOf(false) }
        LaunchedEffect(wanted) {
            late = false
            if (!wanted.isSpecified) return@LaunchedEffect
            delay(waitMs)
            late = true
            if (!fit.settled) GhLog.evt("window_fit_late", "id" to id, "want_dp" to wanted.rounded(), "window_dp" to density.dp(fit.windowNowPx))
        }
        onSizeChanged { size ->
            if (size.height <= 0) return@onSizeChanged
            if (fit.reportedPx > 0 && fit.reportedPx != size.height) {
                GhLog.evt("window_size", "id" to id, "h_dp" to density.dp(size.height), "ms" to SystemClock.uptimeMillis() - fit.askedAtMs)
            }
            fit.reportedPx = size.height
        }
            .layout { measurable, constraints ->
                val maxPx = max.roundToPx()
                val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = maxPx))
                val target = placeable.height.coerceIn(min.roundToPx(), maxPx)
                val window = if (constraints.hasBoundedHeight) constraints.maxHeight else target
                val settled = abs(target - window) <= UiConfig.FIT_TOLERANCE.roundToPx()
                fit.windowNowPx = window
                fit.settled = settled
                layout(placeable.width, window) { placeable.placeWithLayer(0, 0) { alpha = if (settled || late) 1f else 0f } }
            }
            .onSizeChanged { size ->
                val height = with(density) { size.height.toDp() }.coerceIn(min, max)
                if (wanted.isSpecified && abs((height - wanted).value) <= UiConfig.FIT_TOLERANCE.value) return@onSizeChanged
                GhLog.evt("window_fit", "id" to id, "want_dp" to height.rounded(), "window_dp" to density.dp(fit.windowNowPx))
                fit.askedAtMs = SystemClock.uptimeMillis()
                wanted = height
                onHeight(height)
            }
    }

private class WindowFit {
    var windowNowPx = 0
    var settled = true
    var reportedPx = 0
    var askedAtMs = 0L
}

private fun Dp.rounded(): Int = value.roundToInt()

private fun Density.dp(px: Int): Int = px.toDp().rounded()
