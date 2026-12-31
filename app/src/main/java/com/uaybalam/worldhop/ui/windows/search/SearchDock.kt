package com.uaybalam.worldhop.ui.windows.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextField
import com.pico.spatial.ui.design.TextFieldDefaults
import com.pico.spatial.ui.foundation.geometry.DpOffset3D
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.window.Augment
import com.pico.spatial.ui.foundation.window.AugmentContentAlignment
import com.uaybalam.worldhop.R
import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.core.airports.AirportsState
import com.uaybalam.worldhop.core.trip.Field
import com.uaybalam.worldhop.domain.FareState
import com.uaybalam.worldhop.domain.SearchStatus
import com.uaybalam.worldhop.platform.LocalAppContainer
import com.uaybalam.worldhop.platform.LocalAppLocale
import com.uaybalam.worldhop.ui.common.probeContainerSize
import com.uaybalam.worldhop.ui.common.tourHalo
import com.uaybalam.worldhop.ui.theme.GlobeHopColors
import com.uaybalam.worldhop.ui.theme.GlobeHopFonts
import com.uaybalam.worldhop.ui.theme.darkPanel

@Composable
fun SearchDock(
    viewModel: SearchViewModel,
    anchor: NormalizedPoint3D,
    fieldFocus: Map<Field, FocusRequester>,
    tour: TourDock = TourDock.NONE,
) {
    val app = LocalAppContainer.current
    val context = LocalContext.current
    val trip by viewModel.trip.collectAsStateWithLifecycle()
    val airports by viewModel.airports.collectAsStateWithLifecycle()
    val typing by viewModel.typing.collectAsStateWithLifecycle()
    val datesOpen by viewModel.datesOpen.collectAsStateWithLifecycle()
    val datesPassed by viewModel.datesPassed.collectAsStateWithLifecycle()
    val fares by viewModel.fares.collectAsStateWithLifecycle()
    val live by app.live.collectAsStateWithLifecycle()
    val status = viewModel.status(trip, airports, datesPassed)
    val loaded = airports is AirportsState.Ready
    val idle = !datesOpen
    LaunchedEffect(viewModel) { viewModel.focusRequests.collect { fieldFocus.getValue(it).requestFocus() } }

    Augment(
        anchor = anchor,
        alignment = AugmentContentAlignment.TopCenter,
        offset = DpOffset3D(0.dp, 0.dp, 0.dp),
        cornerRadius = scaled(UiConfig.DOCK_CORNER),
        enableMaterialBackground = false,
        focusable = true,
    ) {
        val focusManager = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(viewModel, focusManager) {
            viewModel.closeKeyboard.collect { reason ->
                keyboard?.hide()
                focusManager.clearFocus(force = true)
                viewModel.onKeyboardClosed(reason)
            }
        }
        DockScaled {
            Row(
                modifier =
                    Modifier.size(UiConfig.DOCK_WIDTH, UiConfig.DOCK_HEIGHT)
                        .darkPanel(UiConfig.DOCK_CORNER)
                        .probeContainerSize(DOCK_PROBE)
                        .padding(UiConfig.DOCK_PADDING),
                horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_GAP)) {
                        for (field in Field.entries) {
                            val airport = viewModel.airport(trip.airport(field))
                            val editing = typing?.takeIf { it.field == field }
                            val control = if (field == Field.FROM) DockControl.FROM else DockControl.TO
                            DockField(
                                caption = stringResource(if (field == Field.FROM) R.string.from else R.string.to),
                                iata = airport?.iata,
                                text = editing?.query ?: airport?.cityIn(LocalAppLocale.current.ui) ?: "",
                                hint = stringResource(if (!loaded && airports is AirportsState.Loading) R.string.loading_airports else R.string.dock_city_hint),
                                active = trip.active == field,
                                highlighted = tour.target == control,
                                alpha = tour.alphaOf(control),
                                enabled = loaded && idle,
                                onFocusChange = { viewModel.onFieldFocus(field, it) },
                                onTextChange = { viewModel.onQueryChange(field, it) },
                                onClear = { viewModel.onClear(field) },
                                onImeSearch = { viewModel.onImeSearch(field) },
                                focusRequester = fieldFocus.getValue(field),
                            ) {
                                if (field == Field.FROM) app.debugHooks.FromFieldProbe()
                            }
                        }
                    }
                    SwapButton(enabled = loaded && idle, alpha = tour.alphaOf(DockControl.SWAP), onClick = viewModel::onSwap)
                }
                DockDatesButton(
                    trip = trip,
                    enabled = idle,
                    onOpen = viewModel::onOpenDates,
                    highlighted = tour.target == DockControl.DATES,
                    modifier = Modifier.alpha(tour.alphaOf(DockControl.DATES)),
                )
                DockSearchButton(
                    ready = status == SearchStatus.Ready,
                    enabled = idle,
                    external = live && fares is FareState.Off,
                    savePlan = !live,
                    modifier =
                        Modifier.tourHalo(tour.target == DockControl.SEARCH, UiConfig.DOCK_FIELD_CORNER)
                            .alpha(tour.alphaOf(DockControl.SEARCH)),
                ) {
                    viewModel.onSearch(context)
                }
                app.debugHooks.SearchProbes()
            }
        }
    }
}

