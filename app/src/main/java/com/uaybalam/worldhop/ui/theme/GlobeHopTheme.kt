package com.uaybalam.worldhop.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.ColorScheme
import com.pico.spatial.ui.design.LocalContentColor
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Typography
import com.pico.spatial.ui.foundation.vibrant.Vibrant
import com.pico.spatial.ui.foundation.vibrant.withVibrant
import com.uaybalam.worldhop.R
import com.uaybalam.worldhop.config.UiConfig
import com.uaybalam.worldhop.platform.LocalAppLocale

@Composable
fun GlobeHopTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    val cjk = LocalAppLocale.current.ui.cjk
    PicoTheme {
        val pico = PicoTheme.typography
        val typography = remember(pico, cjk) { pico.withFontFamily(GlobeHopFonts.sans).let { if (cjk) it.forCjk() else it } }
        val native = PicoTheme.colorScheme
        val colors = if (dark) remember(native) { native.onDarkPanels() } else native
        PicoTheme(colorScheme = colors, typography = typography) {
            CompositionLocalProvider(LocalContentColor provides colors.labelPrimary, content = content)
        }
    }
}

@Composable
fun OnSystemGlass(content: @Composable () -> Unit) = GlobeHopTheme(dark = false, content = content)

fun Modifier.darkPanel(corner: Dp = UiConfig.WINDOW_CORNER, color: Color = GlobeHopColors.panel): Modifier =
    clip(RoundedCornerShape(corner)).background(color)

private fun ColorScheme.onDarkPanels(): ColorScheme =
    copy(
        fillPrimary = GlobeHopColors.panelFillStrong.pinned(),
        fillSecondary = GlobeHopColors.panelFill.pinned(),
        fillTertiary = GlobeHopColors.panelCard.pinned(),
        fillLight = GlobeHopColors.panelFillLight.pinned(),
        labelPrimary = GlobeHopColors.onPanel.pinned(),
        labelSecondary = GlobeHopColors.onPanelSecondary.pinned(),
        labelTertiary = GlobeHopColors.onPanelTertiary.pinned(),
        labelQuaternary = GlobeHopColors.onPanelQuaternary.pinned(),
        lightenHover = GlobeHopColors.panelFill.pinned(),
        lightenPressed = GlobeHopColors.panelPressed.pinned(),
        dividerLine = GlobeHopColors.panelDivider.pinned(),
    )

private fun Color.pinned(): Color = withVibrant(Vibrant.None)

object GlobeHopFonts {
    val sans =
        FontFamily(
            Font(R.font.inter_regular, FontWeight.Normal),
            Font(R.font.inter_medium, FontWeight.Medium),
            Font(R.font.inter_semibold, FontWeight.SemiBold),
            Font(R.font.inter_bold, FontWeight.Bold),
        )

    val mono =
        FontFamily(
            Font(R.font.dm_mono_regular, FontWeight.Normal),
            Font(R.font.dm_mono_medium, FontWeight.Medium),
        )
}

private fun Typography.withFontFamily(family: FontFamily): Typography =
    copy(
        displayLarge = displayLarge.copy(fontFamily = family),
        displayMedium = displayMedium.copy(fontFamily = family),
        displaySmall = displaySmall.copy(fontFamily = family),
        headlineLarge = headlineLarge.copy(fontFamily = family),
        headlineMedium = headlineMedium.copy(fontFamily = family),
        headlineSmall = headlineSmall.copy(fontFamily = family),
        titleLarge = titleLarge.copy(fontFamily = family),
        titleMedium = titleMedium.copy(fontFamily = family),
        titleSmall = titleSmall.copy(fontFamily = family),
        bodyLarge = bodyLarge.copy(fontFamily = family),
        bodyLargeMultiline = bodyLargeMultiline.copy(fontFamily = family),
        bodyMedium = bodyMedium.copy(fontFamily = family),
        bodyMediumMultiline = bodyMediumMultiline.copy(fontFamily = family),
        bodySmall = bodySmall.copy(fontFamily = family),
        bodyTiny = bodyTiny.copy(fontFamily = family),
        labelLarge = labelLarge.copy(fontFamily = family),
        labelMedium = labelMedium.copy(fontFamily = family),
        labelSmall = labelSmall.copy(fontFamily = family),
    )

internal fun Typography.forCjk(): Typography =
    copy(
        displayLarge = displayLarge.cjk(),
        displayMedium = displayMedium.cjk(),
        displaySmall = displaySmall.cjk(),
        headlineLarge = headlineLarge.cjk(),
        headlineMedium = headlineMedium.cjk(),
        headlineSmall = headlineSmall.cjk(),
        titleLarge = titleLarge.cjk(),
        titleMedium = titleMedium.cjk(),
        titleSmall = titleSmall.cjk(),
        bodyLarge = bodyLarge.cjk(lineHeightOf = bodyLargeMultiline),
        bodyLargeMultiline = bodyLargeMultiline.cjk(),
        bodyMedium = bodyMedium.cjk(lineHeightOf = bodyMediumMultiline),
        bodyMediumMultiline = bodyMediumMultiline.cjk(),
        bodySmall = bodySmall.cjk(),
        bodyTiny = bodyTiny.cjk(),
        labelLarge = labelLarge.cjk(),
        labelMedium = labelMedium.cjk(),
        labelSmall = labelSmall.cjk(),
    )

private fun TextStyle.cjk(lineHeightOf: TextStyle? = null): TextStyle {
    if (!fontSize.isSp) return this
    val size = fontSize.value
    val weight =
        when {
            size <= UiConfig.CJK_MEDIUM_MAX_SP -> FontWeight.Medium
            fontWeight == FontWeight.SemiBold -> FontWeight.Bold
            else -> fontWeight
        }
    return copy(
        fontWeight = weight,
        fontSize = maxOf(size, UiConfig.CJK_MIN_SP).sp,
        lineHeight = lineHeightOf?.lineHeight ?: lineHeight,
    )
}
