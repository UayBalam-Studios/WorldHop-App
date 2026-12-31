package com.uaybalam.worldhop.ui.windows.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.DatePicker
import com.pico.spatial.ui.design.DatePickerDefaults
import com.pico.spatial.ui.design.DateRangePicker
import com.pico.spatial.ui.design.HeaderStyle
import com.pico.spatial.ui.design.HorizontalDivider
import com.pico.spatial.ui.design.NumberField
import com.pico.spatial.ui.design.NumberFieldDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SegmentControl
import com.pico.spatial.ui.design.SegmentControlDefaults
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.rememberDatePickerState
import com.pico.spatial.ui.design.rememberDateRangePickerState
import com.uaybalam.worldhop.R
import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.core.config.TripConfig
import com.uaybalam.worldhop.core.trip.TripDraft
import com.uaybalam.worldhop.core.trip.TripType
import com.uaybalam.worldhop.domain.DatesPanelCommand
import com.uaybalam.worldhop.platform.LocalAppLocale
import com.uaybalam.worldhop.ui.theme.GlobeHopColors
import com.uaybalam.worldhop.ui.theme.darkPanel
import com.uaybalam.worldhop.ui.windows.trips.PATTERN_DAY
import com.uaybalam.worldhop.ui.windows.trips.rememberDatePattern
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.Flow

@Composable
fun DatesPanel(
    trip: TripDraft,
    today: LocalDate,
    commands: Flow<DatesPanelCommand>,
    onTripType: (TripType) -> Unit,
    onPassengers: (Int) -> Unit,
    onCancel: () -> Unit,
    onConfirm: (LocalDate, LocalDate?) -> Unit,
) {
    val format = rememberDatePattern(LocalAppLocale.current.locale, PATTERN_DAY)
    val oneWay = trip.tripType == TripType.ONE_WAY
    val shownMonth = DateMillis.of(trip.departure ?: today)
    val range =
        rememberDateRangePickerState(trip.departure?.let(DateMillis::of), trip.returnDate?.let(DateMillis::of), shownMonth)
    val single = rememberDatePickerState(trip.departure?.let(DateMillis::of), shownMonth)
    val start = (if (oneWay) single.selectedDateMillis else range.selectedStartDateMillis)?.let(DateMillis::toDate)
    val end = if (oneWay) null else range.selectedEndDateMillis?.let(DateMillis::toDate)
    val currentCancel by rememberUpdatedState(onCancel)
    val currentConfirm by rememberUpdatedState(onConfirm)

    fun confirm() {
        val departure = (if (oneWay) single.selectedDateMillis else range.selectedStartDateMillis)?.let(DateMillis::toDate)
        val returnDate = if (oneWay) null else range.selectedEndDateMillis?.let(DateMillis::toDate)
        if (departure == null) currentCancel() else currentConfirm(departure, returnDate)
    }
    LaunchedEffect(commands, oneWay) {
        commands.collect { command ->
            when (command) {
                is DatesPanelCommand.Pick ->
                    if (oneWay) {
                        single.selectedDateMillis = DateMillis.of(command.departure)
                    } else {
                        range.setSelection(DateMillis.of(command.departure), command.returnDate?.let(DateMillis::of))
                    }
                DatesPanelCommand.Confirm -> confirm()
            }
        }
    }
    val colors =
        DatePickerDefaults.datePikerColors(
            selectedDateBackgroundColor = GlobeHopColors.action,
            rangeBackgroundColor = GlobeHopColors.dateRange,
        )
    val header = HeaderStyle.Navigation(yearSwitchable = false)
    val segmentColors =
        SegmentControlDefaults.colors(
            selectedItemBackgroundColor = GlobeHopColors.segmentSelected,
            selectedItemContentColor = GlobeHopColors.onSegmentSelected,
        )
    Column(
        modifier =
            Modifier.width(UiConfig.DATES_PANEL_WIDTH)
                .darkPanel(UiConfig.DATES_PANEL_CORNER, GlobeHopColors.popupPanel)
                .padding(UiConfig.DATES_PANEL_PADDING),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DATES_PANEL_GAP),
    ) {
        SegmentControl(modifier = Modifier.fillMaxWidth()) {
            for (type in TripType.entries) {
                SegmentItem(
                    selected = trip.tripType == type,
                    onClick = { if (trip.tripType != type) onTripType(type) },
                    colors = segmentColors,
                    title = { Text(text = stringResource(if (type == TripType.ROUND_TRIP) R.string.round_trip else R.string.one_way)) },
                )
            }
        }
        Column {
            Text(
                text = stringResource(if (oneWay) R.string.departure else R.string.select_dates),
                style = PicoTheme.typography.bodySmall,
            )
            Text(
                text =
                    rangeLabel(
                        start = start,
                        end = end,
                        oneWay = oneWay,
                        format = format,
                        departure = stringResource(R.string.departure),
                        returnLabel = stringResource(R.string.return_label),
                        rangeTemplate = stringResource(R.string.dates_range),
                    ),
                style = PicoTheme.typography.titleLarge,
            )
        }
        HorizontalDivider()
        if (oneWay) {
            DatePicker(
                onDateSelected = {},
                modifier = Modifier.fillMaxWidth(),
                state = single,
                colors = colors,
                headerStyle = header,
            )
        } else {
            DateRangePicker(
                onStartSelected = {},
                onEndSelected = {},
                modifier = Modifier.fillMaxWidth(),
                state = range,
                colors = colors,
                headerStyle = header,
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(text = stringResource(R.string.adults), modifier = Modifier.weight(1f), style = PicoTheme.typography.bodyLarge)
            NumberField(
                value = trip.passengers,
                onValueChange = { if (it != trip.passengers) onPassengers(it) },
                valueRange = TripConfig.MIN_PASSENGERS..TripConfig.MAX_PASSENGERS,
                size = NumberFieldDefaults.size(UiConfig.MIN_TARGET),
                editable = false,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(UiConfig.ITEM_GAP, Alignment.End),
        ) {
            Button(onClick = onCancel) { Text(text = stringResource(R.string.cancel)) }
            Button(
                onClick = ::confirm,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = GlobeHopColors.action,
                        contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                    ),
            ) {
                Text(text = stringResource(R.string.done))
            }
        }
    }
}

internal fun rangeLabel(
    start: LocalDate?,
    end: LocalDate?,
    oneWay: Boolean,
    format: DateTimeFormatter,
    departure: String,
    returnLabel: String,
    rangeTemplate: String,
): String {
    val from = start?.format(format) ?: departure
    if (oneWay) return from
    return rangeTemplate.format(from, end?.format(format) ?: returnLabel)
}