@Composable
private fun DockField(
    caption: String,
    iata: String?,
    text: String,
    hint: String,
    active: Boolean,
    highlighted: Boolean,
    alpha: Float,
    enabled: Boolean,
    onFocusChange: (Boolean) -> Unit,
    onTextChange: (String) -> Unit,
    onClear: () -> Unit,
    onImeSearch: () -> Unit,
    focusRequester: FocusRequester,
    probe: @Composable () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier =
            Modifier.alpha(alpha)
                .tourHalo(highlighted, UiConfig.DOCK_FIELD_CORNER)
                .size(UiConfig.DOCK_FIELD_WIDTH, UiConfig.DOCK_FIELD_HEIGHT)
                .clip(RoundedCornerShape(UiConfig.DOCK_FIELD_CORNER))
                .background(if (focused || highlighted) GlobeHopColors.panelFillLight else GlobeHopColors.panelFill),
    ) {
        Column(modifier = Modifier.padding(top = UiConfig.COLUMN_GAP)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = UiConfig.DOCK_FIELD_PADDING),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (active) {
                    Icon(
                        painter = painterResource(R.drawable.ic_gh_globe),
                        contentDescription = stringResource(R.string.active_field),
                        modifier = Modifier.size(UiConfig.DOCK_HINT_ICON - UiConfig.COLUMN_GAP).padding(end = UiConfig.COLUMN_BADGE_INSET),
                        tint = GlobeHopColors.activeField,
                    )
                }
                Text(text = caption, style = PicoTheme.typography.bodySmall, color = PicoTheme.colorScheme.labelSecondary)
                Spacer(modifier = Modifier.weight(1f))
                if (iata != null) {
                    Text(
                        text = iata,
                        style = PicoTheme.typography.bodySmall.copy(fontFamily = GlobeHopFonts.mono),
                        color = PicoTheme.colorScheme.labelSecondary,
                    )
                }
            }
            TextField(
                value = text,
                onValueChange = onTextChange,
                modifier =
                    Modifier.fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged {
                            focused = it.isFocused
                            onFocusChange(it.isFocused)
                        },
                placeholder = { Text(text = hint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                trailingContent =
                    if (focused && text.isNotEmpty() && enabled) {
                        { ClearButton(onClear) }
                    } else {
                        null
                    },
                enabled = enabled,
                textStyle = PicoTheme.typography.bodyMedium,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onImeSearch() }, onDone = { onImeSearch() }, onGo = { onImeSearch() }),
                singleLine = true,
                colors = TextFieldDefaults.textFieldColors(backgroundColor = Color.Transparent, focusedColor = Color.Transparent),
            )
        }
        probe()
    }
}

@Composable
private fun ClearButton(onClear: () -> Unit) {
    IconButton(
        onClick = onClear,
        size = IconButtonDefaults.iconButtonSize(UiConfig.DOCK_CLEAR),
        colors =
            IconButtonDefaults.iconButtonColors(
                containerColor = Color.Transparent,
                contentColor = PicoTheme.colorScheme.labelSecondary,
            ),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_gh_clear),
            contentDescription = stringResource(R.string.clear_field),
            modifier = Modifier.size(UiConfig.DOCK_HINT_ICON),
        )
    }
}

@Composable
private fun SwapButton(enabled: Boolean, alpha: Float, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.alpha(alpha).clip(CircleShape),
        size = IconButtonDefaults.iconButtonSize(UiConfig.DOCK_SWAP),
        colors =
            IconButtonDefaults.iconButtonColors(
                containerColor = GlobeHopColors.popupPanel,
                contentColor = PicoTheme.colorScheme.labelPrimary,
            ),
    ) {
        Icon(painter = painterResource(R.drawable.ic_gh_swap), contentDescription = stringResource(R.string.swap), modifier = Modifier.size(UiConfig.DOCK_HINT_ICON))
    }
}

@Composable
private fun DockSearchButton(
    ready: Boolean,
    enabled: Boolean,
    external: Boolean,
    savePlan: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = ready && enabled,
        size = ButtonDefaults.buttonSize(width = UiConfig.DOCK_SEARCH_WIDTH, height = UiConfig.DOCK_FIELD_HEIGHT),
        shape = RoundedCornerShape(UiConfig.DOCK_FIELD_CORNER),
        colors =
            if (ready) {
                ButtonDefaults.buttonColors(containerColor = GlobeHopColors.action, contentColor = PicoTheme.colorScheme.labelPrimaryLight)
            } else {
                ButtonDefaults.buttonColors(containerColor = PicoTheme.colorScheme.fillSecondary, contentColor = PicoTheme.colorScheme.labelPrimary)
            },
        leadingIcon = {
            Icon(
                painter = painterResource(if (savePlan) R.drawable.ic_gh_bookmark else R.drawable.ic_gh_search),
                contentDescription = null,
                modifier = Modifier.size(UiConfig.SMALL_ICON),
            )
        },
        trailingIcon =
            if (external) {
                { Icon(painter = painterResource(R.drawable.ic_gh_arrow_up_right), contentDescription = null, modifier = Modifier.size(UiConfig.DOCK_HINT_ICON)) }
            } else {
                null
            },
    ) {
        Text(text = stringResource(if (savePlan) R.string.dock_save_plan else R.string.dock_search), maxLines = 1)
    }
}

@Composable
fun DockScaled(content: @Composable () -> Unit) {
    if (UiConfig.DOCK_SCALE == 1f) {
        content()
        return
    }
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density * UiConfig.DOCK_SCALE, density.fontScale)) { content() }
}

fun scaled(size: Dp): Dp = size * UiConfig.DOCK_SCALE

private const val DOCK_PROBE = "dock"
