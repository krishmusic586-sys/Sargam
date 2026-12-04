package com.sargam.player.core.designsystem

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared spacing scale (4, 8, 12, 16, 20, 24, 28, 40 dp) and standard insets for Sargam.
 */
object SargamSpacing {
    val space4: Dp = 4.dp
    val space8: Dp = 8.dp
    val space12: Dp = 12.dp
    val space16: Dp = 16.dp
    val space20: Dp = 20.dp
    val space24: Dp = 24.dp
    val space28: Dp = 28.dp
    val space40: Dp = 40.dp

    val screenHorizontalPadding: Dp = 20.dp
    val sectionSpacingAbove: Dp = 40.dp
    val sectionSpacingBelow: Dp = 16.dp

    // Mini player (64dp) + gap (12dp) + nav bar (68dp) + column padding (12dp) + gap (24dp) = 180dp
    val bottomFloatingBarsPadding: Dp = 180.dp

    @Composable
    fun screenContentPadding(
        top: Dp = 0.dp,
        start: Dp = 0.dp,
        end: Dp = 0.dp,
        additionalBottom: Dp = 0.dp
    ): PaddingValues {
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        return PaddingValues(
            start = start,
            top = top,
            end = end,
            bottom = bottomFloatingBarsPadding + navBarBottom + additionalBottom
        )
    }
}
