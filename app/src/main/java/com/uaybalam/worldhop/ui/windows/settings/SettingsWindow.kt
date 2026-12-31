package com.uaybalam.worldhop.ui.windows.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.CheckBoxDefaults
import com.pico.spatial.ui.design.Checkbox
import com.pico.spatial.ui.design.HorizontalDivider
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.ListItem
import com.pico.spatial.ui.design.ListItemDefaults
import com.pico.spatial.ui.design.LocalDisableAlpha
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.ScrollIndicator
import com.pico.spatial.ui.design.SegmentControl
import com.pico.spatial.ui.design.SegmentControlDefaults
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.Switch
import com.pico.spatial.ui.design.SwitchDefaults
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.AlertDialog
import com.uaybalam.worldhop.R
import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.core.config.L10nConfig
import com.uaybalam.worldhop.core.keys.ApiKind
import com.uaybalam.worldhop.core.keys.KeyCheckResult
import com.uaybalam.worldhop.core.keys.KeySlot
import com.uaybalam.worldhop.core.l10n.LanguageChoice
import com.uaybalam.worldhop.core.links.FlightProvider
import com.uaybalam.worldhop.core.math.DistanceUnit
import com.uaybalam.worldhop.core.settings.LabelScale
import com.uaybalam.worldhop.domain.KeysState
import com.uaybalam.worldhop.platform.ContainerIds
import com.uaybalam.worldhop.platform.LocalAppContainer
import com.uaybalam.worldhop.ui.common.ContainerLifecycle
import com.uaybalam.worldhop.ui.common.nameRes
import com.uaybalam.worldhop.ui.common.probeContainerSize
import com.uaybalam.worldhop.ui.theme.GlobeHopColors
import com.uaybalam.worldhop.ui.theme.OnSystemGlass
import com.uaybalam.worldhop.ui.theme.darkPanel

@Composable
fun SettingsWindow(modifier: Modifier = Modifier) {
    val app = LocalAppContainer.current
    val viewModel = remember { SettingsViewModel(app) }
    DisposableEffect(viewModel) {
        viewModel.start()
        onDispose { viewModel.dispose() }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pendingLanguage by viewModel.pendingLanguage.collectAsStateWithLifecycle()
    val keys by viewModel.keys.collectAsStateWithLifecycle()
    val keySheet by viewModel.keySheet.collectAsStateWithLifecycle()
    val keyDraft by viewModel.keyDraft.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scroll = rememberScrollState()
    LaunchedEffect(viewModel) {
        viewModel.scroll.collect { target -> scroll.scrollTo(if (target == SettingsScroll.TOP) 0 else scroll.maxValue) }
    }
    ContainerLifecycle(
        container = ContainerIds.SETTINGS,
        onShown = app.containers::onSettingsShown,
        onGone = app.containers::onSettingsGone,
    )
    Column(modifier = modifier.fillMaxSize().darkPanel().probeContainerSize(ContainerIds.SETTINGS)) {
        Text(
            text = stringResource(R.string.settings),
            modifier =
                Modifier.padding(
                    start = UiConfig.SETTINGS_PADDING,
                    end = UiConfig.SETTINGS_PADDING,
                    top = UiConfig.SETTINGS_TITLE_TOP,
                    bottom = UiConfig.SETTINGS_TITLE_BOTTOM,
                ),
            style = PicoTheme.typography.headlineLarge,
            color = PicoTheme.colorScheme.labelPrimary,
        )
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier =
                    Modifier.fillMaxSize()
                        .verticalScroll(scroll)
                        .padding(start = UiConfig.SETTINGS_PADDING, end = UiConfig.SETTINGS_PADDING, bottom = UiConfig.SETTINGS_PADDING),
                verticalArrangement = Arrangement.spacedBy(UiConfig.SETTINGS_GAP),
            ) {
                LiveGroup(state, keys.liveReady, viewModel::onLiveServices)
                KeysGroup(keys, viewModel::onOpenKey)
                if (L10nConfig.ZH_ENABLED) LanguageGroup(viewModel.language, viewModel::onLanguage)
                ProviderGroup(state, viewModel::onProvider)
                GlobeGroup(state, viewModel)
                DistanceGroup(state.units, viewModel::onUnits)
                TripsGroup(state, viewModel::onLandmarks)
                ChupiGroup(state, viewModel::onChupi, viewModel::onChupiSounds)
                RecentsGroup(state, viewModel::onClearRecents)
                HelpGroup(viewModel::onReplayTour)
                AboutGroup(state)
            }
            ScrollIndicator(state = scroll, orientation = Orientation.Vertical)
        }
    }
    pendingLanguage?.let { LanguageDialog(it, viewModel::onLanguageCancel, viewModel::onLanguageConfirm) }
    keySheet?.let { sheet ->
        KeySheet(
            sheet = sheet,
            draft = keyDraft,
            slot = keys.slot(sheet.kind),
            live = state.settings.liveServices,
            onDraft = viewModel::onKeyDraft,
            onReveal = viewModel::onKeyReveal,
            onPaste = viewModel::onKeyPaste,
            onSave = viewModel::onKeySave,
            onRemove = viewModel::onKeyRemove,
            onGetKey = { viewModel.onGetKey(context, sheet.kind) },
            onDismiss = viewModel::onKeyDismiss,
        )
    }
}

