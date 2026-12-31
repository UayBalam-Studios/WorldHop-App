package com.uaybalam.worldhop.ui.volumes.globe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.ui.design.HorizontalDivider
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.geometry.DpOffset3D
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.window.Augment
import com.pico.spatial.ui.foundation.window.AugmentContentAlignment
import com.uaybalam.worldhop.R
import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.core.companion.ChupiButton
import com.uaybalam.worldhop.core.config.LevelSpecs
import com.uaybalam.worldhop.platform.LocalAppContainer
import com.uaybalam.worldhop.ui.common.CountBadge
import com.uaybalam.worldhop.ui.common.ToolIcon
import com.uaybalam.worldhop.ui.common.ToolToggle
import com.uaybalam.worldhop.ui.common.probeContainerSize
import com.uaybalam.worldhop.ui.common.tourHalo
import com.uaybalam.worldhop.ui.theme.darkPanel
import com.uaybalam.worldhop.ui.windows.search.DockScaled
import com.uaybalam.worldhop.ui.windows.search.SearchViewModel
import com.uaybalam.worldhop.ui.windows.search.scaled

@Composable
fun GlobeControls(
    globe: GlobeViewModel,
    search: SearchViewModel,
    level: Int,
    transitioning: Boolean,
    anchor: NormalizedPoint3D,
    alpha: Float = 1f,
) {
    val context = LocalContext.current
    val app = LocalAppContainer.current
    val shelf by app.landmarks.shelf.collectAsStateWithLifecycle()
    val landmarksShowing by app.containers.landmarksWanted.collectAsStateWithLifecycle()
    val tripsOpen by app.containers.tripsOpen.collectAsStateWithLifecycle()
    val settingsOpen by app.containers.settingsOpen.collectAsStateWithLifecycle()
    val chupiChat by app.chupiChat.ui.collectAsStateWithLifecycle()
    val datesOpen by search.datesOpen.collectAsStateWithLifecycle()
    val savedTrips by search.savedTrips.collectAsStateWithLifecycle()
    val savedTripsLoaded by search.savedTripsLoaded.collectAsStateWithLifecycle()
    val idle = !datesOpen
    val presence by app.companion.presence.collectAsStateWithLifecycle()
    val walkthrough by app.tour.running.collectAsStateWithLifecycle()
    val talk = ChupiButton.of(presence.presence, walkthrough, panelOpen = datesOpen)
    val density = LocalDensity.current
    var talkY by remember { mutableStateOf<Dp?>(null) }
    Augment(
        anchor = anchor,
        alignment = AugmentContentAlignment.CenterRight,
        offset = DpOffset3D(0.dp, 0.dp, 0.dp),
        cornerRadius = scaled(UiConfig.COLUMN_CORNER),
        enableMaterialBackground = false,
        focusable = false,
    ) {
        DockScaled {
            Column(
                modifier =
                    Modifier.alpha(if (walkthrough && talk.usable) 1f else alpha)
                        .width(UiConfig.COLUMN_WIDTH)
                        .darkPanel(UiConfig.COLUMN_CORNER)
                        .probeContainerSize(COLUMN_PROBE)
                        .padding(UiConfig.COLUMN_PADDING),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(UiConfig.COLUMN_GAP),
            ) {
                ToolIcon(
                    icon = R.drawable.ic_gh_plus,
                    label = R.string.zoom_in,
                    enabled = idle && !transitioning && level < LevelSpecs.MAX_LEVEL,
                    onClick = globe::onZoomIn,
                )
                Text(
                    text = stringResource(levelNames[level]),
                    textAlign = TextAlign.Center,
                    style = PicoTheme.typography.bodySmall,
                    color = PicoTheme.colorScheme.labelSecondary,
                    maxLines = 1,
                )
                ToolIcon(
                    icon = R.drawable.ic_gh_minus,
                    label = R.string.zoom_out,
                    enabled = idle && !transitioning && level > 0,
                    onClick = globe::onZoomOut,
                )
                ToolIcon(icon = R.drawable.ic_gh_reset, label = R.string.reset_view, enabled = idle, onClick = globe::onReset)
                HorizontalDivider(modifier = Modifier.width(UiConfig.COLUMN_DIVIDER_WIDTH))
                Box(
                    modifier =
                        Modifier.onGloballyPositioned { button ->
                                val of = button.parentLayoutCoordinates ?: return@onGloballyPositioned
                                val middle = button.positionInParent().y + button.size.height / 2f
                                talkY = with(density) { (middle - of.size.height / 2f).toDp() }
                            }
                            .tourHalo(on = talk.tip, corner = UiConfig.MIN_TARGET / 2),
                ) {
                    ToolToggle(
                        icon = R.drawable.ic_gh_chupi,
                        label = R.string.chupi_button,
                        checked = chupiChat.open && !talk.tip,
                        enabled = talk.usable,
                        onClick = search::onChupi,
                    )
                }
                ToolToggle(
                    icon = R.drawable.ic_gh_landmark,
                    label = R.string.landmarks_button,
                    checked = landmarksShowing,
                    enabled = idle && !shelf?.cities.isNullOrEmpty(),
                ) {
                    search.onLandmarks(context)
                }
                Box {
                    ToolToggle(
                        icon = R.drawable.ic_gh_bookmark,
                        label = R.string.trips,
                        checked = tripsOpen,
                        enabled = idle && savedTripsLoaded,
                        description = stringResource(R.string.trips_cd, savedTrips.size),
                    ) {
                        search.onTrips(context)
                    }
                    if (savedTrips.isNotEmpty()) {
                        CountBadge(
                            count = savedTrips.size,
                            modifier = Modifier.align(Alignment.TopEnd).offset(UiConfig.COLUMN_BADGE_INSET, -UiConfig.COLUMN_BADGE_INSET),
                        )
                    }
                }
                ToolToggle(icon = R.drawable.ic_gh_settings, label = R.string.settings, checked = settingsOpen, enabled = idle) {
                    search.onSettings(context)
                }
            }
        }
    }
    talkY?.takeIf { talk.tip }?.let { y -> ChupiTipAugment(level = level, anchor = anchor, buttonY = y, onShown = search::onChupiTip) }
}

private val levelNames = listOf(R.string.level_0, R.string.level_1, R.string.level_2, R.string.level_3)

private const val COLUMN_PROBE = "column"
