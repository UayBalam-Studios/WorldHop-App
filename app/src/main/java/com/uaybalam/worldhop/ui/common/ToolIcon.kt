package com.uaybalam.worldhop.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.ToggleIconButton
import com.pico.spatial.ui.design.ToggleIconButtonDefaults
import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.ui.theme.GlobeHopColors

@Composable
fun ToolIcon(icon: Int, label: Int, enabled: Boolean, description: String? = null, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        size = IconButtonDefaults.iconButtonSize(UiConfig.MIN_TARGET),
        colors =
            IconButtonDefaults.iconButtonColors(
                containerColor = PicoTheme.colorScheme.fillSecondary,
                contentColor = PicoTheme.colorScheme.labelPrimary,
            ),
    ) {
        Icon(painter = painterResource(icon), contentDescription = description ?: stringResource(label))
    }
}

@Composable
fun ToolToggle(icon: Int, label: Int, checked: Boolean, enabled: Boolean, description: String? = null, onClick: () -> Unit) {
    ToggleIconButton(
        checked = checked,
        onCheckedChange = { onClick() },
        enabled = enabled,
        size = ToggleIconButtonDefaults.toggleIconButtonSize(UiConfig.MIN_TARGET),
        colors =
            ToggleIconButtonDefaults.toggleIconButtonColors(
                checkedContainerColor = GlobeHopColors.selectedFill,
                checkedContentColor = PicoTheme.colorScheme.labelPrimary,
                uncheckedContainerColor = PicoTheme.colorScheme.fillSecondary,
                uncheckedContentColor = PicoTheme.colorScheme.labelPrimary,
            ),
    ) {
        Icon(painter = painterResource(icon), contentDescription = description ?: stringResource(label))
    }
}

@Composable
fun SmallBadge(text: String, description: String, modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .height(UiConfig.SHELF_BADGE_HEIGHT)
                .clip(RoundedCornerShape(UiConfig.SHELF_BADGE_CORNER))
                .background(GlobeHopColors.badge)
                .padding(horizontal = UiConfig.SHELF_BADGE_PADDING)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = PicoTheme.typography.labelSmall, color = GlobeHopColors.onBadge)
    }
}

@Composable
fun CountBadge(count: Int, modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .defaultMinSize(minWidth = UiConfig.TRIPS_COUNT_BADGE, minHeight = UiConfig.TRIPS_COUNT_BADGE)
                .clip(CircleShape)
                .background(GlobeHopColors.badge)
                .padding(horizontal = UiConfig.NEW_BADGE_PADDING),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = count.toString(), style = PicoTheme.typography.labelLarge, color = GlobeHopColors.onBadge)
    }
}
