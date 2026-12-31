package com.uaybalam.worldhop.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.uaybalam.worldhop.R
import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.core.airports.AirportsState
import com.uaybalam.worldhop.core.l10n.UiLanguage
import com.uaybalam.worldhop.core.landmarks.ShelfCatalog
import com.uaybalam.worldhop.core.tour.TourCard
import com.uaybalam.worldhop.core.tour.TourResult
import com.uaybalam.worldhop.core.tour.TourStage
import com.uaybalam.worldhop.core.tour.TourStep
import com.uaybalam.worldhop.domain.FareState
import com.uaybalam.worldhop.platform.AppContainer
import com.uaybalam.worldhop.ui.theme.GlobeHopColors

data class TourCopy(val city: String?, val faresOff: Boolean, val provider: String, val offline: Boolean = false)

fun cityName(iata: String, shelf: ShelfCatalog?, airports: AirportsState, language: UiLanguage): String =
    shelf?.cityOf(iata)?.shownName ?: (airports as? AirportsState.Ready)?.index?.get(iata)?.cityIn(language) ?: iata

@Composable
fun rememberTourCopy(app: AppContainer): TourCopy {
    val trip by app.tripRepository.state.collectAsStateWithLifecycle()
    val fares by app.fares.state.collectAsStateWithLifecycle()
    val settings by app.settings.state.collectAsStateWithLifecycle()
    val shelf by app.landmarks.shelf.collectAsStateWithLifecycle()
    val airports by app.airports.state.collectAsStateWithLifecycle()
    val live by app.live.collectAsStateWithLifecycle()
    return TourCopy(
        city = trip.to?.let { cityName(it, shelf, airports, app.locale.ui) },
        faresOff = fares is FareState.Off,
        provider = stringResource(settings.effectiveProvider().nameRes()),
        offline = !live,
    )
}

@Composable
fun ColumnScope.TourContent(
    card: TourCard,
    chupi: Boolean,
    copy: TourCopy,
    onShowMe: () -> Unit,
    onSkip: () -> Unit,
    onDone: () -> Unit,
    finder: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val city = copy.city.orEmpty()
    when (card) {
        TourCard.Welcome -> {
            if (!chupi) {
                Image(
                    painter = painterResource(R.mipmap.ic_spatial_launcher),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.size(UiConfig.TOUR_ICON),
                )
            }
            TourTitle(stringResource(if (chupi) R.string.tour_welcome_title_chupi else R.string.tour_welcome_title))
            Stages(copy.offline)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(UiConfig.ITEM_GAP)) {
                TourButton(label = stringResource(R.string.tour_welcome_skip), primary = false, modifier = Modifier.weight(1f), onClick = onSkip)
                TourButton(label = stringResource(R.string.tour_welcome_start), primary = true, modifier = Modifier.weight(1f), onClick = onShowMe)
            }
            TourNote(stringResource(R.string.tour_welcome_note))
        }
        is TourCard.Step -> {
            StageBar(card.step.stage, onSkip, copy.offline)
            when (card.step) {
                TourStep.TO ->
                    if (finder != null) {
                        finder()
                    } else {
                        TourTitle(stringResource(R.string.tour_to_title))
                        TourBody(stringResource(R.string.tour_to_body))
                    }
                TourStep.FROM -> {
                    TourTitle(stringResource(R.string.tour_from_title, city))
                    TourBody(stringResource(R.string.tour_from_body))
                    TourNote(stringResource(R.string.tour_from_next))
                }
                TourStep.DATES -> {
                    TourTitle(stringResource(R.string.tour_dates_title))
                    TourBody(stringResource(R.string.tour_dates_body))
                }
                TourStep.SEARCH -> {
                    TourTitle(stringResource(R.string.tour_search_title))
                    TourBody(
                        when {
                            copy.offline -> stringResource(R.string.tour_search_body_offline, city)
                            copy.faresOff -> stringResource(R.string.tour_search_body_browser, city, copy.provider)
                            else -> stringResource(R.string.tour_search_body, city)
                        },
                    )
                }
            }
        }
        is TourCard.Done -> {
            StageBar(TourStage.DAYS, onSkip = null, offline = copy.offline)
            when (card.result) {
                TourResult.LOADING -> TourTitle(stringResource(R.string.tour_done_title_loading))
                TourResult.READY -> {
                    TourTitle(stringResource(R.string.tour_done_title))
                    TourBody(stringResource(R.string.tour_done_body))
                }
                TourResult.FAILED -> {
                    TourTitle(stringResource(R.string.tour_done_title_failed))
                    TourBody(stringResource(R.string.tour_done_body_failed))
                }
                TourResult.BROWSER -> {
                    TourTitle(stringResource(R.string.tour_done_title_browser, city))
                    TourBody(stringResource(R.string.tour_done_body_browser))
                }
            }
            if (card.result == TourResult.BROWSER) TalkNote()
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TourButton(label = stringResource(R.string.done), primary = card.result == TourResult.BROWSER, onClick = onDone)
            }
        }
        TourCard.Saved -> {
            StageBar(current = null, onSkip = null, offline = copy.offline)
            TourTitle(stringResource(R.string.tour_saved_title, city))
            TourBody(
                stringResource(
                    when {
                        copy.offline && chupi -> R.string.tour_saved_body_chupi_offline
                        copy.offline -> R.string.tour_saved_body_offline
                        chupi -> R.string.tour_saved_body_chupi
                        else -> R.string.tour_saved_body
                    },
                ),
            )
            TalkNote()
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TourButton(label = stringResource(R.string.done), primary = true, onClick = onDone)
            }
        }
    }
}

