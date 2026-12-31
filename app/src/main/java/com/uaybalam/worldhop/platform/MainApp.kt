package com.uaybalam.worldhop.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.Placement
import com.pico.spatial.ui.foundation.dsl.PlacementContext
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.Stage
import com.pico.spatial.ui.foundation.dsl.VolumeAlignment
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.pico.spatial.ui.foundation.dsl.WorldScale
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.pico.spatial.ui.platform.resize.ContainerResizeType
import com.pico.spatial.ui.platform.resize.VolumeBasePanelType
import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.core.companion.CompanionPlan
import com.uaybalam.worldhop.core.config.CompanionConfig
import com.uaybalam.worldhop.core.config.GlobeConfig
import com.uaybalam.worldhop.core.config.PreviewConfig
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.ui.stage.RoomStage
import com.uaybalam.worldhop.ui.theme.GlobeHopTheme
import com.uaybalam.worldhop.ui.volumes.globe.GlobeRoot
import com.uaybalam.worldhop.ui.volumes.perch.PerchVolume
import com.uaybalam.worldhop.ui.volumes.preview.PreviewVolume
import com.uaybalam.worldhop.ui.windows.fares.FaresWindow
import com.uaybalam.worldhop.ui.windows.settings.SettingsWindow
import com.uaybalam.worldhop.ui.windows.picks.PicksWindow
import com.uaybalam.worldhop.ui.windows.shelf.ShelfWindow
import com.uaybalam.worldhop.ui.windows.trips.TripsWindow

fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        val container = (context.applicationContext as GlobeHopApp).container

        DefaultWindowContainer {
            AppRoot(container) {
                val volumeM by container.globeVolumeM.collectAsStateWithLifecycle()
                val wanted = LocalPhysicalLengthConverter.current.lengthToDp(volumeM, LengthUnit.Meters)
                val side = minOf(wanted, GlobeConfig.MAX_VOLUME_DP.dp)
                LaunchedEffect(wanted) {
                    if (wanted > side) GhLog.evt("globe_volume_clamped", "dp" to wanted.value, "max_dp" to GlobeConfig.MAX_VOLUME_DP)
                }
                GlobeRoot(
                    modifier =
                        Modifier.windowConstraints(
                            minWidth = side,
                            maxWidth = side,
                            minHeight = side,
                            maxHeight = side,
                            minDepth = side,
                            maxDepth = side,
                        )
                )
            }
        }

        WindowContainer(
            id = ContainerIds.SETTINGS,
            form = Form.Planar,
            defaultSize = WindowContainerSize(width = UiConfig.SETTINGS_WIDTH, height = UiConfig.SETTINGS_HEIGHT),
            resizeType = ContainerResizeType.ContentSize,
            placement = { settingsSpot(container.debugHooks.settingsSpot, container.debugHooks.perchSpot) },
            enableMaterialBackground = false,
        ) {
            AppRoot(container) {
                SettingsWindow(
                    modifier =
                        Modifier.windowConstraints(
                            minWidth = UiConfig.SETTINGS_WIDTH,
                            maxWidth = UiConfig.SETTINGS_WIDTH,
                            minHeight = UiConfig.SETTINGS_HEIGHT,
                            maxHeight = UiConfig.SETTINGS_HEIGHT,
                        )
                )
            }
        }

        WindowContainer(
            id = ContainerIds.FARES,
            form = Form.Planar,
            defaultSize = WindowContainerSize(width = UiConfig.FARES_WIDTH, height = UiConfig.FARES_HEIGHT),
            resizeType = ContainerResizeType.ContentSize,
            placement = { beside(container.debugHooks.faresSpot) },
            enableMaterialBackground = false,
        ) {
            AppRoot(container) {
                FaresWindow(
                    modifier =
                        Modifier.windowConstraints(
                            minWidth = UiConfig.FARES_WIDTH,
                            maxWidth = UiConfig.FARES_WIDTH,
                            minHeight = UiConfig.FARES_HEIGHT,
                            maxHeight = UiConfig.FARES_HEIGHT,
                        )
                )
            }
        }

        WindowContainer(
            id = ContainerIds.TRIPS,
            form = Form.Planar,
            defaultSize = WindowContainerSize(width = UiConfig.TRIPS_WIDTH, height = UiConfig.TRIPS_HEIGHT),
            resizeType = ContainerResizeType.ContentSize,
            placement = { beside(container.debugHooks.tripsSpot) },
            enableMaterialBackground = false,
        ) {
            AppRoot(container) {
                TripsWindow(
                    modifier =
                        Modifier.windowConstraints(
                            minWidth = UiConfig.TRIPS_WIDTH,
                            maxWidth = UiConfig.TRIPS_WIDTH,
                            minHeight = UiConfig.TRIPS_HEIGHT,
                            maxHeight = UiConfig.TRIPS_HEIGHT,
                        )
                )
            }
        }

        WindowContainer(
            id = ContainerIds.SHELF,
            form = Form.Planar,
            defaultSize = WindowContainerSize(width = UiConfig.SHELF_WIDTH, height = UiConfig.SHELF_HEIGHT),
            resizeType = ContainerResizeType.ContentSize,
            placement = { beside(container.debugHooks.shelfSpot) },
            enableMaterialBackground = false,
        ) {
            AppRoot(container) {
                ShelfWindow(
                    modifier =
                        Modifier.windowConstraints(
                            minWidth = UiConfig.SHELF_WIDTH,
                            maxWidth = UiConfig.SHELF_WIDTH,
                            minHeight = UiConfig.SHELF_HEIGHT,
                            maxHeight = UiConfig.SHELF_HEIGHT,
                        )
                )
            }
        }

        WindowContainer(
            id = ContainerIds.PICKS,
            form = Form.Planar,
            defaultSize = WindowContainerSize(width = UiConfig.PICKS_WIDTH, height = UiConfig.PICKS_HEIGHT),
            resizeType = ContainerResizeType.ContentSize,
            placement = { beside(container.debugHooks.picksSpot) },
            enableMaterialBackground = false,
        ) {
            AppRoot(container) {
                var height by remember { mutableStateOf(UiConfig.PICKS_HEIGHT) }
                PicksWindow(
                    onHeight = { height = it },
                    modifier =
                        Modifier.windowConstraints(
                            minWidth = UiConfig.PICKS_WIDTH,
                            maxWidth = UiConfig.PICKS_WIDTH,
                            minHeight = height,
                            maxHeight = height,
                        ),
                )
            }
        }

        WindowContainer(
            id = ContainerIds.PREVIEW,
            form = Form.Volumetric,
            defaultSize = WindowContainerSize(PreviewConfig.VOLUME_W_M, PreviewConfig.VOLUME_H_M, PreviewConfig.VOLUME_D_M, LengthUnit.Meters),
            resizeType = ContainerResizeType.ContentSize,
            enableMaterialBackground = false,
            volumeAlignment = VolumeAlignment.Gravity,
            defaultVolumeBasePanelType = VolumeBasePanelType.Default,
            placement = { beside(container.debugHooks.previewSpot) },
            worldScale = WorldScale.Fixed,
        ) {
            AppRoot(container) {
                val converter = LocalPhysicalLengthConverter.current
                val width = converter.lengthToDp(PreviewConfig.VOLUME_W_M, LengthUnit.Meters)
                val height = converter.lengthToDp(PreviewConfig.VOLUME_H_M, LengthUnit.Meters)
                val depth = converter.lengthToDp(PreviewConfig.VOLUME_D_M, LengthUnit.Meters)
                PreviewVolume(
                    modifier =
                        Modifier.windowConstraints(
                            minWidth = width,
                            maxWidth = width,
                            minHeight = height,
                            maxHeight = height,
                            minDepth = depth,
                            maxDepth = depth,
                        )
                )
            }
        }

        WindowContainer(
            id = ContainerIds.PERCH,
            form = Form.Volumetric,
            defaultSize =
                WindowContainerSize(CompanionConfig.PERCH_VOLUME_W_M, CompanionConfig.PERCH_VOLUME_H_M, CompanionConfig.PERCH_VOLUME_D_M, LengthUnit.Meters),
            resizeType = ContainerResizeType.ContentSize,
            enableMaterialBackground = false,
            volumeAlignment = VolumeAlignment.Gravity,
            defaultVolumeBasePanelType = VolumeBasePanelType.Default,
            placement = { perchSpot(container.debugHooks.perchSpot, container.globeVolumeM.value.toDouble()) },
            worldScale = WorldScale.Fixed,
        ) {
            AppRoot(container) {
                val converter = LocalPhysicalLengthConverter.current
                val width = converter.lengthToDp(CompanionConfig.PERCH_VOLUME_W_M, LengthUnit.Meters)
                val height = converter.lengthToDp(CompanionConfig.PERCH_VOLUME_H_M, LengthUnit.Meters)
                val depth = converter.lengthToDp(CompanionConfig.PERCH_VOLUME_D_M, LengthUnit.Meters)
                PerchVolume(
                    modifier =
                        Modifier.windowConstraints(
                            minWidth = width,
                            maxWidth = width,
                            minHeight = height,
                            maxHeight = height,
                            minDepth = depth,
                            maxDepth = depth,
                        )
                )
            }
        }

        Stage(id = ContainerIds.ROOM) {
            AppRoot(container) { RoomStage() }
        }

        container.debugHooks.declareContainers(this)
    }