@Composable
private fun LanguageGroup(choice: LanguageChoice, onChoose: (LanguageChoice) -> Unit) {
    Group(R.string.settings_language, footnote = R.string.language_footnote) {
        SegmentRow(R.string.language_row, count = LanguageChoice.entries.size) {
            for (option in LanguageChoice.entries) {
                Segment(selected = choice == option, label = languageName(option), onClick = { onChoose(option) })
            }
        }
    }
}

@Composable
private fun languageName(choice: LanguageChoice): String =
    stringResource(
        when (choice) {
            LanguageChoice.SYSTEM -> R.string.language_system
            LanguageChoice.EN -> R.string.language_en
            LanguageChoice.ZH_HANS -> R.string.language_zh
        },
    )

@Composable
private fun LanguageDialog(choice: LanguageChoice, onCancel: () -> Unit, onConfirm: () -> Unit) {
    val title =
        if (choice == LanguageChoice.SYSTEM) {
            stringResource(R.string.language_confirm_system)
        } else {
            stringResource(R.string.language_confirm_title, languageName(choice))
        }
    OnSystemGlass {
        AlertDialog(
            onDismissRequest = onCancel,
            title = { Text(text = title) },
            content = { Text(text = stringResource(R.string.language_confirm_body)) },
            buttons = {
                Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.ITEM_GAP)) {
                    Button(
                        onClick = onCancel,
                        size = ButtonDefaults.buttonSize(height = UiConfig.MIN_TARGET),
                        shape = RoundedCornerShape(UiConfig.MIN_TARGET / 2),
                    ) {
                        Text(text = stringResource(R.string.cancel))
                    }
                    Button(
                        onClick = onConfirm,
                        size = ButtonDefaults.buttonSize(height = UiConfig.MIN_TARGET),
                        shape = RoundedCornerShape(UiConfig.MIN_TARGET / 2),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = GlobeHopColors.action,
                                contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                            ),
                    ) {
                        Text(text = stringResource(R.string.language_restart))
                    }
                }
            },
        )
    }
}

@Composable
private fun Group(caption: Int, footnote: Int? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(UiConfig.SETTINGS_CAPTION_GAP)) {
        Caption(caption)
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(UiConfig.SETTINGS_GROUP_CORNER))
                    .background(PicoTheme.colorScheme.fillTertiary),
            content = content,
        )
        footnote?.let { Caption(it) }
    }
}

