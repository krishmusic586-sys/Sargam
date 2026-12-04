package com.sargam.player.core.designsystem.palette

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

@Immutable
data class PaletteColors(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val baseDark: Color = Color(0xFF0A0A0E),
    val background: Color = Color(0xFF08080A),
    val surface: Color = Color(0xFF141418)
)

val NeutralDarkGrayPalette = PaletteColors(
    primary = Color(0xFF2C2C32),
    secondary = Color(0xFF18181C),
    tertiary = Color(0xFF3A3A42),
    baseDark = Color(0xFF0F0F12),
    background = Color(0xFF0D0D10),
    surface = Color(0xFF1E1E24)
)

/**
 * Cache for cover art extracted palette colors keyed by cover URL.
 */
object CoverColorCache {
    private val cache = ConcurrentHashMap<String, PaletteColors>()

    fun get(url: String): PaletteColors? = cache[url]

    fun put(url: String, colors: PaletteColors) {
        if (url.isNotBlank()) {
            cache[url] = colors
        }
    }

    fun clear() {
        cache.clear()
    }
}

/**
 * Shared color extraction function used by card layout, full-cover layout, and mini player tint (R2-1).
 *
 * a) Downscales cover to about 64x64, runs Palette, collects swatches.
 * b) Ranks swatches by POPULATION (area), ignoring swatches < 8% and near-white/near-black.
 * c) Takes up to 3 colors with different hues (distance >= 25 deg); biggest is base.
 * d) Darkens colors so white text has contrast at least 4.5:1 (lower lightness, keep hue).
 */
fun extractCoverColors(bitmap: Bitmap): PaletteColors {
    val scaled = if (bitmap.width != 64 || bitmap.height != 64) {
        Bitmap.createScaledBitmap(bitmap, 64, 64, true)
    } else {
        bitmap
    }

    val palette = Palette.from(scaled).generate()
    val swatches = palette.swatches
    if (swatches.isEmpty()) {
        return NeutralDarkGrayPalette
    }

    val totalPixels = maxOf(scaled.width * scaled.height, swatches.sumOf { it.population }).coerceAtLeast(1)
    val sortedByPopulation = swatches.sortedByDescending { it.population }

    // Ignore swatches with population below 8% of the pixels (R2-1)
    val minPixels = (totalPixels * 0.08f).toInt()
    val aboveThreshold = sortedByPopulation.filter { it.population >= minPixels }

    val hsl = FloatArray(3)
    fun isNearWhiteOrBlack(rgb: Int): Boolean {
        ColorUtils.colorToHSL(rgb, hsl)
        val l = hsl[2]
        val s = hsl[1]
        return l < 0.08f || (l > 0.92f && s < 0.20f)
    }

    val nonMonochrome = aboveThreshold.filter { !isNearWhiteOrBlack(it.rgb) }
    val candidates = when {
        nonMonochrome.isNotEmpty() -> nonMonochrome
        aboveThreshold.isNotEmpty() -> aboveThreshold
        else -> sortedByPopulation.filter { !isNearWhiteOrBlack(it.rgb) }.ifEmpty { sortedByPopulation }
    }

    fun getHue(rgb: Int): Float {
        val h = FloatArray(3)
        ColorUtils.colorToHSL(rgb, h)
        return h[0]
    }

    fun hueDistance(h1: Float, h2: Float): Float {
        val diff = abs(h1 - h2) % 360f
        return if (diff > 180f) 360f - diff else diff
    }

    val selectedRgb = mutableListOf<Int>()
    for (swatch in candidates) {
        if (swatch.population < minPixels && selectedRgb.isNotEmpty()) continue
        val candHue = getHue(swatch.rgb)
        val isDistinct = selectedRgb.all { chosen ->
            hueDistance(candHue, getHue(chosen)) >= 25f
        }
        if (isDistinct) {
            selectedRgb.add(swatch.rgb)
            if (selectedRgb.size == 3) break
        }
    }

    val baseRgb = selectedRgb.firstOrNull() ?: candidates.first().rgb
    val glow1Rgb = selectedRgb.getOrNull(1) ?: run {
        val h = FloatArray(3)
        ColorUtils.colorToHSL(baseRgb, h)
        h[0] = (h[0] + 30f) % 360f
        ColorUtils.HSLToColor(h)
    }
    val glow2Rgb = selectedRgb.getOrNull(2) ?: run {
        val h = FloatArray(3)
        ColorUtils.colorToHSL(baseRgb, h)
        h[0] = (h[0] + 330f) % 360f
        ColorUtils.HSLToColor(h)
    }

    fun darkenForContrast(rgb: Int, targetLightness: Float): Color {
        val h = FloatArray(3)
        ColorUtils.colorToHSL(rgb, h)
        h[2] = targetLightness.coerceIn(0.10f, 0.35f)
        var colorInt = ColorUtils.HSLToColor(h)
        while (ColorUtils.calculateContrast(android.graphics.Color.WHITE, colorInt) < 4.5 && h[2] > 0.08f) {
            h[2] -= 0.02f
            colorInt = ColorUtils.HSLToColor(h)
        }
        return Color(colorInt)
    }

    val baseTop = darkenForContrast(baseRgb, 0.35f)
    val baseBottom = darkenForContrast(baseRgb, 0.15f)
    val glow1 = darkenForContrast(glow1Rgb, 0.32f)
    val glow2 = darkenForContrast(glow2Rgb, 0.28f)

    return PaletteColors(
        primary = baseTop,
        secondary = glow1,
        tertiary = glow2,
        baseDark = baseBottom,
        background = baseBottom,
        surface = baseTop.copy(alpha = 0.25f)
    )
}

