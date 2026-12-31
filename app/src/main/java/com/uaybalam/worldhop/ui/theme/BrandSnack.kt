package com.uaybalam.worldhop.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.SnackbarDuration
import com.pico.spatial.ui.design.windows.SnackbarHostState
import com.pico.spatial.ui.design.windows.SnackbarResult

suspend fun SnackbarHostState.showBrand(
    message: String,
    icon: Int? = null,
    action: String? = null,
    duration: SnackbarDuration = SnackbarDuration.Default,
): SnackbarResult =
    show(
        message = { Text(text = message, color = GlobeHopColors.onToast) },
        leadingIcon =
            if (icon != null) {
                { Icon(painter = painterResource(icon), contentDescription = null, tint = GlobeHopColors.toastAccent) }
            } else {
                null
            },
        trailingActions =
            if (action != null) {
                {
                    Button(
                        onClick = { performAction() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = GlobeHopColors.toastAccent),
                    ) {
                        Text(text = action)
                    }
                }
            } else {
                null
            },
        duration = duration,
        enableBackgroundMaterial = false,
        backgroundColor = GlobeHopColors.toast,
    )
