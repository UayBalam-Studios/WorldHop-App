package com.uaybalam.worldhop.ui.windows.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.uaybalam.worldhop.R
import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.core.fares.FareFormat
import com.uaybalam.worldhop.core.links.FlightProvider
import com.uaybalam.worldhop.core.trip.BlockReason
import com.uaybalam.worldhop.domain.FareState
import com.uaybalam.worldhop.domain.SearchStatus
import com.uaybalam.worldhop.platform.LocalAppLocale
import com.uaybalam.worldhop.ui.common.nameRes
import com.uaybalam.worldhop.ui.theme.GlobeHopColors
import com.uaybalam.worldhop.ui.theme.darkPanel
import java.util.Locale

data class HintLine(val text: String, val kind: String, val warning: Boolean, val ready: Boolean, val landmark: Boolean = false) {
    fun shownWithTour(touring: Boolean): Boolean = !touring || warning
}

@Composable
fun statusHint(status: SearchStatus, provider: FlightProvider, fares: FareState, live: Boolean, cityName: (String) -> String): HintLine? =
    when (status) {
        SearchStatus.Loading -> null
        SearchStatus.ShelfPrompt -> HintLine(stringResource(R.string.status_shelf_prompt), "shelf_prompt", warning = false, ready = false, landmark = true)
        is SearchStatus.DestinationSet ->
            HintLine(stringResource(R.string.status_destination_set, cityName(status.to)), "destination_set", warning = false, ready = true)
        SearchStatus.DataFailed -> HintLine(stringResource(R.string.data_failed), "data_failed", warning = true, ready = false)
        SearchStatus.Ready ->
            if (!live) {
                HintLine(stringResource(R.string.status_ready_offline), "ready_offline", warning = false, ready = true)
            } else {
                val failed = fares is FareState.Failed
                HintLine(readyLine(stringResource(provider.nameRes()), fares), fareKind(fares), warning = failed, ready = !failed)
            }
        SearchStatus.DatesPassed -> HintLine(stringResource(R.string.dates_passed), "dates_passed", warning = true, ready = false)
        is SearchStatus.Blocked ->
            HintLine(
                stringResource(
                    when (status.reason) {
                        BlockReason.NO_FROM -> R.string.status_no_from
                        BlockReason.NO_TO -> R.string.status_no_to
                        BlockReason.SAME_AIRPORT -> R.string.status_same_airport
                        BlockReason.NO_DEPARTURE -> R.string.status_no_departure
                        BlockReason.DEPARTURE_PAST -> R.string.status_departure_past
                        BlockReason.TOO_FAR_AHEAD -> R.string.status_too_far_ahead
                        BlockReason.NO_RETURN -> R.string.status_no_return
                        BlockReason.RETURN_BEFORE_DEPARTURE -> R.string.status_return_before_departure
                    },
                ),
                kind = "blocked_" + status.reason.name.lowercase(Locale.ROOT),
                warning = status.reason in WARNING_REASONS,
                ready = false,
            )
    }

private val WARNING_REASONS =
    setOf(BlockReason.SAME_AIRPORT, BlockReason.DEPARTURE_PAST, BlockReason.TOO_FAR_AHEAD, BlockReason.RETURN_BEFORE_DEPARTURE)

private fun fareKind(fares: FareState): String =
    when (fares) {
        FareState.Off -> "ready"
        FareState.Idle -> "ready_fares"
        is FareState.Loading -> "finding"
        is FareState.Failed -> "fares_failed"
        is FareState.Ready -> "fares"
    }

@Composable
fun HintPill(text: String, warning: Boolean, ready: Boolean, landmark: Boolean = false) {
    Row(
        modifier =
            Modifier.height(UiConfig.DOCK_HINT_HEIGHT)
                .darkPanel(UiConfig.DOCK_HINT_HEIGHT / 2, GlobeHopColors.popupPanel)
                .padding(start = UiConfig.DOCK_HINT_PADDING_START, end = UiConfig.DOCK_HINT_PADDING_END),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.ITEM_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            warning -> HintIcon(R.drawable.ic_gh_warning, PicoTheme.colorScheme.error)
            ready -> HintIcon(R.drawable.ic_gh_check, GlobeHopColors.activeField)
            landmark -> HintIcon(R.drawable.ic_gh_landmark, GlobeHopColors.activeField)
        }
        Text(text = text, style = PicoTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HintIcon(icon: Int, tint: androidx.compose.ui.graphics.Color) {
    Icon(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(UiConfig.DOCK_HINT_ICON), tint = tint)
}

@Composable
private fun readyLine(provider: String, fares: FareState): String =
    when (fares) {
        FareState.Off -> stringResource(R.string.status_ready, provider)
        FareState.Idle -> stringResource(R.string.status_ready_fares)
        is FareState.Loading -> stringResource(R.string.status_finding)
        is FareState.Failed -> stringResource(R.string.status_fares_failed)
        is FareState.Ready -> {
            val cheapest = fares.result.cheapest
            val level = fares.result.priceLevel
            when {
                cheapest == null -> stringResource(R.string.status_fares_none)
                level == null -> stringResource(R.string.status_fares, FareFormat.money(cheapest, fares.query.currency, LocalAppLocale.current.locale))
                else ->
                    stringResource(
                        R.string.status_fares_level,
                        FareFormat.money(cheapest, fares.query.currency, LocalAppLocale.current.locale),
                        stringResource(level.nameRes()),
                    )
            }
        }
    }
