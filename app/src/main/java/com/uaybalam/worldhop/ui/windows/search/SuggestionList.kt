package com.uaybalam.worldhop.ui.windows.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.design.ListItem
import com.pico.spatial.ui.design.Text
import com.uaybalam.worldhop.R
import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.core.airports.Suggestion
import com.uaybalam.worldhop.ui.common.AirportRow
import com.uaybalam.worldhop.ui.theme.GlobeHopColors
import com.uaybalam.worldhop.ui.theme.darkPanel

@Composable
fun SuggestionList(query: String, suggestions: List<Suggestion>, onChoose: (Int) -> Unit) {
    Column(
        modifier =
            Modifier.width(UiConfig.DOCK_LIST_WIDTH)
                .darkPanel(UiConfig.DOCK_LIST_CORNER, GlobeHopColors.popupPanel)
                .padding(UiConfig.DOCK_LIST_PADDING),
    ) {
        if (suggestions.isEmpty()) {
            ListItem(headlineContent = { Text(text = stringResource(R.string.no_matches, query)) })
        }
        suggestions.forEachIndexed { i, suggestion ->
            AirportRow(airport = suggestion.airport, modifier = Modifier.clickable { onChoose(i) })
        }
    }
}
