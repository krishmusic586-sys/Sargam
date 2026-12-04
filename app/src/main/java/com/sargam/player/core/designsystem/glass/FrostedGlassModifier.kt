package com.sargam.player.core.designsystem.glass

import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * FrostedGlassModifier provides graceful degradation:
 * 1. On Android 12+ (API 31+), uses native RenderEffect / Modifier.blur
 * 2. On older devices or when reduceDynamicBlur is enabled, applies no blur
 *    and relies on high-quality translucent alpha fills.
 */
fun Modifier.frostedGlassBlur(
    blurRadius: Dp = 24.dp,
    enabled: Boolean = true
): Modifier {
    if (!enabled) return this

    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.blur(radius = blurRadius)
    } else {
        this // Graceful fallback to solid translucent fill below API 31
    }
}