/**
 * Extracts dominant cover art colors asynchronously using area-based Palette extraction.
 * Caches results per cover URL.
 */
@Composable
fun rememberArtworkPalette(
    artworkUri: String?,
    seed: String
): PaletteColors {
    val context = LocalContext.current
    val fallbackColors = remember(artworkUri) {
        NeutralDarkGrayPalette
    }

    val colorsState = produceState(
        initialValue = artworkUri?.let { CoverColorCache.get(it) } ?: fallbackColors,
        key1 = artworkUri,
        key2 = seed
    ) {
        if (!artworkUri.isNullOrBlank()) {
            val cached = CoverColorCache.get(artworkUri)
            if (cached != null) {
                value = cached
                return@produceState
            }

            try {
                val imageLoader = context.imageLoader
                val request = ImageRequest.Builder(context)
                    .data(artworkUri)
                    .allowHardware(false)
                    .size(64, 64)
                    .build()

                val result = (imageLoader.execute(request) as? SuccessResult)?.drawable
                val bitmap = (result as? BitmapDrawable)?.bitmap

                if (bitmap != null && !bitmap.isRecycled) {
                    val paletteColors = withContext(Dispatchers.Default) {
                        try {
                            val safeBitmap = if (bitmap.config == Bitmap.Config.HARDWARE) {
                                bitmap.copy(Bitmap.Config.ARGB_8888, false)
                            } else {
                                bitmap
                            }
                            if (safeBitmap != null && !safeBitmap.isRecycled) {
                                extractCoverColors(safeBitmap)
                            } else {
                                fallbackColors
                            }
                        } catch (_: Exception) {
                            fallbackColors
                        }
                    }
                    CoverColorCache.put(artworkUri, paletteColors)
                    value = paletteColors
                } else {
                    value = fallbackColors
                }
            } catch (_: Exception) {
                value = fallbackColors
            }
        } else {
            value = fallbackColors
        }
    }

    return colorsState.value
}

/**
 * Cache for artist page colors keyed by artist ID or name.
 */
object ArtistColorCache {
    private val cache = ConcurrentHashMap<String, Color>()

    fun get(artistKey: String): Color? = cache[artistKey]
    fun put(artistKey: String, color: Color) {
        if (artistKey.isNotBlank()) {
            cache[artistKey] = color
        }
    }
}

