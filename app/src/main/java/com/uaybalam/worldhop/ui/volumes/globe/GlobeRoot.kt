package com.uaybalam.worldhop.ui.volumes.globe

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.uaybalam.worldhop.core.companion.Presence
import com.uaybalam.worldhop.core.globe.GlobeLayout
import com.uaybalam.worldhop.core.globe.LayoutPoint
import com.uaybalam.worldhop.core.config.TourConfig
import com.uaybalam.worldhop.core.tour.TourCard
import com.uaybalam.worldhop.core.tour.TourStep
import com.uaybalam.worldhop.core.trip.Field
import com.uaybalam.worldhop.domain.TourSession
import com.uaybalam.worldhop.platform.LocalAppContainer
import com.uaybalam.worldhop.ui.common.rememberTourCopy
import com.uaybalam.worldhop.ui.windows.search.DatesBesideGlobe
import com.uaybalam.worldhop.ui.windows.search.DockPanels
import com.uaybalam.worldhop.ui.windows.search.SearchDock
import com.uaybalam.worldhop.ui.windows.search.SearchViewModel
import com.uaybalam.worldhop.ui.windows.search.TourDock

@Composable
fun GlobeRoot(modifier: Modifier = Modifier) {
    val app = LocalAppContainer.current
    val globe =
        remember {
            app.containers.onGlobeCreated()
            GlobeViewModel(app)
        }
    val search = remember { SearchViewModel(app) }
    DisposableEffect(search) {
        search.start()
        onDispose { search.dispose() }
    }
    LaunchedEffect(Unit) { search.onFirstComposition() }
    LaunchedEffect(Unit) { app.tour.atLaunch() }

    GlobeVolume(viewModel = globe, modifier = modifier)

    val view by globe.view.collectAsStateWithLifecycle()
    val volumeM by app.globeVolumeM.collectAsStateWithLifecycle()
    val layout = remember { GlobeLayout() }
    val dockTop = layout.dockTop(view.level).anchorIn(volumeM.toDouble())
    val columnRight = layout.columnRight(view.level).anchorIn(volumeM.toDouble())
    val fieldFocus = remember { Field.entries.associateWith { FocusRequester() } }

    val tourCard by app.tour.card.collectAsStateWithLifecycle()
    val tourDock = TourDock.of(tourCard)
    SearchDock(viewModel = search, anchor = dockTop, fieldFocus = fieldFocus, tour = tourDock)
    val candidates = view.candidates
    DockPanels(
        viewModel = search,
        anchor = dockTop,
        touring = tourCard != null,
        candidates =
            candidates?.let { list ->
                {
                    CandidateListPanel(
                        list = list,
                        transitioning = view.transitioning,
                        onChoose = globe::onChooseCandidate,
                        onZoomInHere = globe::onZoomInHere,
                        onCancel = globe::onCancelCandidates,
                    )
                }
            },
    )
    GlobeControls(
        globe = globe,
        search = search,
        level = view.level,
        transitioning = view.transitioning,
        anchor = columnRight,
        alpha = tourDock.columnAlpha,
    )

    val copy = rememberTourCopy(app)
    TripTitleAugment(anchor = layout.titleBottom(view.level).anchorIn(volumeM.toDouble()), city = copy.city)

    val settings by app.settings.state.collectAsStateWithLifecycle()
    val chat by app.chupiChat.ui.collectAsStateWithLifecycle()
    val presence by app.companion.presence.collectAsStateWithLifecycle()
    val sentOff = presence.presence == Presence.DISMISSED
    val inBox = chat.open && chat.guide
    var waited by remember { mutableStateOf(false) }
    LaunchedEffect(tourCard != null, inBox) {
        when {
            tourCard == null -> waited = false
            inBox -> waited = true
            !waited -> {
                delay(TourConfig.CHUPI_WAIT_MS)
                waited = true
            }
        }
    }
    tourCard?.takeIf { !inBox && (!settings.chupi || sentOff || waited) }?.let { card ->
        TourCardAugment(
            card = card,
            level = view.level,
            volumeM = volumeM.toDouble(),
            copy = copy,
            onShowMe = app.tour::showMe,
            onSkip = app.tour::skip,
            onDone = app.tour::finish,
            onFootprint = app.companion::onTourCard,
        )
    }
    DatesBesideGlobe(level = view.level, volumeM = volumeM.toDouble())
    LaunchedEffect(tourCard) {
        if (tourCard == TourCard.Step(TourStep.DATES) && app.tour.takeDatesOffer()) {
            delay(TourConfig.DATES_DELAY_MS)
            search.onOpenDates(TourSession.REASON_TOUR)
        }
    }
}

internal fun LayoutPoint.anchorIn(volumeM: Double): NormalizedPoint3D =
    NormalizedPoint3D((HALF + x / volumeM).toFloat(), (HALF - y / volumeM).toFloat(), (HALF + z / volumeM).toFloat())

private const val HALF = 0.5
