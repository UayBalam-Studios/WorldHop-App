package com.uaybalam.worldhop.ui.windows.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.uaybalam.worldhop.R
import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.core.trip.TripDraft
import com.uaybalam.worldhop.core.trip.TripType
import com.uaybalam.worldhop.platform.LocalAppLocale
import com.uaybalam.worldhop.ui.common.tourHalo
import com.uaybalam.worldhop.ui.theme.GlobeHopColors
import com.uaybalam.worldhop.ui.windows.trips.PATTERN_SHORT_DAY
import com.uaybalam.worldhop.ui.windows.trips.rememberDatePattern
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

object DateMillis {
    fun of(date: LocalDate): Long = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    fun toDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
}

internal fun dockDatesValue(
    departure: LocalDate?,
    returnDate: LocalDate?,
    oneWay: Boolean,
    format: DateTimeFormatter,
    addDates: String,
    returnLabel: String,
    rangeTemplate: String,
): String {
    val start = departure?.format(format) ?: return addDates
    if (oneWay) return start
    return rangeTemplate.format(start, returnDate?.format(format) ?: returnLabel)
}

@Composable
fun DockDatesButton(trip: TripDraft, enabled: Boolean, onOpen: () -> Unit, highlighted: Boolean = false, modifier: Modifier = Modifier) {
    val format = rememberDatePattern(LocalAppLocale.current.locale, PATTERN_SHORT_DAY)
    val oneWay = trip.tripType == TripType.ONE_WAY
    val caption =
        stringResource(
            R.string.dock_dates_caption,
            stringResource(if (oneWay) R.string.one_way else R.string.round_trip),
            pluralStringResource(R.plurals.adults_n, trip.passengers, trip.passengers),
        )
    val value =
        dockDatesValue(
            departure = trip.departure,
            returnDate = trip.returnDate,
            oneWay = oneWay,
            format = format,
            addDates = stringResource(R.string.dock_add_dates),
            returnLabel = stringResource(R.string.return_label),
            rangeTemplate = stringResource(R.string.dates_range),
        )
    Button(
        onClick = onOpen,
        modifier = modifier.tourHalo(highlighted, UiConfig.DOCK_FIELD_CORNER),
        enabled = enabled,
        size = ButtonDefaults.buttonSize(width = UiConfig.DOCK_DATES_WIDTH, height = UiConfig.DOCK_FIELD_HEIGHT),
        shape = RoundedCornerShape(UiConfig.DOCK_FIELD_CORNER),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = if (highlighted) GlobeHopColors.panelFillLight else PicoTheme.colorScheme.fillSecondary,
                contentColor = PicoTheme.colorScheme.labelPrimary,
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.Center) {
            Text(
                text = caption,
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = PicoTheme.typography.titleSmall,
                color = if (trip.departure == null) PicoTheme.colorScheme.labelSecondary else PicoTheme.colorScheme.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

