package com.sargam.player.core.designsystem

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class SargamColors(
    val isDark: Boolean,
    val background: Color,
    val backgroundGradientTop: Color,
    val backgroundGradientBottom: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceElevated: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val divider: Color,
    val accent: Color,
    val onAccent: Color,
    val chipSelectedBg: Color,
    val chipSelectedText: Color,
    val chipUnselectedBg: Color,
    val chipUnselectedText: Color,
    val glassBackground: Color,
    val glassBorder: Color,
    val glassContent: Color,
    val glassSelectedPill: Color,
    val topScrimColor: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
    val modalContainer: Color,
    val playingHighlight: Color
)

private val DarkSargamColorsBase = SargamColors(
    isDark = true,
    background = Color(0xFF0A0A0A),
    backgroundGradientTop = Color(0xFF0A0A0A),
    backgroundGradientBottom = Color(0xFF0A0A0A),
    surface = SargamSurface,
    surfaceVariant = SargamSurfaceVariant,
    surfaceElevated = SargamSurfaceElevated,
    cardBorder = Color(0x14FFFFFF),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0x99FFFFFF),
    textTertiary = Color(0x66FFFFFF),
    divider = SargamDivider,
    accent = SargamAccentWhite,
    onAccent = Color.Black,
    chipSelectedBg = Color.White,
    chipSelectedText = Color.Black,
    chipUnselectedBg = SargamSurfaceVariant,
    chipUnselectedText = Color(0x99FFFFFF),
    glassBackground = GlassPillBackground,
    glassBorder = GlassBorderHighlight,
    glassContent = Color.White,
    glassSelectedPill = GlassSelectedCapsule,
    topScrimColor = Color(0xCC000000),
    shimmerBase = Color(0xFF1C1C1E),
    shimmerHighlight = Color(0xFF2C2C30),
    modalContainer = Color(0xF5141418),
    playingHighlight = BitChordGreen
)

private val LightSargamColors = SargamColors(
    isDark = false,
    background = SargamLightBackgroundTop,
    backgroundGradientTop = SargamLightBackgroundTop,
    backgroundGradientBottom = SargamLightBackgroundBottom,
    surface = SargamLightSurface,
    surfaceVariant = SargamLightSurfaceVariant,
    surfaceElevated = SargamLightSurface,
    cardBorder = SargamLightCardBorder,
    textPrimary = SargamLightTextPrimary,
    textSecondary = SargamLightTextSecondary,
    textTertiary = Color(0xFF8E8E93),
    divider = SargamLightDivider,
    accent = SargamLightAccent,
    onAccent = Color.White,
    chipSelectedBg = SargamLightAccent,
    chipSelectedText = Color.White,
    chipUnselectedBg = SargamLightSurface,
    chipUnselectedText = SargamLightTextPrimary,
    glassBackground = SargamLightGlassBg,
    glassBorder = SargamLightGlassBorder,
    glassContent = SargamLightTextPrimary,
    glassSelectedPill = SargamLightGlassSelectedPill,
    topScrimColor = Color(0xCCFFFFFF),
    shimmerBase = Color(0xFFF2ECEA),
    shimmerHighlight = Color(0xFFFAF6F5),
    modalContainer = Color(0xFFFAF8F7),
    playingHighlight = SargamLightAccent
)

val LocalSargamColors = compositionLocalOf { DarkSargamColorsBase }

/**
 * CompositionLocal to allow any component in the tree to read the active accent color
 * without passing it down through parameters.
 */
val LocalSargamAccent = compositionLocalOf { SargamAccentWhite }

private val DarkColorScheme = darkColorScheme(
    primary = SargamAccentWhite,
    onPrimary = Color.Black,
    primaryContainer = Color(0x33FFFFFF),
    onPrimaryContainer = Color.White,
    secondary = SargamAccentLime,
    onSecondary = Color.Black,
    background = SargamBlack,
    onBackground = SargamTextPrimary,
    surface = SargamSurface,
    onSurface = SargamTextPrimary,
    surfaceVariant = SargamSurfaceVariant,
    onSurfaceVariant = SargamTextSecondary,
    outline = Color(0x1FFFFFFF),
    outlineVariant = Color(0x14FFFFFF)
)

private val LightColorScheme = lightColorScheme(
    primary = SargamLightAccent,
    onPrimary = Color.White,
    primaryContainer = SargamLightGlassSelectedPill,
    onPrimaryContainer = SargamLightTextPrimary,
    secondary = SargamLightAccent,
    onSecondary = Color.White,
    background = SargamLightBackgroundTop,
    onBackground = SargamLightTextPrimary,
    surface = SargamLightSurface,
    onSurface = SargamLightTextPrimary,
    surfaceVariant = SargamLightSurfaceVariant,
    onSurfaceVariant = SargamLightTextSecondary,
    outline = SargamLightCardBorder,
    outlineVariant = SargamLightDivider
)

/**
 * Applies the theme's background: solid dark in Dark mode, or #FFFFFF -> #FFF7F5 gradient in Light mode.
 */
fun Modifier.sargamBackground(): Modifier = composed {
    val colors = LocalSargamColors.current
    if (colors.isDark) {
        background(colors.background)
    } else {
        background(
            Brush.verticalGradient(
                listOf(colors.backgroundGradientTop, colors.backgroundGradientBottom)
            )
        )
    }
}

/**
 * Applies card surface styling: surface fill with 1dp border (#00000010) and soft shadow in light mode.
 */
fun Modifier.sargamCardSurface(
    shape: Shape = SargamCardShape,
    elevation: Dp = 4.dp
): Modifier = composed {
    val colors = LocalSargamColors.current
    if (colors.isDark) {
        background(colors.surfaceVariant, shape)
    } else {
        shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = Color(0x14000000),
            spotColor = Color(0x1A000000)
        )
            .background(colors.surface, shape)
            .border(1.dp, colors.cardBorder, shape)
    }
}

/**
 * SargamTheme provides Material3 color scheme, SargamColors tokens, typography, shapes,
 * and sets edge-to-edge transparent system bars with dark/light icon appearance.
 */
@Composable
fun SargamTheme(
    darkTheme: Boolean = true,
    accentColor: Color = SargamAccentWhite,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val effectiveAccent = if (darkTheme) accentColor else SargamLightAccent
    val sargamColors = if (darkTheme) {
        DarkSargamColorsBase.copy(accent = effectiveAccent)
    } else {
        LightSargamColors
    }
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()

            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalSargamColors provides sargamColors,
        LocalSargamAccent provides effectiveAccent
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SargamTypography,
            shapes = SargamShapes,
            content = content
        )
    }
}