@Composable
private fun Caption(text: Int) {
    Text(
        text = stringResource(text),
        modifier = Modifier.padding(start = UiConfig.SETTINGS_CAPTION_INSET, end = UiConfig.SETTINGS_CAPTION_INSET),
        style = PicoTheme.typography.bodySmall,
        color = PicoTheme.colorScheme.labelSecondary,
    )
}

@Composable
private fun ProviderGroup(state: SettingsUiState, onSelect: (FlightProvider) -> Unit) {
    val current = state.settings.effectiveProvider()
    Group(R.string.settings_provider) {
        state.providers.forEachIndexed { index, provider ->
            if (index > 0) HorizontalDivider()
            val selected = provider == current
            ListItem(
                headlineContent = { Text(text = stringResource(provider.nameRes())) },
                modifier =
                    Modifier.fillMaxWidth()
                        .height(UiConfig.SETTINGS_ROW_HEIGHT)
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(provider) }),
                leadingContent = {
                    Checkbox(
                        checked = selected,
                        onCheckedChange = { onSelect(provider) },
                        colors =
                            if (selected) {
                                CheckBoxDefaults.checkboxColors(
                                    backgroundColor = GlobeHopColors.activeField,
                                    contentColor = GlobeHopColors.bone,
                                    borderColor = GlobeHopColors.activeField,
                                )
                            } else {
                                CheckBoxDefaults.checkboxColors()
                            },
                    )
                },
            )
        }
    }
}

@Composable
private fun GlobeGroup(state: SettingsUiState, viewModel: SettingsViewModel) {
    Group(R.string.settings_globe) {
        SwitchRow(R.string.auto_rotate, state.settings.autoRotate, viewModel::onAutoRotate)
        HorizontalDivider()
        SwitchRow(R.string.reduce_motion, state.settings.reduceMotion, viewModel::onReduceMotion)
        HorizontalDivider()
        SegmentRow(R.string.label_size, count = LabelScale.entries.size) {
            for (scale in LabelScale.entries) {
                Segment(
                    selected = state.settings.labelScale == scale,
                    label = stringResource(R.string.label_scale_percent, scale.percent),
                    onClick = { viewModel.onLabelScale(scale) },
                )
            }
        }
    }
}

@Composable
private fun DistanceGroup(units: DistanceUnit, onUnits: (DistanceUnit) -> Unit) {
    Group(R.string.settings_distance) {
        SegmentRow(R.string.units, count = DistanceUnit.entries.size) {
            Segment(selected = units == DistanceUnit.KM, label = stringResource(R.string.units_km), onClick = { onUnits(DistanceUnit.KM) })
            Segment(selected = units == DistanceUnit.MI, label = stringResource(R.string.units_mi), onClick = { onUnits(DistanceUnit.MI) })
        }
    }
}

@Composable
private fun TripsGroup(state: SettingsUiState, onLandmarks: (Boolean) -> Unit) {
    Group(R.string.settings_trips) {
        SwitchRow(R.string.landmarks_in_room, state.settings.landmarks, onLandmarks)
    }
}

@Composable
private fun LiveGroup(state: SettingsUiState, keysReady: Boolean, onLive: (Boolean) -> Unit) {
    Group(R.string.settings_live, footnote = R.string.live_footnote) {
        SwitchRow(
            R.string.live_switch,
            checked = state.settings.liveServices && keysReady,
            onChange = onLive,
            detail = if (keysReady) R.string.live_switch_detail else R.string.live_switch_needs_keys,
            enabled = keysReady,
        )
    }
}

@Composable
private fun KeysGroup(keys: KeysState, onOpen: (ApiKind) -> Unit) {
    Group(R.string.settings_keys, footnote = R.string.keys_footnote) {
        KeyRow(keys.slot(ApiKind.SERPAPI), R.string.key_serpapi_detail, keys.loaded, onOpen)
        HorizontalDivider()
        KeyRow(keys.slot(ApiKind.ANTHROPIC), R.string.key_anthropic_detail, keys.loaded, onOpen)
    }
}

