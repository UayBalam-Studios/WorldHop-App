package com.uaybalam.worldhop.platform

import androidx.compose.runtime.Composable
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.uaybalam.worldhop.ecs.GlobeHandle

data class DebugCommand(val cmd: String, val arg: String?)

enum class WindowSpot { LEFT, RIGHT, ABOVE, BELOW, DEFAULT }

interface DebugHooks {
    fun install(container: AppContainer)

    val settingsSpot: WindowSpot

    val faresSpot: WindowSpot

    val tripsSpot: WindowSpot

    val shelfSpot: WindowSpot

    val previewSpot: WindowSpot

    val picksSpot: WindowSpot

    val perchSpot: WindowSpot

    fun declareContainers(scope: SpatialAppScope)

    fun onGlobeAssembled(globe: GlobeHandle)

    fun onGlobeDisposed()

    @Composable
    fun SearchProbes()

    @Composable
    fun FromFieldProbe()
}
