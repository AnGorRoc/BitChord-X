package com.music.bitchord.ui.customization

import android.os.Build
import android.view.RoundedCorner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Resolves the physical bottom corner radius of the user's screen so the lifted
 * app viewport can match the hardware display curvature when creating the
 * inverted-corner junction with the personalization sheet.
 *
 * Uses [android.view.WindowInsets.getRoundedCorner] on Android 12+ (API 31+)
 * and falls back to the platform dimen resource on API 26-30.
 */
@Composable
fun rememberDeviceBottomCornerRadius(fallback: Dp = 24.dp): Dp {
    val view = LocalView.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current

    return remember(view, context, density, configuration.orientation, configuration.screenWidthDp, configuration.screenHeightDp) {
        val px = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val insets = view.rootWindowInsets
            val left = insets?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0
            val right = insets?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0
            val topFallback = insets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
            when {
                left > 0 && right > 0 -> (left + right) / 2
                left > 0 -> left
                right > 0 -> right
                topFallback > 0 -> topFallback
                else -> 0
            }
        } else {
            val res = context.resources
            val bottomId = res.getIdentifier("rounded_corner_radius_bottom", "dimen", "android")
            val genericId = res.getIdentifier("rounded_corner_radius", "dimen", "android")
            when {
                bottomId > 0 -> res.getDimensionPixelSize(bottomId)
                genericId > 0 -> res.getDimensionPixelSize(genericId)
                else -> 0
            }
        }

        if (px > 0) {
            with(density) { px.toDp() }.coerceIn(8.dp, 56.dp)
        } else {
            fallback
        }
    }
}