@Composable
private fun Stages(offline: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(UiConfig.TOUR_STAGE_ROW_GAP)) {
        for (stage in TourStage.entries) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = UiConfig.TOUR_STAGE_ROW),
                horizontalArrangement = Arrangement.spacedBy(UiConfig.TOUR_CARD_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(UiConfig.TOUR_STAGE_ICON).clip(CircleShape).background(GlobeHopColors.tourIconFill),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(stage.icon()),
                        contentDescription = null,
                        modifier = Modifier.size(UiConfig.DOCK_HINT_ICON),
                        tint = GlobeHopColors.activeField,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tour_stage_numbered, stage.number, stringResource(stage.label(offline))),
                        style = PicoTheme.typography.titleSmall,
                    )
                    Text(text = stringResource(stage.detail(offline)), style = PicoTheme.typography.bodySmall, color = PicoTheme.colorScheme.labelSecondary)
                }
            }
        }
    }
}

@Composable
internal fun StageBar(current: TourStage?, onSkip: (() -> Unit)?, offline: Boolean = false) {
    val now = current ?: TourStage.DAYS
    val description = stringResource(R.string.tour_step, now.number, TourStage.COUNT, stringResource(now.label(offline)))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(UiConfig.ITEM_GAP), verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
            horizontalArrangement = Arrangement.spacedBy(UiConfig.TOUR_STAGE_GAP),
        ) {
            for (stage in TourStage.entries) {
                val done = current == null || stage.ordinal < current.ordinal
                val bar = when {
                    done -> GlobeHopColors.activeField
                    stage == current -> GlobeHopColors.onPanel
                    else -> GlobeHopColors.panelFillStrong
                }
                val label = when {
                    done -> GlobeHopColors.activeField
                    stage == current -> GlobeHopColors.onPanel
                    else -> PicoTheme.colorScheme.labelSecondary
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(UiConfig.TOUR_STAGE_GAP)) {
                    Box(
                        modifier =
                            Modifier.fillMaxWidth()
                                .height(UiConfig.TOUR_STAGE_BAR)
                                .clip(RoundedCornerShape(UiConfig.TOUR_STAGE_BAR / 2))
                                .background(bar),
                    )
                    Text(
                        text = stringResource(R.string.tour_stage_numbered, stage.number, stringResource(stage.label(offline))),
                        style = PicoTheme.typography.labelSmall,
                        color = label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (onSkip != null) {
            Button(
                onClick = onSkip,
                size = ButtonDefaults.buttonSize(height = UiConfig.MIN_TARGET),
                shape = RoundedCornerShape(UiConfig.MIN_TARGET / 2),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = PicoTheme.colorScheme.labelSecondary),
            ) {
                Text(text = stringResource(R.string.tour_skip))
            }
        }
    }
}

@Composable
internal fun TourTitle(text: String) {
    Text(text = text, style = PicoTheme.typography.titleLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
internal fun TourBody(text: String) {
    Text(text = text, style = PicoTheme.typography.bodyLargeMultiline, color = PicoTheme.colorScheme.labelSecondary)
}

@Composable
internal fun TourNote(text: String) {
    Text(text = text, style = PicoTheme.typography.bodySmall, color = PicoTheme.colorScheme.labelSecondary)
}

@Composable
private fun TalkNote() {
    Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.ITEM_GAP), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(R.drawable.ic_gh_chupi),
            contentDescription = null,
            modifier = Modifier.size(UiConfig.DOCK_HINT_ICON),
            tint = GlobeHopColors.activeField,
        )
        TourNote(stringResource(R.string.tour_talk_note, stringResource(R.string.chupi_button)))
    }
}

@Composable
internal fun TourButton(label: String, primary: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        size = ButtonDefaults.buttonSize(height = UiConfig.MIN_TARGET),
        shape = RoundedCornerShape(UiConfig.MIN_TARGET / 2),
        colors =
            if (primary) {
                ButtonDefaults.buttonColors(containerColor = GlobeHopColors.action, contentColor = PicoTheme.colorScheme.labelPrimaryLight)
            } else {
                ButtonDefaults.buttonColors(containerColor = GlobeHopColors.panelFill, contentColor = PicoTheme.colorScheme.labelPrimary)
            },
    ) {
        Text(text = label, maxLines = 1)
    }
}

private fun TourStage.label(offline: Boolean): Int =
    when (this) {
        TourStage.PLACE -> R.string.tour_stage_place
        TourStage.FLIGHT -> if (offline) R.string.tour_stage_save else R.string.tour_stage_flight
        TourStage.DAYS -> R.string.tour_stage_days
    }

private fun TourStage.detail(offline: Boolean): Int =
    when (this) {
        TourStage.PLACE -> R.string.tour_stage_place_detail
        TourStage.FLIGHT -> if (offline) R.string.tour_stage_save_detail else R.string.tour_stage_flight_detail
        TourStage.DAYS -> if (offline) R.string.tour_stage_days_detail_offline else R.string.tour_stage_days_detail
    }

private fun TourStage.icon(): Int =
    when (this) {
        TourStage.PLACE -> R.drawable.ic_gh_landmark
        TourStage.FLIGHT -> R.drawable.ic_gh_plane
        TourStage.DAYS -> R.drawable.ic_gh_map
    }
