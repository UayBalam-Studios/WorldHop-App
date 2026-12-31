package com.uaybalam.worldhop.ui.theme

import androidx.compose.ui.graphics.Color

object GlobeHopColors {
    val jaguarCobalt = Color(0xFF094BAB)

    val eyeIndigo = Color(0xFF1D3E8E)

    val cobaltLight = Color(0xFF5A98F2)

    val bone = Color(0xFFFFFFFF)

    val ink = Color(0xFF000000)

    val action = jaguarCobalt

    val activeField = cobaltLight

    val selectedFill = eyeIndigo.copy(alpha = SELECTED_FILL_ALPHA)

    val dateRange = eyeIndigo.copy(alpha = DATE_RANGE_ALPHA)

    val filterSelected = eyeIndigo.copy(alpha = FILTER_SELECTED_ALPHA)

    val segmentSelected = bone

    val onSegmentSelected = jaguarCobalt

    val badge = bone

    val onBadge = jaguarCobalt

    val toast = bone

    val onToast = ink

    val toastAccent = jaguarCobalt

    val pinnedStop = eyeIndigo.copy(alpha = PINNED_STOP_ALPHA)

    val planAccent = cobaltLight

    val pinnedStopIconFill = cobaltLight.copy(alpha = PINNED_ICON_FILL_ALPHA)

    val planIconFill = eyeIndigo.copy(alpha = SELECTED_FILL_ALPHA)

    val dropColumn = eyeIndigo.copy(alpha = DROP_COLUMN_ALPHA)

    val dropSlot = eyeIndigo.copy(alpha = DROP_SLOT_ALPHA)

    val onDropSlot = cobaltLight

    val draggedStop = Color(0xFF30343D).copy(alpha = DRAGGED_STOP_ALPHA)

    val panel = Color(0xFF1A1C21).copy(alpha = PANEL_ALPHA)

    val popupPanel = Color(0xFF22242A).copy(alpha = POPUP_PANEL_ALPHA)

    val onPanel = Color(0xFFF5F5F7)

    val onPanelSecondary = Color(0xFFEBEBF5).copy(alpha = SECONDARY_ALPHA)

    val onPanelTertiary = onPanelSecondary.copy(alpha = TERTIARY_ALPHA)

    val onPanelQuaternary = onPanelSecondary.copy(alpha = QUATERNARY_ALPHA)

    val panelFillStrong = bone.copy(alpha = FILL_STRONG_ALPHA)

    val panelFill = bone.copy(alpha = FILL_ALPHA)

    val panelCard = bone.copy(alpha = CARD_ALPHA)

    val panelFillLight = bone.copy(alpha = FILL_LIGHT_ALPHA)

    val panelDivider = bone.copy(alpha = DIVIDER_ALPHA)

    val panelPressed = bone.copy(alpha = PRESSED_ALPHA)

    val planGrip = onPanelSecondary.copy(alpha = GRIP_ALPHA)

    val tourHalo = cobaltLight.copy(alpha = TOUR_HALO_ALPHA)

    val tourLabel = cobaltLight

    val chatLabel = cobaltLight

    val chatYou = panelFillStrong

    val quotaFree = cobaltLight
    val quotaUsed = panelFillStrong

    val tourIconFill = cobaltLight.copy(alpha = PINNED_ICON_FILL_ALPHA)

    val monthBars = listOf(onPanelSecondary.copy(alpha = MONTH_POOR_ALPHA), onPanelSecondary.copy(alpha = MONTH_OKAY_ALPHA), cobaltLight.copy(alpha = MONTH_GOOD_ALPHA), cobaltLight)

    val monthYours = cobaltLight.copy(alpha = PINNED_ICON_FILL_ALPHA)

    val bestMatch = eyeIndigo.copy(alpha = BEST_MATCH_ALPHA)

    val globeTile = cobaltLight.copy(alpha = GLOBE_TILE_ALPHA)

    private const val SELECTED_FILL_ALPHA = 0.55f
    private const val PINNED_STOP_ALPHA = 0.45f
    private const val PINNED_ICON_FILL_ALPHA = 0.18f
    private const val DROP_COLUMN_ALPHA = 0.18f
    private const val DROP_SLOT_ALPHA = 0.30f
    private const val DRAGGED_STOP_ALPHA = 0.98f
    private const val GRIP_ALPHA = 0.50f
    private const val TOUR_HALO_ALPHA = 0.22f
    private const val DATE_RANGE_ALPHA = 0.85f
    private const val FILTER_SELECTED_ALPHA = 0.80f
    private const val PANEL_ALPHA = 0.78f
    private const val POPUP_PANEL_ALPHA = 0.92f
    private const val SECONDARY_ALPHA = 0.72f
    private const val TERTIARY_ALPHA = 0.38f
    private const val QUATERNARY_ALPHA = 0.18f
    private const val FILL_STRONG_ALPHA = 0.22f
    private const val FILL_ALPHA = 0.08f
    private const val CARD_ALPHA = 0.06f
    private const val FILL_LIGHT_ALPHA = 0.13f
    private const val DIVIDER_ALPHA = 0.08f
    private const val PRESSED_ALPHA = 0.14f
    private const val MONTH_POOR_ALPHA = 0.25f
    private const val MONTH_OKAY_ALPHA = 0.47f
    private const val MONTH_GOOD_ALPHA = 0.62f
    private const val BEST_MATCH_ALPHA = 0.30f
    private const val GLOBE_TILE_ALPHA = 0.16f
}