private fun PlacementContext.beside(spot: WindowSpot): Placement {
    val globe = containers.firstOrNull { it.id == ContainerIds.GLOBE } ?: return Placement.none()
    return when (spot) {
        WindowSpot.LEFT -> Placement.left(globe)
        WindowSpot.RIGHT -> Placement.right(globe)
        WindowSpot.ABOVE -> Placement.top(globe)
        WindowSpot.BELOW -> Placement.bottom(globe)
        WindowSpot.DEFAULT -> Placement.none()
    }
}

private fun PlacementContext.perchSpot(spot: WindowSpot, volumeM: Double): Placement {
    val globe = containers.firstOrNull { it.id == ContainerIds.GLOBE }
    if (globe == null || (spot != WindowSpot.LEFT && spot != WindowSpot.RIGHT)) return beside(spot)
    val gapM = CompanionPlan().perchGapM(volumeM)
    val gap = (gapM / GlobeConfig.EMULATOR_M_PER_DP).dp
    val left = spot == WindowSpot.LEFT
    GhLog.evt("perch_window_spot", "side" to if (left) "left" else "right", "gap_m" to gapM, "volume_m" to volumeM)
    return if (left) Placement.left(globe, gap) else Placement.right(globe, gap)
}

private fun PlacementContext.settingsSpot(spot: WindowSpot, perchSpot: WindowSpot): Placement {
    val perch = containers.firstOrNull { it.id == ContainerIds.PERCH }
    return if (spot == WindowSpot.LEFT && perchSpot == WindowSpot.LEFT && perch != null) Placement.top(perch) else beside(spot)
}

@Composable
fun AppRoot(container: AppContainer, dark: Boolean = true, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAppContainer provides container, LocalAppLocale provides container.locale) {
        GlobeHopTheme(dark = dark, content = content)
    }
}