@Composable
private fun KeyRow(slot: KeySlot, detail: Int, loaded: Boolean, onOpen: (ApiKind) -> Unit) {
    ListItem(
        headlineContent = { Text(text = stringResource(serviceName(slot.kind))) },
        modifier = Modifier.fillMaxWidth().heightIn(min = UiConfig.SETTINGS_ROW_HEIGHT).clickable(enabled = loaded) { onOpen(slot.kind) },
        supportingContent = { Text(text = stringResource(detail)) },
        leadingContent = { Icon(painter = painterResource(R.drawable.ic_gh_lock), contentDescription = null) },
        trailingContent = { if (loaded) KeyStatus(slot) },
    )
}

@Composable
private fun KeyStatus(slot: KeySlot) {
    val (main, note) =
        when {
            slot.unreadable -> stringResource(R.string.key_unreadable) to null
            !slot.set -> stringResource(R.string.key_not_added) to null
            else -> stringResource(R.string.key_masked, slot.shown.orEmpty()) to checkText(slot)
        }
    val trouble = slot.unreadable || slot.check == KeyCheckResult.REJECTED || slot.check == KeyCheckResult.REFUSED_ACCESS
    Column(
        modifier = Modifier.padding(end = UiConfig.KEY_STATUS_END),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(UiConfig.KEY_STATUS_GAP),
    ) {
        Text(text = main, style = PicoTheme.typography.labelLarge, color = if (slot.unreadable) PicoTheme.colorScheme.error else PicoTheme.colorScheme.labelPrimary)
        note?.let { Text(text = it, style = PicoTheme.typography.bodySmall, color = if (trouble) PicoTheme.colorScheme.error else PicoTheme.colorScheme.labelSecondary) }
    }
}

@Composable
private fun checkText(slot: KeySlot): String =
    when (slot.check) {
        null -> stringResource(R.string.key_unchecked)
        KeyCheckResult.VALID ->
            slot.searchesLeft?.let { pluralStringResource(R.plurals.key_searches_left, it, it) } ?: stringResource(R.string.key_works)
        KeyCheckResult.NO_SEARCHES_LEFT -> stringResource(R.string.key_no_searches)
        KeyCheckResult.REJECTED -> stringResource(R.string.key_rejected)
        KeyCheckResult.REFUSED_ACCESS -> stringResource(R.string.key_refused_access)
        KeyCheckResult.BUSY, KeyCheckResult.UNREADABLE -> stringResource(R.string.key_check_failed)
        KeyCheckResult.OFFLINE -> stringResource(R.string.key_unchecked)
    }

@Composable
private fun ChupiGroup(state: SettingsUiState, onChupi: (Boolean) -> Unit, onSounds: (Boolean) -> Unit) {
    Group(R.string.settings_chupi, footnote = R.string.chupi_privacy) {
        SwitchRow(R.string.chupi_switch, state.settings.chupi, onChupi, detail = R.string.chupi_switch_detail)
        HorizontalDivider()
        SwitchRow(R.string.chupi_sounds, state.settings.chupiSounds, onSounds, detail = R.string.chupi_sounds_detail)
    }
}

@Composable
private fun RecentsGroup(state: SettingsUiState, onClear: () -> Unit) {
    Group(R.string.recent) {
        val armed = state.clearArmed
        ListItem(
            headlineContent = { Text(text = stringResource(if (armed) R.string.tap_again_clear else R.string.clear_recents)) },
            modifier =
                Modifier.fillMaxWidth()
                    .height(UiConfig.SETTINGS_ROW_HEIGHT)
                    .alpha(if (state.hasRecents) 1f else LocalDisableAlpha.current)
                    .clickable(enabled = state.hasRecents, onClick = onClear),
            leadingContent = { Icon(painter = painterResource(R.drawable.ic_gh_trash), contentDescription = null) },
            colors =
                if (armed) {
                    ListItemDefaults.listItemColors(backgroundColor = GlobeHopColors.selectedFill)
                } else {
                    ListItemDefaults.listItemColors()
                },
        )
    }
}