/**
 * Darkens a color for the bottom gradient stop of the artist/album page.
 */
fun Color.darkenedForGradient(factor: Float = 0.5f): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(this.toArgb(), hsl)
    hsl[2] = (hsl[2] * factor).coerceIn(0.06f, 0.16f)
    return Color(ColorUtils.HSLToColor(hsl))
}

/**
 * Creates a lighter translucent tint of the color for cards and rows.
 */
fun Color.lighterTranslucentTint(alpha: Float = 0.35f): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(this.toArgb(), hsl)
    hsl[2] = (hsl[2] * 1.35f).coerceIn(0.30f, 0.45f)
    return Color(ColorUtils.HSLToColor(hsl)).copy(alpha = alpha)
}

/**
 * Extracts the dominant/dark-vibrant color of an artist photo via software bitmap Palette,
 * darkens to 25-30% lightness, caches it per artist ID, and falls back to #1B1B1B.
 */
@Composable
fun rememberArtistPageColor(
    artistKey: String,
    photoUrl: String?
): Color {
    val context = LocalContext.current
    val fallback = remember { Color(0xFF1B1B1B) }
    val initial = remember(artistKey) {
        ArtistColorCache.get(artistKey) ?: fallback
    }

    val colorState = produceState(initialValue = initial, key1 = artistKey, key2 = photoUrl) {
        val cached = ArtistColorCache.get(artistKey)
        if (cached != null) {
            value = cached
            return@produceState
        }

        if (photoUrl.isNullOrBlank()) {
            value = fallback
            return@produceState
        }

        try {
            val imageLoader = context.imageLoader
            val request = ImageRequest.Builder(context)
                .data(photoUrl)
                .allowHardware(false)
                .size(64, 64)
                .build()

            val result = (imageLoader.execute(request) as? SuccessResult)?.drawable
            val bitmap = (result as? BitmapDrawable)?.bitmap

            if (bitmap != null && !bitmap.isRecycled) {
                val extracted = withContext(Dispatchers.Default) {
                    try {
                        val safeBitmap = if (bitmap.config == Bitmap.Config.HARDWARE) {
                            bitmap.copy(Bitmap.Config.ARGB_8888, false)
                        } else {
                            bitmap
                        }
                        if (safeBitmap != null && !safeBitmap.isRecycled) {
                            val colors = extractCoverColors(safeBitmap)
                            colors.primary
                        } else {
                            fallback
                        }
                    } catch (_: Exception) {
                        fallback
                    }
                }
                ArtistColorCache.put(artistKey, extracted)
                value = extracted
            } else {
                value = fallback
            }
        } catch (_: Exception) {
            value = fallback
        }
    }

    return colorState.value
}

/**
 * Deterministic fallback palette from seed string used in tests and offline state.
 */
fun generateFallbackPalette(seed: String): PaletteColors {
    val hash = kotlin.math.abs(seed.hashCode())
    val presetPalettes = listOf(
        PaletteColors(
            primary = Color(0xFFFF416C),
            secondary = Color(0xFF4A0E17),
            tertiary = Color(0xFFFF4B2B)
        ),
        PaletteColors(
            primary = Color(0xFFA6E34A),
            secondary = Color(0xFF132B0E),
            tertiary = Color(0xFF7BC62D)
        ),
        PaletteColors(
            primary = Color(0xFF8A2387),
            secondary = Color(0xFF1A102F),
            tertiary = Color(0xFFE94057)
        ),
        PaletteColors(
            primary = Color(0xFFF27121),
            secondary = Color(0xFF381414),
            tertiary = Color(0xFFE94057)
        ),
        PaletteColors(
            primary = Color(0xFF00C9FF),
            secondary = Color(0xFF0C2433),
            tertiary = Color(0xFF92FE9D)
        ),
        PaletteColors(
            primary = Color(0xFF654EA3),
            secondary = Color(0xFF1B142F),
            tertiary = Color(0xFFEAAFC8)
        )
    )
    return presetPalettes[hash % presetPalettes.size]
}

