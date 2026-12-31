package com.uaybalam.worldhop.ui.windows.search

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.ui.foundation.geometry.DpOffset3D
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.window.Augment
import com.pico.spatial.ui.foundation.window.AugmentContentAlignment
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.core.globe.TourLayout
import com.uaybalam.worldhop.core.trip.TripAction
import com.uaybalam.worldhop.domain.DatesSession
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.platform.AppContainer
import com.uaybalam.worldhop.platform.DatesSpot
import com.uaybalam.worldhop.platform.LocalAppContainer
import com.uaybalam.worldhop.platform.RightSpot
import com.uaybalam.worldhop.ui.common.probeContainerSize
import com.uaybalam.worldhop.ui.volumes.globe.anchorIn

@Composable
fun DatesOverWindow(spot: RightSpot) {
    val app = LocalAppContainer.current
    val open by app.dates.open.collectAsStateWithLifecycle()
    if (!open || datesSpot(app) != spot) return
    val left = spot == RightSpot.TRIPS
    Augment(
        anchor = NormalizedPoint3D(if (left) 0f else HALF, HALF, if (spot == RightSpot.PREVIEW) 1f else 0f),
        alignment = if (left) AugmentContentAlignment.CenterLeft else AugmentContentAlignment.Center,
        offset = DpOffset3D(if (left) UiConfig.DATES_PANEL_INSET else 0.dp, 0.dp, UiConfig.DATES_PANEL_LIFT),
        cornerRadius = UiConfig.DATES_PANEL_CORNER,
        enableMaterialBackground = false,
        focusable = false,
    ) {
        Dates(app, at = spot.code)
    }
}

@Composable
fun DatesBesideGlobe(level: Int, volumeM: Double) {
    val app = LocalAppContainer.current
    val open by app.dates.open.collectAsStateWithLifecycle()
    if (!open || datesSpot(app) != null) return
    val converter = LocalPhysicalLengthConverter.current
    fun meters(dp: Dp): Double = converter.dpToLength(scaled(dp), LengthUnit.Meters).toDouble()
    val layout = remember { TourLayout() }
    Augment(
        anchor = layout.beside(level, meters(UiConfig.DATES_PANEL_WIDTH)).point.anchorIn(volumeM),
        alignment = AugmentContentAlignment.CenterLeft,
        offset = DpOffset3D(0.dp, 0.dp, 0.dp),
        cornerRadius = scaled(UiConfig.DATES_PANEL_CORNER),
        enableMaterialBackground = false,
        focusable = false,
    ) {
        DockScaled { Dates(app, at = AT_GLOBE) }
    }
}

@Composable
private fun datesSpot(app: AppContainer): RightSpot? {
    val fares by app.containers.faresOpen.collectAsStateWithLifecycle()
    val trips by app.containers.tripsOpen.collectAsStateWithLifecycle()
    val shelf by app.containers.shelfOpen.collectAsStateWithLifecycle()
    val preview by app.containers.previewOpen.collectAsStateWithLifecycle()
    val picks by app.containers.picksOpen.collectAsStateWithLifecycle()
    return DatesSpot.over(
        buildSet {
            if (fares) add(RightSpot.FARES)
            if (trips) add(RightSpot.TRIPS)
            if (shelf) add(RightSpot.SHELF)
            if (preview) add(RightSpot.PREVIEW)
            if (picks) add(RightSpot.PICKS)
        },
    )
}

@Composable
private fun Dates(app: AppContainer, at: String) {
    val trip by app.tripRepository.state.collectAsStateWithLifecycle()
    LaunchedEffect(at) { GhLog.evt("dates_shown", "at" to at) }
    Box(modifier = Modifier.probeContainerSize(PROBE)) {
        DatesPanel(
            trip = trip,
            today = app.clock.today(),
            commands = app.dates.commands,
            onTripType = { app.tripRepository.dispatch(TripAction.SetTripType(it)) },
            onPassengers = { app.tripRepository.dispatch(TripAction.SetPassengers(it)) },
            onCancel = { app.dates.close(DatesSession.REASON_CANCEL) },
            onConfirm = app.dates::confirm,
        )
    }
}

private const val HALF = 0.5f
private const val AT_GLOBE = "globe"
private const val PROBE = "dates"
