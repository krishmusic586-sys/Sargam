package com.sargam.player.core.designsystem

import androidx.compose.ui.graphics.Color

/**
 * Sargam Design System Color Palette.
 *
 * We embrace a "True Black" (#000000) canvas for OLED battery efficiency and
 * maximum visual contrast with translucent liquid-glass surfaces and vivid album art.
 */

// Canvas & Surfaces
val SargamBlack = Color(0xFF000000)
val SargamSurface = Color(0xFF121214)
val SargamSurfaceVariant = Color(0xFF1C1C1E)
val SargamSurfaceElevated = Color(0xFF242428)

// Brand Accents
val SargamAccentCoral = Color(0xFFFF3B3B) // Legacy red-coral accent (kept for picker)
val SargamAccentWhite = Color(0xFFFFFFFF) // New default white accent
val SargamAccentLime = Color(0xFFA6E34A)  // App icon brand lime green
val SargamAccentLimeDark = Color(0xFF7BC62D)
val BitChordGreen = Color(0xFF22C55E)        // BitChord playing marker lime-green

// Light Theme Tokens (Apple Music-inspired warm rose-copper light mode)
val SargamLightBackgroundTop = Color(0xFFFFFFFF)
val SargamLightBackgroundBottom = Color(0xFFFFF7F5)
val SargamLightSurface = Color(0xFFFFFFFF)
val SargamLightSurfaceVariant = Color(0xFFF6F0EE)
val SargamLightCardBorder = Color(0x10000000)      // #00000010
val SargamLightDivider = Color(0x0F000000)         // #0000000F
val SargamLightTextPrimary = Color(0xFF1A1A1A)     // #1A1A1A
val SargamLightTextSecondary = Color(0xFF6B6B70)   // #6B6B70
val SargamLightAccent = Color(0xFFD6454F)          // Rose-copper single accent
val SargamLightGlassBg = Color(0xEBFFFFFF)         // White at 92% alpha
val SargamLightGlassBorder = Color(0x1A000000)     // 1dp border #0000001A
val SargamLightGlassSelectedPill = Color(0x1CD6454F)

// Typography & Content Colors
val SargamTextPrimary = Color(0xFFFFFFFF)
val SargamTextSecondary = Color(0x99FFFFFF) // 60% opacity white
val SargamTextTertiary = Color(0x66FFFFFF)  // 40% opacity white
val SargamDivider = Color(0x1FFFFFFF)

// Glass & Translucent Highlights
val GlassBorderSubtle = Color(0x1FFFFFFF)   // 12% white 1dp stroke
val GlassBorderHighlight = Color(0x1FFFFFFF)// 12% white 1dp border
val GlassPillBackground = Color(0xE0121214) // Surface colour (#121214) at 88% alpha
val GlassPillFallback = Color(0xE0121214)   // Surface colour (#121214) at 88% alpha
val GlassSelectedCapsule = Color(0x33FFFFFF) // Soft white translucent selected tab capsule

// Search Category Tile Gradient Colors
val CategoryMint = Color(0xFF38B2AC)
val CategoryIndigo = Color(0xFF5A45FF)
val CategoryCoralRed = Color(0xFFE53935)
val CategoryHotPink = Color(0xFFE91E63)
val CategoryAmber = Color(0xFFFF9800)
val CategoryCobalt = Color(0xFF1E88E5)
val CategoryPurple = Color(0xFF8E24AA)
val CategoryTeal = Color(0xFF00897B)