@Composable
private fun HelpGroup(onReplay: () -> Unit) {
    Group(R.string.settings_help) {
        ListItem(
            headlineContent = { Text(text = stringResource(R.string.settings_replay_tour)) },
            modifier = Modifier.fillMaxWidth().heightIn(min = UiConfig.SETTINGS_ROW_HEIGHT).clickable(onClick = onReplay),
            supportingContent = { Text(text = stringResource(R.string.settings_replay_tour_detail)) },
            leadingContent = { Icon(painter = painterResource(R.drawable.ic_gh_pinch), contentDescription = null) },
        )
    }
}

@Composable
private fun AboutGroup(state: SettingsUiState) {
    Group(R.string.about) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(UiConfig.SETTINGS_ROW_PADDING),
            verticalArrangement = Arrangement.spacedBy(UiConfig.SETTINGS_ABOUT_GAP),
        ) {
            val name = stringResource(R.string.app_name)
            val version = state.version?.let { stringResource(R.string.about_version, it) }
            val secondary = PicoTheme.colorScheme.labelSecondary
            Text(
                text =
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(name) }
                        if (version != null) {
                            append(' ')
                            withStyle(SpanStyle(color = secondary)) { append(version) }
                        }
                    },
                style = PicoTheme.typography.bodyLarge,
                color = PicoTheme.colorScheme.labelPrimary,
            )
            AboutLine(stringResource(R.string.credit_airports, state.snapshotDate))
            AboutLine(stringResource(R.string.credit_airport_names))
            AboutLine(stringResource(R.string.credit_imagery))
            AboutLine(stringResource(R.string.credit_fares))
            AboutLine(stringResource(R.string.credit_guides))
            AboutLine(stringResource(R.string.credit_places))
            AboutLine(stringResource(R.string.credit_plans))
            AboutLine(stringResource(R.string.about_privacy))
            AboutLine(stringResource(R.string.about_trademarks))
        }
    }
}

@Composable
private fun AboutLine(text: String) {
    Text(text = text, style = PicoTheme.typography.bodyLargeMultiline, color = PicoTheme.colorScheme.labelSecondary)
}

@Composable
private fun SwitchRow(label: Int, checked: Boolean, onChange: (Boolean) -> Unit, detail: Int? = null, enabled: Boolean = true) {
    ListItem(
        headlineContent = { Text(text = stringResource(label)) },
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = UiConfig.SETTINGS_ROW_HEIGHT)
                .alpha(if (enabled) 1f else LocalDisableAlpha.current)
                .clickable(enabled = enabled) { onChange(!checked) },
        supportingContent = detail?.let { { Text(text = stringResource(it)) } },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = onChange,
                enabled = enabled,
                colors = SwitchDefaults.switchColors(checkedTrackColor = GlobeHopColors.action),
            )
        },
    )
}

@Composable
private fun SegmentRow(label: Int, count: Int, segments: @Composable RowScope.() -> Unit) {
    val width =
        UiConfig.SETTINGS_SEGMENT_WIDTH * count +
            SegmentControlDefaults.ItemSpace * (count - 1) +
            SegmentControlDefaults.ContainerPadding * 2
    ListItem(
        headlineContent = { Text(text = stringResource(label)) },
        modifier = Modifier.fillMaxWidth().height(UiConfig.SETTINGS_SEGMENT_ROW_HEIGHT),
        trailingContent = { SegmentControl(modifier = Modifier.width(width), content = segments) },
    )
}

@Composable
private fun RowScope.Segment(selected: Boolean, label: String, onClick: () -> Unit) {
    SegmentItem(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.width(UiConfig.SETTINGS_SEGMENT_WIDTH).height(UiConfig.MIN_TARGET),
        colors =
            SegmentControlDefaults.colors(
                selectedItemBackgroundColor = GlobeHopColors.segmentSelected,
                selectedItemContentColor = GlobeHopColors.onSegmentSelected,
            ),
        title = { Text(text = label) },
    )
}
