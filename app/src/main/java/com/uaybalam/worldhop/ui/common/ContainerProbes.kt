package com.uaybalam.worldhop.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.uaybalam.worldhop.log.GhLog
import kotlin.math.roundToInt

@Composable
fun ContainerLifecycle(
    container: String,
    onShown: () -> Unit = {},
    onGone: () -> Unit = {},
    onForeground: () -> Unit = {},
    onBackground: () -> Unit = {},
) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, container) {
        onShown()
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> {
                        GhLog.evt("lifecycle", "container" to container, "state" to "foreground")
                        onForeground()
                    }
                    Lifecycle.Event.ON_STOP -> {
                        GhLog.evt("lifecycle", "container" to container, "state" to "background")
                        onBackground()
                    }
                    else -> Unit
                }
            }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            onGone()
        }
    }
}

fun Modifier.probeContainerSize(id: String): Modifier =
    composed {
        val density = LocalDensity.current
        val converter = LocalPhysicalLengthConverter.current
        var logged by remember { mutableStateOf(false) }
        onSizeChanged { size ->
            if (logged || size.width <= 0 || size.height <= 0) return@onSizeChanged
            logged = true
            val width = with(density) { size.width.toDp() }
            val height = with(density) { size.height.toDp() }
            GhLog.evt(
                "probe_container",
                "id" to id,
                "size" to "${width.value.roundToInt()}x${height.value.roundToInt()}",
                "unit" to "dp",
                "w_m" to converter.dpToLength(width, LengthUnit.Meters),
                "h_m" to converter.dpToLength(height, LengthUnit.Meters),
            )
        }
    }

fun Modifier.logVolumeResizes(): Modifier =
    composed {
        val density = LocalDensity.current
        val converter = LocalPhysicalLengthConverter.current
        var first by remember { mutableStateOf(true) }
        onSizeChanged { size ->
            if (size.width <= 0 || size.height <= 0) return@onSizeChanged
            if (first) {
                first = false
                return@onSizeChanged
            }
            GhLog.evt(
                "globe_volume_size",
                "w_m" to converter.dpToLength(with(density) { size.width.toDp() }, LengthUnit.Meters),
                "h_m" to converter.dpToLength(with(density) { size.height.toDp() }, LengthUnit.Meters),
            )
        }
    }
